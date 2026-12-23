"""Original multilayer translucent Lantern Jelly, with explicit alpha and glow separation."""
from pathlib import Path
import array,json,math,random,subprocess,tempfile,wave
from generate_far_rift_creatures import Rig,PALETTE
from rig import ASSETS,save
PALETTE.update(jouter='669da9',jinner='426189',jrim='a1c7ce',jcore='b6f4d9',jtent='668f9f',jfil='9ac7d2')
n='lantern_jelly';rig=Rig(n,1.8,1.55,128);b=rig.bone;c=rig.box;clip=rig.clip;Z=[0,0,0]
b('root',[0,0,0])
b('umbrella_outer',[0,10,0],'root')
# Stepped dome, side lips only, transparent/open under-surface.
c('umbrella_outer',[-2,13,-2],[4,1,4],'jouter')
c('umbrella_outer',[-3,12,-3],[6,1,6],'jouter')
c('umbrella_outer',[-4,11,-3],[8,1,6],'jouter')
c('umbrella_outer',[-5,11,-4],[10,1,8],'jouter')
for x in (-6,5):c('umbrella_outer',[x,9,-3],[1,3,6],'jrim')
for z in (-5,4):c('umbrella_outer',[-5,9,z],[10,2,1],'jrim')
b('umbrella_inner',[0,10,0],'root')
c('umbrella_inner',[-3,10,-3],[6,2,6],'jinner')
c('umbrella_inner',[-4,9,-2],[8,1,4],'jinner')
b('core',[0,10,0],'root')
c('core',[-1,10,-1],[2,3,2],'jcore')
c('core',[-2,10,-1],[4,1,2],'jcore')
# Actual long/short separate tentacles; longest about 2x the 5px dome.
for i,(x,z,length) in enumerate([(-3,-2,9),(-1,-3,7),(2,-3,10),(3,-1,6),(3,2,9),(1,3,7),(-2,3,10),(-3,1,6)]):
 b('tentacle_'+str(i),[x,9,z],'root')
 c('tentacle_'+str(i),[x,9-length,z],[1,length,1],'jtent')
 b('filament_'+str(i),[x*.5,10,z*.5],'root')
 c('filament_'+str(i),[x*.5,10-max(4,length-2),z*.5],[1,max(4,length-2),1],'jfil')
# Animation tracks provide editable neutral, hurt and death; pulse is same actual
# UUID-phase code as the propulsion, not independent random animation clocks.
clip('idle',40,{'root.position':{0:Z,40:Z},'core':{0:Z,40:Z}})
clip('swim',40,{'root.position':{0:Z,40:Z},'umbrella_outer':{0:Z,40:Z}})
clip('hurt',8,{'root':{0:Z,2:[9,0,14],8:Z},'umbrella_outer.scale':{0:[1,1,1],2:[.79,1.18,.79],8:[1,1,1]},
 'umbrella_inner.scale':{0:[1,1,1],2:[.8,1.12,.8],8:[1,1,1]},'core.scale':{0:[1,1,1],2:[.9,.9,.9],8:[1,1,1]}},False)
clip('death',19,{'root':{0:Z,5:[9,0,15],13:[22,0,40],19:[35,0,68]},'root.position':{0:Z,19:[0,-2,0]},
 'umbrella_outer.scale':{0:[1,1,1],19:[.72,.55,.72]},'umbrella_inner.scale':{0:[1,1,1],19:[.7,.5,.7]}},False)
# Keep maximum neutral length within original .91 body: some decorative strands reach slightly below; pivot at y9.
save(f'geo/{n}.geo.json',{'format_version':'1.12.0','minecraft:geometry':[{'description':{'identifier':'geometry.lantern_jelly','texture_width':128,'texture_height':128,'visible_bounds_width':1.8,'visible_bounds_height':1.55,'visible_bounds_offset':[0,.45,0]},'bones':list(rig.bones.values())}]})
save(f'animations/{n}.animation.json',{'format_version':'1.8.0','animations':rig.animations})
from PIL import Image
p=ASSETS/'textures/entity'
for variant,tint in enumerate([(1,1,1),(.78,1,1.07),(1.08,.88,1)]):
 for phase,gain in enumerate((.49,.73,1)):
  skin=rig.texture.copy();glow=Image.new('RGBA',skin.size)
  for name,bone in rig.bones.items():
   alpha=94 if name=='umbrella_outer' else 70 if name=='umbrella_inner' else 155 if name.startswith('tentacle_') else 205 if name.startswith('filament_') else 244
   luminous=name=='core' or name.startswith('filament_')
   for box in bone['cubes']:
    x,y=box['uv'];w,h,d=box['size']
    for j in range(h+d):
     for i in range(2*(w+d)):
      px=skin.getpixel((x+i,y+j))
      if not px[3]:continue
      rgb=tuple(min(255,int(px[k]*tint[k]*(gain if luminous else 1))) for k in range(3))
      skin.putpixel((x+i,y+j),rgb+(alpha,))
      if luminous:glow.putpixel((x+i,y+j),rgb+(int(220*gain) if name=='core' else int(110*gain),))
  skin.save(p/f'{n}_v{variant}_p{phase}.png');glow.save(p/f'{n}_v{variant}_p{phase}_glowmask.png')
  if variant==0 and phase==1:skin.save(p/f'{n}.png');glow.save(p/f'{n}_glowmask.png')
SOUNDS={'pulse':(.44,119,'Soft jelly pulse','水母轻柔脉冲'),'hurt':(.25,101,'Jelly recoils','水母受扰'),
 'death':(.55,68,'Jelly fades','水母光息渐隐')}
def audio(cue,secs,base):
 sr=22050;rng=random.Random(n+cue);samples=array.array('h');prior=0
 for i in range(int(sr*secs)):
  t=i/sr;env=min(1,t*55)*math.exp(-t*7)
  prior=.87*prior+.13*rng.uniform(-1,1)
  tone=sum(math.sin(math.tau*base*f*t)/(k+1)**1.65 for k,f in enumerate((1,1.51,2.7)))
  samples.append(max(-20000,min(20000,int(4300*env*(.65*tone+.35*prior)))))
 dst=ASSETS/'sounds/entity/lantern_jelly';dst.mkdir(parents=True,exist_ok=True)
 with tempfile.TemporaryDirectory() as td:
  wav=Path(td)/'s.wav'
  with wave.open(str(wav),'wb') as out:out.setparams((1,2,sr,0,'NONE','not compressed'));out.writeframes(samples.tobytes())
  subprocess.run(['ffmpeg','-v','error','-y','-i',str(wav),'-c:a','libvorbis','-q:a','4',str(dst/f'{cue}.ogg')],check=True)
out=Path(__file__).resolve().parents[1]/'art/immersion/lantern_jelly';out.mkdir(parents=True,exist_ok=True)
for name,ix in [('en_us',2),('zh_cn',3)]:(out/(name+'.json')).write_text(json.dumps({f'subtitles.riftstrata.lantern_jelly.{k}':v[ix] for k,v in SOUNDS.items()},ensure_ascii=False,indent=2)+'\n')
(out/'sounds.json').write_text(json.dumps({f'lantern_jelly.{k}':{'subtitle':f'subtitles.riftstrata.lantern_jelly.{k}','sounds':[f'riftstrata:entity/lantern_jelly/{k}']} for k in SOUNDS},indent=2)+'\n')
if '--audio' in __import__('sys').argv:
 for k,v in SOUNDS.items():audio(k,*v[:2])
