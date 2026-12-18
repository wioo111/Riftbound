"""Winter Deerclops. Hand-built volumes in Bedrock units, facing -Z."""
from math import sin, cos, pi, atan2, degrees, hypot
import rig
from rig import ASSETS, Image, save, bone, box, bones, clip, clips, zero, rng

rig.N=1024
rig.atlas=Image.new('RGB',(rig.N,rig.N),'#283249')
rig.colors.update(fur='acc1cb',shadow='74889f',tip='e2eded',silver='cadce0',
    mane='91acbb',black='211f2c',horn='403747',edgehorn='594658',skin='60546a',
    mouth='311f35',tongue='a44c5e',ivory='fae7c9',iris='f4cb79',glint='fffaf2',
    claw='372f43',nose='232233',lid='554c60',red='b74d4a')

def segment(j,a,b,r,m):
    dx,dy,dz=[y-x for x,y in zip(a,b)]
    steps=round(hypot(dx,dy,dz))
    for i in range(steps+1):
        mid=[round(x+(y-x)*i/steps,2) for x,y in zip(a,b)]
        box(j,mid,[r,r,r],m)

bone('root',[0,0,0])
bone('hips',[0,16,0],'root')
box('hips',[0,19,1],[22,11,19],'shadow')
bone('spine',[0,25,1],'hips')
bone('coat',[0,36,0],'spine')
# Tapered chest with interlocking rows of guard hair.
for y,w,d,z in [(17,14,13,0),(22,24,21,0),(27,31,27,1),(32,37,32,1),
                (37,41,36,2),(42,45,39,2),(47,47,40,2),(52,46,39,2),
                (57,41,34,3),(62,32,27,3),(66,21,18,3)]:
    box('coat',[0,y,z],[w,7,d-6],'mane')
    box('coat',[0,y,z],[w-8,7,d],'fur')
    count=int(w*.72)
    for i in range(count):
        a=2*pi*(i+y*.23)/count
        h=rng.randint(7,12)
        x=round(sin(a)*w*.46,2)
        depth=round(z+cos(a)*d*.46,2)
        mat=rng.choice(['silver','tip','fur'] if y>49 else ['mane','fur','silver'] if y>27 else ['shadow','mane'])
        slope=23 if y>49 else 4 if y>39 else -17
        box('coat',[x,y,depth],[6,h,5],mat,[-round(cos(a)*slope),round(degrees(a)),round(sin(a)*slope)])
        box('coat',[round(x+sin(a)*slope*.08,2),y-h/2,round(depth+cos(a)*slope*.08,2)],
            [3,4,3],mat,[0,round(degrees(a)),rng.randint(-16,16)])
bone('neck',[0,58,-11],'spine')
bone('head',[0,63,-18],'neck')
box('neck',[0,61,-15],[19,17,15],'mane')
for y,w,d,z in [(56,16,14,-26),(60,23,20,-24),(66,26,22,-23),(72,22,18,-21),(76,15,12,-20)]:
    box('head',[0,y,z],[w,7,d-4],'silver')
    box('head',[0,y,z],[w-5,7,d],'tip')
bone('eye',[0,67,-33],'head')
for w,h,z,m in [(19,10,-34,'lid'),(14,15,-34,'lid'),(16,9,-35,'ivory'),(12,12,-35,'ivory'),(8,14,-35,'ivory')]:
    box('eye',[0,67,z],[w,h,3],m)
bone('pupil',[0,67,-37],'eye')
box('pupil',[0,67,-37],[8,9,2],'iris')
box('pupil',[0,67,-38],[5,8,2],'black')
box('pupil',[-1,69,-39],[2,2,1],'glint')
bone('lid',[0,74,-37],'head')
box('lid',[0,74,-38],[17,2,3],'lid')
box('head',[0,58,-35],[13,6,9],'silver')
box('head',[0,59,-40],[10,5,4],'nose')
box('head',[0,54,-29],[15,7,11],'mouth')
bone('jaw',[0,55,-24],'head')
box('jaw',[0,49,-31],[16,5,13],'fur')
box('jaw',[0,52,-32],[13,2,10],'tongue')
for i in range(-3,4):
    box('head',[2*i,55,-38],[1,3+(i%2),2],'ivory',[0,0,3*i])
    box('jaw',[2*i,52,-37],[1,3,2],'ivory')
