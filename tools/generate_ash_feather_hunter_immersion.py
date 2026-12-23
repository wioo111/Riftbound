"""Independent original Ash Feather Hunter. Run after common wildlife assets."""
from pathlib import Path
import array,json,math,random,subprocess,tempfile,wave
from generate_far_rift_creatures import Rig,PALETTE
from rig import ASSETS,save
PALETTE.update(ash='72767a',ashdark='363a40',ashlight='a7a5a1',clothgrey='45464a',greyleather='776454',bowwood='705139',cord='c4b7a1',beak='b19a79')
n='ash_feather_hunter';rig=Rig(n,2.7,2.9,256);b=rig.bone;c=rig.box;clip=rig.clip;Z=[0,0,0]
b('root',[0,0,0]);b('body',[0,14,0],'root')
c('body',[-2,13,-2],[4,11,4],'clothgrey')
c('body',[-3,14,-3],[6,2,1],'greyleather')
b('head',[0,24,-1],'body')
c('head',[-3,24,-4],[6,6,6],'ashdark')
c('head',[-3,25,-5],[6,2,1],'ashlight')
c('head',[-2,24,-6],[4,2,2],'beak')
c('head',[-1,24,-8],[2,1,2],'beak')
c('head',[-2,26,-6],[1,1,1],'eye');c('head',[1,26,-6],[1,1,1],'eye')
for sg,side in [(-1,'left'),(1,'right')]:
 x=sg*4
 b(side+'_arm',[x,22,-1],'body')
 c(side+'_arm',[x-1,15,-2],[2,8,3],'clothgrey')
 b(side+'_fore',[x,15,-1],side+'_arm')
 c(side+'_fore',[x-1,9,-2],[2,6,2],'greyleather')
 c(side+'_fore',[x-1,9,-3],[2,2,2],'ashdark')
 b(side+'_feathers',[sg*3,24,1],'body')
 # Distinct descending feather tiers, outer shoulders broader than pointed lower cape.
 c(side+'_feathers',[sg*4-2,22,-2],[4,3,4],'ash')
 c(side+'_feathers',[sg*3-2,20,0],[4,3,3],'ashlight')
 c(side+'_feathers',[sg*3-1,17,1],[2,5,2],'ash')
 c(side+'_feathers',[sg*2-1,15,2],[2,5,1],'ashdark')
 c(side+'_feathers',[sg*3-1,19,-3],[2,4,1],'ashlight')
 c(side+'_feathers',[sg*2-1,17,-3],[2,4,1],'ash')
 c(side+'_feathers',[sg*1-1,15,-3],[2,4,1],'ashdark')
 b(side+'_leg',[sg*2,14,0],'root')
 c(side+'_leg',[sg*2-1,7,-1],[2,7,3],'ashdark')
 b(side+'_shin',[sg*2,7,0],side+'_leg')
 c(side+'_shin',[sg*2-1,1,-1],[2,6,2],'clothgrey')
 c(side+'_shin',[sg*2-1,0,-3],[2,2,4],'greyleather')
b('mantle',[0,23,2],'body')
c('mantle',[-3,17,2],[6,6,1],'ash')
c('mantle',[-2,13,3],[4,5,1],'ashdark')
c('mantle',[-1,10,3],[2,4,1],'ashlight')
b('quiver',[-2,19,3],'body')
c('quiver',[-4,10,3],[3,12,3],'greyleather',[0,0,-12])
c('quiver',[-4,20,3],[4,2,4],'ashdark',[0,0,-12])
for i,(x,y,z) in enumerate([(-3,22,4),(-2,24,5),(-1,21,4)]):
 c('quiver',(x,y-3,z),(1,4,1),'bowwood')
 c('quiver',(x-1,y,z),(2,2+i%2,1),'ashlight')
