#include <bits/stdc++.h>
using namespace std;
struct vec {
 float x=0,z=0,y=0;
 float &operator[](int i){return (&x)[i];}
 vec operator+(vec b)const{return {x+b.x,z+b.z,y+b.y};}
 vec operator-(vec b)const{return {x-b.x,z-b.z,y-b.y};}
 vec operator*(float t)const{return {x*t,z*t,y*t};}
 vec operator*(vec b)const{return {x*b.x,z*b.z,y*b.y};}
 vec norm(){return *this*(1/sqrtf(x*x+z*z+y*y));}
 float dot(vec b){return x*b.x+z*b.z+y*b.y;}
};
vec gray(float x){return {x,x,x};}
float sat(float a){return clamp(a,0.f,1.f);}
vec mix(vec a,vec b,float t){return a*(1-t)+b*t;}
uint32_t hash1(uint32_t a){a=(a^61)^(a>>16);a*=9;a^=a>>4;a*=0x27d4eb2d;a^=a>>15;return a;}
float rnd(int a,int b,int c=0){return (hash1((a*994781u)^(b*119521u)^(c*68991u))&65535)/65535.f;}
float sf(float t){return t*t*(3-2*t);}
float noise(float x,float y){
 int a=floorf(x),b=floorf(y);float q=sf(x-a),p=sf(y-b);
 return ((1-q)*rnd(a,b)+q*rnd(a+1,b))*(1-p)+((1-q)*rnd(a,b+1)+q*rnd(a+1,b+1))*p;
}
vec hex(int h){return {float(h>>16&255),float(h>>8&255),float(h&255)};}
const int N=224,H=112;
uint16_t A[N][N][H];unsigned char L[N][N][H],skyH[N][N];
struct Box{vec a,b;int tag;};
struct Mat{vec color;string s;int mode=0;bool full=true;int glow=0;vector<Box>boxes;};
Mat m[1024];
int countmat=0;
int block(int x,int z,int y){if((unsigned)x>=N||(unsigned)z>=N||(unsigned)y>=H)return 0;return A[x][z][y];}
void add(string inp){
 Mat& M=m[countmat++];string s=inp.substr(0,inp.find(':'));M.s=s;
 auto has=[&](string t){return inp.find(t)!=string::npos;};
 auto c=[&](int col,int type=0){M.color=hex(col);M.mode=type;};
 int hue=has("dark_oak")?0x523427:has("spruce")?0x935937:has("mangrove")?0x984536:0xc08a51;
 c(0x925839);
 if(has("terracotta")){
  c(has("white")?0xf0d8c4:has("light_gray")?0xbd9481:has("cyan")?0x637076:has("yellow")?0xe49b37:has("orange")?0xc6612b:has("red")?0xa14031:has("brown")?0x734132:has("green")?0x68774c:0xb96441);
 }else if(has("red_sandstone"))c(has("smooth")?0xdf803e:0xd77437,has("cut")?3:0);
 else if(has("sandstone"))c(has("smooth")?0xf8dcb1:0xf1ce90,has("cut")?3:0);
 else if(has("red_sand"))c(0xda7937);
 else if(has("wool")||has("carpet")||has("_bed"))c(has("red")?0xae3127:has("yellow")?0xffbf30:has("cyan")?0x367e85:0xe8d9bc);
 else if(has("log"))c(has("stripped")?hue:has("dark")?0x4e3024:0x623e29,has("axis=")?1:2);
 else if(has("planks")||has("fence")||has("trapdoor")||has("oak")||has("spruce"))c(hue,1);
 else if(has("stone_brick")||has("cobble"))c(has("mossy")?0x727656:0x777378,3);
 else if(has("mud_brick"))c(0x996040,3);
 else if(has("brick")&&!has("deepslate")&&!has("blackstone"))c(0xa1543f,3);
 else if(has("prismarine"))c(0x29585a,6);
 else if(has("deepslate")||has("blackstone"))c(0x40414a,3);
 else if(has("raw_copper"))c(0xbc7650,6);
 else if(has("copper"))c(has("weathered")?0x46887b:has("oxidized")?0x2f7872:0xb4613c,6);
 else if(has("chain")||has("iron")||has("anvil")||has("cauldron")||has("hopper"))c(0x4e4744,6);
 else if(has("gravel")||has("andesite")||has("stone")||has("tuff"))c(0x807573);
 else if(has("dirt")||has("mud"))c(has("packed")?0xb48559:0x996343);
 else if(has("chest"))c(0xbe7e32,4);
 else if(has("barrel"))c(0x9b643a,4);
 else if(has("bookshelf"))c(0x8e4931,5);
 else if(has("shroomlight")||has("lantern")||has("glow")||has("torch")||has("lava")||has("campfire")){c(0xffcd63);M.glow=15;}
 else if(has("hay")||has("bell")||has("gold"))c(0xd49c33,6);
 else if(has("cactus"))c(0x658335,2);
 else if(has("water"))c(0x397780);
 else if(has("bush"))c(0x925122);
 else if(has("glass"))c(has("blue")?0x507780:0xe5a341,7);
 auto box=[&](int x,int z,int y,int x1,int z1,int y1,int tag=0){
 M.full=false;M.boxes.push_back({{x/16.f,z/16.f,y/16.f},{x1/16.f,z1/16.f,y1/16.f},tag});};
 bool north=has("facing=north"),south=has("facing=south"),east=has("facing=east");
 if(has("_slab"))box(0,0,0,16,16,8);
 else if(has("stairs")){bool t=has("half=top");box(0,0,t?8:0,16,16,t?16:8);
 box(east?8:0,south?8:0,t?0:8,(north||south||east)?16:8,north?8:16,t?8:16);}
 else if(has("fence")||has("iron_bars")||has("pane")||has("_wall")){
  int w=has("_wall")?4:(has("fence")?2:1);int l=8-w,r=8+w;
  box(l,l,0,r,r,16);
  for(int i=0;i<4;i++){
   int a=i==0?0:l,b=i==1?0:l,h=i==2?16:r,d=i==3?16:r;
   if(has("fence")||has("iron_bars")){box(a,b,5,h,d,8,i+1);box(a,b,11,h,d,14,i+1);}
   else box(a,b,0,h,d,16,i+1);
  }
 }else if(has("chain"))box(7,7,0,9,9,16);
 else if(has("lantern")){
  int y=has("hanging")?4:0;box(5,5,y+1,11,11,y+8);
  box(4,4,y,12,12,y+1,6);box(4,4,y+8,12,12,y+10,6);box(7,7,y+10,9,9,16,6);
 }else if(has("torch")){box(7,7,0,9,9,9,6);box(6,6,8,10,10,11);}
 else if(has("bell")){box(3,3,3,13,13,13);box(2,2,2,14,14,5);box(6,6,13,10,10,16,6);}
 else if(has("rail")){for(int j:{3,12}){if(has("north_south"))box(j,0,0,j+2,16,2,7);else box(0,j,0,16,j+2,2,7);}box(0,0,0,16,16,1,6);}
 else if(has("trapdoor")||has("ladder")||has("iron_door")){
 int a=east?0:(north||south?0:13),b=north?13:0;
 box(a,b,0,north||south?16:a+3,north||south?b+3:16,16);
 }else if(has("dead_bush")){
 for(int i=0;i<6;i++){box(8+i,8,2+i,10+i,10,5+i);box(7-i,7,1+i,9-i,9,3+i);box(8,8-i,3+i,9,10-i,5+i);}
 box(7,7,0,9,9,13);
 }else if(has("cactus"))box(1,1,0,15,15,16);
 else if(has("_bed"))box(0,0,1,16,16,9);
 else if(has("chest"))box(1,1,0,15,15,14);
 else if(has("pot"))box(5,5,0,11,11,7);
 else if(has("lever")){box(0,4,4,4,12,12);box(4,7,9,10,9,13);}
 else if(has("tripwire_hook"))box(east?0:10,5,0,east?6:16,11,6);
 else if(has("tripwire"))box(0,7,1,16,8,2);
 else if(has("plate")||has("carpet"))box(0,0,0,16,16,1);
 else if(has("anvil")){box(2,3,0,14,13,4);box(5,4,4,11,12,11);box(0,3,11,16,13,16);}
 if(s=="air")M.full=false;
}
struct hit{int mat=0,axis=0,tag=0,x,z,y;float t=0;};
bool trace(vec o,vec d,float lim,hit& out,bool dark=false){
 int a[3];vec iv,step,tn;int dir[3];int last=2;float t=0;
 for(int k=0;k<3;k++){
  if(abs(d[k])<.000001)d[k]=.000001;
  a[k]=floorf(o[k]);iv[k]=1/d[k];step[k]=abs(iv[k]);dir[k]=d[k]>0?1:-1;tn[k]=(a[k]+(dir[k]>0)-o[k])*iv[k];
 }
 while(t<lim){
  int x=a[0],z=a[1],y=a[2];
  int id=block(x,z,y);
  if(id&&!(dark&&m[id].mode==7)){
   Mat& u=m[id];
   if(u.full){out={id,last,0,x,z,y,t};return true;}
   float best=lim;int at=-1,s=0;
   for(Box b:u.boxes){
    int j=b.tag;
    if(j>0&&j<5&&!block(x+(j==3)-(j==1),z+(j==4)-(j==2),y))continue;
    float ne=-1e7,fa=1e7;int side=0;
    for(int k=0;k<3;k++){
     float r=a[k]-o[k],f=(r+b.a[k])*iv[k],g=(r+b.b[k])*iv[k];
     if(g<f)swap(g,f);
     if(f>ne){ne=f;side=k;}fa=min(fa,g);
    }
    if(ne<=fa&&ne>0&&ne<best){best=ne;at=side;s=j;}
   }
   if(at>=0){out={id,at,s,x,z,y,best};return true;}
  }
  if((y>=H&&d.y>0)||(x>=N&&d.x>0)||(z>=N&&d.z>0)||(x<0&&d.x<0)||(z<0&&d.z<0))return false;
  int k=tn.x<tn.z?(tn.x<tn.y?0:2):(tn.z<tn.y?1:2);
  t=tn[k];a[k]+=dir[k];tn[k]+=step[k];last=k;
 }
 return false;
}
vec tex(hit h,vec w){
 Mat &M=m[h.mat];int k=h.axis;
 int i=floor(w[k==0?1:0]*16),j=floor(w[k==2?1:2]*16);
 int a=i&15,b=j&15;
 vec col=M.color;
 float v=1+(rnd(h.x,h.z,h.y)-.5f)*.075f+(rnd(i,j)-.5f)*.14f+(rnd(i/3,j/3)-.5f)*.10f;
 if(M.mode==1||M.mode==2){
  if(M.mode==2&&k!=2){swap(i,j);swap(a,b);}
  v+=(rnd(i/6,j)-.5f)*.227f;
  if(M.mode==1){if(b%4==0)v*=.78f;if((a+(b/4%2)*8)%16==0)v*=.87f;}
  else if(!b||b==15)v*=.7f;
 }else if(M.mode==3){
  if((a+(b/5%2)*5)%11==0||b%5==0)v*=.71f;
  else if(b%5==1)v*=1.09f;
 }else if(M.mode==4){
  if(b==2||b==12||b==11||a==0||a==15)col=hex(0x503727);
  else if(a%4==1)v*=.82f;
  if(M.s=="chest"&&a>=7&&a<=8&&b>=6&&b<11)col=hex(0xeac776);
 }else if(M.mode==5){
  if(b%8<2)col=hex(0x593929);
  else col=hex((int[]){0x783d32,0xc78542,0x536364,0x95765e}[(int)(rnd(i/2,j/8)*3.99)]);
 }else if(M.mode==6){if(b==0||a==0)v*=.82;else if(b==1||a==1)v*=1.1;}
 else if(M.mode==7){if(!a||!b||a==15||b==15)v*=.58f;else if((a+b)%11==2)v*=1.52;}
 if(M.s.find("stairs")!=string::npos&&k!=2&&(b==7||b==15))v*=.78f;
 if(h.tag==6)col=hex(0x48352a);
 if(h.tag==7)col=hex(0xa9a59f);
 return col*v;
}
vec sun={-.52,.7,.58};float dusk=0;
vec sky(vec d){
 float e=sat(d.y*1.7+.04);
 vec c=mix(hex(0xffdbb0),hex(0x4896ba),powf(e,.6));
 float halo=powf(sat(sun.dot(d)),12);
 c=c+vec{68,44,15}*halo;
 if(d.y>.01f){
  float x=d.x/d.y*2,z=d.z/d.y*4;
  float t=noise(x,z)*.66+noise(x*2,z*2)*.26+noise(x*7,z*7)*.08;
  c=mix(c,hex(0xfff5dd),sat((t-.54)*5)*sat(e*4)*.62f);}
 return mix(c,mix(hex(0xd57865),hex(0x233459),powf(e,.48)),dusk);
}
vec shade(vec o,vec d,int seed,int it){
 hit h;
 if(!trace(o,d,520,h))return sky(d);
 vec w=o+d*h.t,n={};n[h.axis]=d[h.axis]<0?1:-1;
 vec origin=w+n*.002;
 vec c=tex(h,w);int k=h.axis;
 if(m[h.mat].glow&&h.tag!=6)return vec{335,232,106};
 vec l=sun+vec{rnd(it,seed)-.5f,rnd(seed,29+it)-.5f,rnd(14+seed,it)-.5f}*.023;
 hit test;float dot=max(0.f,l.dot(n));float direct=dot&&!trace(origin,l,240,test,true)?dot:0;
 int a=floor(origin.x),b=floor(origin.z),y=floor(origin.y);
 float ao=0,torch=0,ambient=0;
 for(int u=-1;u<=1;u++)for(int v=-1;v<=1;v++){
  vec r=origin;r[(k+1)%3]+=.54*u;r[(k+2)%3]+=.54*v;
  int i=floor(r.x),j=floor(r.z),q=floor(r.y);
  if((unsigned)i<N&&(unsigned)j<N&&(unsigned)q<H){
   bool occ=m[A[i][j][q]].full;
   if(occ)ao+=1;
   else torch=max(torch,float(L[i][j][q])-.6f*(abs(u)+abs(v)));
   ambient+=sat(1-(skyH[i][j]-q)*.165f);
  }else ambient+=1;
 }
 float light=sat(ambient/9.f);float af=1-.048f*ao;
 float top=(n.y==1?1.f:n.y==0?.78f:.53f);
 vec diffuse=mix(vec{.57,.612,.695},vec{.18,.224,.37},dusk)*(.55f+.45f*light)*top;
 vec directLight=mix(vec{.91,.81,.68},vec{.45,.21,.11},dusk)*powf(direct,.82);
 vec fire=vec{1.07,.765,.43}*powf(torch/15.f,2);
 c=c*(diffuse+directLight+fire)*af;
 float fade=1-expf(-max(0.f,h.t-4)*.00165);
 c=mix(c,mix(hex(0xffdbb9),hex(0x635079),dusk),fade);
 return c;
}
int main(int argc,char**args){
 ifstream inp("palette.txt");string line;
 while(getline(inp,line))add(line);
 fread(A,2,N*N*H,fopen("grid.bin","rb"));
 queue<array<int,3>>q;
 for(int i=0;i<N;i++)for(int j=0;j<N;j++)for(int y=0;y<H;y++){
  Mat& u=m[A[i][j][y]];if(u.glow){L[i][j][y]=15;q.push({i,j,y});}
  if(u.full)skyH[i][j]=y;
 }
 while(!q.empty()){
  auto a=q.front();q.pop();
  int t=L[a[0]][a[1]][a[2]]-1;if(!t)continue;
  for(int k=0;k<3;k++)for(int dx:{-1,1}){auto b=a;b[k]+=dx;auto [x,z,y]=b;
   if(x<0||z<0||y<0||x>=N||z>=N||y>=H||m[A[x][z][y]].full||L[x][z][y]>=t)continue;
   L[x][z][y]=t;q.push(b);}
 }
 int width=atoi(args[1]),height=atoi(args[2]),ss=atoi(args[3]);
 vec o,t;float fov;
 string name;vector<unsigned char>pic(width*height*3);
 while(cin>>name>>o.x>>o.z>>o.y>>t.x>>t.z>>t.y>>fov>>dusk){
  sun=vec{-.51f,.73f,.65f}.norm();
  vec d=(t-o).norm(),r=vec{-d.z,d.x,0}.norm(),u=vec{-r.z*d.y,r.x*d.y,hypotf(d.x,d.z)};
  float ratio=2*tanf(fov*.008726646);
  #pragma omp parallel for schedule(dynamic,6)
  for(int y=0;y<height;y++)for(int x=0;x<width;x++){
   vec c={};int idx=y*width+x;
   for(int s=0;s<ss;s++)for(int a=0;a<ss;a++){
    float px=(x+(s+.5f)/ss-width*.5f)/width,py=(height*.5f-y-(a+.5f)/ss)/width;
    c=c+shade(o,(d+r*(px*ratio)+u*(py*ratio)).norm(),idx,s*ss+a);
   }
   c=c*(1.f/(ss*ss));
   for(int j=0;j<3;j++){float t=c[j];if(t>216)t=216+39*(1-expf(-(t-216)/39));
   pic[idx*3+j]=clamp(int(t*1.038-4),0,255);}
  }
  if(argc>4&&string(args[4])=="--stream"){fwrite(pic.data(),1,pic.size(),stdout);if(name.back()=='0')cerr<<name<<endl;continue;}
  FILE*f=fopen(("views/"+name+".ppm").c_str(),"wb");fprintf(f,"P6\n%d %d\n255\n",width,height);fwrite(pic.data(),1,pic.size(),f);fclose(f);cerr<<name<<endl;
 }
}
