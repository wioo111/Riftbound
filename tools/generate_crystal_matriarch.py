"""Original editable geometry, pixel UV, attack timelines, and synth cues for Crystal Matriarch."""
import argparse
import copy
import json
import math
import random
import subprocess
from array import array
from pathlib import Path

from PIL import Image
import rig

ID='crystal_matriarch'
ZERO=[0,0,0]


def clip(name,ticks,tracks,loop=False):
    rig.clip(name,ticks,tracks,loop=loop)


def repose(ticks,a,b):
    return {0:a,ticks//2:b,ticks:a}


def build():
    rig.colors.update(basalt='283544',edge='6d638f',joint='443553',snow='b0a9bd',
                      ice='a06bd0',light='ecc2fb',bronze='7c4d81',deep='594186',
                      shell='65537a',vein='df90fe',violet='9a62cf',white='ffe2fd')
    rig.bone('root',[0,0,0])
    rig.bone('plinth',[0,11,1],'root')
    rig.box('plinth',[0,10,1],[23,12,20],'basalt')
    rig.box('plinth',[0,15,1],[29,8,25],'shell')
    rig.box('plinth',[0,17,-1],[26,5,25],'edge')
    rig.bone('heart',[0,23,-5],'plinth')
    rig.box('heart',[0,23,-5],[16,18,16],'deep',[0,45,0])
    rig.box('heart',[0,25,-6],[10,19,10],'vein',[17,45,22])
    rig.box('heart',[0,25,-9],[7,12,7],'white',[17,45,22])
    rig.bone('diadem',[0,30,-7],'plinth')
    rig.box('diadem',[0,33,-6],[13,9,8],'shell',[0,17,0])
    for s in (-1,1):
        rig.box('diadem',[s*6,37,-6],[4,14,4],'violet',[-6,s*12,-s*31])
        rig.box('diadem',[s*4,34,-9],[3,3,2],'light')
    rig.bone('crest',[0,20,7],'plinth')
    for (x,y,z,size,rot) in ((0,29,13,[7,27,6],[-22,45,7]),(-7,25,10,[7,20,6],[-30,36,21]),
              (7,27,10,[6,25,6],[-19,-35,-24]),(-10,21,10,[5,15,5],[-39,35,36]),(11,21,12,[5,17,5],[-34,-31,-39])):
        rig.box('crest',[x,y,z],size,'violet',rot)
        rig.box('crest',[x,y+size[1]/3,z], [2,5,2],'light',rot)

    for s,n in ((-1,'left'),(1,'right')):
        rig.bone(f'{n}_carapace',[s*9,22,-5],'plinth')
        rig.box(f'{n}_carapace',[s*10,24,-8],[13,17,14],'shell',[-5,s*13,s*11])
        rig.box(f'{n}_carapace',[s*13,29,-5],[8,11,13],'violet',[14,s*27,s*14])
        rig.box(f'{n}_carapace',[s*9,25,-16],[5,13,2],'vein',[11,s*18,s*6])
        rig.bone(f'{n}_arm',[s*12,17,-1],'plinth')
        rig.box(f'{n}_arm',[s*17,14,-4],[10,9,9],'basalt',[-10,s*20,s*28])
        rig.box(f'{n}_arm',[s*18,19,-3],[7,10,8],'shell',[12,s*36,s*19])
        rig.bone(f'{n}_claw',[s*19,13,-8],f'{n}_arm')
        rig.box(f'{n}_claw',[s*19,11,-11],[7,6,8],'violet',[12,s*24,s*16])
        for i in (-2,2):
            rig.box(f'{n}_claw',[s*19+i,9,-15],[2,3,7],'white',[-27,s*12,0])
        for j,z in enumerate((-5,4,11)):
            thigh=f'{n}_leg_{j}'
            rig.bone(thigh,[s*10,11,z],'root')
            rig.box(thigh,[s*15,8,z],[13,6,6],'shell',[j*6,0,-s*22])
            rig.bone(thigh+'_ankle',[s*20,6,z],thigh)
            rig.box(thigh+'_ankle',[s*21,3,z-1],[6,6,6],'basalt',[10,j*6,s*6])
            rig.box(thigh+'_ankle',[s*22,2,z-4],[4,3,5],'edge')
    w={f'{n}_carapace': {0:[0,0,sign*3],15:[-9,sign*26,sign*26],24:[-18,sign*36,sign*34]}
       for sign,n in ((-1,'left'),(1,'right'))}
    clip('idle',56,{'diadem':repose(56,[0,0,0],[5,6,-3]),'heart.scale':repose(56,[1,1,1],[1.04,1.04,1.04]),
                    'left_arm':repose(56,[0,0,0],[0,-8,8]),'right_arm':repose(56,[0,0,0],[0,8,-8])},True)
    clip('pulse',24,dict(w,**{'plinth.position':{0:ZERO,15:[0,-1,0],24:[0,-3,0]},
              'heart.scale':{0:[1,1,1],16:[1.18,1.18,1.18],24:[1.26,1.26,1.26]},
              'crest':{0:ZERO,12:[-7,0,0],24:[-15,0,0]}}))
    clip('reflect',34,{'diadem':{0:ZERO,12:[15,0,0],34:[21,0,0]},
              'left_carapace':{0:ZERO,16:[0,-11,-20],34:[0,-28,-40]},
              'right_carapace':{0:ZERO,16:[0,11,20],34:[0,28,40]},
              'heart.scale':{0:[1,1,1],18:[1.10,1.10,1.10],34:[1.28,1.28,1.28]}})
    clip('sweep',18,{'right_arm':{0:ZERO,10:[-19,-42,-8],17:[-19,-42,-8],18:[13,49,4]},
              'right_claw':{0:ZERO,10:[0,-25,-6],18:[12,23,3]},'plinth':{0:ZERO,10:[0,-7,0],18:[0,11,0]}})
    clip('open',28,{'left_carapace':repose(28,[0,-28,-29],[0,-32,-32]),'right_carapace':repose(28,[0,28,29],[0,32,32]),
                    'diadem':repose(28,[20,0,0],[23,0,0]),'heart.scale':repose(28,[1.07,1.07,1.07],[1.18,1.18,1.18])},True)
    clip('broken',28,{'left_carapace':{0:ZERO,12:[0,-42,-23],28:[0,-35,-35]},
                       'right_carapace':{0:ZERO,12:[0,42,23],28:[0,35,35]},
                       'heart.position':{0:ZERO,12:[0,1,-1],28:[0,0,-1]},
                       'crest':{0:ZERO,12:[-19,0,0],28:ZERO}})
    clip('death',20,{'plinth.position':{0:ZERO,11:[0,-5,0],20:[0,-7,0]},
                     'plinth.rotation':{0:ZERO,11:[0,0,13],20:[0,0,20]},
                     'heart.scale':{0:[1,1,1],11:[.7,.7,.7],20:[.35,.35,.35]}})
    geo= {'format_version':'1.12.0','minecraft:geometry':[{'description':
        {'identifier':'geometry.'+ID,'texture_width':rig.N,'texture_height':rig.N,
         'visible_bounds_width':5.3,'visible_bounds_height':4.4,'visible_bounds_offset':[0,1.7,0]},
        'bones':list(rig.bones.values())}]}
    rig.save(f'geo/{ID}.geo.json',geo)
    damaged=copy.deepcopy(geo)
    damaged['minecraft:geometry'][0]['description']['identifier']+='.broken'
    for b in damaged['minecraft:geometry'][0]['bones']:
        if b['name'].endswith('_carapace'):
            b['cubes']=b['cubes'][2:]
        if b['name']=='crest':
            b['cubes']=b['cubes'][4:]
    rig.save(f'geo/{ID}_broken.geo.json',damaged)
    rig.save(f'animations/{ID}.animation.json',{'format_version':'1.8.0','animations':rig.clips})
    path=rig.ASSETS/f'textures/entity/{ID}.png'
    path.parent.mkdir(exist_ok=True,parents=True)
    rig.atlas.save(path)
    glow=Image.new('RGBA',rig.atlas.size)
    for mat,(x0,y0,x1,y1) in rig.regions:
        if mat in ('light','vein','white'):
            rect=rig.atlas.crop((x0,y0,x1,y1)).convert('RGBA')
            for y in range(rect.height):
                for x in range(rect.width):
                    rgb=rect.getpixel((x,y))
                    if rgb[:3]==(21,36,50): rect.putpixel((x,y),(0,0,0,0))
            glow.paste(rect,(x0,y0))
    glow.save(path.with_name(path.stem+'_glowmask.png'))


def audio():
    base=rig.ASSETS/'sounds/matriarch'
    base.mkdir(exist_ok=True,parents=True)
    rn=random.Random(8679)
    for name,seconds,freq,decay,grit in [('warning',1.35,409,3.0,.045),('release',.83,196,6,.19),('shatter',.89,260,6.7,.25)]:
        samples=array('h')
        for n in range(int(22050*seconds)):
            t=n/22050
            env=min(1,t/.012)*math.exp(-decay*t)
            tone=sum(math.sin(2*math.pi*freq*k*t+k*.4)*gain for k,gain in [(1,.38),(1.51,.22),(2.93,.17),(4.12,.1)])
            sample=env*(tone+grit*(rn.random()*2-1))*25000*min(1,(seconds-t)/.035)
            samples.append(int(sample))
        subprocess.run(['ffmpeg','-nostdin','-hide_banner','-loglevel','error','-y','-f','s16le','-ar','22050','-ac','1',
                        '-i','pipe:0','-c:a','libvorbis','-q:a','5',str(base/f'{name}.ogg')],input=samples.tobytes(),check=True)


if __name__=='__main__':
    p=argparse.ArgumentParser()
    p.add_argument('--audio',action='store_true')
    args=p.parse_args()
    build()
    if args.audio: audio()