# Tall recurved bow; independent bone moves from back to true nock stance.
b('bow',[-4,10,-2],'left_fore')
c('bow',[-4,1,-2],[1,18,1],'bowwood')
c('bow',[-4,19,-3],[1,3,1],'bowwood')
c('bow',[-4,-1,-3],[1,2,1],'bowwood')
c('bow',[-4,9,-3],[1,3,2],'greyleather')
b('string_upper',[-4,21,-3],'bow')
c('string_upper',[-4,10,-3],[1,11,1],'cord')
b('string_lower',[-4,0,-3],'bow')
c('string_lower',[-4,0,-3],[1,10,1],'cord')
b('arrow',[-4,10,-3],'bow')
c('arrow',[-4,10,-13],[1,1,10],'bowwood')
c('arrow',[-4,10,-14],[1,1,2],'ashlight')
c('arrow',[-5,10,-3],[3,1,1],'ash')
low={'body.position':[0,-2,0],'body':[12,0,0],'left_leg':[18,0,0],'right_leg':[-8,0,0],
 'left_shin':[-12,0,0],'right_shin':[8,0,0],'mantle':[6,0,0],'head':[-6,0,0],
 'bow':[0,0,-17],'bow.position':[7,6,7],'arrow.scale':Z}
clip('idle',64,{k:{0:v,64:v} for k,v in low.items()}|{'head':{0:[-6,0,0],32:[-5,-12,0],64:[-6,0,0]},
 'left_feathers':{0:Z,32:[3,0,2],64:Z},'right_feathers':{0:Z,32:[3,0,-2],64:Z}})
