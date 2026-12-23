"""Original slender Lost Sentinel. Independent layer; run after common Far Rift generator."""
from pathlib import Path
import array,json,math,random,subprocess,tempfile,wave
from generate_far_rift_creatures import Rig,PALETTE
from rig import ASSETS,save
PALETTE.update(court_iron='4d5265',court_gilt='b39050',court_shadow='20232e',
               court_rust='80654e',court_cloth='3b405d',court_hewn='73788a')
n='lost_sentinel'; rig=Rig(n,2.7,3.05,256);b=rig.bone;c=rig.box;clip=rig.clip;Z=[0,0,0]
b('root',[0,0,0]);b('frame',[0,15,0],'root')
c('frame',[-3,15,-2],[6,9,4],'court_iron')
c('frame',[-3,23,-2],[6,2,4],'court_hewn')
c('frame',[-1,19,-3],[2,2,1],'court_gilt')
c('frame',[-2,22,-3],[1,2,1],'court_gilt');c('frame',[0,22,-3],[1,3,1],'court_gilt');c('frame',[2,22,-3],[1,1,1],'court_gilt')
b('lens',[0,25,0],'frame')
c('lens',[-3,25,-3],[6,6,6],'court_iron')
c('lens',[-3,30,-3],[4,2,5],'court_hewn')
c('lens',[1,30,-1],[2,1,3],'court_rust')
c('lens',[-2,27,-4],[4,2,1],'court_shadow')
c('lens',[-2,27,-4.12],[3,1,1],'vein')
c('lens',[-1,25,-4],[2,2,1],'court_hewn')
# One complete shoulder: other exposed hinge, emphatically no mirrored armor.
for side,x in [('left',-4),('right',4)]:
 b(side+'_arm',[x,23,0],'frame')
 c(side+'_arm',[x-1,16,-1],[2,7,2],'court_shadow')
 b(side+'_forearm',[x,16,0],side+'_arm')
 c(side+'_forearm',[x-1,10,-1],[2,6,3],'court_iron')
 c(side+'_forearm',[x-1,9,-2],[2,2,3],'court_hewn')
b('left_pauldron',[-4,23,0],'left_arm')
c('left_pauldron',[-6,21,-3],[4,4,5],'court_hewn')
c('left_pauldron',[-6,23,-4],[4,1,1],'court_gilt')
# No right shoulder plate; open pin visible rather than symmetric silhouette.
c('right_arm',[3,22,-1],[2,2,2],'court_rust')
for side,x in [('left',-2),('right',2)]:
 b(side+'_leg',[x,15,0],'root')
 c(side+'_leg',[x-1,7,-1],[2,8,3],'court_iron')
 b(side+'_shin',[x,7,0],side+'_leg')
 c(side+'_shin',[x-1,1,-1],[2,6,2],'court_shadow')
 c(side+'_shin',[x-1,0,-3],[2,2,4],'court_hewn')
