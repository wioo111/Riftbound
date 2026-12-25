from pathlib import Path
r=Path("before/ray.cpp").read_text()
r=r.replace('unsigned char L[N][N][H],','unsigned char C[N][N][H],L[N][N][H],')
r=r.replace('auto box=[&]', '''if(s=="cobweb")c(0xaba9a2,8);
 if(s=="candle"||s=="red_candle"){c(0xe9b487);if(has("lit=true"))M.glow=has("candles=3")?9:6;}
 if(s=="soul_lantern"||s=="soul_torch"){M.glow=-10;c(0x44eef8);}
 if(s=="sea_lantern"){M.glow=-15;c(0x82efdf);}
 if(s=="magma_block"||s=="redstone_torch"){c(0x9d341e,6);M.glow=5;}
 if(has("campfire")&&has("lit=false")){M.glow=0;c(0x312723,1);}
 if(has("bone_block")||has("calcite")||has("skeleton_skull"))c(0xc8bfaa,has("skull")?10:0);
 if(has("dripstone")||has("granite"))c(0x966659,0);
 if(has("basalt"))c(0x47454f,2);
 if(has("blackstone"))c(0x2e2532,3);
 if(has("coal_block"))c(0x211e22,2);
 if(has("cobbled_deepslate"))c(0x4a484e);
 if(has("sculk"))c(0x133439,9);
 if(has("nether_brick")||has("nether_wart")||has("redstone_wire"))c(0x732729,3);
 if(has("black_"))c(0x191922);else if(has("gray_wool"))c(0x444141);
 if(has("mangrove_planks")||has("mangrove_slab"))c(0x813835,1);
 if(has("red_wool")||has("red_carpet"))c(0x902525);
 if(has("vine"))c(0x5a6235);
 if(has("iron_door"))c(0x8c8c91,6);
 if(s=="ladder")c(0x825b3e);
 if(s=="chain")c(0x676370);
 auto box=[&]''')
r=r.replace('if(has("_slab"))box(0,0,0,16,16,8);','''if(has("_slab"))box(0,0,has("type=top")?8:0,16,16,has("type=top")?16:8);
 else if(has("cobweb")){for(int i=0;i<16;i++){box(i,i,0,i+1,i+1,16);box(15-i,i,0,16-i,i+1,16);}}
 else if(has("pointed_dripstone")){int rad=has("tip")?3:has("frustum")?5:7;box(8-rad,8-rad,0,8+rad,8+rad,16);}
 else if(has("skeleton_skull"))box(4,4,0,12,12,8);
 else if(has("campfire")){box(0,0,0,16,16,6);}
 else if(has("redstone_wire"))box(0,0,0,16,16,1);
 else if(has("candle")){box(5,7,0,7,9,6,6);box(5,7,6,7,9,8);box(9,6,0,11,8,4,6);box(9,6,4,11,8,6);if(has("candles=3")){box(8,10,0,10,12,5,6);box(8,10,5,10,12,7);}}''')
r=r.replace('if(g<f)swap(g,f);','''if(g<f)swap(g,f);''').replace('if(ne<=fa&&ne>0&&ne<best){best=ne;','''if(ne<=fa&&ne>0&&ne<best){
     if(u.mode==8){vec pos=o+d*ne;int a=int(pos.x*16)&15,b=int(pos.y*16)&15;
      if(!(a==b||15-a==b||((a+b)%7==0)||((a-b+16)%7==0&&a>5)))continue;}
     best=ne;''')
r=r.replace('if(M.s.find("stairs")','''if(M.mode==9&&rnd(i,j)>.935f)col=hex(0x3f9990);
 if(M.mode==10&&k!=2){if(b>=3&&b<=4&&(a==5||a==6||a==9||a==10))col=hex(0x111115);if(b==1&&a>5&&a<10)col=hex(0x332323);}
 if(M.s.find("stairs")''')