for s,suffix in [(-1,'L'),(1,'R')]:
    def part(n):return n+suffix
    def B(n,p,parent):bone(part(n),[s*p[0],*p[1:]],parent)
    def C(n,x,y,z,w,h,d,m,rx=0,rz=0):
        box(part(n),[s*x,y,z],[w,h,d],m,[rx,0,s*rz])
    box('head',[s*14,70,-20],[12,4,6],'mane',[0,15*s,14*s])
    box('head',[s*16,70,-23],[7,2,1],'skin',[0,0,14*s])
    box('head',[s*6,73,-36],[10,3,4],'silver',[0,0,20*s])
    for k in range(5):
        box('head',[s*(10+k%3),63-k,-29+k],[4,9,5],'silver' if k%2 else 'fur',[12,0,28*s])
    box('jaw',[s*7,53,-37],[2,6,2],'ivory',[-8,0,s*13])
    B('antler',[7,74,-19],'head')
    paths=[[(7,74,-19),(11,82,-16),(16,86,-12),(25,85,-9),(31,87,-7),(36,93,-5),(36,100,-4),(32,105,-4),(29,106,-4)],
           [(23,85,-9),(28,89,-9),(30,95,-9),(28,101,-9),(25,103,-9)],
           [(14,85,-13),(10,90,-14),(9,94,-15),(12,98,-15),(15,96,-15)]]
    for j,path in enumerate(paths):
        for k,(a,b) in enumerate(zip(path,path[1:])):
            segment(part('antler'),[s*a[0],*a[1:]],[s*b[0],*b[1:]],
                max(2,min(5-j,len(path)-k)), 'horn' if k<len(path)-3 else 'edgehorn')
    B('arm',[21,51,0],'spine')
    C('arm',24,45,-2,9,18,11,'mane',14,16)
    B('fore',[26,37,-4],part('arm'))
    C('fore',28,31,-7,8,16,9,'shadow',22,12)
    for j in range(10):
        C('arm' if j<5 else 'fore',25+j*.66,51-j*2.7,-j*.65,5,10,10,'fur' if j%2 else 'mane',12,32)
    B('paw',[30,24,-10],part('fore'))
    C('paw',30,21,-12,10,9,10,'skin',20)
    for i in range(3):
        x=26+4*i
        C('paw',x,18,-17,3,8,4,'claw',32,i*7-7)
        C('paw',x,13,-18,2,5,3,'black',-12)
        C('paw',x,11,-16,1,2,4,'black',-25)
    C('paw',24,20,-13,3,7,4,'claw',40,-25)
    B('leg',[8,19,0],'hips')
    C('leg',9,15,0,8,12,10,'shadow',-12,8)
    B('shin',[10,10,1],part('leg'))
    C('shin',10,8,1,6,9,7,'skin',10)
    for i in range(4):C('shin',8+i*2,10,0,3,7,8,'mane',0,14)
    B('foot',[10,4,0],part('shin'))
    C('foot',10,3,-2,9,6,11,'claw')
    for x in (7,12):C('foot',x,2,-9,4,4,6,'black',9)
for side,s in [('L',-1),('R',1)]:
    bone('shard'+side,[14*s,55,12],'spine')
    box('shard'+side,[21*s,55,8],[13,8,15],'deep',[-10,0,20*s])
    for k in range(3):
        for i,w in enumerate([7,6,4,2]):
            box('shard'+side,[(17+k*4+i*3)*s,57+i*7-k*4,12+i*2-k*5],[w+2,10,w+1],
                ['deep','ice','light','glint'][i],[-18,0,23*s])
save('geo/deerclops.geo.json',{'format_version':'1.12.0','minecraft:geometry':[dict(
    description=dict(identifier='geometry.deerclops',texture_width=rig.N,texture_height=rig.N,
        visible_bounds_width=9,visible_bounds_height=9,visible_bounds_offset=[0,3,0]),bones=list(bones.values()))]})
