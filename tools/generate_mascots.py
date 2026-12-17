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
    def gel(self,col,b='spine'):
        # A continuous rounded drop: lower rings flatten towards the neutral floor;
        # the narrower crown leaves a recognizable silhouette even without leaves.
        profile=((1.034,0),(.998,.113),(.94,.222),(.86,.322),(.758,.414),
                 (.642,.489),(.506,.532),(.368,.541),(.231,.513),(.126,.443),
                 (.055,.333),(.014,.218),(0,.095),(0,0))
        # Refine the drawn silhouette, not just the horizontal circles. Short,
        # interpolated rings remove the visible shoulder and foot-profile facets.
        controls=profile
        dense=[]
        for i,(y,r) in enumerate(controls[:-1]):
            y1,r1=controls[i+1]
            before=controls[max(0,i-1)]
            after=controls[min(len(controls)-1,i+2)]
            for q in range(3):
                t=q/3
                # Monotonic Y retains a flat base; interpolate radius independently.
                rr=.5*((2*r)+(-before[1]+r1)*t+(2*before[1]-5*r+4*r1-after[1])*t*t+
                       (-before[1]+3*r-3*r1+after[1])*t*t*t)
                dense.append((y+(y1-y)*t,max(0,rr)))
        profile=[*dense,controls[-1]]
        n=72
        ps,ns,js,idx=self.a[(col,0)]
        k=len(ps)//3
        def vertex(x,y,z,nx,ny,nz):
            length=math.hypot(nx,ny,nz)
            ps.extend((x,y,z));ns.extend((nx/length,ny/length,nz/length))
            js.extend((self.bones[b],0,0,0))
        vertex(0,profile[0][0],0,0,1,0)
        for r,(y,radius) in enumerate(profile[1:-1],1):
            dy=profile[r-1][0]-profile[r+1][0]
            dr=profile[r+1][1]-profile[r-1][1]
            for a in range(n):
                angle=TAU*a/n
                x,z=math.cos(angle),math.sin(angle)
                vertex(radius*x,y,radius*z*.84,dy*x,dr,dy*z/.84)
        end=len(ps)//3
        vertex(0,0,0,0,-1,0)
        for a in range(n):
            lo=k+1+a; ln=k+1+(a+1)%n
            idx.extend((k,ln,lo))
            for r in range(len(profile)-3):
                u,v=lo+r*n,ln+r*n
                idx.extend((u,v,u+n,v,v+n,u+n))
            u,v=end-n+a,end-n+(a+1)%n
            idx.extend((u,v,end))

    def face(self):
        if self.flavor=='slime':
            # All the visible slime details share the body's pivot; no floating eyes
            # when a host looks, jumps, or adds procedural body squash.
            b='spine'
            for s in (-1,1):
                self.egg('425A82',(s*.159,.636,.380),(.068,.077,.022),b,n=20)
                self.egg('668EBE',(s*.159,.613,.399),(.044,.033,.008),b,n=18)
                self.egg('F0FAFF',(s*.159-.018,.662,.401),(.017,.022,.006),b,glow=.04)
                self.egg('CBECFF',(s*.159+.020,.621,.405),(.008,.009,.004),b,n=12)
                self.egg('EAB9D3',(s*.253,.544,.397),(.064,.024,.011),b,roll=-s*.14)
            self.cord('54749B',[(-.060,.545,.442),(-.038,.518,.448),
                                (0,.509,.451),(.038,.518,.448),(.060,.545,.442)],.010,b)
            return
        x,y,z=.163,.946,.383
        iris='8D619E' if self.flavor=='cat' else 'A76983'
        eye='513E62' if self.flavor=='cat' else '674A61'
        blush='F2B8D2' if self.flavor=='cat' else 'F3BCC4'
        for s in (-1,1):
            self.egg(eye,(s*x,y,z),(.071,.093,.032),n=22,m=14,roll=s*.080)
            self.egg(iris,(s*x,y-.020,z+.030),(.052,.056,.010),n=18)
            self.egg('FFFCFF',(s*x-.017,y+.027,z+.030),(.020,.024,.008),glow=.04)
            self.egg('EFF4FF',(s*x+.026,y-.028,z+.036),(.009,.011,.005),n=12,glow=.03)
            self.egg(blush,(s*(x+.114),y-.112,z-.053),(.064,.028,.018),roll=s*.16,n=18)
            for streak in range(2):
                self.egg('F4989F',(s*(x+.085+streak*.024),y-.113,z-.030-streak*.012),
                         (.005,.018,.004),roll=-.31,n=10,m=8)
        if self.flavor=='cat':
            self.egg('AE5C7D',(0,y-.101,z+.039),(.029,.020,.015),n=16)
            self.cord('704664',[(-.067,y-.122,z+.028),(-.041,y-.139,z+.048),(0,y-.122,z+.053),
                                (.041,y-.139,z+.048),(.067,y-.122,z+.028)],.009)
            for s in (-1,1):
                for k in range(2):
                    self.cord('9F82AA',[(s*.279,y-.079-.048*k,z-.048),(s*.322,y-.062-.056*k,z-.067),
                                        (s*.362,y-.062-.058*k,z-.114)],.007)
        else:
            self.egg('D78196',(0,y-.108,z+.015),(.025,.018,.015),n=16)
            self.cord('8D5064',[(-.051,y-.134,z+.016),(-.030,y-.146,z+.026),(0,y-.129,z+.036),
                                (.030,y-.146,z+.026),(.051,y-.134,z+.016)],.008)
            self.egg('FFF8F2',(0,y-.151,z+.021),(.015,.020,.011),n=14)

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
            plum,lilac,pale='C4A5E0','DDD0EE','FFF2F5'
            self.limbs(plum,pale)
            self.egg(plum,(0,.463,0),(.320,.337,.245),'spine')
            self.egg(pale,(0,.454,.151),(.205,.225,.117),'spine')
            self.egg(lilac,(0,.922,0),(.433,.340,.400),n=28,m=20,taper=.10)
            for s in (-1,1):
                # Slightly angled, padded cat ears with a rosy inner ear.
                self.egg(lilac,(s*.285,1.185,-.016),(.156,.197,.135),roll=-s*.34,n=22,taper=.51)
                self.egg('F6AAC7',(s*.299,1.223,.078),(.088,.118,.064),roll=-s*.34,n=18,taper=.46)
                self.egg(pale,(s*.085,.803,.356),(.140,.098,.072))
                self.egg(plum,(s*.063,1.165,.290),(.024,.047,.029),roll=-s*.27,n=14)
            self.cord('A172C8',[(.232,.395,-.15),(.408,.42,-.214),(.507,.54,-.212),(.515,.636,-.189),(.467,.702,-.172)],.055,'hips')
            self.egg('FFDF9F',(0,.657,.219),(.079,.068,.041),'chest',glow=.04)
            self.egg('A66B27',(0,.637,.257),(.018,.008,.006),'chest')
        elif self.flavor=='rabbit':
            peach,pale='F4CAA9','FFF4EB'
            self.limbs(peach,pale)
            self.egg(peach,(0,.457,0),(.308,.333,.248),'spine')
            self.egg(pale,(0,.441,.165),(.192,.215,.101),'spine')
            self.egg(pale,(0,.918,0),(.411,.330,.401),n=28,m=20,taper=.08)
            for s in (-1,1):
                angle=.17 if s<0 else -.37
                length=.348 if s<0 else .305
                height=1.298 if s<0 else 1.282
                self.egg(pale,(s*.210,height,-.015),(.119,length,.126),roll=angle,n=24)
                self.egg('F6A0AC',(s*.222,height+.028,.084),(.073,length*.75,.045),roll=angle,n=18)
            self.egg(pale,(0,.303,-.257),(.125,.122,.126),'hips')
            # A two-tone bow with a rounded knot and two floating ribbon tails.
            self.egg('8EC9B3',(-.087,.670,.235),(.090,.050,.034),'chest',roll=.45)
            self.egg('8EC9B3',(.087,.670,.235),(.090,.050,.034),'chest',roll=-.45)
            self.egg('C7F0C6',(0,.668,.268),(.045,.042,.027),'chest')
            for s in (-1,1):
                self.egg('8EC9B3',(s*.047,.611,.229),(.030,.066,.025),'chest',roll=s*.47)
        else:
            sky_blue='A6E3FC'
            self.gel(sky_blue)
            # Glassy patches are modeled as opaque local accents; no alpha sorting
            # or material extension is needed by the wallpaper's lightweight renderer.
            self.egg('C5EDFF',(-.255,.787,.267),(.060,.081,.009),'spine',roll=-.46,glow=.025,n=18)
            self.egg('E7F7FF',(-.268,.807,.270),(.018,.034,.005),'spine',roll=-.46,glow=.035,n=14)
            self.egg('CFF1FF',(-.343,.690,.264),(.026,.030,.008),'spine',glow=.035,n=14)
            self.egg('86C5A4',(0,1.035,-.01),(.052,.061,.046),'spine',n=16)
            self.egg('80C4A0',(-.079,1.091,-.01),(.057,.102,.035),'spine',roll=.78,n=20)
            self.egg('A9D49D',(.080,1.091,-.002),(.055,.103,.035),'spine',roll=-.78,n=20)
        self.face()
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
            mat=dict(name=hexcol,pbrMetallicRoughness=dict(baseColorFactor=[*color,1],metallicFactor=0,roughnessFactor=.94))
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
    for flavor,title in [('cat','Moon Mochi Cat'),('rabbit','Peach Bunny'),('slime','Sky Sprout Slime')]:
        Avatar(flavor,title).save()