# Broken spear has irregular socket and cut blade, no extended intact lance.
b('spear',[4,12,-2],'right_forearm')
c('spear',[4,3,-4],[1,18,1],'court_rust')
c('spear',[3,20,-4],[3,2,2],'court_hewn')
c('spear',[3,22,-4],[2,2,1],'court_hewn')
c('spear',[3,24,-4],[1,1,1],'court_hewn')
c('spear',[4,19,-4],[1,1,2],'court_shadow')
# Tattered court flag on short back haft; split lower cloth trails at ankle.
b('banner_haft',[0,22,2],'frame')
c('banner_haft',[0,9,3],[1,19,1],'court_rust')
b('banner_upper',[0,25,3],'banner_haft')
c('banner_upper',[-3,14,3],[6,12,1],'court_cloth')
c('banner_upper',[-2,22,4],[1,2,1],'court_gilt')
c('banner_upper',[0,22,4],[1,3,1],'court_gilt')
c('banner_upper',[2,22,4],[1,2,1],'court_gilt')
c('banner_upper',[-1,18,4],[2,3,1],'court_gilt')
b('banner_l',[-1,14,4],'banner_upper');b('banner_r',[1,14,4],'banner_upper')
c('banner_l',[-3,7,4],[2,7,1],'court_cloth')
c('banner_l',[-3,3,4],[1,5,1],'court_cloth')
c('banner_l',[-2,0,4],[1,5,1],'court_cloth')
c('banner_l',[-3,6,5],[1,1,1],'court_rust')
c('banner_r',[0,9,4],[3,5,1],'court_cloth')
c('banner_r',[2,5,4],[1,5,1],'court_cloth')
c('banner_r',[0,7,4],[1,3,1],'court_cloth')
# Broken rhythm: small stagger on left, delayed right, stop and inspect separately.
clip('idle',80,{'lens':{0:Z,40:[0,-4,0],80:Z},'banner_l':{0:[-7,0,2],40:[-5,0,0],80:[-7,0,2]}})
clip('patrol',32,{'frame.position':{0:Z,6:[0,.5,0],12:Z,18:[0,.2,0],24:Z,32:Z},
 'frame':{0:[0,0,-2],6:[0,0,-2],16:[0,0,2],24:[0,0,2],32:[0,0,-2]},
 'left_leg':{0:Z,6:[27,0,0],12:Z,19:[-12,0,0],26:Z,32:Z},
 'right_leg':{0:Z,5:[-14,0,0],12:Z,21:[24,0,0],27:Z,32:Z},
 'left_shin':{0:Z,8:[-20,0,0],15:Z,24:[12,0,0],32:Z},
 'right_shin':{0:Z,10:[12,0,0],18:Z,24:[-17,0,0],32:Z},
 'banner_upper':{0:Z,8:[12,0,-5],18:[3,0,2],26:[-6,0,4],32:Z},
 'banner_l':{0:Z,12:[18,0,-6],24:[-9,0,2],32:Z},'banner_r':{0:Z,16:[15,0,4],28:[-8,0,-2],32:Z}})
clip('check',18,{'lens':{0:Z,4:[0,-62,0],11:[5,-70,0],18:Z},
 'frame':{0:Z,7:[0,-15,0],13:[0,-12,0],18:Z},
 'banner_upper':{0:[8,0,0],8:[-6,0,4],18:Z}},False)
clip('alert',44,{'lens':{0:[-6,0,0],22:[-4,18,0],44:[-6,0,0]},
 'right_forearm':{0:[14,0,0],22:[14,0,0],44:[14,0,0]},'banner_l':{0:Z,22:[8,0,0],44:Z}})
