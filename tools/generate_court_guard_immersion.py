"""Original independent Court Guard asset layer. Run AFTER common Far Rift generator."""
from pathlib import Path
import array, json, math, random, subprocess, tempfile, wave
from generate_far_rift_creatures import Rig, PALETTE
from rig import ASSETS, save
PALETTE.update(court_iron='4d5265',court_gilt='b39050',court_shadow='20232e',
               court_rust='80654e',court_cloth='3b405d',court_hewn='73788a')
n="court_guard"; rig=Rig(n,4.1,4,256); b=rig.bone; c=rig.box; clip=rig.clip
Z=[0,0,0]
b('root',[0,0,0]);b('core',[0,23,0],'root')
c('core',[-6,23,-4],[12,15,8],'court_iron')
c('core',[-5,27,-5],[10,8,1],'court_hewn')
c('core',[-7,21,-4],[14,2,8],'court_gilt')
# Shared court heraldry: three crown bars above a split central lozenge. Immutable mark.
c('core',[-2,31,-6],[4,1,1],'court_gilt')
c('core',[-1,28,-6],[2,3,1],'court_gilt')
c('core',[-2,30,-6],[4,1,1],'court_gilt')
b('helm',[0,38,0],'core')
c('helm',[-4,37,-4],[8,8,8],'court_iron')
c('helm',[-5,43,-4],[10,2,8],'court_gilt')
c('helm',[-4,45,-3],[2,2,2],'court_gilt')
c('helm',[-1,45,-3],[2,3,2],'court_gilt')
c('helm',[2,45,-3],[2,2,2],'court_gilt')
c('helm',[-3,40,-5],[6,1,1],'court_shadow')
c('helm',[-2,40,-6],[1,1,1],'eye');c('helm',[1,40,-6],[1,1,1],'eye')
c('helm',[-1,37,-5],[2,3,2],'court_hewn')
for sg,side in [(-1,'left'),(1,'right')]:
 x=4*sg
 b(side+'_thigh',[x,23,0],'root')
 c(side+'_thigh',[x-3,13,-3],[6,10,6],'court_iron')
 b(side+'_shin',[x,13,0],side+'_thigh')
 c(side+'_shin',[x-3,2,-3],[6,11,6],'court_hewn')
 c(side+'_shin',[x-3,0,-5],[6,3,8],'court_iron')
 sx=8*sg
 b(side+'_arm',[sx,35,0],'core')
 c(side+'_arm',[sx-3,29,-3],[6,7,6],'court_iron')
 b(side+'_shoulder',[sx,35,0],side+'_arm')
 c(side+'_shoulder',[sx-3,33,-4],[6,4,8],'court_hewn')
 c(side+'_shoulder',[sx-3,32,-5],[6,2,1],'court_gilt')
 b(side+'_forearm',[sx,28,0],side+'_arm')
 c(side+'_forearm',[sx-3,18,-3],[6,10,6],'court_iron')
 c(side+'_forearm',[sx-2,16,-4],[4,3,6],'court_shadow')
