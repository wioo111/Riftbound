"""Standalone original Ruin Scavenger: compact barrel animal, curl tail, actual carry pose."""
from pathlib import Path
import array,json,math,random,subprocess,tempfile,wave
from generate_far_rift_creatures import Rig,PALETTE
from rig import ASSETS,save
PALETTE.update(fur='755943',fur_dark='47372d',fur_light='ab8d6b',snout='705550',pottery='a96c46',copper='568375',cloth='60626f')
n='ruin_scavenger';rig=Rig(n,1.55,1.15,128);b=rig.bone;c=rig.box;clip=rig.clip;Z=[0,0,0]
b('root',[0,0,0]);b('body',[0,4,0],'root')
# Round, plump low animal: nested belly, wider central barrel, narrower hips.
c('body',[-4,3,-3],[8,3,6],'fur')
c('body',[-3,2,-4],[6,4,8],'fur')
c('body',[-3,1,-3],[6,2,6],'fur_light')
c('body',[-3,6,-3],[6,1,6],'fur_dark')
b('neck',[0,5,-3],'body');c('neck',[-2,3,-5],[4,4,3],'fur')
b('head',[0,5,-5],'neck');c('head',[-2,3,-6],[4,4,3],'fur_light')
c('head',[-2,5,-6],[1,1,1],'fur_dark');c('head',[1,5,-6],[1,1,1],'fur_dark')
b('snout',[0,4,-6],'head');c('snout',[-1,3,-8],[2,2,3],'snout')
b('nose_tip',[0,4,-8],'snout');c('nose_tip',[-1,3,-9],[2,2,1],'fur_dark')
for x,side in [(-2,'left'),(2,'right')]:
 b(side+'_ear',[x,6,-5],'head');c(side+'_ear',[x-1,6,-5],[2,2,1],'fur_dark')
 for z,label in [(-3,'front'),(3,'back')]:
  name=side+'_'+label;b(name,[x,3,z],'body');c(name,[x-1,0,z-1],[2,3,2],'fur_dark')
  c(name,[x-1,0,z-2],[2,1,2],'fur')
# Curled rather than canine long tail.
b('tail',[0,4,4],'body');c('tail',[-1,3,4],[2,2,2],'fur_dark')
b('tail_mid',[0,4,6],'tail');c('tail_mid',[-1,4,5],[2,3,2],'fur')
b('tail_tip',[0,7,6],'tail_mid');c('tail_tip',[-1,7,4],[2,1,3],'fur_light')
c('tail_tip',[-1,6,4],[2,1,1],'fur_light')
b('load',[0,7,0],'body')
b('shard',[-2,7,-1],'load');c('shard',[-3,7,-2],[3,1,3],'pottery')
c('shard',[-2,8,-2],[2,1,2],'pottery')
c('shard',[-3,8,-1],[1,1,1],'fur_light')
b('copper',[2,7,1],'load');c('copper',[1,7,0],[2,1,3],'copper')
c('copper',[1,8,0],[2,1,1],'copper')
c('copper',[3,7,1],[1,1,1],'copper')
b('rag',[0,7,3],'load');c('rag',[-2,7,2],[4,1,2],'cloth')
c('rag',[-2,6,4],[2,2,1],'cloth')
# Pose actual carried native passenger at mouth, not a fake fixed model material.
clip('scavenger.idle',48,{'body.position':{0:Z,24:[0,.25,0],48:Z},'head':{0:Z,12:[-3,8,0],24:[0,-8,0],48:Z},
 'nose_tip':{0:Z,8:[4,0,0],16:Z,24:[5,0,0],48:Z},'tail_tip':{0:Z,24:[0,0,10],48:Z}})
