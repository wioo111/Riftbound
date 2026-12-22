"""Original segmented mechanical geometry: four editable Bedrock pieces and deterministic UVs."""
from rig import *
from PIL import ImageDraw

colors.update(carbon='20222d',steel='626977',bevel='979aac',silver='c1c7cc',
              obsidian='151723',coil='594b64',warning='ff353e',eye='ffb4ad',dim='672f39',
              lens='ff669b',inner='352e49')

def plate(j,x,y,z,w,h,d,m,rot=None):
    box(j,[x,y,z],[w,h,d],m,rot)

for part in ('head','body','tail','probe'):
    bones.clear()
    bone('aim',[0,10,0])
    bone('carapace',[0,10,0],'aim')
    bone('mandible',[0,8,-8],'carapace')
    bone('spine',[0,17,0],'carapace')
    bone('lamp',[0,10,-2],'carapace')
    cap='carapace'
    if part=='head':
        plate(cap,0,12,1,18,17,22,'carbon')
        plate(cap,0,16,1,16,9,18,'steel')
        plate(cap,0,20,2,12,3,12,'bevel')
        plate(cap,0,10,-10,12,10,5,'obsidian')
        plate('lamp',0,13,-13,7,4,2,'warning')
        plate('lamp',0,13,-14,4,2,1,'eye')
        for sign in (-1,1):
            plate(cap,sign*8,12,-3,5,11,16,'silver',[0,sign*13,sign*8])
            plate(cap,sign*6,10,-10,4,6,6,'bevel')
            plate('mandible',sign*6,7,-11,3,4,7,'steel',[12,sign*18,0])
            plate('mandible',sign*3,6,-14,2,3,5,'silver',[17,0,0])
        plate('mandible',0,5,-9,9,3,7,'carbon')
        plate('spine',0,23,4,4,5,10,'bevel',[-19,0,0])
    elif part=='body':
        plate(cap,0,10,1,12,11,24,'coil')
        for z,w,h,d in [(-6,16,15,7),(0,19,17,9),(7,16,14,6)]:
            plate(cap,0,11,z,w,h,d,'steel')
            plate(cap,0,18,z,w-4,3,d,'bevel')
        for sign in (-1,1):
            plate(cap,sign*8,10,-2,5,9,10,'carbon',[0,0,sign*13])
            plate(cap,sign*9,10,-6,3,7,8,'inner')
            plate('lamp',sign*10,10,-7,2,5,5,'warning')
            plate('lamp',sign*11,11,-8,1,2,2,'eye')
            plate('mandible',sign*7,5,2,5,4,11,'bevel',[0,sign*10,0])
        plate('spine',0,20,3,3,4,11,'steel',[-17,0,0])
    elif part=='tail':
        plate(cap,0,11,-6,14,13,12,'steel')
        plate(cap,0,10,1,11,10,11,'bevel')
        plate(cap,0,9,8,7,7,8,'carbon')
        plate(cap,0,8,14,4,5,9,'silver',[9,0,0])
        plate('lamp',0,12,10,3,3,4,'dim')
        for sign in (-1,1):
            plate('spine',sign*4,15,5,4,4,12,'bevel',[0,sign*14,sign*12])
            plate('mandible',sign*4,7,-3,3,4,9,'carbon',[0,sign*8,0])
    else:
        plate(cap,0,8,0,9,7,10,'steel')
        plate(cap,0,11,0,7,2,7,'bevel')
        plate(cap,0,8,-5,7,5,2,'obsidian')
        plate('lamp',0,8,-6,4,3,2,'lens')
        plate('lamp',0,8,-7,2,1,1,'eye')
        for sign in (-1,1):
            plate('spine',sign*5,9,1,5,2,7,'bevel',[0,sign*24,0])
            plate('mandible',sign*4,6,2,2,3,6,'carbon')
    save(f'geo/the_destroyer_{part}.geo.json',{'format_version':'1.12.0','minecraft:geometry':[dict(
        description=dict(identifier='geometry.the_destroyer_'+part,texture_width=N,texture_height=N,
                         visible_bounds_width=4,visible_bounds_height=4,visible_bounds_offset=[0,1,0]),
        bones=list(bones.values()))]})

clip('drive',28,{'mandible':{0:zero,7:[6,0,0],14:zero,21:[5,0,0],28:zero},
    'spine':{0:[-2,0,0],14:[5,0,0],28:[-2,0,0]}},True)
clip('aim',18,{'mandible':{0:zero,12:[9,0,0],18:[16,0,0]},
    'lamp.scale':{0:[1,1,1],9:[1.,1.14,1.14],18:[1.,1.25,1.25]}},True)
clip('damage',8,{'carapace':{0:zero,2:[-4,0,7],5:[2,0,-2],8:zero}})
clip('break',20,{'carapace':{0:zero,8:[12,0,10],20:[34,0,18]},
    'carapace.position':{0:zero,8:[0,-2,0],20:[0,-5,0]},
    'spine':{0:zero,10:[35,0,15],20:[65,0,28]}})
save('animations/the_destroyer.animation.json',dict(format_version='1.8.0',animations=clips))
tex=ASSETS/'textures/entity'
atlas.save(tex/'the_destroyer.png')
bright=Image.new('RGBA',atlas.size)
charged=atlas.copy()
spent=atlas.copy()
dark=Image.new('RGBA',atlas.size)
active={'warning','eye','lens'}
for mat,rect in regions:
    if mat in active:
        bright.paste(atlas.crop(rect),rect)
        charged.paste({'warning':'#ff781a','eye':'#ffead0','lens':'#ff58c1'}[mat],rect)
        spent.paste({'warning':'#39242c','eye':'#744650','lens':'#371a32'}[mat],rect)
    if mat=='dim': dark.paste(atlas.crop(rect),rect)
