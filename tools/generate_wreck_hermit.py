"""Original editable six shell meshes, pixel textures and material percussion (#327)."""
import math,random,array,tempfile,wave,subprocess,json
from PIL import Image,ImageDraw
from pathlib import Path
from generate_far_rift_creatures import Rig,loop,PALETTE
from rig import ASSETS,save
PALETTE.update(crab='7d5138',wood='705139',iron='514f4b',copper='706848',coral='8a5551',barnacle='b0a997',rope='80754d')
shells=['barrel','chest','prow','barnacle','diving','coral']
def make(i):
 r=Rig('wreck_hermit',1.6,1.1,256)
 r.bone('root',[0,0,0]);r.bone('body',[0,3,0],'root')
 r.box('body',[-3,1,-3],[6,3,6],'crab')
 r.bone('shell',[0,3,1],'root')
 def b(o,s,c='wood'):r.box('shell',o,s,c)
 # distinct silhouettes; no full chest lid, lock, interactable inventory or exact vanilla block atlas.
 if i==0:
  b([-3,3,-2],[6,1,6]);b([-4,4,-3],[8,4,8]);b([-5,5,-2],[1,2,6]);b([4,5,-2],[1,2,6]);b([-3,8,-2],[6,1,6]);b([-4,4,-3],[8,1,8],'iron');b([-4,7,-3],[8,1,8],'iron')
  b([-3,9,0],[1,1,3],'rope')
 elif i==1:
  b([-5,3,-3],[10,4,7]);b([-5,7,-2],[2,2,6]);b([-3,7,1],[5,1,3]);b([-5,9,0],[2,1,4]);b([3,3,-4],[2,3,2]);b([-5,3,-4],[2,3,2]);b([-4,4,-4],[1,2,1],'iron');b([3,7,1],[2,1,3],'iron')
 elif i==2:
  b([-5,3,0],[10,4,5]);b([-4,3,-3],[8,3,3]);b([-2,3,-6],[4,3,3]);b([-1,3,-7],[2,4,1]);b([-1,7,-5],[2,2,1]);b([-4,7,1],[8,1,1],'iron');b([-1,5,-7],[2,1,1])
 elif i==3:
  b([-5,3,-3],[10,2,8]);b([-4,5,-2],[3,1,7]);b([0,5,-3],[5,1,8]);b([-4,6,1],[3,2,2],'barnacle');b([1,6,-2],[2,2,2],'barnacle');b([3,6,3],[2,1,2],'barnacle');b([-2,6,-3],[1,1,1],'barnacle')
 elif i==4:
  b([-4,3,-3],[8,5,7],'copper');b([-3,8,-2],[6,2,5],'copper');b([-2,10,-1],[4,1,3],'copper');b([-3,5,-4],[6,3,1],'iron');b([-2,6,-5],[4,1,1],'blue');b([-5,4,2],[1,3,3],'copper');b([4,4,-1],[1,2,4],'iron')
 else:
  b([-5,3,-2],[10,3,7]);b([-4,6,-1],[8,1,6]);b([-3,5,-5],[6,2,3]);b([-2,7,2],[2,3,1],'coral');b([-3,9,2],[4,1,1],'coral');b([2,6,-3],[2,3,2],'coral');b([3,8,-4],[1,1,4],'coral');b([-4,6,4],[2,2,1],'barnacle')
 for n,sg in [('left',-1),('right',1)]:
  r.bone(n+'_eye',[sg,3,-3],'body');r.box(n+'_eye',[sg-1,3,-4],[1,3,1],'joint');r.box(n+'_eye',[sg-1,6,-5],[2,1,2],'eye')
  r.bone(n+'_arm',[sg*2,2,-2],'body');r.box(n+'_arm',[min(sg*2,sg*4),2,-4],[2,2,2],'crab')
  r.bone(n+'_claw',[sg*4,2,-4],n+'_arm');w=3 if sg<0 else 2
  r.box(n+'_claw',[min(sg*4,sg*(4+w)),1,-6],[w,2,2],'crab')
  r.bone(n+'_pincer',[sg*4,2,-5],n+'_claw');r.box(n+'_pincer',[min(sg*4,sg*(4+w)),2,-7],[w,1,2],'crab')
  for leg,z in enumerate([-2,0,2,4]):
   k=n+'_leg'+str(leg);r.bone(k,[sg*2,2,z],'body')
   r.box(k,[min(sg*2,sg*5),1,z],[3,1,1],'crab')
   r.bone(k+'_foot',[sg*5,1,z],k);r.box(k+'_foot',[min(sg*5,sg*6),0,z],[1,2,1],'joint')
 # color material texture with weathered longitudinal grain and differentiated fittings.
 # phase-authored common skeleton; angular retraction keeps claws tucked below solid shell.
 zero=[0,0,0];idle={'body.scale':loop(44,[.47,.55,.60],[.57,.62,.66]),'shell.position':loop(44,[0,-2,0],[0,-1.8,0])}
 shell={'body.scale':{0:[.35,.42,.52],30:[.35,.42,.52]},'shell.position':{0:[0,-2.8,0],30:[0,-2.8,0]}}
 peek={'body.scale':{0:[.35,.42,.52],3:[.45,.6,.6],6:[1,1,1]},'shell.position':{0:[0,-2.8,0],3:[0,-2.1,0],6:[0,0,0]}}
 withdraw={'body.scale':{0:[1,1,1],6:[.35,.42,.52]},'shell.position':{0:[0,0,0],6:[0,-2.8,0]}}
 emerge={'body.scale':{0:[.35,.42,.52],6:[.5,.7,.7],18:[1,1,1]},'shell.position':{0:[0,-2.8,0],6:[0,-2,0],18:[0,0,0]}}
 tell={'body.scale':{0:[1,1,1],12:[1,1,1]}}
 snap={'body.scale':{0:[1,1,1],3:[1.04,1.04,1.04],9:[1,1,1]}}
 hurt={'shell':{0:zero,3:[0,0,10],8:zero}}
 death={'root':{0:zero,8:[0,0,23],18:[0,0,73]}}
 scuttle={};dash={}
 for n,sg in [('left',-1),('right',1)]:
  e=n+'_eye';a=n+'_arm';p=n+'_pincer'
  idle[e+'.position']=loop(44,[0,-1,0],[0,0,-.5]);idle[p]=loop(44,zero,[0,0,sg*8])
  shell[e+'.position']={0:[0,-3,1],30:[0,-3,1]};shell[a]={0:[0,sg*50,0],30:[0,sg*50,0]}
  peek[e+'.position']={0:[0,-3,1],3:[0,.4,-.6],6:zero};withdraw[e+'.position']={0:zero,6:[0,-3,1]};emerge[e+'.position']={0:[0,-3,1],6:[0,.4,-.6],18:zero}
  tell[a]={0:zero,12:[-12,sg*18,0]};tell[p]={0:zero,12:[0,0,sg*36]};snap[p]={0:zero,3:[0,0,sg*12],9:zero}
  for leg in range(4):
   k=n+'_leg'+str(leg);sgn=sg*(-1)**leg
   for motion,t,amp in [(scuttle,20,18),(dash,12,30)]:
    motion[k]=loop(t,zero,[0,sgn*amp,sg*8],[0,-sgn*amp,sg*-7]);motion[k+'_foot']=loop(t,zero,[0,0,sgn*24])
   shell[k]={0:[0,sg*45,0],30:[0,sg*45,0]};withdraw[k]={0:zero,6:[0,sg*45,0]};peek[k]={0:[0,sg*45,0],6:zero};emerge[k]={0:[0,sg*45,0],18:zero}
   death[k]={0:zero,18:[0,sg*30,sg*-30]}
 for motion,t in [(scuttle,20),(dash,12)]:
  motion['shell']=loop(t,[0,0,-4],[0,0,4]);motion['shell.position']=loop(t,zero,[0,.3,0])
 for n,t,tr,rep in [('idle',44,idle,True),('shell',30,shell,True),('peek',6,peek,False),('withdraw',6,withdraw,False),('emerge',18,emerge,False),('tell',12,tell,False),('snap',9,snap,False),('hurt',8,hurt,False),('death',18,death,False),('scuttle',20,scuttle,True),('dash',12,dash,True)]:r.clip(n,t,tr,rep)
 suffix='' if i==0 else '_'+str(i)
 save('geo/wreck_hermit'+suffix+'.geo.json',{'format_version':'1.12.0','minecraft:geometry':[{'description':{'identifier':'geometry.wreck_hermit'+suffix,'texture_width':256,'texture_height':256,'visible_bounds_width':1.6,'visible_bounds_height':1.1,'visible_bounds_offset':[0,.25,0]},'bones':list(r.bones.values())}]})
 # Weathering along the plank grain, mottled copper patina and barnacle crust.
 for c in r.bones['shell']['cubes']:
  u,v=c['uv'];w,h,d=c['size']
  for y in range(v,v+h+d):
   for x in range(u,u+2*(w+d)):
    px=r.texture.getpixel((x,y))
    if not px[3]:continue
    bias=-18 if (y-v)%3==0 else 6
    if i==4 and (x*7+y*13)%19<5:
     rgb=(57,103,87)
    else:rgb=tuple(max(0,min(255,k+bias)) for k in px[:3])
    r.texture.putpixel((x,y),rgb+(255,))
 r.texture.save(ASSETS/('textures/entity/wreck_hermit'+suffix+'.png'))
 if i==0:save('animations/wreck_hermit.animation.json',{'format_version':'1.8.0','animations':r.animations})
 return r
