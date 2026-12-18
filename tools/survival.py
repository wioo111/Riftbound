"""Item sprites, translations and 1.20.1 data pack resources."""
from PIL import Image, ImageDraw
from rig import ASSETS,save
import json

def data(path, obj):
    p=ASSETS.parents[1]/'data/riftbound'/(path+'.json')
    p.parent.mkdir(exist_ok=True,parents=True)
    p.write_text(json.dumps(obj,indent=2,ensure_ascii=False)+'\n',encoding='utf8')

def sprite(name, shapes):
    img=Image.new('RGBA',(32,32))
    d=ImageDraw.Draw(img)
    for color,points in shapes:
        d.polygon(points,fill='#'+color)
    p=ASSETS/'textures/item'/(name+'.png')
    p.parent.mkdir(exist_ok=True,parents=True)
    img.save(p)
    parent='handheld' if name=='rimeblade' else 'generated'
    save('models/item/'+name+'.json',dict(parent='minecraft:item/'+parent,textures=dict(layer0='riftbound:item/'+name)))

gem=[('19243c',[(16,3),(26,12),(23,21),(16,29),(8,22),(5,12)]),
     ('41659d',[(16,5),(24,12),(21,20),(16,27),(10,21),(7,12)]),
     ('75eeff',[(16,5),(24,12),(16,15),(7,12)]),
     ('3683c1',[(7,12),(16,15),(16,27)]),
     ('cafaff',[(16,8),(20,14),(16,22),(12,14)]),
     ('ffffff',[(16,8),(16,16),(12,14)])]
sprite('glacier_heart',gem)
sprite('frost_sigil',[('172b45',[(16,0),(31,15),(16,31),(0,15)]),
    ('d4a259',[(16,2),(29,15),(16,29),(2,15)]),
    ('273755',[(16,5),(26,15),(16,26),(5,15)])]+gem[2:])
sprite('rimeblade',[('15243c',[(1,27),(10,18),(6,12),(13,15),(25,3),(31,1),(29,8),(17,20),(20,26),(14,22),(5,31),(1,31)]),
    ('835739',[(3,28),(12,18),(15,20),(4,30)]),
    ('348dcc',[(12,17),(25,4),(30,2),(28,7),(15,20)]),
    ('97f4ff',[(12,17),(25,4),(30,2),(14,18)]),
    ('ffffff',[(16,14),(25,4),(30,2)]),
    ('dcb268',[(7,14),(15,17),(18,24),(13,20)]),
    ('65eafd',[(11,18),(13,16),(15,18),(13,20)]),
    ('83e4ff',[(2,28),(4,27),(5,29),(2,30)])])
for lang,strings in {
    'zh_cn':['霜岩守卫','霜岩守卫刷怪蛋','霜岩印记','冰川之心','凛冬裂刃','破冰者','首次击败霜岩守卫','需要开阔地面，且附近没有其他守卫'],
    'en_us':['Froststone Guardian','Froststone Guardian Spawn Egg','Frost Sigil','Glacier Heart','Rimeblade','Icebreaker','Defeat a Froststone Guardian','Clear the area and move away from other guardians']
}.items():
    keys=['entity.riftbound.froststone_guardian','item.riftbound.froststone_guardian_spawn_egg',
          'item.riftbound.frost_sigil','item.riftbound.glacier_heart','item.riftbound.rimeblade',
          'riftbound.kill.title','riftbound.kill.description','riftbound.blocked']
    texts=dict(zip(keys,strings))
    texts['riftbound.sigil.hint']='在开阔地面使用，召唤霜岩守卫' if lang=='zh_cn' else 'Use on open ground to summon a Froststone Guardian'
    texts['riftbound.blade.hint']='右键释放霜风，减速前方敌人 3 秒，冷却 5 秒' if lang=='zh_cn' else 'Use to chill enemies ahead for 3s. Cooldown 5s.'
    save('lang/'+lang+'.json',texts)

def recipe(name,pattern,items):
    data('recipes/'+name,dict(type='minecraft:crafting_shaped',pattern=pattern,
        key={k:dict(item=v) for k,v in items.items()}, result=dict(item='riftbound:'+name)))

recipe('frost_sigil',[' S ','IAI',' S '],{'I':'minecraft:iron_ingot','S':'minecraft:snow_block','A':'minecraft:amethyst_shard'})
recipe('rimeblade',['  H',' D ','S  '],{'H':'riftbound:glacier_heart','D':'minecraft:diamond','S':'minecraft:stick'})
data('loot_tables/entities/froststone_guardian',dict(type='minecraft:entity',pools=[
    dict(rolls=1,conditions=[dict(condition='minecraft:killed_by_player')],
         entries=[dict(type='minecraft:item',name='riftbound:glacier_heart')])]))
data('advancements/icebreaker',dict(parent='minecraft:adventure/root',display=dict(
    icon=dict(item='riftbound:glacier_heart'),title=dict(translate='riftbound.kill.title'),
    description=dict(translate='riftbound.kill.description'),frame='challenge',show_toast=True,announce_to_chat=True,hidden=True),
    criteria=dict(kill=dict(trigger='minecraft:player_killed_entity',conditions=dict(entity=dict(type='riftbound:froststone_guardian')))),
    rewards=dict(recipes=['riftbound:rimeblade'])))
data('advancements/sigil_recipe',dict(criteria=dict(find=dict(trigger='minecraft:inventory_changed',
    conditions=dict(items=[dict(items=['minecraft:amethyst_shard'])]))),rewards=dict(recipes=['riftbound:frost_sigil'])))
