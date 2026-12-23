"""Standalone Copper Sentinel authored rig. No old ancient generator edits."""
from pathlib import Path
import array,json,math,random,subprocess,tempfile,wave
from generate_far_rift_creatures import Rig,PALETTE
from rig import ASSETS,save
PALETTE.update(copper='a86d43',oxide='477e70',verdigris='547d6b',seam='313c3a',worn='c69c67',axle='5d6059')
n='copper_sentinel';rig=Rig(n,2.35,2,128);b=rig.bone;c=rig.box;clip=rig.clip;Z=[0,0,0]
b('root',[0,0,0]);b('barrel',[0,7,0],'root')
# Octagonal stepped barrel: flat front/back narrower than central body, no human waist.
c('barrel',[-4,5,-4],[8,11,8],'copper')
c('barrel',[-5,7,-3],[10,7,6],'oxide')
c('barrel',[-3,7,-5],[6,7,10],'copper')
c('barrel',[-4,14,-4],[8,2,8],'copper')
c('barrel',[-3,16,-3],[6,1,6],'worn')
c('barrel',[-4,5,-4],[8,1,8],'oxide')
c('barrel',[-3,4,-3],[6,1,6],'axle')
c('barrel',[-3,9,-6],[6,2,1],'seam')
c('barrel',[-2,10,-6],[1,2,1],'verdigris')
c('barrel',[2,8,-6],[1,3,1],'oxide')
b('head',[0,17,0],'barrel')
c('head',[-3,17,-3],[6,4,6],'oxide')
c('head',[-2,21,-2],[4,2,4],'copper')
c('head',[-2,18,-4],[4,2,1],'seam')
c('head',[-1,18,-5],[2,2,1],'eye')
for s,side in [(-1,'left'),(1,'right')]:
 x=s*4
 b(side+'_leg',[s*2,5,0],'root')
 c(side+'_leg',[s*2-1,1,-1],[2,4,2],'axle')
 c(side+'_leg',[s*2-2,0,-3],[4,2,5],'copper')
 b(side+'_arm',[x,13,0],'barrel')
 c(side+'_arm',[x-1,9,-2],[2,5,4],'oxide')
 b(side+'_forearm',[x,10,0],side+'_arm')
 c(side+'_forearm',[x-2,5,-2],[4,6,4],'copper')
 c(side+'_forearm',[x-2,5,-3],[4,2,1],'worn')
 # Exposed rear-mounted cog wheel, pivot independent from body, teeth broad enough to read.
 b(side+'_gear',[s*3,10,4],'barrel')
 c(side+'_gear',[s*3-2,8,4],[4,4,1],'axle')
 c(side+'_gear',[s*3-1,7,4],[2,6,1],'worn')
 c(side+'_gear',[s*3-3,9,4],[6,2,1],'worn')
 c(side+'_gear',[s*3-1,9,5],[2,2,1],'seam')
# Original no movement while scanning: eye turns, barrel stays rigid until true entity yaw turn.
clip('sentinel.sleep',80,{'head':{0:Z,80:Z}})
clip('sentinel.awake',48,{'head':{0:Z,24:[0,6,0],48:Z}})
for sign,label in [(-1,'left'),(1,'right')]:
 clip('sentinel.scan_'+label,6,{'head':{0:Z,3:[0,sign*24,0],6:[0,sign*42,0]}},False)
 label2='sentinel.warning_left' if sign<0 else 'sentinel.warning'
 clip(label2,16,{'head':{0:Z,3:[0,sign*25,0],6:[0,sign*42,0],10:[0,sign*24,0],13:[0,sign*10,0],16:Z}},False)
for sign,name in [(-1,'sentinel.turn_left'),(1,'sentinel.turn')]:
 clip(name,9,{'head':{0:[0,sign*42,0],3:[0,sign*28,0],6:[0,sign*14,0],9:Z},
  'left_gear':{0:Z,9:[0,0,35]},'right_gear':{0:Z,9:[0,0,-35]}},False)
clip('sentinel.walk',24,{'left_leg':{0:Z,6:[23,0,0],12:Z,18:[-23,0,0],24:Z},'right_leg':{0:Z,6:[-23,0,0],12:Z,18:[23,0,0],24:Z},
 'barrel.position':{0:Z,6:[0,.35,0],12:Z,18:[0,.35,0],24:Z},'left_arm':{0:Z,6:[-9,0,0],18:[9,0,0],24:Z},'right_arm':{0:Z,6:[9,0,0],18:[-9,0,0],24:Z},
 'left_gear':{0:Z,6:[0,0,90],12:[0,0,180],18:[0,0,270],24:Z},
 'right_gear':{0:Z,6:[0,0,-90],12:[0,0,-180],18:[0,0,-270],24:Z}})
