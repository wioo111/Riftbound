"""Create a disposable test datapack under the marked instance, never a normal save."""
from pathlib import Path
import sys
root=Path(sys.argv[1])
assert (root/'winter.lab').exists()
pack=root/'saves/Milestone/datapacks/winterlab'
def write(file,content):
    p=pack/file
    p.parent.mkdir(parents=True,exist_ok=True)
    p.write_text(content.strip()+'\n',encoding='utf8')
write('pack.mcmeta','{"pack":{"pack_format":15,"description":"Disposable winter lab"}}')
for name in ['load','tick']:
    write('data/minecraft/tags/functions/'+name+'.json','{"values":["winterlab:'+name+'"]}')
def fn(name,text):write('data/winterlab/functions/'+name+'.mcfunction',text)
fn('load','scoreboard objectives add winter dummy')
fn('setup','''tag @s add winterlab
gamerule doDaylightCycle false
gamerule doWeatherCycle false
gamerule doMobSpawning false
gamerule mobGriefing true
gamerule sendCommandFeedback false
gamerule doImmediateRespawn true
time set noon
weather clear
difficulty normal
fill -55 63 -55 55 63 55 snow_block
fill -40 64 -40 40 67 40 air
kill @e[type=!player]
tp @s 0.5 64 0.5 180 -7
clear @s
gamemode survival @s
effect clear @s
effect give @s saturation infinite 0 true
effect give @s instant_health 1 5 true
item replace entity @s armor.chest with iron_chestplate
item replace entity @s armor.head with iron_helmet
item replace entity @s armor.legs with iron_leggings
item replace entity @s armor.feet with iron_boots
item replace entity @s weapon.mainhand with riftstrata:hostile_flare 3
fill -3 64 -6 3 64 -6 oak_fence
setblock 4 64 -6 chest
setblock 5 64 -6 crafting_table
scoreboard players set #t winter 0
say WINTER_READY''')
d='@e[type=riftstrata:deerclops,limit=1]'
lines=['execute as @a[tag=!winterlab] at @s run function winterlab:setup',
    'execute if entity '+d+' run scoreboard players add #t winter 1',
    'execute if entity '+d+' unless score #t winter matches 1800.. run function winterlab:scene']
lines.extend(['execute if score #t winter matches 450.. unless entity '+d+' run scoreboard players add #after winter 1',
'execute if score #after winter matches 2 run say DOWN',
'execute if score #after winter matches 5 as @e[type=item,distance=0..] run tp @s @p',
'execute if score #after winter matches 28 if entity @p[advancements={riftstrata:long_winter=true}] run say ADVANCED',
'execute if score #after winter matches 30 if entity @p[nbt={Inventory:[{id:"riftstrata:deerclops_eyeball"},{id:"minecraft:beef",Count:8b}]}] run say LOOT_OK',
'execute if score #after winter matches 60 run item replace entity @p weapon.mainhand with riftstrata:hostile_flare 2'])
fn('tick','\n'.join(lines))
scene=[]
def at(t,cmd):scene.append(f'execute if score #t winter matches {t} run {cmd}')
at(1,'say ARRIVAL')
at(1,'tp '+d+' 0.5 64 -11.5 0 0')
at(2,'data get entity @p SelectedItem')
at(2,'data get entity '+d+' Camp')
at(3,'item replace entity @p weapon.mainhand with minecraft:iron_sword')
at(242,'item replace entity @p weapon.mainhand with bow')
at(243,'give @p arrow 32')
at(290,'item replace entity @p weapon.mainhand with iron_sword')
at(3,'item replace entity @p weapon.offhand with minecraft:shield')
at(36,'tp @p -10 64 -12 -90 -8')
at(67,'tp @p 0 64 -23 0 -7')
at(95,'tp @p 9 72 -4 135 27')
at(121,'tp @p 0.5 64 0.5 180 -7')
for t in [125,210,300,400,500,600,700,800,900,1000,1200,1400,1600]:
    for cmd in ['data get entity '+d+' Broken','data get entity '+d+' Health','data get entity @p Health','data get entity @p TicksFrozen','data get entity @p Inventory']:
        at(t,cmd)
