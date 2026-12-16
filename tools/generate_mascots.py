#!/usr/bin/env python3
"""Build the original, texture-free VRM 1.0 avatars using only Python stdlib."""
import math
import struct
import json
from pathlib import Path
from collections import defaultdict

TARGET=Path(__file__).resolve().parents[1]/'app/src/main/assets/mascots'
TAU=2*math.pi
def rgb(hex):
    s=[int(hex[i:i+2],16)/255 for i in (0,2,4)]
    return [round(x**2.2,6) for x in s]
class Avatar:
    def __init__(self, flavor,title):
        self.flavor,self.title=flavor,title
        self.a=defaultdict(lambda:[[],[],[],[]])
        self.bones={}
        self.nodes=[]
        self.pivots=[]
        def add(n,p,parent=None):
            self.bones[n]=len(self.nodes)
            dp=tuple(x-y for x,y in zip(p,self.pivots[self.bones[parent]])) if parent else p
            self.nodes.append(dict(name=n,translation=dp))
            self.pivots.append(p)
            if parent:self.nodes[self.bones[parent]].setdefault('children',[]).append(self.bones[n])
        add('hips',(0,.40,0))
        add('spine',(0,.53,0),'hips')
        add('chest',(0,.63,0),'spine')
        add('neck',(0,.72,0),'chest')
        add('head',(0,.83,0),'neck')
        for pre,s in [('left',1),('right',-1)]:
            add(pre+'Shoulder',(s*.22,.66,0),'chest')
            add(pre+'UpperArm',(s*.30,.60,0),pre+'Shoulder')
            add(pre+'LowerArm',(s*.39,.53,.01),pre+'UpperArm')
            add(pre+'Hand',(s*.45,.48,.035),pre+'LowerArm')
            add(pre+'UpperLeg',(s*.14,.35,0),'hips')
            add(pre+'LowerLeg',(s*.15,.23,.01),pre+'UpperLeg')
            add(pre+'Foot',(s*.17,.105,.04),pre+'LowerLeg')
            add(pre+'Toes',(s*.17,.08,.13),pre+'Foot')
    def egg(self,col,c,r,b='head',roll=0,n=16,m=10,glow=0,taper=0):
        ps,ns,js,idx=self.a[(col,glow)]; k=len(ps)//3
        co,si=math.cos(roll),math.sin(roll)
        def rot(v):return v[0]*co-v[1]*si,v[0]*si+v[1]*co,v[2]
        def v(x,y,z):
            f=1-taper*y
            ps.extend(round(a+h,6) for a,h in zip(c,rot((x*r[0]*f,y*r[1],z*r[2]*f))))
            norm=rot((x/r[0]/f,(y+taper*(x*x+z*z)/f)/r[1],z/r[2]/f)); vlen=math.sqrt(sum(t*t for t in norm))
            ns.extend(round(t/vlen,6) for t in norm); js.extend([self.bones[b],0,0,0])
        v(0,1,0)
        for j in range(1,m):
            p=math.pi*j/m
            for i in range(n):
                h=TAU*i/n
                v(math.sin(p)*math.cos(h),math.cos(p),math.sin(p)*math.sin(h))
        end=len(ps)//3
        v(0,-1,0)
        for i in range(n):
            an=k+1+i; bn=k+1+(i+1)%n
            idx.extend((k,bn,an))
            for j in range(m-2):
                lo,ln=an+j*n,bn+j*n
                idx.extend((lo,ln,lo+n,ln,ln+n,lo+n))
            lo,ln=an+(m-2)*n,bn+(m-2)*n
            idx.extend((lo,ln,end))
    def cord(self,col,points,r=.024,b='head'):
        # Parallel, rounded tube rings along a Catmull-Rom spline.
        p=[points[0],*points,points[-1]]
        samples=[]
        for a,c,d,e in zip(p,p[1:],p[2:],p[3:]):
            for i in range(6):
                t=i/6
                samples.append(tuple(.5*((2*y)+(-x+z)*t+(2*x-5*y+4*z-w)*t*t+(-x+3*y-3*z+w)*t**3) for x,y,z,w in zip(a,c,d,e)))
        samples.append(points[-1])
        def cross(u,v): return (u[1]*v[2]-u[2]*v[1],u[2]*v[0]-u[0]*v[2],u[0]*v[1]-u[1]*v[0])
        def norm(u):
            k=math.sqrt(sum(x*x for x in u));return tuple(x/k for x in u)
        def difference(u,v):return tuple(x-y for x,y in zip(u,v))
        ps,ns,js,idx=self.a[(col,0)]; k=len(ps)//3; n=10
        for i,c in enumerate(samples):
            t=norm(difference(samples[min(i+1,len(samples)-1)],samples[max(0,i-1)]))
            a=norm(cross(t,(0.,0.,1.) if abs(t[2])<.80 else (0.,1.,0.)))
            b2=cross(t,a)
            for j in range(n):
                h=TAU*j/n
                v=tuple(x*math.cos(h)+y*math.sin(h) for x,y in zip(a,b2))
                ps.extend(x+r*z for x,z in zip(c,v));ns.extend(v);js.extend([self.bones[b],0,0,0])
        for i in range(len(samples)-1):
            for j in range(n):
                a=k+i*n+j; c=k+i*n+(j+1)%n
                idx.extend((a,c,a+n,c,c+n,a+n))
        for q in (points[0],points[-1]):
            self.egg(col,q,(r,r,r),b,n=10,m=6)
    def face(self,large=False):
        z=.354 if self.flavor=='doll' else (.385 if not large else .435)
        y=.934 if not large else .79
        x=.169 if not large else .143
        iris={'cat':'603C69','rabbit':'61527D','slime':'176775','doll':'51446F'}[self.flavor]
        for s in (-1,1):
            self.egg('3B294A',(s*x,y,z),(.069,.088,.038),n=20)
            self.egg(iris,(s*x,y-.014,z+.031),(.042,.055,.019),n=18)
            self.egg('FFFFFF',(s*x-.020,y+.029,z+.034),(.023,.026,.012),glow=.14)
            self.egg('E3F5FF',(s*x+.025,y-.032,z+.043),(.010,.011,.007),n=12,glow=.12)
            self.egg('FF9EBB',(s*(x+.100),y-.105,z-.048),(.057,.028,.018),n=18)
        if self.flavor=='cat':
            self.egg('B15D81',(0,y-.105,z+.043),(.037,.024,.021))
            self.cord('6F4361',[(-.080,y-.133,z+.025),(-.051,y-.151,z+.044),(0,y-.128,z+.050),(.051,y-.151,z+.044),(.080,y-.133,z+.025)],.013)
            for s in (-1,1):
                for k in range(2):
                    self.cord('996D99',[(s*.277,y-.077-.047*k,z-.056),(s*.326,y-.060-.054*k,z-.086),(s*.367,y-.061-.057*k,z-.125)],.010)
        else:
            self.cord(iris,[(-.042,y-.112,z+.046),(0,y-.138,z+.061),(.042,y-.112,z+.046)],.014)
    def limbs(self,body,paw):
        for s,side in [(-1,'right'),(1,'left')]:
            self.egg(body,(s*.323,.571,.019),(.092,.109,.085),side+'UpperArm',roll=s*.50)
            self.egg(body,(s*.396,.507,.026),(.088,.093,.089),side+'LowerArm',roll=s*.65)
            self.egg(paw,(s*.440,.471,.048),(.090,.087,.101),side+'Hand')
            self.egg(body,(s*.148,.269,.014),(.115,.126,.095),side+'UpperLeg')
            self.egg(body,(s*.154,.181,.019),(.110,.103,.102),side+'LowerLeg')
            self.egg(paw,(s*.167,.094,.084),(.139,.094,.180),side+'Foot')
    def decorate(self):
        if self.flavor=='cat':
            plum,lilac,pale='B289D5','CDB3E7','FFF1F5'
            self.limbs(plum,pale)
            self.egg(plum,(0,.463,0),(.320,.337,.245),'spine')
            self.egg(pale,(0,.454,.151),(.205,.225,.117),'spine')
            self.egg(lilac,(0,.918,0),(.418,.336,.382))
            for s in (-1,1):
                # Slightly angled, padded cat ears with a rosy inner ear.
                self.egg(lilac,(s*.285,1.185,-.016),(.147,.206,.123),roll=-s*.35,n=20,taper=.62)
                self.egg('F6AAC7',(s*.299,1.223,.078),(.088,.128,.056),roll=-s*.35,n=18,taper=.52)
                self.egg(pale,(s*.085,.803,.356),(.136,.100,.080))
                self.egg(plum,(s*.087,1.158,.275),(.026,.073,.047),roll=-s*.27)
            self.cord('A172C8',[(.232,.395,-.15),(.408,.42,-.214),(.507,.54,-.212),(.515,.636,-.189),(.467,.702,-.172)],.055,'hips')
            self.egg('FFDF9F',(0,.657,.219),(.079,.068,.041),'chest',glow=.04)
            self.egg('A66B27',(0,.637,.257),(.018,.008,.006),'chest')
        elif self.flavor=='rabbit':
            peach,pale,apricot='F1BC9E','FFF3E7','FFCCA8'
            self.limbs(peach,pale)
            self.egg(peach,(0,.457,0),(.308,.333,.248),'spine')
            self.egg(pale,(0,.441,.165),(.192,.215,.101),'spine')
            self.egg(pale,(0,.909,0),(.390,.323,.384))
            for s in (-1,1):
                self.egg(pale,(s*.210,1.293,-.015),(.116,.362,.113),roll=-s*.20,n=22)
                self.egg('F6A0AC',(s*.225,1.323,.074),(.067,.276,.041),roll=-s*.20,n=18)
            self.egg(pale,(0,.303,-.257),(.125,.122,.126),'hips')
            # A two-tone bow with a rounded knot and two floating ribbon tails.
            self.egg('8EC9B3',(-.087,.670,.235),(.090,.050,.034),'chest',roll=.45)
            self.egg('8EC9B3',(.087,.670,.235),(.090,.050,.034),'chest',roll=-.45)
            self.egg('C7F0C6',(0,.668,.268),(.045,.042,.027),'chest')
            for s in (-1,1):
                self.egg('8EC9B3',(s*.047,.611,.229),(.030,.066,.025),'chest',roll=s*.47)
        elif self.flavor=='doll':
            skin,cream,ink,teal,red='FFE0C5','FFF4D8','4F3655','428A85','E77286'
            for sign,side in [(-1,'right'),(1,'left')]:
                self.egg(teal,(sign*.307,.597,.014),(.101,.097,.091),side+'UpperArm',roll=sign*.52)
                self.egg(skin,(sign*.372,.529,.027),(.075,.091,.074),side+'LowerArm',roll=sign*.62)
                self.egg(skin,(sign*.434,.465,.049),(.081,.082,.083),side+'Hand')
                self.egg(cream,(sign*.148,.265,.000),(.085,.132,.084),side+'UpperLeg')
                self.egg(cream,(sign*.154,.173,.016),(.084,.108,.084),side+'LowerLeg')
                self.egg(ink,(sign*.170,.076,.073),(.114,.076,.143),side+'Foot',n=18)
            self.egg(teal,(0,.413,0),(.299,.259,.230),'hips',taper=.44,n=22,m=14)
            self.egg(teal,(0,.600,0),(.245,.174,.166),'spine',n=20)
            self.egg(cream,(0,.450,.232),(.148,.140,.048),'spine')
            for y in (.583,.637):
                self.egg('FFC973',(0,y,.178),(.025,.025,.017),'spine',n=12,m=8)
            self.egg(ink,(0,.955,-.107),(.423,.347,.334),n=22)
            self.egg(skin,(0,.920,.060),(.360,.315,.328),n=24,m=15)
            for sign in (-1,1):
                self.egg(ink,(sign*.315,.930,.109),(.102,.261,.224),roll=sign*.11,n=20)
            self.egg(ink,(-.118,1.166,.207),(.254,.112,.153),roll=.30,n=20)
            self.egg('61436B',(.148,1.151,.209),(.194,.091,.147),roll=-.25,n=20)
            # Ribbon, not cat ears: two short lobes and a center knot.
            for sign in (-1,1):
                self.egg(red,(.022+sign*.081,1.279,.152),(.084,.050,.037),roll=sign*.38,n=18)
            self.egg('FF9D9D',(.022,1.285,.172),(.036,.044,.036),n=16)
        else:
            teal,sky,pale='70D5BD','9DEBD1','D6FFF0'
            # Low raindrop silhouette; paddles and feet still follow the shared humanoid motions.
            for s,side in [(-1,'right'),(1,'left')]:
                self.egg(teal,(s*.376,.455,.015),(.137,.103,.100),side+'LowerArm',roll=s*.32)
                self.egg(pale,(s*.446,.424,.055),(.076,.069,.087),side+'Hand')
                self.egg(teal,(s*.195,.110,.062),(.161,.110,.170),side+'Foot')
            self.egg(teal,(0,.344,0),(.463,.313,.378),'spine',n=24,m=16)
            self.egg(sky,(0,.657,0),(.449,.411,.451),'head',n=28,m=18)
            self.egg(pale,(0,.383,.299),(.294,.193,.111),'spine',n=20)
            self.egg(sky,(0,1.066,-.022),(.083,.101,.085))
            self.egg('63A983',(-.084,1.168,-.010),(.055,.126,.034),roll=.69,n=18)
            self.egg('84BD7F',(.092,1.160,-.004),(.052,.115,.034),roll=-.65,n=18)
            self.egg('EEFFF2',(-.227,.947,.294),(.040,.072,.021),roll=-.40,glow=.12,n=18)
        self.face(self.flavor=='slime')
    def save(self):
        self.decorate()
        root=dict(asset=dict(version='2.0',generator='VRM Habitat original mascots'),scene=0,scenes=[{'nodes':[0,len(self.nodes)]}],
            nodes=[*self.nodes,dict(name='Geometry',mesh=0,skin=0)],meshes=[dict(primitives=[])],materials=[],accessors=[],bufferViews=[],
            extensionsUsed=['VRMC_vrm'],extensions={'VRMC_vrm':dict(specVersion='1.0',meta=dict(name=self.title,version='1.0',authors=['VRM Habitat'],licenseUrl='https://vrm.dev/licenses/1.0/',avatarPermission='everyone',allowExcessivelyViolentUsage=False,allowExcessivelySexualUsage=False,commercialUsage='personalNonProfit',allowPoliticalOrReligiousUsage=False,allowAntisocialOrHateUsage=False,creditNotation='unnecessary',allowRedistribution=True,modification='allowModificationRedistribution'),humanoid={'humanBones':{n:{'node':i} for n,i in self.bones.items()}})})
        blob=bytearray()
        def acc(vals,fmt,typ,comp,arity,minmax=False,target=None):
            blob.extend(b'\x00'*((-len(blob))%4));start=len(blob)
            blob.extend(struct.pack('<'+str(len(vals))+fmt,*vals))
            vw=dict(buffer=0,byteOffset=start,byteLength=len(blob)-start)
            if target:vw['target']=target
            ai=dict(bufferView=len(root['bufferViews']),componentType=comp,type=typ,count=len(vals)//arity)
            root['bufferViews'].append(vw)
            if minmax:
                ai['min']=[min(vals[k::arity]) for k in range(arity)]
                ai['max']=[max(vals[k::arity]) for k in range(arity)]
            root['accessors'].append(ai)
            return len(root['accessors'])-1
        ib=[]
        for x,y,z in self.pivots:
            ib.extend([1,0,0,0,0,1,0,0,0,0,1,0,-x,-y,-z,1])
        root['skins']=[dict(name='Mascot rig',skeleton=0,joints=list(range(len(self.pivots))),inverseBindMatrices=acc(ib,'f','MAT4',5126,16))]
        for (hexcol,glow),(pos,nor,j,idx) in self.a.items():
            color=rgb(hexcol)
            mat=dict(name=hexcol,pbrMetallicRoughness=dict(baseColorFactor=[*color,1],metallicFactor=0,roughnessFactor=.83))
            if glow:mat['emissiveFactor']=[round(c*glow,5) for c in color]
            matid=len(root['materials']);root['materials'].append(mat)
            root['meshes'][0]['primitives'].append(dict(material=matid,attributes=dict(
                POSITION=acc(pos,'f','VEC3',5126,3,True,34962),NORMAL=acc(nor,'f','VEC3',5126,3,target=34962),
                JOINTS_0=acc(j,'B','VEC4',5121,4,target=34962),WEIGHTS_0=acc([255,0,0,0]*(len(j)//4),'B','VEC4',5121,4,target=34962)),
                indices=acc(idx,'H','SCALAR',5123,1,target=34963)))
            root['accessors'][-2]['normalized']=True
        blob.extend(b'\x00'*((-len(blob))%4));root['buffers']=[dict(byteLength=len(blob))]
        payload=json.dumps(root,separators=(',',':'),ensure_ascii=False).encode()
        payload+=b' '*((-len(payload))%4)
        out=struct.pack('<4sIIII',b'glTF',2,28+len(payload)+len(blob),len(payload),0x4e4f534a)+payload+struct.pack('<II',len(blob),0x004e4942)+blob
        path=TARGET/(self.flavor+'.vrm');path.write_bytes(out)
        print(path.name, len(out), sum(len(v[3])//3 for v in self.a.values()), 'triangles')
if __name__=='__main__':
    TARGET.mkdir(parents=True,exist_ok=True)
    for flavor,title in [('cat','Moon Mochi Cat'),('rabbit','Peach Bunny'),('slime','Mint Sprout Slime'),('doll','Ribbon Pocket Doll')]:
        Avatar(flavor,title).save()
