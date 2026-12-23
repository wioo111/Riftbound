"""Original independent Corpse Dog. Run after common wildlife asset generation."""
from pathlib import Path
import array,json,math,random,subprocess,tempfile,wave
from generate_far_rift_creatures import Rig,PALETTE
from rig import ASSETS,save
PALETTE.update(dogh='514c41',dogdark='2e2b29',dogpale='8e805f',rib='ad9e7e',wound='684b45',snout='403b35')
n='corpse_dog';rig=Rig(n,2.2,1.55,128);b=rig.bone;c=rig.box;clip=rig.clip;Z=[0,0,0]
b('root',[0,0,0]);b('torso',[0,7,0],'root')
# Continuous emaciated canine torso: large front rib cage to tucked abdomen.
c('torso',[-3,4,-6],[6,7,8],'dogh')
c('torso',[-2,6,2],[4,4,5],'dogdark')
c('torso',[-3,6,6],[6,4,3],'dogh')
c('torso',[-2,10,-6],[4,1,13],'dogdark')
for s in (-1,1):
 x=-4 if s<0 else 3
 for z in (-5,-3,-1,1):
  c('torso',(x,5,z),(1,4,1),'rib')
b('neck',[0,9,-5],'torso')
c('neck',[-2,5,-9],[4,5,4],'dogh')
b('head',[0,7,-9],'neck')
c('head',[-2,5,-12],[4,5,4],'dogh')
c('head',[-2,5,-13],[4,3,2],'snout')
c('head',[-1,5,-15],[2,2,3],'snout')
c('head',[-1,6,-16],[2,1,1],'dogdark')
c('head',[-2,8,-13],[1,1,1],'eye');c('head',[1,8,-13],[1,1,1],'eye')
b('jaw',[0,5,-11],'head')
c('jaw',[-1,3,-15],[2,2,4],'wound')
c('jaw',[-2,3,-12],[1,2,2],'wound')
c('jaw',[-1,4,-14],[2,1,1],'rib')
b('ear_l',[-2,9,-9],'head');c('ear_l',[-2,9,-10],[2,3,1],'dogdark')
b('ear_r',[2,9,-9],'head');c('ear_r',[1,9,-10],[2,1,1],'wound')
# One missing ear, hanging lower lip and asymmetrical damaged right rear leg.
for s,side in [(-1,'left'),(1,'right')]:
 x=s*2
 for z,label in [(-4,'front'),(7,'back')]:
  name=side+'_'+label
  b(name,[x,6,z],'torso')
  c(name,[x-1,3,z-1],[2,4,2],'dogh')
  b(name+'_shin',[x,3,z],name)
  c(name+'_shin',[x-1,0,z-1],[2,3,2],'dogdark' if side=='right' and label=='back' else 'dogh')
  c(name+'_shin',[x-1,0,z-2],[2,1,2],'wound' if side=='right' and label=='back' else 'dogdark')
b('tail',[0,9,8],'torso');c('tail',[-1,7,8],[2,2,3],'dogdark')
b('tail_tip',[0,8,11],'tail');c('tail_tip',[0,6,10],[1,2,4],'dogh')
clip('idle',48,{'neck':{0:[-6,0,0],24:[-4,3,0],48:[-6,0,0]},
 'torso.position':{0:Z,24:[0,.2,0],48:Z},'jaw':{0:[4,0,0],12:[8,0,0],24:[4,0,0],36:[9,0,0],48:[4,0,0]},
 'tail_tip':{0:[24,0,0],24:[24,10,0],48:[24,0,0]},'right_back_shin':{0:[16,0,0],48:[16,0,0]}})
clip('walk',28,{'left_front':{0:[22,0,0],14:[-22,0,0],28:[22,0,0]},
 'right_front':{0:[-22,0,0],14:[22,0,0],28:[-22,0,0]},
 'left_back':{0:[-19,0,0],14:[19,0,0],28:[-19,0,0]},
 'right_back':{0:[8,0,0],8:[-14,0,0],19:[12,0,0],28:[8,0,0]},
 'right_back_shin':{0:[12,0,0],8:[-8,0,0],19:[24,0,0],28:[12,0,0]},
 'torso.position':{0:Z,6:[0,.25,0],14:Z,20:[0,.4,0],28:Z},
 'neck':{0:[-11,0,0],14:[-8,0,0],28:[-11,0,0]},
 'tail_tip':{0:[0,-4,0],14:[0,8,0],28:[0,-4,0]}})
clip('sniff',24,{'neck':{0:[-13,0,0],12:[-20,6,0],24:[-13,0,0]},
 'head':{0:Z,12:[-8,0,0],24:Z},'right_back_shin':{0:[16,0,0],24:[16,0,0]},'jaw':{0:Z,8:[6,0,0],16:Z,24:Z}})
clip('feed',12,{'neck':{0:[-20,0,0],3:[-24,0,0],8:[18,18,0],12:[-24,0,0]},
 'head':{0:[-8,0,0],3:[-9,0,0],8:[12,0,0],12:[-9,0,0]},'jaw':{0:Z,4:[17,0,0],8:Z,12:[-3,0,0]},
 'ear_l':{0:Z,8:[-8,0,-12],12:Z}},False)
