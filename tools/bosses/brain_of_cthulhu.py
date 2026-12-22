"""Original cuboid surfaces informed by the reference's volume, not copied triangles."""
from rig import ASSETS, N, Image, atlas, bone, bones, box, clip, clips, colors, save
from PIL import ImageDraw
import rig

colors.update(cortex='ab475e', fold='79304e', rim='df8490', nerve='ac4b5c',
              exposed='fbd097', pupil='6d2634', eye='f4b693', ivory='fff1cf')

def output(name, width, height):
    save(f'geo/{name}.geo.json', {
        'format_version':'1.12.0',
        'minecraft:geometry':[{'description':{
            'identifier':f'geometry.{name}', 'texture_width':N, 'texture_height':N,
            'visible_bounds_width':width,'visible_bounds_height':height,'visible_bounds_offset':[0,1,0]},
            'bones':list(bones.values())}]})
    save(f'animations/{name}.animation.json', {'format_version':'1.8.0','animations':clips})
    path=ASSETS/f'textures/entity/{name}.png'
    path.parent.mkdir(parents=True,exist_ok=True)
    atlas.save(path)

bone('root',[0,13,0])
bone('midline',[0,14,2],'root')
bone('core',[0,12,-8],'root')
box('midline',[0,15,2],[8,17,24],'fold')
box('midline',[0,4,-1],[7,9,8],'nerve',[19,0,0])
for side,label in [(-1,'left'),(1,'right')]:
    bone(label,[side*4,14,4],'root')
    box(label,[side*7,14,0],[12,19,25],'cortex',[0,0,side*8])
    box(label,[side*11,15,0],[8,15,20],'fold',[0,side*-11,side*12])
    box(label,[side*6,23,0],[10,9,21],'cortex',[-7,side*5,side*5])
    # Offset front-to-back rows form three-dimensional cortical folds.
    for i,(y,z,w,d) in enumerate([(25,-6,7,5),(24,1,9,5),(22,7,8,5),(18,11,7,5),
        (19,-10,8,5),(13,-12,8,4),(10,-9,10,5),(8,-3,9,7),(9,4,8,6),(13,8,8,6)]):
        box(label,[side*(7+i%3),y,z],[w,4+i%2,d],'rim' if i%3==0 else 'cortex',
            [(-12+i*11)%25-12,side*(i%3-1)*12,side*(i%4-1)*9])
    for j in range(3):
        name=f'{label}_nerve_{j}'
        bone(name,[side*(3+j*2),7,2+j*2],label)
        box(name,[side*(3+j*2),3-j%2,2+j*2],[2,9-j,2],'nerve',[24+j*9,0,side*(19+6*j)])
        box(name,[side*(4+j*3),1,3+j*2],[2,5,2],'fold',[37,side*7,side*18])
box('core',[0,12,-11],[10,12,12],'pupil')
box('core',[0,13,-14],[8,8,6],'rim',[0,0,8])
box('core',[0,13,-18],[6,5,4],'exposed')
box('core',[0,13,-20],[2,3,1],'ivory')
box('core',[0,13,-21],[1,2,1],'pupil')