def sounds():
 rate=24000
 for name,duration,notes,noise in [('wood',.38,[(0,122),(.1, 90)],.60),('copper',.55,[(0,575),(.11,831)],.16),('coral',.32,[(0,360),(.09,510)],.55),('claw',.24,[(0,470),(.065,290)],.73),('feet',.25,[(0,180),(.08,220),(.14,140)],.75),('hurt',.34,[(0,280),(.10,165)],.50),('death',.66,[(0,112),(.22,70)],.56)]:
  rng=random.Random(327+len(name));out=array.array('h')
  for j in range(round(rate*duration)):
   t=j/rate;v=sum(math.exp(-(t-start)*(12 if name=='copper' else 32))*(.42*math.sin(2*math.pi*f*(t-start))+.14*math.sin(2*math.pi*f*2.72*(t-start))+noise*.30*rng.uniform(-1,1)) for start,f in notes if t>=start)
   v*=min(1,t/.005)*min(1,(duration-t)/.045);out.append(round(max(-1,min(1,v))*21000))
  with tempfile.TemporaryDirectory() as tmp:
   path=Path(tmp)/'cue.wav'
   with wave.open(str(path),'wb') as w:w.setnchannels(1);w.setsampwidth(2);w.setframerate(rate);w.writeframes(out.tobytes())
   subprocess.run(['ffmpeg','-loglevel','error','-y','-i',str(path),'-c:a','libvorbis','-q:a','4','-serial_offset','327','-fflags','+bitexact',str(ASSETS/'sounds/entity'/f'wreck_hermit_{name}.ogg')],check=True)
