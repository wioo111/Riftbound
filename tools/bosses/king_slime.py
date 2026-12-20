"""Source for original King Slime Bedrock geometry, texture, animation and data."""
from PIL import Image, ImageDraw
from pathlib import Path
import json
import rig
from rig import ASSETS, save, bone, box, bones, clip, clips, zero

rig.N=1024
rig.atlas=Image.new('RGBA',(rig.N,rig.N),(0,0,0,0))
rig.colors.update(jelly='468cca',gel_edge='2e80b6',gel_light='9bd9f6',gel_core='276fa3',
    gold='d19030',bright='ffd879',bronze='a06129',gem='ad427e',gem_glint='fba7d4',
    indigo='343456',indigo_deep='191f37',mask='d79e71',ink='17344c',foam='d5f7ff')
bone('root',[0,0,0])
bone('body',[0,0,0],'root')
bone('inside',[0,15,0],'body')
bone('face',[0,17,-27],'body')
bone('royal',[0,38,0],'root')
bone('gel_shell',[0,0,0],'body')

# The opaque internal jelly base and passenger are rendered before the translucent outer bands.
box('body',[0,4,0],[50,8,48],'gel_core')
box('inside',[0,11,1],[13,8,8],'indigo_deep',[0,0,-13])
box('inside',[1,17,1],[14,11,9],'indigo',[0,-12,17])
box('inside',[-3,24,-1],[12,10,10],'indigo')
box('inside',[-3,25,-6],[9,4,2],'mask')
box('inside',[-5,25,-7],[2,1,1],'ink')
box('inside',[1,26,-7],[2,1,1],'ink')
box('inside',[-10,18,0],[4,10,5],'indigo_deep',[0,0,-25])
box('inside',[8,17,-3],[4,11,5],'indigo',[16,0,28])
box('inside',[-6,8,-5],[4,9,5],'indigo_deep',[28,0,-12])
box('inside',[5,9,1],[5,8,5],'indigo',[22,0,18])

for x in (-12,12):
    box('face',[x,23,-30],[7,7,3],'ink')
    box('face',[x-1,25,-32],[2,2,1],'foam')
box('face',[0,11,-33],[15,3,2],'ink')
box('face',[7,13,-32],[3,4,2],'ink')
box('face',[-7,13,-32],[3,4,2],'ink')

box('royal',[0,40,0],[28,4,24],'bronze')
box('royal',[0,43,0],[30,3,25],'gold')
for z in (-11.5,11.5):
    for x,y,w,h,m in [(-12,49,5,13,'gold'),(0,51,6,15,'bright'),(12,49,5,13,'gold')]:
        box('royal',[x,y,z],[w,h,3],m)
for x in (-14,14):
    box('royal',[x,48,0],[3,10,19],'gold')
    box('royal',[x,54,0],[3,7,5],'bright')
box('royal',[0,47,-14],[8,7,3],'gem',[0,0,45])
box('royal',[-1,49,-16],[3,3,1],'gem_glint')
box('royal',[0,47,14],[7,7,2],'gem')

# Tapered shell: walls are thin and separately editable. No coplanar UV or stacked solid body cubes.
for y,w,d,h,m in [(7,63,61,13,'gel_edge'),(19,67,63,11,'jelly'),
                   (28,58,56,7,'jelly'),(34,48,46,5,'jelly'),(38,35,31,3,'gel_light')]:
    for side in (-1,1):
        box('gel_shell',[0,y,side*(d/2-1)],[w,h,2],m)
        box('gel_shell',[side*(w/2-1),y,0],[2,h,d-4],m)
box('gel_shell',[0,40,0],[35,2,31],'jelly')
box('gel_shell',[-18,26,-29],[12,2,2],'gel_light')
box('gel_shell',[17,31,-25],[10,1,1],'gel_light')

alpha={'jelly':95,'gel_edge':142,'gel_light':174}
for name,(x1,y1,x2,y2) in rig.regions:
    if name in alpha:
        for y in range(y1,y2):
            for x in range(x1,x2):
                r,g,b,a=rig.atlas.getpixel((x,y))
                if a:
                    shade=(x+y)%7-3
                    rig.atlas.putpixel((x,y),(r,g,b,alpha[name]+shade))

def move(y=0,x=0,z=0): return [x,y,z]
def scale(x=1,y=1): return [x,y,x]
def pose(name,duration,body,crown,ninja,offsets=None,loop=False,rotation=None):
    tracks={'body.scale':body,'royal.position':crown,'inside.rotation':ninja}
    if offsets: tracks['body.position']=offsets
    if rotation: tracks['royal.rotation']=rotation
    clip(name,duration,tracks,loop)

pose('idle',36,{0:scale(),18:scale(1.018,.97),36:scale()},
    {0:zero,18:move(-1),36:zero},{0:zero,18:[0,6,5],36:zero},loop=True)
pose('ready',8,{0:scale(),4:scale(1.12,.72),8:scale(1.17,.64)},
    {0:zero,4:move(-7),8:move(-14)},{0:zero,4:[0,-7,-13],8:[0,4,12]},
    rotation={0:zero,4:[-7,0,0],8:[10,0,0]})
pose('air',24,{0:scale(.81,1.28),5:scale(.87,1.21),13:scale(.96,1.04),20:scale(1.04,.93),24:scale(.94,1.1)},
    {0:move(7),5:move(12),13:move(4),20:move(-3),24:move(7)},
    {0:[-19,0,0],5:[15,3,0],13:[4,-3,0],24:[-19,0,0]},
    loop=True,rotation={0:[-13,0,0],5:[14,0,0],13:[-6,0,0],24:[-13,0,0]})