r=r.replace('return mix(c,mix(hex(0xd57865),hex(0x233459),powf(e,.48)),dusk);','''float deep=sf(sat((dusk-.50f)*2.16f));
 vec night=mix(hex(0x747481),hex(0x17253b),powf(e,.68));
 float moon=d.dot(vec{.22f,-.928f,.30f}.norm());
 night=night+vec{38,48,68}*powf(sat(moon),14)+vec{140,148,151}*sf(sat((moon-.9986f)*2800));
 float cloud=noise(7*d.x,16*d.y+3*d.z)*.7f+noise(29*d.x,58*d.y+4*d.z)*.3f;
 night=mix(night,hex(0x232435),sat((cloud-.37)*2.5)*sat(e*2.9f)*.83);
 return mix(mix(c,mix(hex(0xc88568),hex(0x364162),powf(e,.55)),dusk),night,deep);''')
r=r.replace('if(m[h.mat].glow&&h.tag!=6)return vec{335,232,106};','''if(m[h.mat].glow<0&&h.tag!=6)return vec{119,235,247};
 if(m[h.mat].glow>0&&h.tag!=6)return m[h.mat].glow==5?vec{187,57,19}:vec{358,224,102};''')
r=r.replace('float ao=0,torch=0,ambient=0;','float ao=0,torch=0,cold=0,ambient=0;')
r=r.replace('else torch=max(torch,float(L[i][j][q])-.6f*(abs(u)+abs(v)));','''else {torch=max(torch,float(L[i][j][q])-.64f*(abs(u)+abs(v)));cold=max(cold,float(C[i][j][q])-.64f*(abs(u)+abs(v)));}''')
s=r.index(' vec diffuse=');e=r.index(' return c;',s)
r=r[:s]+''' float night=sf(sat((dusk-.4f)*1.62f));
 float roof=sat((w.y-27)*.125f);
 vec skyLit=mix(vec{.53,.57,.67},vec{.31,.46,.72},dusk);
 vec shade=skyLit*top*(.38f+.62f*light);
 vec directLight=mix(vec{.94,.79,.64},vec{.60,.30,.17},dusk)*powf(direct,.82);
 vec moon=vec{.30,.48,.70}*powf(direct,.95f);
 vec illum=mix(shade+directLight,shade*.78+moon,night);
 float brightness=powf(torch/15.f,2.45f),ice=powf(cold/15.f,2.f);
 vec fire=vec{1.67,.90,.36}*brightness+vec{.27,1.1,1.40}*ice;
 c=c*(illum+fire)*af;
 float grayVal=c.x*.32+c.z*.52+c.y*.16;
 c=mix(c,gray(grayVal),night*.2f*(1-sat(brightness*4)));
 float haze=(.00145f+night*(.0042f+.006f*sat(1-fabsf(w.y-36)*.10f)))*max(0.f,h.t-3);
 float fade=1-expf(-haze);
 vec fog=mix(hex(0x35455b),hex(0x556883),roof);
 c=mix(c,mix(hex(0xfdd5b4),fog,night),fade);
 c=c+vec{1.9,3.5,6.3}*night;
''' +r[e:]
r=r.replace('if(u.glow){L[i][j][y]=15;q.push({i,j,y});}','if(u.glow){if(u.glow>0)L[i][j][y]=u.glow;else C[i][j][y]=-u.glow;q.push({i,j,y});}')
r=r.replace('int t=L[a[0]][a[1]][a[2]]-1;if(t)continue;','').replace('int t=L[a[0]][a[1]][a[2]]-1;if(!t)continue;','''int t=L[a[0]][a[1]][a[2]]-1,u=C[a[0]][a[1]][a[2]]-1;if(t<=0&&u<=0)continue;''').replace('||L[x][z][y]>=t)continue;\n   L[x][z][y]=t;q.push(b);','''||(L[x][z][y]>=t&&C[x][z][y]>=u))continue;
   if(t>0)L[x][z][y]=max(int(L[x][z][y]),t);
   if(u>0)C[x][z][y]=max(int(C[x][z][y]),u);q.push(b);''')
r=r.replace('sun=vec{-.51f,.73f,.65f}.norm();','sun=(dusk>.78?vec{.22f,-.928f,.30f}:vec{-.51f,.73f,.65f}).norm();')
Path('ray.cpp').write_text(r)
