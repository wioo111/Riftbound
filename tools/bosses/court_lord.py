"""Original ruler silhouette, weapon morph, skeletal poses and synthetic court chime."""
import sys
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from rig import *
import math
import struct
import subprocess
import wave
from tempfile import TemporaryDirectory

colors.update(clay='443630',sand='6e5451',bright='b38a71',cloak='423052',
              seam='d3a177',silver='a2b0b2',black='211a28',scar='fb7459',seal='aef4e1')
for name,p,parent in (
    ('root',[0,0,0],None),('hips',[0,20,0],'root'),('torso',[0,22,0],'hips'),
    ('head',[0,39,0],'torso'),('mantle',[0,35,4],'torso'),
    ('left_arm',[9,35,0],'torso'),('right_arm',[-9,35,0],'torso'),
    ('weapon',[-9,22,-4],'right_arm'),('spear_head',[-9,37,-4],'weapon'),
    ('halberd_head',[-9,37,-4],'weapon'),('plate_left',[9,34,0],'left_arm'),
    ('plate_right',[-9,34,0],'right_arm'),('left_leg',[4,20,0],'hips'),
    ('right_leg',[-4,20,0],'hips'),('left_shin',[4,9,0],'left_leg'),
    ('right_shin',[-4,9,0],'right_leg')
): bone(name,p,parent)
for name,p,sz,mat in [
    ('hips',[0,20,0],[14,5,8],'black'),('torso',[0,29,0],[16,15,10],'clay'),
    ('torso',[0,32,-5.75],[12,7,2],'sand'),('torso',[0,27,-6],[4,4,2],'scar'),
    ('torso',[0,23,-4],[6,3,3],'bright'),('head',[0,43,0],[10,10,9],'clay'),
    ('head',[0,42,-4.9],[8,4,2],'black'),('head',[0,43,-6.1],[6,1,1],'seal'),
    ('head',[0,47,0],[11,3,10],'bright'),('head',[0,50,1],[2,5,3],'silver'),
    ('mantle',[0,29,6],[15,16,2],'cloak'),('mantle',[0,20,7],[13,6,2],'black'),
    ('weapon',[-9,23,-4],[2,40,2],'black'),('weapon',[-9,19,-4],[3,8,3],'seam'),
    ('weapon',[-9,34,-4],[3,4,3],'silver'),('weapon',[-9,3,-4],[3,4,3],'sand'),
    ('spear_head',[-9,44,-4],[3,14,3],'silver'),('spear_head',[-9,50,-4],[2,3,2],'seam'),
    ('halberd_head',[-9,40,-4],[3,6,4],'silver'),('halberd_head',[-6,41,-4],[8,5,3],'scar'),
    ('halberd_head',[-5,44,-4],[6,3,3],'silver'),('halberd_head',[-12,38,-4],[6,4,3],'bright'),
]: box(name,p,sz,mat)
for side,k in [('left',1),('right',-1)]:
    box('head',[k*4,48,-.5],[3,6,3],'bright',[0,0,-18*k])
    box('head',[k*3,40,-4.8],[2,6,2],'sand',[0,0,k*16])
    box(side+'_arm',[k*9,29,0],[5,13,6],'clay')
    box(side+'_arm',[k*9,24,-1],[5,5,6],'black')
    for i in range(3):
        box('plate_'+side,[k*(9+i*.7),36-i*1.6,0],[7-i,3,8-i],'sand',[0,0,-k*12])
    box(side+'_leg',[k*4,15,0],[6,11,7],'cloak')
    box(side+'_shin',[k*4,6,0],[6,9,7],'clay')
    box(side+'_shin',[k*4,7,-3.8],[5,6,2],'bright')
    box(side+'_shin',[k*4,1,-2],[6,3,10],'black')
    box('mantle',[k*7,24,6],[3,18,3],'cloak',[-11,0,k*8])
save('geo/court_lord.geo.json',{'format_version':'1.12.0','minecraft:geometry':[{
    'description':{'identifier':'geometry.riftstrata.court_lord','texture_width':N,'texture_height':N,
                   'visible_bounds_width':8,'visible_bounds_height':7,'visible_bounds_offset':[0,1.7,0]},
    'bones':list(bones.values())}]})