def gait(name,t,amp):
 tracks={k:{0:v,t:v} for k,v in low.items()}
 for k,sg in [('left_leg',1),('right_leg',-1)]:
  tracks[k]={0:[sg*amp,0,0],t//2:[-sg*amp,0,0],t:[sg*amp,0,0]}
 tracks['left_feathers']={0:Z,t//2:[9,0,5],t:Z};tracks['right_feathers']={0:Z,t//2:[7,0,-4],t:Z}
 tracks['quiver']={0:[-3,0,3],t//2:[3,0,-3],t:[-3,0,3]}
 tracks['mantle']={0:[6,0,0],t//2:[12,0,0],t:[6,0,0]}
 clip(name,t,tracks)
gait('walk',26,21);gait('retreat',20,15)
clip('listen',16,{k:{0:v,16:v} for k,v in low.items()}|{'head':{0:[-6,0,0],7:[-9,45,0],16:[-6,0,0]},
 'body':{0:[12,0,0],9:[12,14,0],16:[12,0,0]}},False)
for sign,name in [(-1,'draw_left'),(1,'draw_right')]:
 tracks={k:{0:v,12:v} for k,v in low.items()}
 tracks.update({'body.position':{0:[0,-2,0],5:[0,-.5,0],12:[0,1,0]},'body':{0:[12,0,0],5:[8,sign*15,0],12:[5,sign*18,0]},
 'left_arm':{0:Z,5:[65,0,-6],12:[75,0,-4]},
 'left_fore':{0:Z,5:[12,0,0],12:[8,0,0]},
 'right_arm':{0:Z,5:[45,0,26],12:[63,0,23]},
 'right_fore':{0:Z,5:[30,0,0],12:[39,0,0]},
 'bow.position':{0:[7,6,7],5:[2,1,1],12:Z},
 'bow':{0:[0,0,-17],5:[-77,0,0],12:[-83,sign*5,0]},
 'string_upper':{0:Z,5:[-6,0,0],12:[-16,0,0]},
 'string_lower':{0:Z,5:[6,0,0],12:[16,0,0]},
 'arrow.position':{0:Z,5:[0,0,1],12:[0,0,3]},
 'arrow.scale':{0:Z,4:Z,5:[1,1,1],12:[1,1,1]},
 'left_feathers':{0:Z,5:[-5,0,-3],12:[-10,0,-3]},
 'right_feathers':{0:Z,5:[-3,0,3],12:[-8,0,4]}})
 clip(name,12,tracks,False)
# Exact release pose starts from each corresponding nock endpoint. Arrow visual
# is hidden at the same logical tick the real vanilla projectile is added.
for draw,release in [('draw_left','attack'),('draw_right','attack_right')]:
 contact={}
 for bone,channels in rig.animations[draw]['bones'].items():
  for channel,frames in channels.items():
   key=bone if channel=='rotation' else bone+'.'+channel
   v=frames['0.6'];end=low.get(key,[1,1,1] if channel=='scale' else Z)
   if key=='arrow.scale':v=Z;end=Z
   contact[key]={0:v,6:end}
   if key in ('string_upper','string_lower'):contact[key][1]=Z
 clip(release,6,contact,False)
clip('action',12,{'body':{0:[12,0,0],6:[7,0,0],12:[12,0,0]},'arrow.scale':{0:Z,12:Z}},False)
clip('hurt',9,{k:{0:Z,2:v,9:Z} for k,v in {'body':[-8,0,8],'head':[11,0,-3],'quiver':[14,0,5],'left_feathers':[14,0,6],'right_feathers':[11,0,-7]}.items()}|{'arrow.scale':{0:Z,9:Z}},False)
clip('death',19,{k:{0:Z,5:[i*.25 for i in v],12:[i*.7 for i in v],19:v} for k,v in {'root':[10,0,82],'root.position':[0,-3,0],'head':[14,0,6],'left_arm':[12,0,-13],'right_arm':[12,0,16],'mantle':[22,0,-9]}.items()}|{'arrow.scale':{0:Z,19:Z}},False)
save(f'geo/{n}.geo.json',{'format_version':'1.12.0','minecraft:geometry':[{'description':{'identifier':'geometry.ash_feather_hunter','texture_width':256,'texture_height':256,'visible_bounds_width':2.7,'visible_bounds_height':2.9,'visible_bounds_offset':[0,1,0]},'bones':list(rig.bones.values())}]})
save(f'animations/{n}.animation.json',{'format_version':'1.8.0','animations':rig.animations})
p=ASSETS/'textures/entity';rig.texture.save(p/f'{n}.png')
for variant in (1,2):
 skin=rig.texture.copy()
 for name in ('left_feathers','right_feathers','mantle','quiver','head'):
  for box in rig.bones[name]['cubes']:
   x,y=box['uv'];w,h,d=box['size'];rng=random.Random(f'{variant}:{name}:{x}:{y}')
   for j in range(h+d):
    for i in range(2*(w+d)):
     px=skin.getpixel((x+i,y+j))
     if px[3] and (rng.randrange(8)==0 or (i+variant*j)%17==0):
      skin.putpixel((x+i,y+j),tuple(max(0,int(k*.72)) for k in px[:3])+(255,))
 skin.save(p/f'{n}_worn{variant}.png')
SOUNDS={'feather':(.28,108,'Feathers rustle','灰羽窸窣'),'draw':(.56,143,'Bowstring draws taut','弓弦渐紧'),
 'release':(.27,196,'Bowstring snaps','弓弦松响')}
def audio(cue,secs,base):
 sr=22050;rng=random.Random(n+cue);samples=array.array('h');prior=0
 for i in range(int(sr*secs)):
  t=i/sr;env=min(1,t*170)*math.exp(-t*(7 if cue=='draw' else 18))
  if cue=='draw':env*=.3+.7*t/secs
  prior=.63*prior+.37*rng.uniform(-1,1)
  value=sum(math.sin(math.tau*base*f*t)/(k+1)**1.8 for k,f in enumerate((1,2.17,3.6,5.21)))
  mix=prior*1.6 if cue=='feather' else .57*value+.43*prior
  samples.append(max(-25000,min(25000,int(6500*env*mix))))
 dst=ASSETS/'sounds/wild/ash_feather_hunter';dst.mkdir(parents=True,exist_ok=True)
 with tempfile.TemporaryDirectory() as td:
  wav=Path(td)/'s.wav'
  with wave.open(str(wav),'wb') as out:out.setparams((1,2,sr,0,'NONE','not compressed'));out.writeframes(samples.tobytes())
  subprocess.run(['ffmpeg','-v','error','-y','-i',str(wav),'-c:a','libvorbis','-q:a','4',str(dst/f'{cue}.ogg')],check=True)
out=Path(__file__).resolve().parents[1]/'art/immersion/ash_feather_hunter';out.mkdir(parents=True,exist_ok=True)
for name,ix in [('en_us',2),('zh_cn',3)]:
 (out/(name+'.json')).write_text(json.dumps({f'subtitles.riftstrata.wild.ash_feather_hunter.{k}':v[ix] for k,v in SOUNDS.items()},ensure_ascii=False,indent=2)+'\n')
(out/'sounds.json').write_text(json.dumps({f'wild.ash_feather_hunter.{k}':{'subtitle':f'subtitles.riftstrata.wild.ash_feather_hunter.{k}','sounds':[f'riftstrata:wild/ash_feather_hunter/{k}']} for k in SOUNDS},indent=2)+'\n')
if '--audio' in __import__('sys').argv:
 for k,v in SOUNDS.items():audio(k,*v[:2])