glow=Image.new('RGBA',rig.atlas.size)
for mat,rect in rig.regions:
    if mat in ('iris','glint','light'):glow.paste(rig.atlas.crop(rect),rect)
path=ASSETS/'textures/entity'
rig.atlas.save(path/'deerclops.png')
frozen=rig.atlas.copy()
for mat,rect in rig.regions:
    if mat in ('mane','silver','fur','tip','shadow','horn','edgehorn','iris'):
        region=frozen.crop(rect)
        red,green,blue=region.split()
        tile=Image.merge('RGB',(red.point(lambda v:v*.60),green.point(lambda v:v*.97+12),blue.point(lambda v:v*1.07+32)))
        frozen.paste(tile,rect)
frozen.save(path/'deerclops_crystal.png')
glow.save(path/'deerclops_glowmask.png')
iceglow=Image.new('RGBA',frozen.size)
for mat,rect in rig.regions:
    if mat in ('iris','glint','light','ice'):iceglow.paste(frozen.crop(rect),rect)
iceglow.save(path/'deerclops_crystal_glowmask.png')
print('Winter',len(bones),sum(len(b['cubes']) for b in bones.values()))

def pitch(a):return [a,0,0]
def yaw(a):return [0,a,0]
def rise(a):return [0,a,0]
def frames(f,*values):return {t:f(x) for t,x in values}
clip('idle',80,{'spine':{0:zero,32:[2,0,2],60:[-1,0,-2],80:zero},
    'neck':frames(pitch,(0,0),(40,5),(80,0))},True)
clip('breathe',64,{'coat.scale':{0:[1,1,1],26:[1.04,1.035,1.05],64:[1,1,1]}},True)
clip('blink',99,{'lid.position':frames(rise,(0,0),(91,0),(94,-7),(96,-7),(99,0)),
    'lid.scale':{0:[1,1,1],91:[1,1,1],94:[1,7,2],96:[1,7,2],99:[1,1,1]}},True)
clip('watch',128,{'pupil.position':{0:zero,28:zero,32:[3,1,0],60:[3,1,0],67:[-3,-1,0],106:[-3,-1,0],113:zero,128:zero}},True)
walk={'hips.position':frames(rise,(0,0),(10,1),(20,0),(30,1),(40,0)),
      'spine':{0:[2,8,4],10:[0,0,0],20:[2,-8,-4],30:zero,40:[2,8,4]},
      'neck':frames(pitch,(0,0),(7,5),(18,0),(27,5),(40,0))}
for s,n in [(1,'L'),(-1,'R')]:
    for j,a in [('leg',24),('arm',-19),('foot',-13),('antler',3)]:
        walk[j+n]=frames(pitch,(0,a*s),(20,-a*s),(40,a*s))
    walk['shin'+n]=frames(pitch,(0,0),(10,18 if s>0 else 0),(20,0),(30,18 if s<0 else 0),(40,0))
clip('walk',40,walk,True)
clip('turn',12,{'neck':frames(yaw,(0,0),(5,15),(12,0)),'spine':{0:zero,6:[1,8,-5],12:zero}},True)
clip('hurt',10,{'neck':frames(pitch,(0,0),(3,-18),(10,0)),'spine':{0:zero,3:[-6,6,0],10:zero}})
clip('roar',38,{'neck':frames(pitch,(0,0),(8,12),(14,-28),(31,-22),(38,0)),
    'jaw':frames(pitch,(0,0),(9,0),(14,47),(30,39),(38,0)),
    'spine':frames(pitch,(0,0),(9,7),(16,-9),(38,0))})