def gait(nm,t,amp):
 tracks={}
 for k,sign in [('left_front',1),('right_front',-1),('left_back',-1),('right_back',1)]:
  tracks[k]={0:[sign*amp,0,0],t//2:[-sign*amp,0,0],t:[sign*amp,0,0]}
 tracks['body.position']={0:Z,t//4:[0,.35,0],t//2:Z,3*t//4:[0,.35,0],t:Z}
 tracks['load']={0:[-4,0,4],t//2:[4,0,-4],t:[-4,0,4]}
 tracks['rag']={0:Z,t//2:[7,0,6],t:Z}
 tracks['tail']={0:[0,-8,0],t//2:[0,8,0],t:[0,-8,0]}
 if nm=='scavenger.carry':
  tracks['head']={0:Z,t//2:Z,t:Z};tracks['nose_tip']={0:Z,t//2:Z,t:Z}
 clip(nm,t,tracks)
gait('scavenger.walk',24,23);gait('scavenger.bolt',14,35);gait('scavenger.carry',18,28)
clip('scavenger.carry_idle',22,{'head':{0:Z,22:Z},'nose_tip':{0:Z,22:Z},'load':{0:Z,11:[1,0,0],22:Z}})
clip('scavenger.rootle',17,{'head':{0:Z,4:[-21,0,0],10:[-27,0,0],17:Z},
 'snout.position':{0:Z,5:[0,-1,-1],10:[0,-1,-.5],17:Z},
 'nose_tip':{0:Z,6:[8,0,0],12:[-6,0,0],17:Z},
 'body':{0:Z,5:[-6,0,0],12:[3,0,0],17:Z},'load':{0:Z,6:[9,0,4],12:[-5,0,-4],17:Z}},False)
clip('scavenger.hurt',8,{k:{0:Z,2:v,8:Z} for k,v in {'body':[-8,0,7],'head':[16,0,0],'load':[13,0,7],'tail':[0,0,-18]}.items()},False)
clip('scavenger.death',16,{k:{0:Z,4:[i*.25 for i in v],11:[i*.7 for i in v],16:v} for k,v in {'root':[3,0,77],'root.position':[0,-1,0],'head':[14,0,3],'load':[12,0,11],'tail':[0,0,15]}.items()},False)
save(f'geo/{n}.geo.json',{'format_version':'1.12.0','minecraft:geometry':[{'description':{'identifier':'geometry.ruin_scavenger','texture_width':128,'texture_height':128,'visible_bounds_width':1.55,'visible_bounds_height':1.15,'visible_bounds_offset':[0,.4,0]},'bones':list(rig.bones.values())}]})
save(f'animations/{n}.animation.json',{'format_version':'1.8.0','animations':rig.animations})
p=ASSETS/'textures/entity';rig.texture.save(p/f'{n}.png')
# Geometry variant same baseline bounds, varied visible composition via true alternate pack shape.
for variant in (1,2):
 skin=rig.texture.copy()
 for name in ('shard','copper','rag'):
  for box in rig.bones[name]['cubes']:
   x,y=box['uv'];w,h,d=box['size'];rng=random.Random(f'{variant}:{name}:{x}:{y}')
   for j in range(h+d):
    for i in range(2*(w+d)):
     px=skin.getpixel((x+i,y+j))
     if px[3]:
      if (variant==1 and name=='copper') or (variant==2 and name=='shard'):col=(int(px[0]*.85),int(px[1]*1.05),min(255,int(px[2]*1.12)),255)
      else:col=tuple(max(0,min(255,k+rng.randint(-15,15))) for k in px[:3])+(255,)
      skin.putpixel((x+i,y+j),col)
 skin.save(p/f'{n}_worn{variant}.png')
# Distinct packed shape variants, same rig and within conservative physical height envelope.
import copy
for variant in (1,2):
 bones=copy.deepcopy(list(rig.bones.values()))
 for bone in bones:
  if bone['name']=='shard' and variant==1:
   
   for c0 in bone['cubes']:c0['origin'][1]-=1
  if bone['name']=='copper' and variant==2:
   for c0 in bone['cubes']:c0['origin'][1]-=1
  if bone['name']=='rag' and variant==2:bone['cubes'][1]['origin'][2]+=1
 save(f'geo/{n}_worn{variant}.geo.json',{'format_version':'1.12.0','minecraft:geometry':[{'description':{'identifier':'geometry.ruin_scavenger_worn'+str(variant),'texture_width':128,'texture_height':128,'visible_bounds_width':1.55,'visible_bounds_height':1.15,'visible_bounds_offset':[0,.4,0]},'bones':bones}]})
SOUNDS={'sniff':(.26,83,'Scavenger snuffles','拾荒兽鼻息'),'rootle':(.38,95,'Rubble rustles','瓦砾拱响'),
 'rattle':(.24,246,'Pottery clinks','陶片轻撞'),'grip':(.22,115,'Scavenger startles','拾荒兽叼物或惊动'),
 'hurt':(.27,137,'Scavenger squeaks','拾荒兽尖叫'),'death':(.47,70,'Scavenger falls','拾荒兽倒下')}
def audio(cue,secs,base):
 sr=22050;rng=random.Random(n+cue);samples=array.array('h');prior=0
 for i in range(int(sr*secs)):
  t=i/sr;env=min(1,t*150)*math.exp(-t*(6 if cue in ('sniff','rootle') else 12))
  prior=.55*prior+.45*rng.uniform(-1,1)
  value=sum(math.sin(math.tau*base*f*t)/(k+1)**1.55 for k,f in enumerate((1,2.2,3.5,5.47)))
  mix=prior*1.4 if cue in ('sniff','rootle') else .6*value+.4*prior
  samples.append(max(-25000,min(25000,int(6500*env*mix))))
 dst=ASSETS/'sounds/entity/ruin_scavenger';dst.mkdir(parents=True,exist_ok=True)
 with tempfile.TemporaryDirectory() as td:
  wav=Path(td)/'s.wav'
  with wave.open(str(wav),'wb') as out:out.setparams((1,2,sr,0,'NONE','not compressed'));out.writeframes(samples.tobytes())
  subprocess.run(['ffmpeg','-v','error','-y','-i',str(wav),'-c:a','libvorbis','-q:a','4',str(dst/f'{cue}.ogg')],check=True)
out=Path(__file__).resolve().parents[1]/'art/immersion/ruin_scavenger';out.mkdir(parents=True,exist_ok=True)
for name,ix in [('en_us',2),('zh_cn',3)]:(out/(name+'.json')).write_text(json.dumps({f'subtitles.riftstrata.ruin_scavenger.{k}':v[ix] for k,v in SOUNDS.items()},ensure_ascii=False,indent=2)+'\n')
(out/'sounds.json').write_text(json.dumps({f'ruin_scavenger.{k}':{'subtitle':f'subtitles.riftstrata.ruin_scavenger.{k}','sounds':[f'riftstrata:entity/ruin_scavenger/{k}']} for k in SOUNDS},indent=2)+'\n')
if '--audio' in __import__('sys').argv:
 for k,v in SOUNDS.items():audio(k,*v[:2])