# Physical game bite: windup and exact contact frame with recovery.
contact={'neck':[11,0,0],'head':[7,0,0],'jaw':[-5,0,0],'torso':[4,0,0]}
clip('windup',8,{k:{0:Z,6:[-12,0,0] if k!='jaw' else [23,0,0],8:v} for k,v in contact.items()},False)
clip('attack',20,{k:{0:v,4:v,12:[i*.4 for i in v],20:Z} for k,v in contact.items()},False)
clip('stagger',20,{'neck':{0:[-10,0,8],5:[5,0,-4],20:Z},'torso':{0:[-7,0,4],20:Z},'jaw':{0:[10,0,0],20:Z}},False)
clip('listen',13,{'neck':{0:Z,5:[15,0,0],13:Z},'head':{0:Z,6:[0,25,0],13:Z}},False)
clip('action',12,{'neck':{0:[-12,0,0],6:[-22,0,0],12:Z},'jaw':{0:Z,4:[18,0,0],12:Z}},False)
clip('retreat',16,{'left_front':{0:[30,0,0],8:[-30,0,0],16:[30,0,0]},'right_front':{0:[-30,0,0],8:[30,0,0],16:[-30,0,0]},
 'left_back':{0:[-24,0,0],8:[24,0,0],16:[-24,0,0]},'right_back':{0:[14,0,0],5:[-20,0,0],12:[18,0,0],16:[14,0,0]},
 'tail':{0:[16,0,0],8:[21,0,0],16:[16,0,0]}})
clip('hurt',9,{k:{0:Z,2:v,9:Z} for k,v in {'torso':[-8,0,7],'head':[12,0,0],'jaw':[14,0,0],'tail':[0,0,-15]}.items()},False)
clip('death',19,{k:{0:Z,5:[i*.25 for i in v],12:[i*.7 for i in v],19:v} for k,v in {'root':[4,0,81],'root.position':[0,-2,0],'head':[15,0,4],'left_front':[18,0,-7],'right_back':[21,0,6],'tail':[5,0,9]}.items()},False)
save(f'geo/{n}.geo.json',{'format_version':'1.12.0','minecraft:geometry':[{'description':{'identifier':'geometry.corpse_dog','texture_width':128,'texture_height':128,'visible_bounds_width':2.2,'visible_bounds_height':1.55,'visible_bounds_offset':[0,.6,0]},'bones':list(rig.bones.values())}]})
save(f'animations/{n}.animation.json',{'format_version':'1.8.0','animations':rig.animations})
p=ASSETS/'textures/entity';rig.texture.save(p/f'{n}.png')
for variant in (1,2):
 skin=rig.texture.copy()
 for name in ('torso','head','ear_r','right_back_shin'):
  for box in rig.bones[name]['cubes']:
   x,y=box['uv'];w,h,d=box['size'];rng=random.Random(f'{variant}:{name}:{x}:{y}')
   for j in range(h+d):
    for i in range(2*(w+d)):
     px=skin.getpixel((x+i,y+j))
     if px[3] and (rng.randrange(8)==0 or (i+variant*j)%19==0):skin.putpixel((x+i,y+j),tuple(int(k*.69) for k in px[:3])+(255,))
 skin.save(p/f'{n}_worn{variant}.png')
SOUNDS={'pant':(.34,73,'Corpse dog pants','食尸犬喘息'),'growl':(.4,88,'Corpse dog growls','食尸犬低吼'),
 'gnaw':(.32,153,'Corpse dog gnaws','食尸犬啃咬')}
def audio(cue,secs,base):
 sr=22050;rng=random.Random(n+cue);samples=array.array('h');prior=0
 for i in range(int(sr*secs)):
  t=i/sr;env=min(1,t*160)*math.exp(-t*(8 if cue=='growl' else 10))
  prior=.62*prior+.38*rng.uniform(-1,1)
  tone=sum(math.sin(math.tau*base*f*t)/(k+1)**1.65 for k,f in enumerate((1,1.93,3.7,5.1)))
  if cue=='gnaw':env*=abs(math.sin(t*math.pi*12))**2
  mix=prior*1.5 if cue=='pant' else .5*tone+.5*prior
  samples.append(max(-24000,min(24000,int(6700*env*mix))))
 dst=ASSETS/'sounds/wild/corpse_dog';dst.mkdir(parents=True,exist_ok=True)
 with tempfile.TemporaryDirectory() as td:
  wav=Path(td)/'s.wav'
  with wave.open(str(wav),'wb') as out:out.setparams((1,2,sr,0,'NONE','not compressed'));out.writeframes(samples.tobytes())
  subprocess.run(['ffmpeg','-v','error','-y','-i',str(wav),'-c:a','libvorbis','-q:a','4',str(dst/f'{cue}.ogg')],check=True)
out=Path(__file__).resolve().parents[1]/'art/immersion/corpse_dog';out.mkdir(parents=True,exist_ok=True)
for name,ix in [('en_us',2),('zh_cn',3)]:(out/(name+'.json')).write_text(json.dumps({f'subtitles.riftstrata.wild.corpse_dog.{k}':v[ix] for k,v in SOUNDS.items()},ensure_ascii=False,indent=2)+'\n')
(out/'sounds.json').write_text(json.dumps({f'wild.corpse_dog.{k}':{'subtitle':f'subtitles.riftstrata.wild.corpse_dog.{k}','sounds':[f'riftstrata:wild/corpse_dog/{k}']} for k in SOUNDS},indent=2)+'\n')
if '--audio' in __import__('sys').argv:
 for k,v in SOUNDS.items():audio(k,*v[:2])