at(126,'gamerule mobGriefing false')
at(127,'fill -3 64 -6 3 64 -6 oak_fence')
at(130,'tp @p 0.5 64 -0.5 180 -6')
at(215,'execute if block 0 64 -6 oak_fence if block 4 64 -6 chest run say PROTECTED')
at(220,'gamerule mobGriefing true')
at(240,'damage '+d+' 1 minecraft:player_attack by @p')
at(241,'tp @p 0.5 64 -20.5 0 -6')
at(337,'execute at '+d+' run tp @p ~ ~ ~-5 0 -6')
at(440,'execute at '+d+' run tp @p ~ ~ ~-3.8 0 -19')
at('441..1700','execute at '+d+' run tp @p ~ ~ ~-3.8 0 -19')
at(436,'item replace entity @p armor.feet with leather_boots')
at(438,'item replace entity @p weapon.mainhand with diamond_sword')
at(439,'effect give @p instant_health 1 3 true')
at(440,'item replace entity @p armor.chest with diamond_chestplate')
at(441,'item replace entity @p armor.legs with diamond_leggings')
at(442,'item replace entity @p armor.head with diamond_helmet')
at(443,'effect give @p regeneration 60 0 true')
scene.append('execute store result score #r winter run scoreboard players get #t winter')
scene.append('scoreboard players set #step winter 10')
scene.append('scoreboard players operation #r winter %= #step winter')
def nbt(entity,key):return '{"nbt":"'+key+'","entity":"'+entity+'"}'
fields=[nbt(d,k) for k in ['DeerMove','DeerTick','Health','Broken','Pos']]+[nbt('@p',k) for k in ['Health','TicksFrozen','Inventory[{Slot:-106b}].tag.Damage','Pos']]
scene.append('execute if score #r winter matches 0 run tellraw @p ["WIN ",{"score":{"name":"#t","objective":"winter"}}," ", '+', " ",'.join(fields)+']')
fn('scene','\n'.join(scene))

if 'forest' in sys.argv:
    fn('load','scoreboard objectives add forest dummy\nscoreboard objectives add winter dummy')
    fn('setup','''tag @s add forestlab
effect give @s regeneration infinite 3 true
effect give @s resistance infinite 2 true
effect give @s instant_health 1 5 true
item replace entity @s armor.feet with iron_boots
tp @s 0.5 64 0.5 180 -9
fillbiome -20 60 -20 20 72 20 minecraft:forest
fill -3 64 -6 3 64 -6 oak_fence
setblock 4 64 -6 chest
setblock 5 64 -6 crafting_table
item replace entity @s weapon.mainhand with bow
item replace entity @s weapon.offhand with air
give @s arrow 32
gamerule mobGriefing true
say RELOAD'''+''.join(f'''
fill {x} 67 {z} {x+3} 70 {z+3} oak_leaves[persistent=true]
fill {x+1} 64 {z+1} {x+1} 68 {z+1} oak_log''' for x,z in [(-8,-11),(8,-9),(-10,-18),(10,-17),(-3,-19),(3,-21),(-9,-3),(10,-2)]))
    fn('tick','''execute as @a[tag=!forestlab] at @s run function winterlab:setup
execute if entity '''+d+''' run scoreboard players add #t forest 1
execute if entity '''+d+''' run function winterlab:scene''')
    scene=[]
    at(1,'tp '+d+' 0.5 64 -12.5 0 0')
    at(1,'say RESUMED')
    at(5,'execute if entity @p[advancements={riftstrata:long_winter=true},nbt={Inventory:[{id:"riftstrata:deerclops_eyeball"}]}] run say RETAINED')
    at(45,'tp @p -11 64 -12 -90 -8')
    at(70,'tp @p 0 64 -17 0 -13')
    at(87,'tp @p 9 71 -4 131 20')
    at('88..122','tp @p 9 71 -4 131 20')
    at(123,'tp @p 0.5 64 0.5 180 -7')
    at(125,'execute if block 0 64 -6 oak_fence if block 4 64 -6 chest run say FENCES_DISABLED')
    at(126,'fill -3 64 -6 3 64 -6 air')
    at(130,'tp '+d+' 0.5 64 -13.5 0 0')
    at(165,'tp '+d+' 0.5 64 -12.5 0 0')
    at(205,'tp '+d+' 0.5 64 -10.5 0 0')
    at(250,'item replace entity @p weapon.mainhand with iron_sword')
    at('250..570','execute at '+d+' run tp @p ~ ~ ~4 180 -19')
    at(430,'item replace entity @p weapon.offhand with riftstrata:eyebrella')
    at(500,'setblock 1 64 0 campfire')
    at(570,'tp @p 0.5 64 3.5 180 -8')
    at(571,'tp '+d+' 0.5 64 -10.5 0 0')
    for i,(name,x) in enumerate([('froststone_guardian',-5),('rift_ray',4),('eye_of_cthulhu',-3),('eater_of_worlds',6)]):
        at(580+i,'summon riftstrata:'+name+' '+str(x)+' '+str(69 if i in (1,2) else 64)+' -11')
    at(625,'execute if entity @e[type=riftstrata:froststone_guardian] if entity @e[type=riftstrata:rift_ray] if entity @e[type=riftstrata:eye_of_cthulhu] if entity @e[type=riftstrata:eater_segment] run say FIVE_BOSSES')
    at(815,'say SAVE_ACTIVE')
    scene.append('execute store result score #r winter run scoreboard players get #t forest')
    scene.append('scoreboard players set #step winter 10')
    scene.append('scoreboard players operation #r winter %= #step winter')
    scene.append('execute if score #r winter matches 0 run tellraw @p ["FOREST ",{"score":{"name":"#t","objective":"forest"}}," ", '+', " ",'.join(fields+[nbt(d,"UUID")])+']')
    fn('scene','\n'.join(scene).replace('#t winter','#t forest'))

