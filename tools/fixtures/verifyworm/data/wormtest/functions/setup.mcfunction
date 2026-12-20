tag @s add wormready
gamerule doDaylightCycle false
gamerule doMobSpawning false
gamerule doWeatherCycle false
gamerule sendCommandFeedback false
weather clear
difficulty hard
time set noon
fill -55 63 -55 55 63 55 minecraft:smooth_stone
fill -23 52 -23 23 62 23 minecraft:stone
tp @s 0.5 64 0.5 180 4
gamemode survival @s
effect clear @s
effect give @s minecraft:regeneration infinite 2 true
effect give @s minecraft:resistance infinite 3 true
effect give @s minecraft:instant_health 1 3 true
effect give @s minecraft:saturation infinite 0 true
clear @s
item replace entity @s weapon.mainhand with riftstrata:worm_food 2
item replace entity @s armor.chest with minecraft:iron_chestplate
item replace entity @s armor.legs with minecraft:iron_leggings
say WORM_READY