b('shield',[-8,22,-7],'left_forearm')
# Heavy rectangular tower shield with stepped shoulders and bottom, deliberate old fracture.
c('shield',[-11,6,-7],[12,27,2],'court_iron')
c('shield',[-10,33,-7],[10,3,2],'court_iron')
c('shield',[-9,3,-7],[8,3,2],'court_iron')
for x in [-11,0]:c('shield',[x,8,-8],[1,25,1],'court_gilt')
c('shield',[-10,34,-8],[10,1,1],'court_gilt')
c('shield',[-9,5,-8],[7,1,1],'court_gilt')
c('shield',[-7,16,-9],[4,4,1],'court_gilt')
c('shield',[-6,12,-9],[2,4,1],'court_gilt')
c('shield',[-8,22,-9],[1,4,1],'court_gilt');c('shield',[-5,22,-9],[1,5,1],'court_gilt');c('shield',[-2,22,-9],[1,3,1],'court_gilt')
# Keep old reliable heavy-strike geometry as restrained mace rather than replacing damage type.
b('maul',[8,18,-3],'right_forearm')
c('maul',[7,15,-5],[2,10,2],'court_shadow')
c('maul',[5,11,-7],[6,5,6],'court_hewn')
c('maul',[4,12,-8],[8,2,7],'court_gilt')
b('cape',[0,34,4],'core')
c('cape',[-6,20,4],[12,15,1],'court_cloth')
b('cape_l',[-3,20,4],'cape');b('cape_r',[3,20,4],'cape')
c('cape_l',[-6,7,4],[5,14,1],'court_cloth')
c('cape_r',[0,10,4],[6,11,1],'court_cloth')
c('cape_l',[-5,5,4],[2,3,1],'court_cloth')
c('cape_r',[3,7,4],[2,4,1],'court_cloth')
# Kneeling = both thigh chains repositioned with right knee at ground and left foot planted.
kneel={'root.position':[0,-11,0],'core':[8,0,0],'helm':[28,0,0],
 'left_thigh':[78,0,0],'left_shin':[-78,0,0],'right_thigh':[0,0,0],'right_shin':[-85,0,0],
 'left_arm':[12,0,-5],'left_forearm':[20,0,0],'shield':[-20,0,0],'shield.position':[0,8,0],
 'right_arm':[14,0,0],'cape':[12,0,0],'cape_l':[10,0,-4],'cape_r':[12,0,4]}
clip('kneel',80,{k:{0:v,80:v} for k,v in kneel.items()})
rise={}
for k,v in kneel.items():
 if k=='helm':rise[k]={0:v,12:[2,0,0],36:Z,48:Z}
 elif k=='shield':rise[k]={0:v,12:v,36:[-12,0,0],42:Z,48:Z}
 elif k=='shield.position':rise[k]={0:v,12:v,36:Z,42:[0,-3,0],48:Z}
 else:rise[k]={0:v,12:v,36:Z,48:Z}
clip('rise',48,rise,False)
clip('sink',28,{k:{0:Z,28:v} for k,v in kneel.items()},False)
clip('idle',72,{'helm':{0:[0,-5,0],36:[0,5,0],72:[0,-5,0]},'cape':{0:Z,36:[2,0,0],72:Z}})
clip('march',32,{k:{0:Z,8:v,16:Z,24:[-i for i in v],32:Z} for k,v in {'left_thigh':[20,0,0],'right_thigh':[-20,0,0],'left_shin':[-12,0,0],'right_shin':[12,0,0],'cape':[7,0,0],'cape_l':[8,0,2],'cape_r':[7,0,-2]}.items()})
contact={'right_arm':[43,0,2],'right_forearm':[6,0,0],'maul':[28,0,0],'core':[14,-11,0],'shield':[0,0,-5]}
clip('lift',22,{k:{0:Z,7:[-53,0,-7] if k=='right_arm' else [-6,0,0],20:[-92,0,-10] if k=='right_arm' else [-10,0,0],22:v} for k,v in contact.items()},False)
clip('slam',32,{k:{0:v,4:v,16:[i*.45 for i in v],32:Z} for k,v in contact.items()},False)
clip('stagger',32,{'core':{0:[-7,0,6],8:[4,0,-2],32:Z},'right_arm':{0:[-25,0,0],12:[4,0,0],32:Z},'shield':{0:[8,0,-5],12:Z,32:Z}},False)
clip('hurt',8,{k:{0:Z,2:v,8:Z} for k,v in {'core':[-7,0,5],'helm':[8,0,0],'right_arm':[-9,0,0],'shield':[5,0,-3],'cape':[5,0,0]}.items()},False)
clip('death',16,{k:{0:Z,4:[i*.2 for i in v],10:[i*.65 for i in v],16:v} for k,v in {'root':[12,0,77],'root.position':[0,-5,0],'helm':[15,0,11],'left_arm':[17,0,-15],'right_arm':[36,0,20],'shield':[25,0,-11],'cape':[15,0,7]}.items()},False)
save(f'geo/{n}.geo.json',{'format_version':'1.12.0','minecraft:geometry':[{'description':{'identifier':'geometry.court_guard','texture_width':256,'texture_height':256,'visible_bounds_width':4.1,'visible_bounds_height':4,'visible_bounds_offset':[0,1.5,0]},'bones':list(rig.bones.values())}]})
save(f'animations/{n}.animation.json',{'format_version':'1.8.0','animations':rig.animations})
p=ASSETS/'textures/entity'
rig.texture.save(p/f'{n}.png');rig.glow.save(p/f'{n}_glowmask.png')
for variant in [1,2]:
 skin=rig.texture.copy()
 for name in ('helm','left_shoulder','right_shoulder','cape','cape_l','cape_r'):
  for cube in rig.bones[name]['cubes']:
   x,y=cube['uv'];w,h,d=cube['size'];seed=random.Random(f'{variant}:{name}:{x}:{y}')
   for j in range(h+d):
    for i in range(2*(w+d)):
     px=skin.getpixel((x+i,y+j))
     if px[3] and (seed.randrange(11)==0 or (i+variant*j)%23==0):
      skin.putpixel((x+i,y+j),tuple(max(0,int(k*.68)) for k in px[:3])+(255,))
 skin.save(p/f'{n}_worn{variant}.png');rig.glow.save(p/f'{n}_worn{variant}_glowmask.png')