for name,lock,hit,end in [('swipe',10,20,44),('pound',16,32,60),('break',18,36,64)]:
    swipe=name=='swipe'
    tracks={'hips.position':frames(rise,(0,0),(lock,2),(hit,-6),(hit+6,-6),(end,0)),
        'spine':{0:zero,lock:[-12,-38 if swipe else 0,4],hit:[24,32 if swipe else 0,-5],hit+6:[24,18 if swipe else 0,0],end:zero},
        'neck':frames(pitch,(0,0),(lock,10),(hit,-14),(end,0)),
        'jaw':frames(pitch,(0,0),(lock,23),(hit,36),(hit+10,0),(end,0))}
    for s,n in [(1,'L'),(-1,'R')]:
        tracks['antler'+n]=frames(pitch,(0,0),(lock+3,9),(hit,-7),(hit+4,11),(hit+11,-4),(end,0))
        a=36 if swipe and s==1 else 116 if name=='break' else 94
        tracks['arm'+n]={0:zero,lock:[a*.8,0,-s*24],hit-5:[a,0,-s*16],
            hit:[23,0,s*13],hit+6:[18,0,s*10],end:zero}
        tracks['fore'+n]=frames(pitch,(0,0),(lock,27),(hit-5,35),(hit,16),(hit+6,6),(end,0))
        tracks['paw'+n]=frames(pitch,(0,0),(lock,-24),(hit,14),(hit+6,-16),(end,0))
    clip(name,end,tracks)
clip('death',20,{'hips.position':frames(rise,(0,0),(8,-12),(20,-14)),
    'spine':{0:zero,8:[20,0,7],17:[74,0,20],20:[68,0,18]},
    'neck':frames(pitch,(0,0),(7,-16),(20,9)),
    'jaw':frames(pitch,(0,0),(12,32),(20,18))})
clip('corpse',40,{'hips.position':{0:[0,-14,0],40:[0,-14,0]},
    'spine':{0:[68,0,18],40:[68,0,18]},'neck':{0:[9,0,0],40:[9,0,0]},
    'jaw':{0:[18,0,0],40:[18,0,0]}},True)
clip('rise',44,{'hips.position':frames(rise,(0,-14),(17,-13),(28,2),(44,0)),
    'spine':{0:[68,0,18],16:[54,0,12],30:[-12,0,0],44:zero},
    'jaw':frames(pitch,(0,18),(15,0),(30,45),(44,0)),
    'neck':frames(pitch,(0,9),(16,18),(28,-20),(44,0))})
clip('throw',58,{'spine':{0:zero,9:[-15,-32,0],16:[24,33,0],38:[12,8,0],58:zero},
    'armR':frames(pitch,(0,0),(9,175),(16,84),(38,43),(58,0)),
    'foreR':frames(pitch,(0,0),(9,72),(16,5),(38,0),(58,0)),
    'neck':frames(pitch,(0,0),(9,20),(16,-13),(38,-8),(58,0))})
for name,lock,hit,end in [('fissure',12,28,49),('rake',10,26,50)]:
    sweep=name=='rake'
    tracks={'hips.position':frames(rise,(0,0),(lock,-3 if sweep else 3),(hit,-8),(end,0)),
        'spine':{0:zero,lock:[12,-54,8] if sweep else [-18,8,0],
                 hit-5:[18,-60,8] if sweep else [-21,0,0],
                 hit:[25,52,-9] if sweep else [32,0,0],hit+6:[20,62,-6] if sweep else [28,0,0],end:zero},
        'neck':{0:zero,lock:[21,-22,0] if sweep else [-17,0,0],hit:[19,31,0] if sweep else [8,0,0],end:zero},
        'jaw':frames(pitch,(0,0),(lock,25),(hit,40),(hit+9,0),(end,0))}
    for sign,n in [(1,'L'),(-1,'R')]:
        tracks['antler'+n]=frames(pitch,(0,0),(lock+3,8),(hit,-9),(hit+4,12),(end,0))
        tracks['arm'+n]={0:zero,lock:[12,-20,-sign*40] if sweep else [125,0,-sign*14],
            hit-5:[10,-28,-sign*51] if sweep else [148,0,-sign*12],
            hit:[20,30,-sign*53] if sweep else [25,0,sign*8],end:zero}
        tracks['fore'+n]=frames(pitch,(0,0),(lock,26),(hit,9),(end,0))
    clip(name,end,tracks)
# Animation rotations use the opposite pitch from our anatomical sketch.
for action in clips.values():
    for tracks in action['bones'].values():
        for key,v in tracks.get('rotation',{}).items():
            tracks['rotation'][key]=[-v[0],v[1],v[2]]
save('animations/deerclops.animation.json',dict(format_version='1.8.0',animations=clips))