Z=[0,0,0]
fold=lambda t:{0:Z,t//2:[0,3,3],t:Z}
def antenna(t):
    return {f'{s}_nerve_{i}':{0:Z,t//3:[13,-6,8*i],2*t//3:[-16,4,-4*i],t:Z}
            for s in ('left','right') for i in range(3)}
def shell(t):
    return {'left':{0:[0,-18,-13],t:[0,-18,-13]},'right':{0:[0,18,13],t:[0,18,13]}}
clip('brain.idle',38,{'root.position':{0:Z,19:[0,1.3,0],38:Z},'left':fold(38),
     'right':{0:Z,19:[0,-3,-3],38:Z},**antenna(38)},True)
clip('brain.open',26,{'root.position':{0:Z,8:[0,-2,0],19:[0,3,0],26:Z},
    'left':{0:Z,7:[0,7,5],21:[0,-26,-17],26:[0,-18,-13]},
    'right':{0:Z,7:[0,-7,-5],21:[0,26,17],26:[0,18,13]},
    'core.scale':{0:[.15,.15,.15],8:[.18,.18,.18],20:[1.16,1.16,1.16],26:[1,1,1]},**antenna(26)})
clip('brain.exposed',32,{'root.position':{0:Z,16:[0,1.6,0],32:Z},
    'core.scale':{0:[1,1,1],16:[1.13,1.09,1.06],32:[1,1,1]},**shell(32),**antenna(32)},True)
clip('brain.windup',24,{'root':{0:Z,12:[-21,0,3],24:[-27,0,0]},
    'core.scale':{0:[1,1,1],8:[1.26,1.26,1.26],16:[.8,.8,.8],24:[1.36,1.36,1.36]},**shell(24),**antenna(24)})
clip('brain.lunge',12,{'root':{0:[-27,0,0],4:[24,0,0],8:[14,0,0],12:Z},
    'core.scale':{0:[1.36,1.36,1.36],5:[1.12,1.12,1.22],12:[1,1,1]},**shell(12),**antenna(12)})
clip('brain.recover',24,{
    'root.position':{0: [0, 0, 0], 4: [0, -1.4, 0.2], 13: [0, -0.75, 0], 24: [0, 0, 0]},
    'root':{0: [0, 0, 0], 4: [-8, 0, 0], 13: [-4, 0, 0], 24: [0, 0, 0]},
    'core.scale':{0: [1, 1, 1], 6: [0.9, 0.88, 0.92], 14: [0.96, 0.94, 0.97], 24: [1, 1, 1]},
    'left':{0: [0, -18, -13], 24: [0, -18, -13]},
    'right':{0: [0, 18, 13], 24: [0, 18, 13]},
    'left_nerve_0':{0: [0, 0, 0], 8: [13, -6, 0], 16: [-16, 4, 0], 24: [0, 0, 0]},
    'left_nerve_1':{0: [0, 0, 0], 8: [13, -6, 8], 16: [-16, 4, -4], 24: [0, 0, 0]},
    'left_nerve_2':{0: [0, 0, 0], 8: [13, -6, 16], 16: [-16, 4, -8], 24: [0, 0, 0]},
    'right_nerve_0':{0: [0, 0, 0], 8: [13, -6, 0], 16: [-16, 4, 0], 24: [0, 0, 0]},
    'right_nerve_1':{0: [0, 0, 0], 8: [13, -6, 8], 16: [-16, 4, -4], 24: [0, 0, 0]},
    'right_nerve_2':{0: [0, 0, 0], 8: [13, -6, 16], 16: [-16, 4, -8], 24: [0, 0, 0]},
})
clip('brain.death',20,{'root':{0:Z,20:[72,30,17]},'root.scale':{0:[1,1,1],20:[.66,.18,.66]},
    'root.position':{0:Z,20:[0,-9,0]},**shell(20),**antenna(20)})
output('brain_of_cthulhu',3.8,3.4)

# Independently edit/pack the guard in its own geometry and atlas.
bones.clear(); clips.clear(); rig.u=rig.v=rig.shelf=0
atlas.paste('#18101a',(0,0,N,N))
bone('guard',[0,4,0])
bone('iris',[0,4,-4],'guard')
box('guard',[0,4,0],[7,7,7],'nerve')
box('guard',[0,4,1],[5,6,6],'rim')
box('guard',[0,5,4],[2,3,5],'fold',[21,0,0])
box('iris',[0,4,-4],[5,5,2],'ivory')
box('iris',[0,4,-5],[3,3,1],'eye')
box('iris',[0,4,-6],[1,2,1],'pupil')
clip('guard.orbit',18,{'guard':{0:Z,9:[4,0,12],18:Z},
     'guard.position':{0:Z,9:[0,.8,0],18:Z}},True)
clip('guard.charge',12,{'guard':{0:[12,0,0],6:[25,0,0],12:[12,0,0]},
     'iris.scale':{0:[1,1,1],6:[1.17,1.17,1.17],12:[1,1,1]}},True)
output('brain_guard',1.3,1.3)

def item(name,shapes):
    img=Image.new('RGBA',(32,32))
    draw=ImageDraw.Draw(img)
    for color, polygon in shapes: draw.polygon(polygon,fill='#'+color)
    path=ASSETS/f'textures/item/{name}.png'
    path.parent.mkdir(parents=True,exist_ok=True)
    img.save(path)
    save(f'models/item/{name}.json',{'parent':'minecraft:item/generated','textures':{'layer0':f'riftstrata:item/{name}'}})

item('bloody_spine',[('481e31',[(1,29),(5,19),(11,17),(9,11),(16,12),(14,4),(22,6),(27,2),(31,9),(26,15),(21,17),(21,22),(14,24),(10,31)]),
  ('a34750',[(5,26),(9,21),(15,20),(13,15),(21,16),(18,9),(25,10),(28,5),(28,10),(23,17),(20,20),(15,22),(10,27)]),
  ('f6ba93',[(8,25),(13,21),(19,18),(24,12),(27,8),(25,14),(21,20),(14,24)])])
item('neural_tissue',[('4a1b35',[(4,15),(8,6),(16,3),(23,4),(28,10),(27,23),(18,29),(8,25)]),
  ('a64e6c',[(7,14),(10,8),(15,7),(22,6),(25,11),(24,22),(18,25),(10,23)]),
  ('e499a1',[(9,13),(14,9),(19,11),(21,8),(24,12),(20,15),(16,14),(12,17),(17,19),(22,17),(21,22),(16,23),(11,20)])])
item('misdirection_focus',[('362337',[(4,28),(7,22),(19,10),(17,6),(21,1),(29,3),(31,10),(26,16),(22,15),(10,28),(6,31)]),
  ('916c89',[(7,26),(9,22),(23,9),(22,13),(10,27),(7,29)]),('8d4963',[(18,6),(22,3),(28,5),(29,10),(25,14),(21,13)]),
  ('ffd6a1',[(20,7),(23,5),(27,6),(27,9),(24,11),(21,10)]),('fffae0',[(22,7),(25,6),(26,7),(23,9)])])

def data(kind,name,obj):
    from rig import ROOT
    import json
    p=ROOT/f'src/main/resources/data/riftstrata/{kind}/{name}.json'
    p.parent.mkdir(parents=True,exist_ok=True)
    p.write_text(json.dumps(obj,indent=2)+'\n',encoding='utf8')

save('models/item/brain_of_cthulhu_spawn_egg.json',{'parent':'minecraft:item/template_spawn_egg'})
def recipe(name,pattern,key,unlock):
    data('recipes',name,dict(type='minecraft:crafting_shaped',pattern=pattern,
        key={k:dict(item=v) for k,v in key.items()}, result=dict(item='riftstrata:'+name)))
    data('advancements',name+'_recipe',dict(criteria=dict(find=dict(trigger='minecraft:inventory_changed',
        conditions=dict(items=[dict(items=[unlock])]))),rewards=dict(recipes=['riftstrata:'+name])))
recipe('bloody_spine',[' R ','BFB',' R '],dict(R='minecraft:redstone',B='minecraft:bone',F='minecraft:rotten_flesh'),'minecraft:redstone')
recipe('misdirection_focus',['NA ',' ES',' S '],dict(N='riftstrata:neural_tissue',A='minecraft:amethyst_shard',
    E='minecraft:ender_pearl',S='minecraft:stick'),'riftstrata:neural_tissue')
data('loot_tables/entities','brain_guard',dict(type='minecraft:entity',pools=[]))
data('loot_tables/entities','brain_of_cthulhu',dict(type='minecraft:entity',pools=[
    dict(rolls=1,conditions=[dict(condition='minecraft:killed_by_player')],entries=[
        dict(type='minecraft:item',name='riftstrata:neural_tissue',
             functions=[dict(function='minecraft:set_count',count=3)])])]))
data('advancements','see_through',dict(parent='minecraft:adventure/root',display=dict(
    icon=dict(item='riftstrata:neural_tissue'),title=dict(translate='riftstrata.brain.kill'),
    description=dict(translate='riftstrata.brain.desc'),frame='challenge',show_toast=True,announce_to_chat=True,hidden=True),
    criteria=dict(kill=dict(trigger='minecraft:player_killed_entity',
        conditions=dict(entity=dict(type='riftstrata:brain_of_cthulhu'))))))