if 'restore' in sys.argv:
    fn('load','scoreboard objectives add again dummy')
    fn('tick','''execute if entity @p run scoreboard players add #t again 1
execute if entity @p run function winterlab:scene''')
    scene=[]
    at(1,'say ACTIVE_RELOAD')
    at(4,'tellraw @p ["RESTORED ", '+', " ",'.join(fields+[nbt(d,"UUID")])+']')
    at(12,'difficulty peaceful')
    at(25,'clear @p riftstrata:hostile_flare')
    at(25,'clear @p riftstrata:eyebrella')
    at(25,'clear @p bow')
    at(25,'clear @p arrow')
    at(26,'give @p riftstrata:deerclops_eyeball')
    at(26,'give @p minecraft:snow_block')
    at(26,'give @p paper 2')
    at(26,'give @p gunpowder')
    at(26,'give @p redstone')
    at(26,'give @p stick 2')
    at(26,'give @p phantom_membrane 2')
    at(26,'clear @p minecraft:iron_sword')
    at(28,'setblock 0 64 -2 crafting_table')
    at(28,'tp @p 0.5 64 0.5 180 30')
    at(35,'say TABLE')
    at(190,'execute if entity @p[nbt={Inventory:[{id:"riftstrata:hostile_flare"},{id:"riftstrata:eyebrella"}]}] run say CRAFTED')
    at(200,'setblock 0 64 -2 air')
    at(50,'execute unless entity '+d+' run say CLEARED')
    at(62,'difficulty normal')
    at(62,'gamerule doMobSpawning true')
    at(62,'time set 714000')
    at(68,'gamerule mobGriefing false')
    at(69,'fill -3 64 -6 3 64 -6 oak_fence')
    at(70,'summon riftstrata:deerclops 0.5 64 -11.5')
    at(201,'execute if block 0 64 -6 oak_fence if block 4 64 -6 chest run say GRIEF_OFF')
    at(220,'difficulty peaceful')
    at(245,'difficulty normal')
    at(202,'tp @p 0.5 64 0.5 180 -8')

    at(62,'fill -3 64 -6 3 64 -6 oak_fence')
    at(62,'weather rain')
    at(62,'effect give @p night_vision 120 0 true')
    at(205,'item replace entity @p weapon.offhand with riftstrata:eyebrella')
    at(245,'execute if entity @p[nbt={ActiveEffects:[{Id:1}]}] run say RAIN_SPEED')
    at('64..1100','kill @e[type=minecraft:creeper]')
    at(220,'execute unless entity '+d+' run say COOLDOWN')
    at('610..1250','execute if entity '+d+' unless entity @p[tag=arrived] run function winterlab:natural')
    at(275,'say DONE')
    fn('natural','''tag @p add arrived
say NATURAL_ARRIVAL
gamerule doMobSpawning false
gamerule mobGriefing false
tp '''+d+''' 0.5 64 -10.5 0 0''')

    fn('scene','\n'.join(scene).replace('#t winter','#t again'))

