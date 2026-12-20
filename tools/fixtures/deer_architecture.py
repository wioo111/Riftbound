"""Install an opt-in architecture scenario in a disposable, marked Forge instance."""

from pathlib import Path
import sys


instance = Path(sys.argv[1]).resolve()
assert (instance / "winter.lab").is_file()
world = instance / "saves" / "Milestone"
assert (world / "level.dat").is_file()
pack = world / "datapacks" / "deer_architecture"


def write(name, content):
    path = pack / name
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(content.strip() + "\n", encoding="utf-8")


def function(name, content):
    write(f"data/deerlab/functions/{name}.mcfunction", content)


live = "@e[type=riftstrata:deerclops,nbt={Corpse:0b},limit=1]"
body = "@e[type=riftstrata:deerclops,nbt={Corpse:1b},limit=1]"
revived = "@e[type=riftstrata:deerclops,nbt={Revived:1b},limit=1]"
natural = "@e[type=riftstrata:deerclops,nbt={Corpse:0b,WinterEvent:1b}]"
write("pack.mcmeta", '{"pack":{"pack_format":15,"description":"Disposable deer architecture scenario"}}')
for event in ("load", "tick"):
    write(f"data/minecraft/tags/functions/{event}.json", f'{{"values":["deerlab:{event}"]}}')

function("load", "scoreboard objectives add deerlab dummy")
function("setup", """
tag @s add deer_architecture
gamerule doDaylightCycle false
gamerule doWeatherCycle false
gamerule doMobSpawning false
gamerule mobGriefing false
gamerule sendCommandFeedback true
gamerule doImmediateRespawn true
difficulty normal
time set midnight
weather clear
fill -48 63 -48 48 63 48 snow_block
fill -32 64 -32 32 70 32 air
fillbiome -12 60 -12 12 76 12 minecraft:snowy_plains
setblock 2 64 2 chest
setblock 3 64 2 oak_fence
tp @s 0.5 64 0.5 0 12
gamemode survival @s
effect give @s regeneration infinite 1 true
effect give @s resistance infinite 2 true
item replace entity @s armor.feet with leather_boots
item replace entity @s weapon.mainhand with minecraft:amethyst_shard 2
scoreboard players set #global deerlab 0
scoreboard players set #combat deerlab 0
say DEERLAB_READY
""")
function("tick", f"""
execute as @a[tag=!deer_architecture] at @s run function deerlab:setup
execute if entity @p[tag=deer_architecture] run scoreboard players add #global deerlab 1
execute if score #combat deerlab matches ..120 run tp @p 0.5 64 0.5 0 12
execute if score #global deerlab matches 20 run gamerule doMobSpawning true
execute if score #global deerlab matches 220 unless entity {live} run say CLEAR_NO_INVASION
execute if score #global deerlab matches 230 run weather rain 9999
execute if score #global deerlab matches 240 at @p if biome ~ ~ ~ minecraft:snowy_plains run say SNOW_BIOME
execute if entity {natural} run scoreboard players add #combat deerlab 1
execute if score #combat deerlab matches 1 run say SNOW_INVASION
execute if score #combat deerlab matches 1 run tp {live} 0.5 64 5.5 180 0
execute if score #combat deerlab matches 50 run data merge entity {live} {{Health:60.0f}}
execute if score #combat deerlab matches 115 if entity @e[type=riftstrata:deerclops,nbt={{Enraged:1b}}] run say RAGE
execute if score #combat deerlab matches 118 if block 2 64 2 chest if block 3 64 2 oak_fence run say RULE_PROTECTED
execute if score #combat deerlab matches 120 as @p at @s run damage {live} 300 minecraft:player_attack by @s
execute if score #combat deerlab matches 120 run scoreboard players set #combat deerlab 121
execute if score #combat deerlab matches 121 if entity {body} run function deerlab:body
execute if score #combat deerlab matches 122 if entity {revived} run function deerlab:revived
""")
function("body", f"""
scoreboard players set #combat deerlab 122
tp {body} 0.5 64 3.0 180 0
tp @p 0.5 64 0.5 0 12
data get entity {body} UUID
execute if entity @p[advancements={{riftstrata:long_winter=true}}] run say FIRST_KILL_ADVANCEMENT
say CRYSTAL_READY
""")
function("revived", f"""
scoreboard players set #combat deerlab 123
data get entity {revived} UUID
data get entity @p SelectedItem
execute unless entity {body} run say CRYSTAL_REVIVED
""")

if "--reload" in sys.argv[2:]:
    function("load", "scoreboard players set #reload deerlab 0")
    function("tick", f"""
execute if entity @p run scoreboard players add #reload deerlab 1
execute if score #reload deerlab matches 10 if entity {revived} unless entity {body} run say REVIVED_RELOAD
execute if score #reload deerlab matches 10 if entity @p[nbt={{SelectedItem:{{id:"minecraft:amethyst_shard",Count:1b}}}}] run say ONE_CRYSTAL_CONSUMED
""")
