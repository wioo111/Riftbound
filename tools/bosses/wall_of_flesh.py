"""Editable original bone layout; private point silhouette is reference only."""
import sys
from pathlib import Path
from PIL import Image
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
import rig

rig.rng.seed(790041)
rig.colors.update(wall_bark='582a37',wall_rib='8d495a',wall_edge='a25a63',wall_membrane='782945',
                  wall_ash='332730',wall_bone='d8b999',wall_eye='ffe0a1',wall_iris='ff9a38',wall_pupil='27142d')
b=rig.bone;box=rig.box;clip=rig.clip
b('root',[0,0,0]);b('spine',[0,51,1],'root')
# A thin articulated silhouette with genuinely separate upper and lower masses.
for row,y in enumerate(range(10,100,10)):
    n=f'back_band_{row}';b(n,[0,y,2],'spine')
    width=(44,42,36,29,26,27,30,36,43)[row]
    box(n,[0,y,4],[width,11,13],'wall_bark')
    box(n,[0,y-2,9],[width-6,4,6],'wall_ash')
    for sign in (-1,1):
        box(n,[sign*(width/2-2),y,-1],[7,7,15],'wall_rib',[0,sign*9,sign*(4+row%3*3)])
        box(n,[sign*9,y+1,-4],[8,6,6],'wall_edge',[0,0,sign*6])
for label,y in [('lower',24),('upper',82)]:
    e=f'eye_{label}'
    b(e,[0,y,-9],'spine')
    box(e,[0,y,-9],[24,20,15],'wall_rib')
    box(e,[0,y,-16],[16,14,6],'wall_eye')
    box(e,[0,y,-19],[9,10,3],'wall_iris')
    box(e,[0,y,-21],[3,8,2],'wall_pupil')
    for k in (-1,1):
        box(e,[k*8,y-6,-17],[7,4,5],'wall_membrane',[0,0,k*9])
b('jaw_upper',[0,62,-8],'spine');b('jaw_lower',[0,40,-8],'spine')
box('jaw_upper',[0,60,-10],[33,9,13],'wall_membrane')
box('jaw_lower',[0,43,-11],[35,8,15],'wall_rib')
box('spine',[0,51,-14],[27,12,10],'wall_ash')
for x in (-12,-7,-2,3,8,13):
    box('jaw_upper',[x,54,-16],[4,6,5],'wall_bone',[0,0,-4 if x<0 else 4])
    box('jaw_lower',[x,48,-17],[4,5,4],'wall_bone',[0,0,-3 if x<0 else 3])
for direction in ('left','right'):
    q=-1 if direction=='left' else 1
    for i,y in enumerate((31,49,67)):
        n=f'{direction}_edge_{i}';b(n,[q*17,y,3],'spine')
        box(n,[q*20,y,2],[9,15,12],'wall_membrane',[0,0,q*12])
        box(n,[q*23,y-4,4],[5,11,8],'wall_rib',[0,0,q*21])

clip('idle',56,{'spine.scale':{0:[1,1,1],28:[1.03,.985,1.05],56:[1,1,1]},
                'jaw_lower':{0:[0,0,0],28:[7,0,0],56:[0,0,0]}},True)
clip('advance',28,{'spine':{0:[-1,0,0],14:[1,0,0],28:[-1,0,0]},
                   'left_edge_1':{0:[0,0,-3],14:[0,0,9],28:[0,0,-3]},
                   'right_edge_1':{0:[0,0,9],14:[0,0,-3],28:[0,0,9]}},True)
clip('warn',20,{'jaw_lower':{0:[0,0,0],10:[21,0,0],20:[9,0,0]},
                'eye_upper.scale':{0:[.89,.89,1],16:[1.17,1.17,1.04],20:[1.21,1.21,1.05]},
                'eye_lower.scale':{0:[.89,.89,1],16:[1.17,1.17,1.04],20:[1.21,1.21,1.05]}})
clip('warn_rage',14,{'jaw_lower':{0:[0,0,0],7:[23,0,0],14:[11,0,0]},
                     'eye_upper.scale':{0:[.9,.9,1],11:[1.2,1.2,1.07],14:[1.23,1.23,1.11]},
                     'eye_lower.scale':{0:[.9,.9,1],11:[1.19,1.19,1.07],14:[1.26,1.26,1.11]}})
clip('double',11,{'jaw_upper':{0:[0,0,0],4:[-14,0,0],11:[0,0,0]},
                  'eye_lower.position':{0:[0,0,0],3:[0,0,-3.5],7:[0,0,-3.5],11:[0,0,0]},
                  'eye_lower.scale':{0:[1,1,1],3:[1.24,1.14,1],7:[1.24,1.14,1],11:[1,1,1]},
                  'spine':{0:[9,0,0],3:[-4,0,0],11:[0,0,0]}})
clip('recover',31,{'spine':{0:[6,0,0],9:[-7,0,0],31:[0,0,0]},
                   'jaw_lower':{0:[22,0,0],12:[15,0,0],31:[0,0,0]}})
clip('hurt',7,{'spine':{0:[0,0,0],2:[-5,5,4],7:[0,0,0]}})
clip('retreat',22,{'root.position':{0:[0,0,0],22:[0,-21,6]},'spine':{0:[0,0,0],22:[-17,0,0]}})
clip('death',25,{'root.position':{0:[0,0,0],25:[0,-13,0]},
                 'spine':{0:[0,0,0],10:[8,0,0],25:[20,0,9]},
                 'jaw_lower':{0:[14,0,0],25:[44,0,0]}})
# Preserve the accepted draw-order offsets without changing UV allocation.
for row in (1,3,5,7):
    rig.bones[f'back_band_{row}']['cubes'][0]['origin'][2] += .125
for cube in rig.bones['jaw_lower']['cubes'][1:7]:
    cube['origin'][2] -= .125
for side in ('left','right'):
    for i in range(3):
        rig.bones[f'{side}_edge_{i}']['cubes'][1]['origin'][2] += .125
rig.save('geo/wall_of_flesh.geo.json',{'format_version':'1.12.0','minecraft:geometry':[{
    'description':{'identifier':'geometry.wall_of_flesh','texture_width':rig.N,'texture_height':rig.N,
                   'visible_bounds_width':7,'visible_bounds_height':9,'visible_bounds_offset':[0,3,0]},
    'bones':list(rig.bones.values())}]})
rig.save('animations/wall_of_flesh.animation.json',{'format_version':'1.8.0','animations':rig.clips})
out=rig.ASSETS/'textures/entity'
out.mkdir(parents=True,exist_ok=True)
rig.atlas.save(out/'wall_of_flesh.png')
glow=Image.new('RGBA',rig.atlas.size,(0,0,0,0))
for mat,region in rig.regions:
    if mat in ('wall_iris','wall_eye'):
        crop=rig.atlas.crop(region).convert('RGBA')
        glow.paste(crop,region[:2])
glow.save(out/'wall_of_flesh_glowmask.png')