(ASSETS/'textures/entity').mkdir(parents=True, exist_ok=True)
atlas.save(ASSETS/'textures/entity/court_lord.png')
glow=Image.new('RGBA',atlas.size,(0,0,0,0))
for mat,rect in regions:
    if mat in ('seal','scar'): glow.paste(atlas.crop(rect).convert('RGBA'),rect)
glow.save(ASSETS/'textures/entity/court_lord_glowmask.png')
def pose(name,ticks,keys,loop=False):
    tracks={}
    for t,lean,turn,lift,stick,sweep,legs in keys:
        for joint,v in {
          'torso':[lean,turn,0],'head':[-lean*.45,-turn*.2,0],'mantle':[-lean*.5,0,turn*.7],
          'left_arm':[-lift*.35,0,-9],'right_arm':[lift,-sweep*.55,14],
          'weapon':[stick,sweep,0],'left_leg':[legs,0,0],'right_leg':[-legs,0,0],
          'left_shin':[-abs(legs)*.35,0,0],'right_shin':[-abs(legs)*.35,0,0]
        }.items(): tracks.setdefault(joint,{})[t]=v
    clip(name,ticks,tracks,loop)
pose('guard',34,[(0,0,-12,-24,4,-16,2),(17,2,-9,-20,4,-18,-3),(34,0,-12,-24,4,-16,2)],True)
pose('feint',27,[(0,0,-10,-24,4,-13,2),(9,-9,31,-77,-36,30,10),(16,-8,27,-74,-40,25,10),(27,11,-28,-45,-36,-25,-12)])
pose('thrust',14,[(0,11,-28,-45,-36,-25,-12),(7,24,7,-88,-10,0,20),(14,4,7,-18,-54,15,0)])
pose('recover',48,[(0,4,7,-18,-54,15,0),(24,14,12,10,-45,18,4),(48,4,7,-18,-54,15,0)],True)
pose('shatter',34,[(0,2,0,-10,-22,7,0),(8,-23,-15,-64,29,8,-10),(21,21,4,8,-20,11,19),(34,17,2,7,-25,15,9)])
pose('finale',59,[(0,-4,24,-18,-26,44,5),(7,-12,32,-60,33,70,9),(19,18,-34,-71,-32,-79,20),
     (29,-12,-32,-48,29,-70,-7),(41,20,35,-71,-31,77,22),(59,9,5,-5,-32,9,4)])
pose('withdraw',22,[(0,0,-10,-20,-20,0,0),(11,12,0,0,-20,-5,0),(22,25,0,4,-19,0,0)],True)
pose('death',52,[(0,0,0,-12,-18,0,0),(21,23,18,8,-40,6,8),(52,62,-26,19,-54,8,22)])
save('animations/court_lord.animation.json',{'format_version':'1.8.0','animations':clips})
if '--audio' in __import__('sys').argv:
    target=ASSETS/'sounds/entity/court_lord_chime.ogg'
    target.parent.mkdir(parents=True,exist_ok=True)
    with TemporaryDirectory() as tmp:
        src=Path(tmp)/'chime.wav'
        rate=22050
        with wave.open(str(src),'wb') as wav:
            wav.setparams((1,2,rate,0,'NONE','not compressed'))
            frames=[]
            for i in range(int(rate*1.55)):
                t=i/rate
                tone=sum(g*math.sin(math.tau*f*t)*math.exp(-d*t) for f,g,d in
                    ((147,.38,3),(234,.31,3.9),(348,.17,5.5),(555,.09,8),(881,.07,13)))
                frames.append(struct.pack('<h',round(27000*min(t*115,1)*tone)))
            wav.writeframes(b''.join(frames))
        subprocess.run(['ffmpeg','-loglevel','error','-y','-i',str(src),'-c:a','libvorbis','-q:a','4',str(target)],check=True)
print(len(bones),'original bones;',len(clips),'synchronized clips')