contact={'right_arm':[36,0,-4],'right_forearm':[8,0,0],'spear':[-8,0,0],'frame':[8,-8,0]}
clip('lift',8,{k:{0:Z,6:[-44,0,0] if k=='right_arm' else [-8,0,0],8:v} for k,v in contact.items()},False)
clip('hit',20,{k:{0:v,3:v,12:[i*.35 for i in v],20:Z} for k,v in contact.items()},False)
clip('stagger',20,{'frame':{0:[-7,0,8],5:[3,0,-3],20:Z},'spear':{0:[18,0,0],7:[-5,0,0],20:Z},'banner_l':{0:[12,0,8],20:Z}},False)
clip('hurt',8,{k:{0:Z,2:v,8:Z} for k,v in {'frame':[-7,0,8],'lens':[13,0,-3],'left_arm':[7,0,-4],'right_arm':[-12,0,4],'banner_l':[12,0,8]}.items()},False)
clip('death',16,{k:{0:Z,4:[i*.2 for i in v],10:[i*.65 for i in v],16:v} for k,v in {'root':[5,0,78],'root.position':[0,-3,0],'lens':[12,0,8],'spear':[15,0,-10],'left_arm':[18,0,-14],'banner_upper':[20,0,13],'banner_l':[16,0,-12]}.items()},False)
save(f'geo/{n}.geo.json',{'format_version':'1.12.0','minecraft:geometry':[{'description':{'identifier':'geometry.lost_sentinel','texture_width':256,'texture_height':256,'visible_bounds_width':2.7,'visible_bounds_height':3.05,'visible_bounds_offset':[0,1.1,0]},'bones':list(rig.bones.values())}]})
save(f'animations/{n}.animation.json',{'format_version':'1.8.0','animations':rig.animations})
p=ASSETS/'textures/entity';rig.texture.save(p/f'{n}.png');rig.glow.save(p/f'{n}_glowmask.png')
for variant in [1,2]:
 skin=rig.texture.copy()
 for name in ('lens','left_pauldron','banner_upper','banner_l','banner_r'):
  for cube in rig.bones[name]['cubes']:
   x,y=cube['uv'];w,h,d=cube['size'];rng=random.Random(f'{variant}:{name}:{x}:{y}')
   for j in range(h+d):
    for i in range(2*(w+d)):
     px=skin.getpixel((x+i,y+j))
     if px[3] and (rng.randrange(9)==0 or (i+variant*j)%19==0):
      skin.putpixel((x+i,y+j),tuple(max(0,int(k*.6)) for k in px[:3])+(255,))
 skin.save(p/f'{n}_worn{variant}.png');rig.glow.save(p/f'{n}_worn{variant}_glowmask.png')
SOUNDS={'plate':(.29,143,'Loose armor clinks','独肩残甲轻响'),'cloth':(.31,75,'Torn cloth drags','残旗擦地'),
 'alert':(.43,109,'Sentinel braces','哨兵戒备'),'strike':(.38,132,'Broken spear strikes','断矛砸响'),
 'hurt':(.22,158,'Sentinel armor rattles','哨兵残甲震响'),'death':(.64,78,'Sentinel collapses','哨兵倒地')}
def audio(cue,secs,base):
 sr=22050; rng=random.Random(n+cue);samples=array.array('h');prior=0
 for i in range(int(sr*secs)):
  t=i/sr;env=min(1,t*140)*math.exp(-t*(8 if cue=='cloth' else 13))
  prior=.68*prior+.32*rng.uniform(-1,1)
  value=sum(math.sin(math.tau*base*f*t)/(k+1)**1.6 for k,f in enumerate((1,2.49,4.15,6.01)))
  mixed=prior*1.6 if cue=='cloth' else .66*value+.34*prior
  samples.append(max(-26000,min(26000,int(7200*env*mixed))))
 dst=ASSETS/'sounds/entity/lost_sentinel';dst.mkdir(parents=True,exist_ok=True)
 with tempfile.TemporaryDirectory() as td:
  wav=Path(td)/'s.wav'
  with wave.open(str(wav),'wb') as out:out.setparams((1,2,sr,0,'NONE','not compressed'));out.writeframes(samples.tobytes())
  subprocess.run(['ffmpeg','-v','error','-y','-i',str(wav),'-c:a','libvorbis','-q:a','4',str(dst/f'{cue}.ogg')],check=True)
out=Path(__file__).resolve().parents[1]/'art/immersion/lost_sentinel';out.mkdir(parents=True,exist_ok=True)
for name,ix in [('en_us',2),('zh_cn',3)]:
 (out/(name+'.json')).write_text(json.dumps({f'subtitles.riftstrata.lost_sentinel.{k}':v[ix] for k,v in SOUNDS.items()},ensure_ascii=False,indent=2)+'\n')
(out/'sounds.json').write_text(json.dumps({f'lost_sentinel.{k}':{'subtitle':f'subtitles.riftstrata.lost_sentinel.{k}','sounds':[f'riftstrata:entity/lost_sentinel/{k}']} for k in SOUNDS},indent=2)+'\n')
if '--audio' in __import__('sys').argv:
 for k,v in SOUNDS.items():audio(k,*v[:2])
