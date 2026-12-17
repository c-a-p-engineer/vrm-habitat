#include <algorithm>
#include <array>
#include <cmath>
#include <iomanip>
#include <iostream>
#include <vector>
struct P {double x,y,z;};
struct T{P a,b,c;int color,glow;};
using M=std::vector<T>;
constexpr double pi=3.14159265358979323846;
void tri(M&m,P a,P b,P c,int k,int e=0){m.push_back({a,b,c,k,e});}
void quad(M&m,P a,P b,P c,P d,int k,int e=0){tri(m,a,b,c,k,e);tri(m,a,c,d,k,e);}
void box(M&m,double x,double y,double z,double w,double h,double d,int k,int e=0){
 auto v=[&](int i){return P{x+(i&1?w:-w)/2,y+(i&2?h:0),z+(i&4?d:-d)/2};};
 for(auto f:{std::array<int,4>{0,2,3,1},{4,5,7,6},{0,4,6,2},{1,3,7,5},{0,1,5,4},{2,6,7,3}})quad(m,v(f[0]),v(f[1]),v(f[2]),v(f[3]),k,e);
}
void rock(M&m,double x,double y,double z,double rx,double ry,double rz,int id,int k,int tint){
 auto ring=[&](int i,bool up){double a=i*pi/3+.10*id,r=(up?.72:1.0)*(.86+.17*std::sin(i*2.73+id));return P{x+rx*r*std::cos(a)+(up?.13*rx:0),y+ry*(up?.70:.22)+.08*ry*std::sin(4*i+id),z+rz*r*std::sin(a)};};
 for(int i=0;i<6;i++){auto a=ring(i,0),b=ring(i+1,0),c=ring(i+1,1),d=ring(i,1);quad(m,a,d,c,b,(i+id)%3==0?tint:k);tri(m,d,{x+.14*rx,y+ry,z-.11*rz},c,tint);tri(m,a,b,{x,y,z},k);}
}
void arch(M&m,double z,double s,int k,bool open=false){
 const double x=.02, base=.64*s,rx=.76*s,ry=.91*s;
 auto p=[&](int i,double q,double d){double a=pi*i/9;return P{x+q*rx*std::cos(a),base+q*ry*std::sin(a),d};};
 if(!open)quad(m,{x-rx,0,z-.095},{x+rx,0,z-.095},p(0,1,z-.095),p(9,1,z-.095),0x171f2d);
 for(int i=0;i<9;i++){
  auto a=p(i,1,z),b=p(i+1,1,z),c=p(i+1,1.38+.09*std::sin((i+1)*3.7),z+.03),d=p(i,1.38+.09*std::sin(i*3.7),z+.03);
  quad(m,a,d,c,b,i%3==0?k:0x4d515a);quad(m,a,b,p(i+1,1,z-.56),p(i,1,z-.56),0x393c46);
  if(!open)tri(m,{x,base,z-.095},p(i,1,z-.095),p(i+1,1,z-.095),0x171f2d);
 }
 for(int side:{-1,1}){
  box(m,x+side*(rx+.15*s),0,z-.17,.34*s,base+.06,.48,k);
  rock(m,x+side*1.16*s,0,z-.35,.60*s,1.22*s,.85*s,side+2,0x53505d,0x64606a);
 }
}
void crystal(M&m,double x,double z,double s,int id){
 const P tip{x+.06*s,.55*s,z-.10*s};
 auto r=[&](int j,bool top){double a=2*pi*j/5+.13*id;return P{x+s*((top?.095:.14)*std::cos(a)+(top?.025:0)),top?.30*s:.018*s,z+s*((top?.095:.14)*std::sin(a)-(top?.07:0))};};
 const int c[]={0x416f90,0x55b3ba,0xa6e5d8,0x50869b,0x68bbc1};
 for(int j=0;j<5;j++){auto a=r(j,0),b=r(j+1,0),c0=r(j+1,1),d=r(j,1);quad(m,a,d,c0,b,c[(id+j)%5],0x102a2c);tri(m,d,tip,c0,c[(id+j+2)%5],0x163839);}
}
void lamp(M&m,double x,double z){
 box(m,x,0,z,.27,.06,.26,0x4b3838);box(m,x,.06,z,.07,.52,.072,0x6d4e42);
 box(m,x,.58,z,.22,.24,.20,0xecab63,0x6b4119);
 box(m,x,.55,z,.28,.045,.25,0x593f3b);box(m,x,.82,z,.28,.055,.25,0x593f3b);
 for(double sx:{-.102,.102})for(double sz:{-.093,.093})box(m,x+sx,.59,z+sz,.026,.25,.026,0x705044);
}
// Leave the middle walking band flat at y=0. Lower shelf and props sit outside it.
void scree(M&m,int side,double x,double z,int id,double scale=1){
 rock(m,side*x,-.025,z,.31*scale,.20*scale,.29*scale,id,0x464554,0x666374);
 rock(m,side*(x+.26),-.016,z+.18,.21*scale,.13*scale,.22*scale,id+2,0x545161,0x787180);
}
void puddle(M&m,double x,double z,int id){
 P c{x,.002,z};auto edge=[&](int i){double a=i*pi/4,r=.79+.18*std::sin(i*2.34+id);return P{x+.29*r*std::cos(a),.002,z+.51*r*std::sin(a)};};
 for(int i=0;i<8;i++)tri(m,c,edge(i),edge(i+1),i%3==0?0x505b6b:0x3b4757);
}
void cutFace(M&m,int side,double x,double z,int id){
 // Dark irregular bedding seams cut across rock faces rather than neatly around the cave.
 P a{side*x,.52,z-.57},b{side*(x-.24),.71,z-.12},c{side*(x-.13),.85,z+.44};
 auto up=[](P p,double h){p.y+=h; return p;};
 quad(m,a,b,up(b,.12),up(a,.08),id%2?0x302c39:0x716476);
 quad(m,b,c,up(c,.11),up(b,.12),id%2?0x3e3447:0x61556a);
}
M inside(int stage=0){M m;
 box(m,0,-.19,-11.4,16,.19,21,0x494653);
 for(int side:{-1,1})for(int i=0;i<10;i++){
  double d=4.72+i*1.03+(side>0?.20:0),x=side*(2.44+.38*std::sin(i*1.7+side));
  if(stage>0&&side>0&&(i==4||i==5))x+=.74;
  if(stage>1&&side<0&&(i==6||i==7))x-=.66;
  rock(m,x,-.05,-d,.88+.21*(i%3),1.79+.38*(i%4),.93,i+side+2,i%2?0x484754:0x57515e,0x696473);
  if(i%3==0)rock(m,x+side*.39,1.21,-d,.68,1.67+.14*i,.81,i+3,0x3c3947,0x57515f);
  cutFace(m,side,std::abs(x)-.80,-d,i);
  if(i%3==1)puddle(m,side*(1.12+.08*i),-d+.15,i);
  if((i+side+2)%3==1 && !(stage>0&&side>0&&i>=4&&i<=6) && !(stage>1&&side<0&&i>=6&&i<=8))
   scree(m,side,1.30+.11*(i%3),-d+.18,i+9);
 }
 for(int i=0;i<7;i++)if(stage<3||i<2||i>4)rock(m,-3.7+1.23*i,0,-14.1-(i%2)*.31,1.09,1.55+.39*(i%4),1.41,i+2,0x454250,0x625b6f);
 if(stage>=3){arch(m,-14.3,1.08,0x6a686a,true);lamp(m,-1.15,-13.8);lamp(m,1.15,-13.8);box(m,0,0,-14.2,1.76,.018,1.65,0x746b66);}
 // One tiny mineral seam: no decorative line of lights or crystals in unworked stone.
 crystal(m,-1.93,-11.22,.38,1);
 if(stage<1){
  rock(m,1.67,-.036,-9.37,.60,.88,.62,18,0x4d4656,0x655b6b);
  scree(m,1,1.46,-9.71,21,1.12);
 } else {
  box(m,1.91,0,-9.78,1.46,.028,1.88,0x726779);
  lamp(m,2.42,-9.32);
  box(m,2.50,.03,-10.26,.37,.12,.81,0x574137);
  for(double d:{-10.63,-9.89})box(m,2.50,.13,d,.05,.55,.05,0x695040);
  box(m,2.50,.50,-10.26,.37,.058,.83,0xa98566);
 }
 if(stage<2){
  rock(m,-1.81,-.03,-11.81,.68,.97,.68,19,0x514a58,0x706674);
  scree(m,-1,1.42,-11.43,23);
 } else {
  box(m,-1.99,0,-11.84,1.56,.028,1.82,0x726779);
  lamp(m,-2.56,-11.34);
  box(m,-2.22,.03,-12.16,.43,.31,.55,0x725342);
  box(m,-2.22,.34,-12.16,.49,.05,.61,0x8c674d);
 }
 return m;
}
M hiddenGrove(){M m;
 box(m,0,-.19,-10,16,.19,19,0x69965c);
 box(m,0,0,-8.2,1.7,.016,5.8,0xa5976d);
 arch(m,-5.55,1.12,0x777369);
 lamp(m,-1.20,-6.05);lamp(m,1.20,-6.05);
 for(int i=0;i<8;i++){double x=(i%2?1:-1)*(2.1+.29*(i%3)),z=-7.5-i*.94;
  box(m,x,0,z,.24,1.43,.30,0x71543c);rock(m,x,1.25,z,.82,1.25,.89,i+11,0x437c54,0x67a068);}
 for(int i=0;i<5;i++)rock(m,-3.65+1.8*i,0,-15.6,.88,1.45+.22*(i%2),.82,i+18,0x72766a,0x9b9d7d);
 for(int i=0;i<7;i++){double x=-1.65+i*.49,z=-11.67+.13*(i%3);
  box(m,x,0,z,.10,.28,.10,0x679253);box(m,x,.24,z,.25,.15,.23,i%2?0xe49d75:0xf1d98b);}
 rock(m,1.82,.012,-11.69,.64,.53,.46,63,0x7d8771,0xb5b989);
 return m;}