pose('land',12,{0:scale(1.23,.54),4:scale(.97,1.07),8:scale(1.05,.90),12:scale()},
    {0:move(-14),3:move(2),7:move(5),12:zero},
    {0:[28,0,-8],5:[-8,0,7],12:zero},
    rotation={0:[16,0,0],5:[-9,0,0],12:zero})
pose('fade',20,{0:scale(),8:scale(1.10,.57),14:scale(.58,.33),20:scale(.03,.03)},
    {0:zero,8:move(-12),14:move(-26),20:move(-39)},
    {0:zero,20:[0,0,52]},rotation={0:zero,20:[5,0,90]})
# During the final dissolve tick lower the separate crown into the gel; scale that bone independently.
clips['fade']['bones']['royal']['scale']={'0.0':scale(),'0.7':scale(.7,.7),'1.0':scale(.03,.03)}
pose('return',11,{0:scale(.03,.03),5:scale(.66,.56),11:scale()},
    {0:move(-39),5:move(-11),11:zero},{0:[0,0,-38],11:zero})
clips['return']['bones']['royal']['scale']={'0.0':scale(.03,.03),'0.25':scale(.75,.75),'0.55':scale()}
pose('death',20,{0:scale(),9:scale(1.25,.52),20:scale(.02,.02)},
    {0:zero,8:move(-9),20:move(-39)},
    {0:zero,20:[0,0,72]},rotation={0:zero,20:[3,0,100]})
clips['death']['bones']['royal']['scale']={'0.0':scale(),'0.4':scale(),'1.0':scale(.02,.02)}

description=dict(identifier='geometry.king_slime',texture_width=rig.N,texture_height=rig.N,
    visible_bounds_width=6,visible_bounds_height=6,visible_bounds_offset=[0,2,0])
save('geo/king_slime.geo.json',{'format_version':'1.12.0','minecraft:geometry':[
    {'description':description,'bones':list(bones.values())}]})
save('animations/king_slime.animation.json',{'format_version':'1.8.0','animations':clips})
texture=ASSETS/'textures/entity/king_slime.png'
texture.parent.mkdir(exist_ok=True,parents=True)
rig.atlas.save(texture)

DATA=ASSETS.parents[1]/'data/riftstrata'
def data(path,obj):
    out=DATA/(path+'.json')
    out.parent.mkdir(exist_ok=True,parents=True)
    out.write_text(json.dumps(obj,indent=2,ensure_ascii=False)+'\n',encoding='utf8')

def sprite(name,draw):
    img=Image.new('RGBA',(32,32))
    draw(ImageDraw.Draw(img))
    out=ASSETS/f'textures/item/{name}.png'
    out.parent.mkdir(exist_ok=True,parents=True)
    img.save(out)
    save(f'models/item/{name}.json',dict(parent='minecraft:item/generated',textures=dict(layer0=f'riftstrata:item/{name}')))

def crown(d):
    d.polygon([(3,10),(8,15),(12,9),(16,13),(20,6),(23,14),(29,10),(26,23),(23,26),(7,26)],fill='#693c2e')
    d.polygon([(5,12),(8,17),(12,11),(16,16),(20,9),(23,17),(27,12),(24,23),(8,24)],fill='#e8ad49')
    d.line([(8,23),(24,22)],fill='#ffdc7f',width=2)
    d.polygon([(16,18),(19,15),(22,18),(19,21)],fill='#a73c70')
    d.point((18,17),fill='#ffe1f3')

def hopper(d):
    d.polygon([(3,20),(7,14),(25,14),(29,21),(25,27),(8,27)],fill='#234859')
    d.polygon([(5,20),(9,16),(24,16),(27,20),(24,25),(9,25)],fill='#4ca7ba')
    d.line([(8,21),(25,21)],fill='#89ded8',width=2)
    d.polygon([(8,17),(11,8),(23,8),(27,12),(24,18),(15,16)],fill='#542f2c')
    d.polygon([(10,15),(12,10),(22,10),(25,12),(23,16),(15,14)],fill='#ba783e')
    d.rectangle([14,10,20,12],fill='#efd78d')

sprite('slime_crown',crown)
sprite('gel_hopper',hopper)
save('models/item/king_slime_spawn_egg.json',dict(parent='minecraft:item/template_spawn_egg'))
data('recipes/slime_crown',dict(type='minecraft:crafting_shaped',category='misc',pattern=['G G','SRS','SSS'],
    key={k:dict(item='minecraft:'+v) for k,v in dict(G='gold_ingot',S='slime_ball',R='redstone').items()},
    result=dict(item='riftstrata:slime_crown')))
data('advancements/recipes/slime_crown',dict(parent='minecraft:recipes/root',criteria=dict(
    find=dict(trigger='minecraft:inventory_changed',conditions=dict(items=[dict(items=['minecraft:slime_ball'])]))),
    rewards=dict(recipes=['riftstrata:slime_crown'])))
data('loot_tables/entities/king_slime',dict(type='minecraft:entity',pools=[
    dict(rolls=1,conditions=[dict(condition='minecraft:killed_by_player')],
         entries=[dict(type='minecraft:item',name='riftstrata:gel_hopper')])]))
data('loot_tables/entities/crown_slime',dict(type='minecraft:entity',pools=[]))
data('advancements/crown_falls',dict(parent='minecraft:adventure/root',
    display=dict(icon=dict(item='riftstrata:gel_hopper'),title=dict(translate='riftstrata.king_slime.kill'),
    description=dict(translate='riftstrata.king_slime.desc'),frame='challenge',
    show_toast=True,announce_to_chat=True,hidden=True),
    criteria=dict(kill=dict(trigger='minecraft:player_killed_entity',conditions=dict(entity=dict(type='riftstrata:king_slime'))))))