chargedGlow=dark.copy()
for mat,rect in regions:
    if mat in active: chargedGlow.paste(charged.crop(rect),rect)
atlas.save(tex/'the_destroyer.png')
bright.save(tex/'the_destroyer_glowmask.png')
charged.save(tex/'the_destroyer_charge.png')
chargedGlow.save(tex/'the_destroyer_charge_glowmask.png')
spent.save(tex/'the_destroyer_spent.png')
dark.save(tex/'the_destroyer_spent_glowmask.png')

def data(path,obj):
    target=ASSETS.parents[1]/'data/riftstrata'/(path+'.json')
    target.parent.mkdir(exist_ok=True,parents=True)
    target.write_text(json.dumps(obj,indent=2,ensure_ascii=False)+'\n',encoding='utf-8')

def recipe(name,shape,items):
    data('recipes/'+name,dict(type='minecraft:crafting_shaped',pattern=shape,
        key={k:dict(item=v) for k,v in items.items()},result=dict(item='riftstrata:'+name)))

recipe('mechanical_worm',[' R ','ISI',' R '],{'I':'minecraft:iron_ingot','R':'minecraft:redstone','S':'riftstrata:shadow_scale'})
recipe('prism_lance',[' IP',' RI','S  '],{'I':'minecraft:iron_ingot','P':'riftstrata:destroyer_prism',
    'R':'minecraft:redstone','S':'minecraft:stick'})
data('loot_tables/entities/the_destroyer',dict(type='minecraft:entity',pools=[dict(rolls=1,
    conditions=[dict(condition='minecraft:killed_by_player')],entries=[
        dict(type='minecraft:item',name='riftstrata:destroyer_prism',functions=[
            dict(function='minecraft:set_count',count=3)])]),
    dict(rolls=1, conditions=[dict(condition='minecraft:killed_by_player')], entries=[
        dict(type='minecraft:item',name='riftstrata:charged_prism')])]))
for name in ('destroyer_segment','destroyer_probe'):
    data('loot_tables/entities/'+name,dict(type='minecraft:entity',pools=[]))
data('advancements/stop_the_machine',dict(parent='minecraft:adventure/root',display=dict(
    icon=dict(item='riftstrata:destroyer_prism'),title=dict(translate='riftstrata.destroyer.title'),
    description=dict(translate='riftstrata.destroyer.desc'),frame='challenge',show_toast=True,announce_to_chat=True,hidden=True),
    criteria=dict(kill=dict(trigger='minecraft:player_killed_entity',conditions=dict(entity=dict(type='riftstrata:the_destroyer')))),
    rewards=dict(recipes=['riftstrata:prism_lance'])))
data('advancements/mechanical_worm_recipe',dict(parent='minecraft:recipes/root',
    criteria=dict(material=dict(trigger='minecraft:inventory_changed',conditions=dict(items=[dict(items=['riftstrata:shadow_scale'])]))),
    rewards=dict(recipes=['riftstrata:mechanical_worm'])))
save('models/item/the_destroyer_spawn_egg.json',dict(parent='minecraft:item/template_spawn_egg'))

def icon(name, layers, handheld=False):
    img=Image.new('RGBA',(32,32))
    draw=ImageDraw.Draw(img)
    for c,pts in layers:
        draw.polygon(pts, fill=c)
    img.save(ASSETS/f'textures/item/{name}.png')
    save(f'models/item/{name}.json',dict(parent='minecraft:item/'+('handheld' if handheld else 'generated'),
                                      textures=dict(layer0='riftstrata:item/'+name)))

icon('mechanical_worm',[
    ('#292533',[(2,19),(12,7),(23,7),(31,16),(27,26),(16,29),(12,22),(23,20),(23,15),(14,14),(6,23)]),
    ('#777b92',[(4,18),(12,9),(23,9),(29,16),(25,25),(17,26),(15,23),(24,22),(25,15),(14,12),(6,21)]),
    ('#ff3e4e',[(7,14),(10,14),(10,17),(7,17)]),
    ('#ff3e4e',[(13,10),(17,10),(17,13),(13,13)]),
    ('#ff3e4e',[(21,10),(24,11),(24,14),(21,13)]),
    ('#ff3e4e',[(25,16),(28,16),(28,19),(25,19)])])
icon('destroyer_prism',[
    ('#231f34',[(8,6),(23,6),(29,17),(21,28),(10,27),(3,18)]),
    ('#7d717d',[(10,8),(22,8),(26,17),(20,25),(11,24),(6,17)]),
    ('#d35156',[(12,10),(21,10),(24,17),(19,23),(12,22),(8,17)]),
    ('#ff9583',[(12,10),(21,10),(16,16),(8,17)]),
    ('#ffd5ae',[(15,11),(19,12),(16,15),(12,15)])])
icon('prism_lance',[
    ('#292533',[(2,28),(13,17),(10,14),(22,3),(30,1),(31,9),(27,16),(15,23),(7,31)]),
    ('#707087',[(5,28),(17,16),(17,13),(24,6),(27,5),(29,7),(26,14),(20,17),(7,29)]),
    ('#e8beb0',[(15,15),(24,4),(29,3),(23,10),(21,14),(18,18)]),
    ('#fa4a55',[(18,13),(23,7),(27,5),(25,10),(20,15)]),
    ('#ffb49d',[(22,10),(25,7),(27,6),(24,10)])],True)
