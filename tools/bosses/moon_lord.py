"""Original editable Moon Lord cuboids and procedural skins; imports no reference mesh."""
from rig import ASSETS, N, ROOT, Image, atlas, bone, bones, box, clip, clips, colors, save
from PIL import ImageDraw
import json
import rig

colors.update(shell='254a4c', jade='44746b', ridge='65968a', trench='16232f',
              bone='abb6a0', ink='432553', light='76eac9', iris='d8ffed',
              ember='6a406f', tear='703c62', scar='932f61')

def output(name, width, height, offset):
    save(f'geo/{name}.geo.json', {'format_version':'1.12.0','minecraft:geometry':[{
        'description':dict(identifier=f'geometry.{name}',texture_width=N,texture_height=N,
                           visible_bounds_width=width,visible_bounds_height=height,visible_bounds_offset=offset),
        'bones':list(bones.values())}]})
    save(f'animations/{name}.animation.json',{'format_version':'1.8.0','animations':clips})
    path=ASSETS/f'textures/entity/{name}.png'
    path.parent.mkdir(parents=True,exist_ok=True)
    atlas.save(path)

def organ(name,x,y,z,parent,diam):
    bone(name+'_socket',[x,y,z],parent)
    box(name+'_socket',[x,y,z+1],[diam+2,diam+2,4],'trench',[0,0,12])
    bone(name+'_iris',[x,y,z-2],parent)
    box(name+'_iris',[x,y,z-1],[diam,diam-1,3],'light',[0,0,8])
    box(name+'_iris',[x,y,z-3],[max(3,diam//2),diam-3,2],'iris')
    box(name+'_iris',[x,y,z-4],[2,diam-4,1],'ink')
    bone(name+'_lid',[x,y,z],parent)
    box(name+'_lid',[x,y+.5,z-1],[diam,diam-1,3],'shell',[0,0,12])
    box(name+'_lid',[x,y,z-3],[diam-2,2,1],'jade',[0,0,12])
    bone(name+'_rupture',[x,y,z],parent)
    box(name+'_rupture',[x,y,z-1],[diam-1,diam-2,2],'tear',[0,0,24])
    for k in [-1,1]:
        box(name+'_rupture',[x+k*2,y+k*1.5,z-2],[2,diam-3,1],'scar',[0,0,k*35])

bone('root',[0,28,0])
bone('torso',[0,26,0],'root')
box('torso',[0,16,0],[23,34,14],'shell')
box('torso',[0,10,2],[19,16,15],'trench')
box('torso',[0,28,5],[17,16,12],'ink')
for side,label in [(-1,'left'),(1,'right')]:
    bone(label+'_shoulder',[side*10,38,1],'torso')
    box(label+'_shoulder',[side*12,38,1],[11,13,15],'jade',[0,0,side*-21])
    box(label+'_shoulder',[side*14,42,2],[8,7,11],'ridge',[0,0,side*12])
    for row in range(4):
        box('torso',[side*(9-row),28-6*row,-4],[9-row,4,9],'jade' if row%2 else 'ridge',[9,0,side*(19+row*7)])
        box('torso',[side*(6+row),6+row,4],[4,10+row,5],'ink',[31,0,side*(23+row*5)])
    bone(label+'_wrist',[side*29,24,-7],'root')
    box(label+'_wrist',[side*29,25,-3],[11,12,7],'jade',[11,0,side*-14])
    box(label+'_wrist',[side*29,25,-7],[13,13,8],'shell',[0,0,side*-12])
    box(label+'_wrist',[side*33,20,1],[6,11,7],'ridge',[0,0,side*23])
    for index in range(4):
        x=side*(23+index*4)
        joint=f'{label}_digit_{index}'
        bone(joint,[x,30,-5],label+'_wrist')
        box(joint,[x,35-abs(index-1),-5],[4,10,5],'jade',[20,0,side*(index*10-15)])
        box(joint,[x+side*(index-1),40-abs(index-1),-7],[3,7,4],'bone',[29,0,side*(index*10-15)])
        box(joint,[x+side*(index-1),44-abs(index-1),-10],[2,5,3],'ridge',[38,0,side*(index*10-15)])
    organ(label+'_palm',side*29,26,-12,label+'_wrist',9)

bone('head',[0,49,0],'root')
box('head',[0,53,1],[18,19,16],'jade')
box('head',[0,57,0],[15,15,14],'shell')
box('head',[0,58,-4],[13,12,10],'ridge')
box('head',[0,48,-5],[15,7,7],'trench')
for side in [-1,1]:
    box('head',[side*10,59,2],[6,16,8],'ridge',[0,0,side*-24])
    box('head',[side*13,65,4],[3,12,4],'jade',[11,0,side*-26])
    box('head',[side*7,49,-8],[5,10,7],'bone',[13,0,side*16])
    box('head',[side*8,46,-8],[3,6,3],'shell',[22,0,side*20])
organ('forehead',0,57,-10,'head',11)
bone('jaw',[0,47,-3],'head')
box('jaw',[0,47,-7],[10,5,7],'shell')
bone('tongue',[0,47,-9],'jaw')
box('tongue',[0,47,-11],[4,2,7],'scar')

bone('core_plate',[0,25,-10],'torso')
box('core_plate',[0,25,-9],[14,12,5],'trench',[0,0,26])
box('core_plate',[0,25,-12],[11,10,3],'shell',[0,0,45])
box('core_plate',[0,25,-14],[6,8,2],'ridge',[0,0,19])
bone('core_light',[0,25,-11],'torso')
box('core_light',[0,25,-9],[15,13,5],'ember',[0,0,45])
box('core_light',[0,25,-12],[11,12,4],'light',[0,0,45])
box('core_light',[0,25,-15],[6,8,2],'iris',[0,0,45])

Z=[0,0,0]; ONE=[1,1,1]
def breathe(end):
    return {'torso.scale':{0:ONE,end//2:[1.015,1.012,1.015],end:ONE}}
def fingers(side,end):
    return {f'{side}_digit_{i}':{0:Z,end//3:[12+3*i,0,0],2*end//3:[-12,0,0],end:Z} for i in range(4)}
def track(which,end):
    return {which+'_iris':{0:Z,end//3:[-4,-12,0],2*end//3:[3,12,0],end:Z}}
def widen(which,end):
    return {which+'_iris.scale':{0:[.82,.84,1],end//3:[1.11,1.1,1.2],end:[.82,.84,1]}}
clip('animation.moon_lord.idle',42,{**breathe(42),**fingers('left',42),**fingers('right',42)},True)
clip('animation.moon_lord.beam',72,{**breathe(72),**track('forehead',72),**widen('forehead',72),'head':{0:Z,20:[-4,0,0],34:[-2,-11,0],62:[-2,11,0],72:Z}},True)
for hand in ('left','right'):
    clip('animation.moon_lord.'+hand+'_volley',53,{**breathe(53),**track(hand+'_palm',53),**widen(hand+'_palm',53),**fingers(hand,53),
        hand+'_wrist':{0:Z,23:[-9,0,0],30:[8,0,0],37:[7,0,0],44:[8,0,0],53:Z}},True)
clip('animation.moon_lord.tongue',55,{**breathe(55),'jaw':{0:Z,19:[16,0,0],23:[22,0,0],42:[19,0,0],55:Z},
     'tongue.scale':{0:[.6,.5,.2],20:[.85,.65,.7],24:[1,1,2.1],42:[1,.7,1.45],55:[.6,.5,.2]}},True)
clip('animation.moon_lord.recovery',55,{**breathe(55),**track('left_palm',55),**track('right_palm',55),**track('forehead',55),
     'left_wrist':{0:Z,26:[3,0,-4],55:Z},'right_wrist':{0:Z,26:[3,0,4],55:Z}},True)
clip('animation.moon_lord.core',82,{**breathe(82),'core_light.scale':{0:ONE,24:[1.16,1.2,1],36:[1.24,1.23,1.2],48:[.9,.93,.97],82:ONE}},True)
clip('animation.moon_lord.death',20,{'root.scale':{0:ONE,12:[1.05,.9,1.05],20:[.22,.14,.22]},
     'root.position':{0:Z,20:[0,-22,0]},'left_wrist':{0:Z,20:[24,0,75]},'right_wrist':{0:Z,20:[24,0,-75]},
     'head':{0:Z,20:[33,38,20]}},False)
output('moon_lord',7.2,6.6,[0,2,0])

bones.clear(); clips.clear(); rig.u=rig.v=rig.shelf=0
atlas.paste('#171d28',(0,0,N,N))
bone('eye',[0,5,0])
bone('iris',[0,5,-3],'eye')
box('eye',[0,5,0],[8,8,7],'bone')
box('eye',[0,5,2],[6,6,5],'jade')
box('iris',[0,5,-4],[5,6,2],'light')
box('iris',[0,5,-5],[2,4,1],'ink')
for i in range(4):
    joint=f'eye_tail_{i}'
    bone(joint,[(i-1.5)*1.5,5,2],'eye')
    box(joint,[(i-1.5)*2,5,6],[2,2,8],'tear',[i*8,14*(i-1.5),0])
clip('animation.moon_true_eye.idle',32,{'eye':{0:Z,16:[4,6,9],32:Z},
    'iris.scale':{0:ONE,16:[1.17,.95,1.1],32:ONE},
    **{f'eye_tail_{i}':{0:Z,16:[-18+6*i,0,9*i],32:Z} for i in range(4)}},True)
output('moon_true_eye',1.5,1.5,[0,.4,0])

def item(name,wedge,secondary,high):
    image=Image.new('RGBA',(32,32))
    d=ImageDraw.Draw(image)
    for color,points in [wedge,secondary,high]:
        d.polygon(points,fill='#'+color)
    path=ASSETS/f'textures/item/{name}.png'
    path.parent.mkdir(parents=True,exist_ok=True)
    image.save(path)
    save(f'models/item/{name}.json',{'parent':'minecraft:item/generated','textures':{'layer0':f'riftstrata:item/{name}'}})

item('celestial_sigil',('37254c',[(16,1),(27,7),(29,19),(23,28),(9,29),(3,20),(4,8)]),
     ('796492',[(16,3),(24,8),(26,18),(21,25),(10,26),(6,18),(8,10)]),
     ('caffdf',[(15,8),(19,9),(22,14),(20,21),(13,23),(10,19),(15,17),(16,15),(14,13)]))
item('luminite_shard',('2f4a51',[(6,23),(9,9),(21,2),(25,7),(24,17),(16,28),(8,30)]),
     ('4fb69b',[(11,10),(20,5),(22,9),(19,19),(15,25),(10,26)]),
     ('cbffe5',[(19,5),(20,7),(16,17),(12,21),(13,13)]))
item('lunar_ward',('25223f',[(15,1),(25,5),(29,12),(27,21),(20,28),(15,31),(7,24),(3,14),(6,7)]),
     ('3c8e83',[(15,4),(23,7),(26,13),(24,20),(16,27),(9,22),(6,14),(9,9)]),
     ('cefae2',[(15,8),(21,11),(22,17),(17,23),(12,19),(11,14),(15,15),(17,13)]))

def data(kind,name,obj):
    p=ROOT/f'src/main/resources/data/riftstrata/{kind}/{name}.json'
    p.parent.mkdir(parents=True,exist_ok=True)
    p.write_text(json.dumps(obj,indent=2)+'\n',encoding='utf8')

def recipe(name,pattern,key,unlock):
    data('recipes',name,dict(type='minecraft:crafting_shaped',pattern=pattern,
         key={k:dict(item=v) for k,v in key.items()},result=dict(item='riftstrata:'+name)))
    data('advancements',name+'_recipe',dict(criteria=dict(find=dict(trigger='minecraft:inventory_changed',
         conditions=dict(items=[dict(items=[unlock])]))),rewards=dict(recipes=['riftstrata:'+name])))

save('models/item/moon_lord_spawn_egg.json',{'parent':'minecraft:item/template_spawn_egg'})
recipe('celestial_sigil',[' Q ','PEP',' B '],dict(Q='minecraft:quartz',P='minecraft:ender_pearl',
       E='minecraft:end_crystal',B='minecraft:blaze_powder'),'minecraft:end_crystal')
recipe('lunar_ward',['ALA','LEL',' O '],dict(A='minecraft:amethyst_shard',L='riftstrata:luminite_shard',
       E='minecraft:ender_eye',O='minecraft:obsidian'),'riftstrata:luminite_shard')
data('loot_tables/entities','moon_true_eye',dict(type='minecraft:entity',pools=[]))
data('loot_tables/entities','moon_lord',dict(type='minecraft:entity',pools=[dict(rolls=1,
     conditions=[dict(condition='minecraft:killed_by_player')],entries=[dict(type='minecraft:item',
     name='riftstrata:luminite_shard',functions=[dict(function='minecraft:set_count',count=4)])])]))
data('advancements','break_the_moon',dict(parent='minecraft:end/root',display=dict(
     icon=dict(item='riftstrata:luminite_shard'),title=dict(translate='riftstrata.moon.kill'),
     description=dict(translate='riftstrata.moon.desc'),frame='challenge',show_toast=True,announce_to_chat=True,hidden=True),
     criteria=dict(kill=dict(trigger='minecraft:player_killed_entity',conditions=dict(entity=dict(type='riftstrata:moon_lord'))))))