if 'gallery' in sys.argv:
    (root/'saves/Milestone/serverconfig/riftstrata-server.toml').write_text('breakStructures = false\nnaturalCooldownTicks = 200\n')
    assert 'forest' in sys.argv
    setup=pack/'data/winterlab/functions/setup.mcfunction'
    setup.write_text('''time set noon
difficulty normal
gamemode survival @s
gamerule doMobSpawning false
gamerule doDaylightCycle false
gamerule sendCommandFeedback false
item replace entity @s armor.head with diamond_helmet
item replace entity @s armor.legs with diamond_leggings
item replace entity @s armor.chest with diamond_chestplate
'''+setup.read_text()+'''
item replace entity @s weapon.mainhand with riftstrata:hostile_flare
say GALLERY_READY
''')
    scene_file=pack/'data/winterlab/functions/scene.mcfunction'
    scene_file.write_text('execute if score #t forest matches 5 run item replace entity @p weapon.mainhand with bow\n'+scene_file.read_text())

if 'duel' in sys.argv:
    fn('load','scoreboard objectives add duel dummy')
    fn('tick','''execute as @a[tag=!winterduel] at @s run function winterlab:setup
execute if entity @p run scoreboard players add #age duel 1
execute if entity @p run function winterlab:scene''')
    fn('setup','''tag @s add winterduel
scoreboard players set #age duel 0
difficulty normal
gamerule doMobSpawning false
gamerule doDaylightCycle false
gamerule doImmediateRespawn false
gamerule mobGriefing true
gamerule sendCommandFeedback false
gamerule naturalRegeneration true
time set noon
weather clear
gamemode survival @s
clear @s
effect clear @s
effect give @s instant_health 1 5 true
effect give @s saturation 1 5 true
item replace entity @s armor.head with iron_helmet
item replace entity @s armor.chest with iron_chestplate
item replace entity @s armor.legs with iron_leggings
item replace entity @s armor.feet with iron_boots
item replace entity @s weapon.offhand with shield
item replace entity @s weapon.mainhand with riftstrata:hostile_flare 2
tp @s 1024.5 64 0.5 180 -12''')
    scene=[]
    at('20..40','fill 965 63 -55 1080 63 55 snow_block')
    at('20..41','tp @p 1024.5 64 0.5 180 -12')
    at(55,'say DUEL_READY')
    at(210,'tp '+d+' 1024.5 64 -10.5 0 0')
    at(211,'item replace entity @p weapon.mainhand with iron_sword')
    at(212,'tellraw @p ["BEFORE ", '+nbt(d,'UUID')+']')
    at(215,'tp @p 0.5 64 0.5 180 -9')
    at(445,'execute unless entity '+d+' run say UNLOADED')
    at(470,'tp @p 1024.5 64 0.5 180 -10')
    at(505,'tellraw @p ["AFTER ", '+nbt(d,'UUID')+']')
    at('470..2500','execute if entity @p[nbt={Health:0.0f}] run say DOWN_PLAYER')
    at('470..2500','execute if entity @e[type=riftstrata:deerclops,nbt={Enraged:1b}] unless entity @p[tag=raged] run function winterlab:rage')
    fn('rage','tag @p add raged\nsay RAGE')
    at('470..2500','execute if entity '+d+' run tellraw @p ["DUEL ", '+', " ",'.join(fields)+']')
    at('550..2500','execute if entity @p[advancements={riftstrata:long_winter=true},tag=!won] run function winterlab:won')
    fn('won','''tag @p add won
say IRON_WIN''')
    fn('scene','\n'.join(scene).replace('#t winter','#age duel'))

