"""Deterministic Bedrock geometry, box UV atlas and GeckoLib clips for Riftbound."""
from pathlib import Path
from PIL import Image
import json, random, re

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / 'src/main/resources/assets/riftbound'
NAME = 'froststone_guardian'
rng = random.Random(41)
N = 512
atlas = Image.new('RGB', (N, N), '#152432')
colors = dict(basalt='344760', edge='627d94', joint='172539', snow='c0ecf6',
              ice='51c2ee', light='a0fcff', bronze='ba8952', deep='23739f')
bones = {}
u = v = shelf = 0


def save(path, data):
    file = ASSETS / path
    file.parent.mkdir(exist_ok=True, parents=True)
    file.write_text(json.dumps(data, indent=2, ensure_ascii=False)+'\n', encoding='utf8')


def uv(size, mat):
    global u, v, shelf
    w, h, d = size
    width, height = 2*(w+d), h+d
    if u+width >= N:
        u, v, shelf = 0, v+shelf+2, 0
    assert v+height <= N
    base = bytes.fromhex(colors[mat])
    # Shade each face separately. Chipped edges, strata and crystal striations.
    for x, y, a, b, shade in [(d,0,w,d,20),(d+w,0,w,d,-18),(0,d,d,h,-6),
                              (d,d,w,h,0),(d+w,d,d,h,-9),(2*d+w,d,w,h,0)]:
        for j in range(b):
            for i in range(a):
                k = shade + rng.randrange(-9, 10)
                if mat in ('light','ice','deep'):
                    k += (1-j/b)*36 + (24 if (i+j//3)%5 == 0 else 0)
                else:
                    k += ((i//3*7+j//2*11)%17)-8
                    if rng.random() < .055:
                        k -= 19
                if j == 0: k += 24
                elif j == b-1: k -= 24
                elif i in (0,a-1): k += 9
                atlas.putpixel((u+x+i,v+y+j),tuple(max(0,min(255,int(c+k))) for c in base))
    start = [u,v]
    u += width+2
    shelf = max(shelf, height)
    return start


def bone(name, pivot, parent=None):
    bones[name] = dict(name=name, pivot=pivot, cubes=[])
    if parent: bones[name]['parent'] = parent


def box(name, center, size, mat, rot=None):
    cube = dict(origin=[x-s/2 for x,s in zip(center,size)], size=size, uv=uv(size,mat))
    if rot: cube.update(pivot=center,rotation=rot)
    bones[name]['cubes'].append(cube)


bone('root',[0,0,0])
bone('torso',[0,20,0],'root')
box('torso',[0,20,0],[16,7,11],'joint')
box('torso',[0,23,0],[19,3,13],'bronze')
box('torso',[0,29,0],[18,10,12],'basalt')
box('torso',[0,36,0],[24,11,15],'basalt')
box('torso',[0,41,0],[21,3,13],'snow')
box('torso',[0,35,-8],[10,10,3],'joint',[0,0,45])
box('torso',[0,35,-10],[7,7,2],'bronze',[0,0,45])
box('torso',[0,35,-11],[5,5,2],'deep',[0,0,45])
bone('core',[0,35,-12],'torso')
box('core',[0,35,-12],[3,3,2],'light',[0,0,45])
bone('head',[0,42,0],'torso')
box('head',[0,46,-2],[12,10,11],'joint')
box('head',[0,50,-2],[14,4,13],'edge')
box('head',[0,52,-2],[12,2,11],'snow')
box('head',[0,44,-8],[7,4,2],'basalt')
box('head',[0,47,-9],[2,8,2],'bronze')
box('head',[0,51,-10],[2,2,1],'light',[0,0,45])
for s, side in [(-1,'right'),(1,'left')]:
    def part(b,x,y,z,w,h,d,mat,r=0):
        box(b,[s*x,y,z],[w,h,d],mat,[0,0,s*r] if r else None)
    part('head',3,46.5,-9,4,2,1,'light',12)
    part('head',5,49,-8,8,2,2,'edge',15)
    part('head',6,44,-6,3,7,5,'edge',-8)
    part('head',7,51,1,3,8,4,'deep',-23)
    part('head',9,55,1,2,5,3,'ice',-12)
    part('head',9.5,58,1,1,2,2,'light')
    part('torso',9,37,-7,8,5,4,'edge',22)
    for i in range(3):
        part('torso',6,26+i*3,-6,7+i,2,3,'edge',15)
        part('torso',5+i*3,40-i*2,7,4,12,4,'deep',-24)
        part('torso',7+i*3,46-i*2,7,3,6,3,'ice',-24)
    part('torso',8,20,-5,5,8,4,'basalt',14)
    leg, foot = side+'_leg', side+'_foot'
    bone(leg,[s*6,19,0],'root')
    part(leg,6,14,0,7,11,8,'joint')
    part(leg,6,9,0,9,9,10,'basalt')
    part(leg,6,12,-5,6,6,3,'edge',45)
    part(leg,6,12,-7,3,3,1,'ice',45)
    part(leg,6,6,0,10,2,11,'bronze')
    bone(foot,[s*6,5,0],leg)
    part(foot,6,2.5,-2,10,5,14,'basalt')
    part(foot,6,1,-2,11,2,15,'joint')
    for i in (-3,0,3): part(foot,6+i,3,-9,2,3,3,'edge')
    arm, fist = side+'_arm',side+'_fist'
    bone(arm,[s*15,39,0],'torso')
    part(arm,16,33,0,8,14,9,'joint')
    part(arm,17,39,0,11,10,15,'basalt',-10)
    part(arm,17,43,0,12,4,16,'edge',-10)
    part(arm,17,45,0,11,2,15,'snow',-10)
    part(arm,17,38,-8,5,5,2,'deep',45)
    part(arm,17,38,-9,3,3,1,'light',45)
    for i in range(3):
        x = 15+i*4
        part(arm,x,46-i,1,4,9-i,5,'ice',-15-i*15)
        part(arm,x+1+i,51-i*1.5,1,2,4,3,'snow',-15-i*15)
    bone(fist,[s*17,29,0],arm)
    part(fist,17,23,0,11,13,12,'basalt')
    part(fist,17,28,0,12,3,13,'bronze')
    part(fist,17,25,0,12,2,13,'deep')
    part(fist,17,21,-6,8,5,2,'edge')
    for i in (-3,0,3):
        part(fist,17+i,16,-2,3,6,10,'edge')
        part(fist,17+i,16,-7,2,2,1,'ice')
    part(fist,12,19,-4,4,6,6,'basalt',-20)

desc = dict(identifier='geometry.riftbound.'+NAME, texture_width=N,texture_height=N,
            visible_bounds_width=6,visible_bounds_height=7,visible_bounds_offset=[0,2,0])
save(f'geo/{NAME}.geo.json',{'format_version':'1.12.0','minecraft:geometry':[dict(description=desc,bones=list(bones.values()))]})
skin = ASSETS/f'textures/entity/{NAME}.png'
skin.parent.mkdir(parents=True,exist_ok=True)
atlas.save(skin)
print(len(bones),'bones',sum(len(b['cubes']) for b in bones.values()),'cubes',v+shelf,'rows')


clips = {}
zero = [0,0,0]


def clip(name, duration, tracks, loop=False):
    result = {}
    for key, frames in tracks.items():
        joint, _, channel = key.partition('.')
        assert joint in bones and max(frames) <= duration
        result.setdefault(joint,{})[channel or 'rotation'] = {str(t/20):xyz for t,xyz in sorted(frames.items())}
    clips[name] = dict(loop=loop, animation_length=duration/20,bones=result)


clip('idle',60,{
    'torso.position':{0:zero,30:[0,1,0],60:zero},
    'head':{0:[2,-4,0],30:[-3,4,0],60:[2,-4,0]},
    'core.scale':{0:[1]*3,30:[1.22]*3,60:[1]*3},
    'left_arm':{0:zero,30:[-3,0,-5],60:zero},
    'right_arm':{0:zero,30:[3,0,5],60:zero}},True)
walk = {'torso.position':{i:[0,(i//6)%2,0] for i in range(0,25,6)},
        'torso':{0:[6,-8,0],12:[6,8,0],24:[6,-8,0]}}
for side,sign in [('right',1),('left',-1)]:
    for suffix,angle in [('leg',26),('arm',-22),('foot',-12)]:
        walk[side+'_'+suffix] = {t:[sign*angle*k,0,0] for t,k in [(0,1),(12,-1),(24,1)]}
clip('walk',24,walk,True)
java = (ROOT/'src/main/java/dev/riftbound/FroststoneGuardian.java').read_text()
for skill in ('swing','slam'):
    hit,end = map(int,re.search(skill.upper()+r' = new Strike\((\d+), (\d+)',java).groups())
    if skill == 'swing':
        clip(skill,end,{
            'torso':{0:zero,7:[-6,-42,0],hit:[16,34,5],14:[18,48,4],end:zero},
            'right_arm':{0:zero,7:[-110,-25,44],hit:[-67,22,7],14:[-45,40,-12],end:zero},
            'right_fist':{0:zero,7:[-35,0,0],hit:zero,end:zero},
            'left_arm':{0:zero,7:[-40,0,-10],hit:[36,0,-14],end:zero}})
    else:
        tracks = {'torso':{0:zero,13:[-16,0,0],16:[-18,0,0],hit:[51,0,0],26:[50,0,0],end:zero},
                  'torso.position':{0:zero,15:[0,2,0],hit:[0,-7,0],26:[0,-7,0],end:zero}}
        for side,sign in [('right',1),('left',-1)]:
            tracks[side+'_arm'] = {0:zero,13:[-151,0,18*sign],16:[-155,0,16*sign],
                                    hit:[-57,0,-12*sign],26:[-57,0,-12*sign],end:zero}
            tracks[side+'_fist'] = {0:zero,15:[-22,0,0],hit:zero,end:zero}
        clip(skill,end,tracks)
clip('hurt',10,{'torso':{0:zero,2:[-15,8,3],10:zero},'head':{0:zero,3:[-18,0,0],10:zero}})
clip('death',19,{'root':{0:zero,5:[-9,0,0],15:[89,0,0],17:[83,0,0],19:[89,0,0]},
                 'root.position':{0:zero,5:[0,-2,0],15:[0,11,0],19:[0,10,0]},
                 'left_arm':{0:zero,12:[-15,0,-42],19:[0,0,-42]},
                 'right_arm':{0:zero,12:[-15,0,42],19:[0,0,42]}})
save(f'animations/{NAME}.animation.json',dict(format_version='1.8.0',animations=clips))
save(f'models/item/{NAME}_spawn_egg.json',dict(parent='minecraft:item/template_spawn_egg'))
for lang,title,egg in [('zh_cn','霜岩守卫','霜岩守卫刷怪蛋'),('en_us','Froststone Guardian','Froststone Guardian Spawn Egg')]:
    save(f'lang/{lang}.json',{f'entity.riftbound.{NAME}':title,f'item.riftbound.{NAME}_spawn_egg':egg})

