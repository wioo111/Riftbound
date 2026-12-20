from rig import ASSETS, save, bone, box, bones, atlas, clip, clips, zero, N, regions
from PIL import Image
NAME = 'froststone_guardian'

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

# Glacial seams and two articulated mantle plates.
for sign, side in [(1,'left'),(-1,'right')]:
    joint = side+'_mantle'
    bone(joint,[sign*9,39,6],'torso')
    for j in range(3):
        box(joint,[sign*(10+j),36-j*3,9],[4,7,2],'edge',[0,0,sign*14])
        box(joint,[sign*(10+j),34-j*3,10],[2,4,1],'ice')
    for j in range(3):
        box('torso',[sign*(6+j),29+j*2,-8],[1,3,1],'ice',[0,0,sign*-24])
    box(side+'_fist',[sign*17,21,-7.5],[2,2,1],'light',[0,0,45])
desc = dict(identifier='geometry.riftstrata.'+NAME, texture_width=N,texture_height=N,
            visible_bounds_width=6,visible_bounds_height=7,visible_bounds_offset=[0,2,0])
save(f'geo/{NAME}.geo.json',{'format_version':'1.12.0','minecraft:geometry':[dict(description=desc,bones=list(bones.values()))]})
skin = ASSETS/f'textures/entity/{NAME}.png'
skin.parent.mkdir(parents=True,exist_ok=True)
atlas.save(skin)
for suffix in ('awakened','armored','armored_awakened'):
    variant=atlas.copy()
    for mat,rect in regions:
        if 'awakened' in suffix and mat in ('ice','deep','light','bronze'):
            tile=atlas.crop(rect)
            r,g,b=tile.split()
            tile=Image.merge('RGB',(b,r,g)) if mat!='bronze' else Image.merge('RGB',(r,b,g))
            variant.paste(tile,rect)
        if 'armored' in suffix and mat in ('edge','basalt'):
            tile=atlas.crop(rect)
            variant.paste(Image.blend(tile,Image.new('RGB',tile.size,'#85dbff'),.58),rect)
    variant.save(skin.with_name(NAME+'_'+suffix+'.png'))
print(len(bones),'bones',sum(len(b['cubes']) for b in bones.values()),'cubes')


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
for side,k in [('right',1),('left',-1)]:
    walk[side+'_foot.position']={t:[0,max(0,k*y),0] for t,y in [(0,0),(6,2),(12,0),(18,-2),(24,0)]}
    walk[side+'_mantle']={0:[-6,0,4*k],12:[8,0,-5*k],24:[-6,0,4*k]}
walk['root.position']={0:[0,0,0],6:[1,0,0],12:[0,0,0],18:[-1,0,0],24:[0,0,0]}
clip('walk',24,walk,True)

def motion(name, end, keys):
    """Pose = lean, turn, lift, right/left pitch, spread, forearm curl."""
    tracks={}
    def add(channel,t,xyz):
        tracks.setdefault(channel,{})[t]=xyz
    for t,(lean,turn,lift,right,left,spread,curl) in sorted({0:(0,)*7,**keys,end:(0,)*7}.items()):
        add('torso',t,[lean,turn,turn*.08])
        add('torso.position',t,[0,lift,0])
        add('head',t,[-lean*.62,-turn*.68,0])
        for side,k,pitch in [('right',1,right),('left',-1,left)]:
            add(side+'_arm',t,[pitch,0,k*spread])
            add(side+'_fist',t,[curl,0,0])
            add(side+'_mantle',t,[-lean*.42,0,k*spread*.5])
            add(side+'_leg',t,[lift*k*1.5,0,0])
            add(side+'_foot',t,[-lift*k*1.5,0,0])
    clip(name,end,tracks)

motion('swing',22,{4:(-4,-18,-1,-68,-12,15,-12),7:(-7,-38,1,-112,-26,29,-28),
    10:(15,30,-2,-70,20,3,-4),13:(19,42,-3,-48,26,1,0),18:(5,15,-1,-16,10,4,-6)})