M mountainGate(){M m;arch(m,-11.8,1.04,0x5b5660);
 for(int side:{-1,1}){
  for(int i=0;i<3;i++)scree(m,side,1.11+.25*i,-11.15+.26*i,16+i,1.13);
  rock(m,side*1.12,-.04,-11.94,.74,1.95,.75,side+15,0x514b56,0x68616c);
 }
 return m;}
M keepsake(){M m;crystal(m,0,0,1.0,1);crystal(m,-.12,-.07,.6,4);return m;}
void emit(const char* n,const M&m){std::cout<<" private val "<<n<<"Data by lazy { mesh(arrayOf(\n";
 for(size_t i=0;i<m.size();i++){if(i%14==0)std::cout<<"  \"";const auto&t=m[i];
  for(P p:{t.a,t.b,t.c})std::cout<<p.x<<','<<p.y<<','<<p.z<<',';
  std::cout<<t.color<<','<<t.glow<<',';if(i%14==13||i+1==m.size())std::cout<<"\",\n";}
 std::cout<<" )) }\n fun "<<n<<"():Geometry = "<<n<<"Data\n";
}
int main(){std::cout<<std::fixed<<std::setprecision(4)<<R"KT(package io.github.capengineer.vrmhabitat
// Generated by tools/model_island_cave.cpp.
internal object IslandCave {
 private fun mesh(parts:Array<String>):Geometry {
  val entries=parts.joinToString("").split(',');val count=(entries.size-1)/11
  val xyz=FloatArray(count*9);val col=IntArray(count);val emissive=IntArray(count)
  for(i in 0 until count){val base=i*11
   for(j in 0..8)xyz[i*9+j]=entries[base+j].toFloat()
   col[i]=entries[base+9].toInt() or 0xff000000.toInt()
   emissive[i]=entries[base+10].toInt()
  }
  return Geometry(xyz,col,emissive=emissive)
 }
)KT";
 emit("inside",inside());emit("insideOne",inside(1));emit("insideTwo",inside(2));emit("insideThree",inside(3));emit("hiddenGrove",hiddenGrove());std::cout<<" fun expansion(stage:Int):Geometry = when { stage >= 3 -> insideThree(); stage >= 2 -> insideTwo(); stage >= 1 -> insideOne(); else -> inside() }\n";emit("mountainGate",mountainGate());emit("keepsake",keepsake());std::cout<<"}\n";
}