if 'crystal' in sys.argv:
    fn('load','scoreboard objectives add frost dummy')
    live='@e[type=riftstrata:deerclops,nbt={Corpse:0b},limit=1]'
    body='@e[type=riftstrata:deerclops,nbt={Corpse:1b},limit=1]'
    crystal='@e[type=riftstrata:deerclops,nbt={Revived:1b},limit=1]'
    fn('setup',"""tag @s add frosttest
scoreboard players set #clock frost 0
gamerule doDaylightCycle false
gamerule doMobSpawning false
gamerule doWeatherCycle false
gamerule mobGriefing true
gamerule sendCommandFeedback false
gamemode survival @s
difficulty normal
clear @s
effect clear @s
effect give @s resistance infinite 3 true
effect give @s regeneration infinite 2 true
effect give @s night_vision infinite 0 true
effect give @s saturation infinite 0 true
time set midnight
weather clear
fill -55 63 -55 55 63 55 snow_block
fill -32 64 -32 32 70 32 air
fillbiome -10 60 -10 10 76 10 minecraft:snowy_plains
tp @s 0.5 64 0.5 180 -8
fill -3 64 -6 3 64 -6 oak_fence
setblock 4 64 -6 chest
item replace entity @s weapon.mainhand with amethyst_shard 2
say SNOW_READY""")
    fn('tick',f"""kill @e[type=minecraft:zombie]
kill @e[type=minecraft:creeper]
kill @e[type=minecraft:skeleton]
kill @e[type=minecraft:spider]
execute as @a[tag=!frosttest] at @s run function winterlab:setup
execute if entity @p run scoreboard players add #clock frost 1
execute if score #clock frost matches 40 run gamerule doMobSpawning true
execute if score #clock frost matches 230 unless entity {live} run say CLEAR_NO_INVASION
execute if score #clock frost matches 240 run weather rain 9999
execute if score #clock frost matches 250 at @p if biome ~ ~ ~ minecraft:snowy_plains run say SNOW_BIOME
execute if entity {live} unless entity {crystal} run scoreboard players add #base frost 1
execute if score #base frost matches 1 run say SNOW_INVASION
execute if score #base frost matches 1 run gamerule doMobSpawning false
execute if score #base frost matches 1 run weather clear
execute if score #base frost matches 1 run tp {live} 0.5 64 -11.5 0 0
execute if score #base frost matches 118 run tellraw @p ["CAMP ",{{"nbt":"Camp","entity":"{live}"}},{{"nbt":"Broken","entity":"{live}"}},{{"nbt":"DeerMove","entity":"{live}"}}]
execute if score #base frost matches 130 if entity @e[type=riftstrata:deerclops,nbt={{Broken:1}}] if block 4 64 -6 chest run say BREAK_SAFE
execute if score #base frost matches 132 run data merge entity {live} {{Health:60.0f}}
execute if score #base frost matches 184 if entity @e[type=riftstrata:deerclops,nbt={{Enraged:1b}}] run say RAGE
execute if score #base frost matches 198 run damage {live} 300 minecraft:player_attack by @p
execute if score #base frost matches 198 run scoreboard players set #base frost 199
execute if entity {body} unless entity @p[tag=shown] run function winterlab:body
execute if entity {crystal} run scoreboard players add #ice frost 1
execute if entity {crystal} run function winterlab:scene
execute if score #ice frost matches 350.. unless entity {crystal} run scoreboard players add #gone frost 1
execute if score #gone frost matches 1 run say CRYSTAL_DOWN
execute if score #gone frost matches 25 unless entity {body} if entity @e[type=item,nbt={{Item:{{id:"minecraft:echo_shard"}}}}] run say CRYSTAL_REWARD""")
    fn('body',f"""tag @p add shown
fill -3 64 -6 3 64 -6 air
tp {body} 0.5 64 -3.0 0 0
tp @p 0.5 64 0.5 180 10
weather clear
time set noon
say CRYSTAL_READY""")
    scene=[]
    at(1,'say REVIVED')
    at(2,'execute if entity @p[nbt={SelectedItem:{id:"minecraft:amethyst_shard",Count:1b}}] run say COST_OK')
    at(65,'tp @p -9.5 64 -4 -90 -9')
    at(86,'tp @p 0.5 64 8.5 180 -7')
    at(2,'tp @p 0.5 64 8.5 180 -7')
    at(3,'item replace entity @p weapon.mainhand with bow')
    at(3,'give @p arrow 32')
    at(170,'tp @p 0.5 64 0.5 180 -14')
    at(250,'item replace entity @p weapon.offhand with riftstrata:eyebrella')
    at(300,'item replace entity @p weapon.mainhand with diamond_sword')
    at('300..1750','execute at '+crystal+' run tp @p ~ ~ ~3.5 180 -16')
    at('340..1750','execute if entity @e[type=riftstrata:deerclops,nbt={Enraged:1b,Revived:1b}] unless entity @p[tag=ice_rage] run function winterlab:ice_rage')
    fn('ice_rage','tag @p add ice_rage\nsay CRYSTAL_RAGE')
    fields=[nbt(crystal,k) for k in ['DeerMove','DeerTick','Health','Shards','Enraged']]+[nbt('@p','TicksFrozen')]
    scene.append('tellraw @p ["ICE ",{"score":{"name":"#ice","objective":"frost"}}," ", '+', " ",'.join(fields)+']')
    fn('scene','\n'.join(scene).replace('#t winter','#ice frost'))