def preview(rigs):
 out=Path('docs/world/evidence/immersion-327');out.mkdir(parents=True,exist_ok=True)
 canvas=Image.new('RGB',(920,6*155),(24,32,40));d=ImageDraw.Draw(canvas)
 for row,r in enumerate(rigs):
  cubes=[c for b in r.bones.values() for c in b['cubes']]
  d.text((8,row*155+6),shells[row],fill=(230,240,245))
  for vi,(u,v,w) in enumerate([(0,1,2),(2,1,0),(0,1,2),(0,1,2)]):
   dx=170+vi*230;dy=row*155+124
   for c in sorted(cubes,key=lambda c:(-1 if vi==2 else 1)*c['origin'][w]):
    p=c['origin'];s=c['size'];uv=c['uv'];color=r.texture.getpixel((uv[0]+s[2],uv[1]+s[2]))[:3]
    if vi==3:color=(4,6,8)
    off=-1 if vi==2 else 1
    a,b=sorted([dx+off*p[u]*8,dx+off*(p[u]+s[u])*8])
    d.rectangle((a,dy-(p[v]+s[v])*8,b,dy-p[v]*8),fill=color,outline=(12,18,23))
 canvas.save(out/'six-shells.png')
if __name__=='__main__':
 rigs=[make(i) for i in range(6)];sounds();preview(rigs)