# 360° is the same orientation at loop seam, with monotone gear turns.
rig.animations['sentinel.walk']['bones']['left_gear']['rotation']['1.2']=[0,0,360]
rig.animations['sentinel.walk']['bones']['right_gear']['rotation']['1.2']=[0,0,-360]
clip('sentinel.swing',28,{'right_arm':{0:Z,10:[-68,0,0],13:[-78,0,0],14:[28,0,0],20:[15,0,0],28:Z},
 'right_forearm':{0:Z,13:[-34,0,0],14:[18,0,0],28:Z},
 'barrel':{0:Z,10:[-5,-10,0],14:[12,5,0],28:Z}},False)
clip('sentinel.hurt',8,{k:{0:Z,2:v,8:Z} for k,v in {'barrel':[-6,0,5],'head':[9,0,0],'left_arm':[6,0,-8],'right_arm':[-9,0,7]}.items()},False)
clip('sentinel.death',16,{k:{0:Z,5:[i*.25 for i in v],11:[i*.7 for i in v],16:v} for k,v in {'root':[3,0,76],'root.position':[0,-2,0],'head':[17,0,6],'right_arm':[12,0,18],'left_arm':[-15,0,-16],'left_gear':[0,0,72]}.items()},False)
save(f'geo/{n}.geo.json',{'format_version':'1.12.0','minecraft:geometry':[{'description':{'identifier':'geometry.copper_sentinel','texture_width':128,'texture_height':128,'visible_bounds_width':2.35,'visible_bounds_height':2,'visible_bounds_offset':[0,.8,0]},'bones':list(rig.bones.values())}]})
save(f'animations/{n}.animation.json',{'format_version':'1.8.0','animations':rig.animations})
p=ASSETS/'textures/entity';rig.texture.save(p/f'{n}.png');rig.glow.save(p/f'{n}_glowmask.png')
for variant in [1,2]:
 skin=rig.texture.copy()
 for name in ('barrel','head','left_arm','right_arm'):
  for box in rig.bones[name]['cubes']:
   x,y=box['uv'];w,h,d=box['size'];rng=random.Random(f'{variant}:{name}:{x}:{y}')
   for j in range(h+d):
    for i in range(2*(w+d)):
     px=skin.getpixel((x+i,y+j))
     if px[3] and (rng.randrange(9)==0 or (i+variant*j)%17==0):
      skin.putpixel((x+i,y+j),(int(px[0]*.63),int(px[1]*.86),min(255,int(px[2]*1.12)),255))
 skin.save(p/f'{n}_worn{variant}.png');rig.glow.save(p/f'{n}_worn{variant}_glowmask.png')
SOUNDS={'ratchet':(.28,180,'Copper ratchet clicks','铜机棘轮转动'),'lock':(.23,210,'Copper eye locks','铜眼锁定咔哒'),
 'step':(.23,92,'Heavy copper step','铜靴踏响'),'strike':(.38,110,'Copper arm strikes','铜臂砸响'),
 'hurt':(.24,157,'Copper shell rattles','铜壳震响'),'death':(.64,64,'Copper mechanism stalls','铜机停摆')}
def audio(cue,secs,base):
 sr=22050;rng=random.Random(n+cue);samples=array.array('h');prior=0
 for i in range(int(sr*secs)):
  t=i/sr;env=min(1,t*230)*math.exp(-t*10)
  if cue=='ratchet':env*=abs(math.sin(t*math.pi*22))**6
  if cue=='lock':env*=.22+.78*math.exp(-abs(t-.06)*42)
  prior=.57*prior+.43*rng.uniform(-1,1)
  value=sum(math.sin(math.tau*base*f*t)/(k+1)**1.6 for k,f in enumerate((1,2.43,4.05,6.21)))
  samples.append(max(-26000,min(26000,int(7600*env*(.67*value+.33*prior)))))
 dst=ASSETS/'sounds/entity/copper_sentinel';dst.mkdir(parents=True,exist_ok=True)
 with tempfile.TemporaryDirectory() as td:
  wav=Path(td)/'s.wav'
  with wave.open(str(wav),'wb') as out:out.setparams((1,2,sr,0,'NONE','not compressed'));out.writeframes(samples.tobytes())
  subprocess.run(['ffmpeg','-v','error','-y','-i',str(wav),'-c:a','libvorbis','-q:a','4',str(dst/f'{cue}.ogg')],check=True)
out=Path(__file__).resolve().parents[1]/'art/immersion/copper_sentinel';out.mkdir(parents=True,exist_ok=True)
for name,ix in [('en_us',2),('zh_cn',3)]:(out/(name+'.json')).write_text(json.dumps({f'subtitles.riftstrata.copper_sentinel.{k}':v[ix] for k,v in SOUNDS.items()},ensure_ascii=False,indent=2)+'\n')
(out/'sounds.json').write_text(json.dumps({f'copper_sentinel.{k}':{'subtitle':f'subtitles.riftstrata.copper_sentinel.{k}','sounds':[f'riftstrata:entity/copper_sentinel/{k}']} for k in SOUNDS},indent=2)+'\n')
if '--audio' in __import__('sys').argv:
 for k,v in SOUNDS.items():audio(k,*v[:2])