if 'views' in sys.argv:
    fn('load','scoreboard objectives add views dummy')
    fn('tick',"""execute as @a[tag=!winterviews] at @s run function winterlab:setup
execute if entity @p run scoreboard players add #camera views 1
execute if entity @p run function winterlab:scene""")
    fn('setup',"""tag @s add winterviews
scoreboard players set #camera views 0
clear @s
effect clear @s
gamerule doMobSpawning false
gamerule doDaylightCycle false
gamerule mobGriefing false
time set noon
weather clear
difficulty hard
gamemode survival @s
effect give @s resistance infinite 4 true
fill -40 63 -40 40 63 40 snow_block
fill -20 64 -20 20 70 20 air
tp @s 0.5 64 12.5 180 -8
say VIEW_READY""")
    scene=[]
    at(40,'summon riftstrata:deerclops 0.5 64 0.5 {NoAI:1b,Rotation:[0f,0f]}')
    at(108,'tp @p 12.5 64 0.5 90 -8')
    at(168,'tp @p 0.5 64 -11.5 0 -8')
    at('228..287','tp @p -7.5 73 8.5 -135 32')
    at(288,'tp @p 0.5 64 11.5 180 -8')
    at(299,'fill -3 64 5 3 64 5 oak_fence')
    at(300,'data merge entity '+d+' {NoAI:0b,Camp:20544L}')
    at(390,'tp @p 0.5 64 3.5 180 -17')
    at(450,'execute if block 0 64 5 oak_fence run say GRIEF_OFF')
    at(455,'damage '+d+' 500 minecraft:player_attack by @p')
    at(460,'execute as @e[type=item] run tp @s @p')
    at(490,'execute if entity @p[advancements={riftstrata:long_winter=true},nbt={Inventory:[{id:"riftstrata:deerclops_eyeball",Count:1b},{id:"minecraft:beef",Count:8b}]}] run say LOOT_OK')
    at(500,'item replace entity @p weapon.mainhand with riftstrata:hostile_flare 3')
    at(503,'say REPEAT')
    at(530,'execute if entity @p[nbt={SelectedItem:{id:"riftstrata:hostile_flare",Count:2b}}] run say NO_DUPLICATE_COST')
    at(640,'execute if entity @e[type=riftstrata:deerclops,nbt={WinterEvent:1b}] run say REPEAT_OK')
    at(650,'say VIEW_DONE')
    fn('scene','\n'.join(scene).replace('#t winter','#camera views'))
