// Node.js; generates deterministic experimental VRM 1.0 fixtures.
import { mkdirSync, writeFileSync } from "node:fs";
function makeModel(kind) {
 const nodes=[], world=[], humanBones={};
 function bone(name,parent,p){let i=nodes.length;let translation=parent<0?p:p.map((v,k)=>v-world[parent][k]);nodes.push({name,translation});world.push(p);humanBones[name]={node:i};if(parent>=0)(nodes[parent].children??=[]).push(i);return i}
 const h=bone("hips",-1,[0,.35,0]),s=bone("spine",h,[0,.50,0]),head=bone("head",s,[0,.72,0]);
 const limbs=[];
 for(const [side,sign] of [["left",1],["right",-1]]){
  const ul=bone(side+"UpperLeg",h,[sign*.12,.32,0]),ll=bone(side+"LowerLeg",ul,[sign*.12,.19,0]),f=bone(side+"Foot",ll,[sign*.12,.08,0]);
  const ua=bone(side+"UpperArm",s,[sign*.20,.58,0]),la=bone(side+"LowerArm",ua,[sign*.31,.58,0]),hand=bone(side+"Hand",la,[sign*.40,.58,0]);
  limbs.push({sign,ul,ll,f,ua,la,hand});
 }
 const jointCount=nodes.length, groups=new Map();
 const palettes={mascot:{body:[.18,.75,.67],face:[.96,.98,.85],accent:[1,.62,.16]},slime:{body:[.28,.78,1],face:[.45,.88,1],accent:[.9,.49,.65]},dog:{body:[.64,.34,.15],face:[1,.86,.67],accent:[.31,.15,.08]}};
 const colors={...palettes[kind],dark:[.025,.035,.05],white:[1,1,1]};
 function ball(j,c,r,mat){
  if(!groups.has(mat))groups.set(mat,{p:[],n:[],j:[],w:[],idx:[]});
  const g=groups.get(mat), base=g.p.length/3;const seg=12, rings=7;
  function vertex(x,y,z){g.p.push(c[0]+x*r[0],c[1]+y*r[1],c[2]+z*r[2]);let n=[x/r[0],y/r[1],z/r[2]];let m=Math.hypot(...n);g.n.push(...n.map(v=>v/m));g.j.push(j,0,0,0);g.w.push(1,0,0,0)}
  vertex(0,1,0);
  for(let a=1;a<rings;a++)for(let b=0;b<seg;b++){let t=Math.PI*a/rings,q=2*Math.PI*b/seg;vertex(Math.sin(t)*Math.cos(q),Math.cos(t),Math.sin(t)*Math.sin(q))}
  vertex(0,-1,0);
  const bot=g.p.length/3-1;
  function tri(a,b,d){const A=g.p.slice(a*3,a*3+3),B=g.p.slice(b*3,b*3+3),D=g.p.slice(d*3,d*3+3);const u=B.map((v,k)=>v-A[k]),v=D.map((v,k)=>v-A[k]);const cross=[u[1]*v[2]-u[2]*v[1],u[2]*v[0]-u[0]*v[2],u[0]*v[1]-u[1]*v[0]];const dot=cross.reduce((z,x,k)=>z+x*((A[k]+B[k]+D[k])/3-c[k]),0);if(Math.abs(dot)<1e-12)throw Error("degenerate triangle");g.idx.push(a,...(dot>0?[b,d]:[d,b]))}
  for(let b=0;b<seg;b++){let next=(b+1)%seg;tri(base,base+1+b,base+1+next);for(let a=0;a<rings-2;a++){let i=base+1+a*seg;tri(i+b,i+next,i+seg+b);tri(i+next,i+seg+next,i+seg+b)}let i=base+1+(rings-2)*seg;tri(i+b,bot,i+next)}
 }
 if(kind==="slime"){
  ball(s,[0,.47,0],[.31,.40,.29],"body");
  ball(head,[0,.68,.02],[.27,.25,.25],"body");
  for(const l of limbs){ball(l.hand,[l.sign*.39,.55,0],[.09,.085,.085],"body");ball(l.f,[l.sign*.12,.09,.03],[.12,.09,.12],"body")}
 } else {
  ball(s,[0,.46,0],[.22,.27,.17],"body");
  ball(head,[0,.78,0],[.28,.26,.23],"body");
  ball(s,[0,.45,.13],[.13,.17,.07],"face");
  for(const l of limbs){
   ball(l.ul,[l.sign*.12,.26,0],[.085,.095,.085],"body");ball(l.ll,[l.sign*.12,.14,0],[.075,.075,.075],"body");ball(l.f,[l.sign*.12,.07,.055],[.10,.07,.14],"accent");
   ball(l.ua,[l.sign*.255,.58,0],[.08,.07,.07],"body");ball(l.la,[l.sign*.355,.58,0],[.07,.06,.06],"body");ball(l.hand,[l.sign*.43,.58,0],[.075,.075,.07],"face");
  }
  if(kind==="dog"){
   for(let sign of [-1,1])ball(head,[sign*.24,.77,0],[.10,.21,.10],"accent");
   ball(head,[0,.72,.195],[.14,.10,.12],"face");ball(head,[0,.76,.292],[.056,.035,.035],"dark");ball(h,[0,.39,-.21],[.07,.13,.17],"accent");
  }else{
   ball(head,[0,1.04,0],[.065,.095,.065],"accent");ball(head,[0,1.12,0],[.075,.075,.075],"accent");
   ball(head,[0,.77,.18],[.21,.16,.08],"face");
  }
 }
 const eyeY=kind==="slime"?.70:.82, eyeZ=kind==="slime"?.243:.225;
 for(let sign of [-1,1]){ball(head,[sign*.095,eyeY,eyeZ],[.032,.045,.025],"dark");ball(head,[sign*.095-.009,eyeY+.012,eyeZ+.021],[.010,.012,.009],"white")}
 if(kind!=="dog")ball(head,[0,eyeY-.09,eyeZ+.012],[.046,.018,.013],"dark");
 const views=[],acc=[],bytes=[];
 function accessor(values,type,component,target){
  const size=component===5126?4:2;while(bytes.length%4)bytes.push(0);const offset=bytes.length;
  const raw=new ArrayBuffer(values.length*size),dv=new DataView(raw);
  values.forEach((v,i)=>component===5126?dv.setFloat32(i*size,v,true):dv.setUint16(i*size,v,true));for(const x of new Uint8Array(raw))bytes.push(x);
  const bv=views.length;views.push({buffer:0,byteOffset:offset,byteLength:raw.byteLength,...(target?{target}:{})});
  const n={SCALAR:1,VEC3:3,VEC4:4,MAT4:16}[type];const a={bufferView:bv,componentType:component,count:values.length/n,type};if(type==="VEC3"&&target===34962&&component===5126){a.min=[0,1,2].map(k=>Math.min(...values.filter((_,i)=>i%3===k)));a.max=[0,1,2].map(k=>Math.max(...values.filter((_,i)=>i%3===k)))}
  acc.push(a);return acc.length-1
 }
 const materials=[],primitives=[];let triangles=0,vertices=0;
 for(const [mat,g] of groups){const material=materials.length;materials.push({name:mat,pbrMetallicRoughness:{baseColorFactor:[...colors[mat],1],metallicFactor:0,roughnessFactor:.8}});const position=accessor(g.p,"VEC3",5126,34962);const normal=accessor(g.n,"VEC3",5126,34962);const joints=accessor(g.j,"VEC4",5123,34962);const weights=accessor(g.w,"VEC4",5126,34962);const indices=accessor(g.idx,"SCALAR",5123,34963);primitives.push({attributes:{POSITION:position,NORMAL:normal,JOINTS_0:joints,WEIGHTS_0:weights},indices,material});triangles+=g.idx.length/3;vertices+=g.p.length/3;if(Math.max(...g.idx)>=g.p.length/3)throw Error("bad index")}
 const ibm=accessor(world.flatMap(([x,y,z])=>[1,0,0,0,0,1,0,0,0,0,1,0,-x,-y,-z,1]),"MAT4",5126);
 const meshNode=nodes.length;nodes.push({name:kind+"Mesh",mesh:0,skin:0});
 while(bytes.length%4)bytes.push(0);
 const json={asset:{version:"2.0",generator:"VRM Habitat fixture generator"},scene:0,scenes:[{nodes:[h,meshNode]}],nodes,meshes:[{primitives}],skins:[{joints:Array.from({length:jointCount},(_,i)=>i),skeleton:h,inverseBindMatrices:ibm}],materials,accessors:acc,bufferViews:views,buffers:[{byteLength:bytes.length}],extensionsUsed:["VRMC_vrm"],extensions:{VRMC_vrm:{specVersion:"1.0",meta:{name:"Habitat "+kind,version:"0.1",authors:["VRM Habitat"],licenseUrl:"https://vrm.dev/licenses/1.0/",avatarPermission:"everyone",commercialUsage:"personalNonProfit",allowRedistribution:false,modification:"allowModification"},humanoid:{humanBones}}}};
 let js=JSON.stringify(json);while(js.length%4)js+=" ";const total=12+8+js.length+8+bytes.length;const data=new Uint8Array(total),dv=new DataView(data.buffer);dv.setUint32(0,0x46546c67,true);dv.setUint32(4,2,true);dv.setUint32(8,total,true);dv.setUint32(12,js.length,true);dv.setUint32(16,0x4e4f534a,true);for(let i=0;i<js.length;i++)data[20+i]=js.charCodeAt(i);const offset=20+js.length;dv.setUint32(offset,bytes.length,true);dv.setUint32(offset+4,0x004e4942,true);data.set(bytes,offset+8);
 if(jointCount!==15||dv.getUint32(8,true)!==data.length||offset+8+bytes.length!==data.length)throw Error("structure mismatch");
 return {data,triangles,vertices,joints:jointCount}
}
mkdirSync("samples",{recursive:true});
for(const kind of ["mascot","slime","dog"]){const m=makeModel(kind);writeFileSync("samples/"+kind+".vrm",m.data);console.log(kind,m.data.length,m.triangles,m.joints);}