SOUNDS={'armor_rise':(.65,128,'Heavy armor unfolds','重甲缓缓展开'),'shield_set':(.48,83,'Tower shield settles','塔盾落地'),
 'step':(.25,95,'Heavy armored steps','重甲踏响'),'strike':(.45,108,'Guard strikes','重甲击响'),
 'hurt':(.23,155,'Guard armor rattles','守卫甲片震响'),'death':(.75,70,'Guard collapses','守卫重甲倒地')}
def audio(cue,secs,base):
 sr=22050;noise=random.Random(n+cue);samples=array.array('h')
 for i in range(int(sr*secs)):
  t=i/sr;env=min(1,t*180)*math.exp(-t*(6 if cue=='armor_rise' else 12))
  if cue=='armor_rise': env*=.35+.65*abs(math.sin(t*math.pi*8))
  value=sum(math.sin(math.tau*base*f*t)/(k+1)**1.5 for k,f in enumerate((1,2.17,3.81,5.73)))
  samples.append(max(-27000,min(27000,int(7500*env*(.65*value+.35*noise.uniform(-1,1))))))
 dst=ASSETS/'sounds/entity/court_guard';dst.mkdir(parents=True,exist_ok=True)
 with tempfile.TemporaryDirectory() as td:
  wav=Path(td)/'s.wav'
  with wave.open(str(wav),'wb') as out:out.setparams((1,2,sr,0,'NONE','not compressed'));out.writeframes(samples.tobytes())
  subprocess.run(['ffmpeg','-v','error','-y','-i',str(wav),'-c:a','libvorbis','-q:a','4',str(dst/f'{cue}.ogg')],check=True)
out=Path(__file__).resolve().parents[1]/'art/immersion/court_guard';out.mkdir(parents=True,exist_ok=True)
for name,idx in [('en_us',2),('zh_cn',3)]:
 (out/(name+'.json')).write_text(json.dumps({f'subtitles.riftstrata.court_guard.{k}':v[idx] for k,v in SOUNDS.items()},ensure_ascii=False,indent=2)+'\n')
(out/'sounds.json').write_text(json.dumps({f'court_guard.{k}':{'subtitle':f'subtitles.riftstrata.court_guard.{k}','sounds':[f'riftstrata:entity/court_guard/{k}']} for k in SOUNDS},indent=2)+'\n')
if '--audio' in __import__('sys').argv:
 for key,v in SOUNDS.items():audio(key,*v[:2])
