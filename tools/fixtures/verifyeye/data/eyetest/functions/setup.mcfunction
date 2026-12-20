tag @s add readyEye
gamerule doDaylightCycle false
gamerule doMobSpawning false
gamerule doWeatherCycle false
gamerule sendCommandFeedback false
weather clear
difficulty normal
time set midnight
fill -55 63 -55 55 63 55 minecraft:smooth_stone
tp @s 0.5 64 12.5 180 -25
gamemode survival @s
effect clear @s
effect give @s minecraft:night_vision infinite 0 true
effect give @s minecraft:regeneration infinite 1 true
effect give @s minecraft:saturation infinite 0 true
clear @s
item replace entity @s weapon.mainhand with riftstrata:suspicious_lens
item replace entity @s armor.head with minecraft:diamond_helmet{Enchantments:[{id:"minecraft:thorns",lvl:3s},{id:"minecraft:unbreaking",lvl:3s}]}
item replace entity @s armor.chest with minecraft:diamond_chestplate{Enchantments:[{id:"minecraft:thorns",lvl:3s},{id:"minecraft:unbreaking",lvl:3s}]}
item replace entity @s armor.legs with minecraft:diamond_leggings{Enchantments:[{id:"minecraft:thorns",lvl:3s},{id:"minecraft:unbreaking",lvl:3s}]}
item replace entity @s armor.feet with minecraft:diamond_boots{Enchantments:[{id:"minecraft:thorns",lvl:3s},{id:"minecraft:unbreaking",lvl:3s}]}
say RIFT_READY