motion('slam',36,{5:(8,0,-3,-25,-25,14,-20),13:(-14,0,1,-146,-146,16,-19),
    16:(-16,0,2,-154,-154,16,-14),20:(44,0,-6,-56,-56,4,0),24:(43,0,-6,-56,-56,4,0),
    29:(21,0,-4,-30,-30,10,-8)})
motion('spike',38,{8:(-5,18,0,-16,-94,18,-30),18:(-11,29,1,22,-147,21,-18),
    23:(33,-14,-6,30,-47,5,-5),26:(30,-17,-5,20,-49,5,-4),32:(9,-6,-2,4,-24,6,-9)})
dash={8:(14,10,-3,18,-60,9,-25),16:(22,13,-5,32,-72,8,-39),
      31:(32,-12,-5,-35,10,19,-13),36:(12,-4,-2,-23,7,6,-5)}
for t in range(18,29):
    dash[t]=(25,8,(-3 if t%2 else -2),20,-88,8,-25)
motion('charge',42,dash)
for side,k in [('right',1),('left',-1)]:
    for t in range(18,29):
        clips['charge']['bones'][side+'_leg']['rotation'][str(t/20)]=[k*[22,0,-22,0][t%4],0,0]
motion('wave',44,{8:(-9,0,1,-102,-102,36,-22),15:(-13,0,2,-132,-132,42,-18),
    18:(23,0,-4,-49,-49,32,-4),24:(16,0,-2,-47,-47,46,-6),
    30:(-5,0,1,-38,-38,68,-8),36:(-3,0,0,-22,-22,25,-4)})
motion('armor',34,{8:(-7,0,1,-33,-33,35,-25),16:(9,0,-2,-57,-57,-15,-38),
    19:(13,0,-3,-62,-62,-18,-34),24:(9,0,-2,-55,-55,-14,-31)})
motion('combo',60,{8:(-6,-35,0,-108,-13,22,-24),12:(17,32,-2,-68,17,4,-3),
    17:(7,40,-1,-18,-38,15,-11),22:(-5,35,1,-17,-112,19,-23),
    26:(16,-37,-2,21,-68,5,-3),31:(6,-18,-1,-35,-30,13,-11),
    40:(-14,0,2,-148,-148,17,-20),45:(44,0,-6,-56,-56,5,0),
    50:(41,0,-6,-51,-51,5,0),55:(17,0,-3,-20,-20,7,-12)})
motion('awaken',48,{8:(12,0,-3,-24,-24,4,-10),19:(25,0,-6,-45,-45,-8,-33),
    24:(-14,0,2,-103,-103,61,-12),31:(-11,0,1,-95,-95,56,-14),41:(-3,0,0,-19,-19,31,-7)})
clips['awaken']['bones']['core']={'scale':{'0.0':[1]*3,'1.2':[1.65]*3,'2.4':[1]*3}}
motion('hurt',10,{2:(-12,9,1,10,8,8,-5),6:(4,-4,-1,-5,-5,2,0)})
clip('death',19,{'root':{0:zero,6:[-5,0,0],11:[25,0,0],16:[86,0,0],18:[81,0,0],19:[85,0,0]},
    'root.position':{0:zero,6:[0,-1,0],11:[0,2,0],16:[0,10,0],19:[0,10,0]},
    'torso':{0:zero,5:[16,0,0],11:[13,0,0],16:zero,19:zero},
    'head':{0:zero,5:[20,0,0],16:zero,19:zero},
    'left_arm':{0:zero,10:[-16,0,-26],19:[0,0,-38]},
    'right_arm':{0:zero,10:[-16,0,26],19:[0,0,38]}})
for data in clips.values():
    for channels in data['bones'].values():
        for name,frames in channels.items():
            channels[name]=dict(sorted(frames.items(),key=lambda pair:float(pair[0])))
save(f'animations/{NAME}.animation.json',dict(format_version='1.8.0',animations=clips))
save(f'models/item/{NAME}_spawn_egg.json',dict(parent='minecraft:item/template_spawn_egg'))
