execute as @a[tag=!wormready] at @s run function wormtest:setup
execute if entity @e[type=riftstrata:eater_segment] run scoreboard players add #t rw 1
execute store result score #n rw if entity @e[type=riftstrata:eater_segment]
execute store result score #s rw if entity @e[type=riftstrata:vile_spit]
execute store result score #hp rw run data get entity @p Health 10
execute if entity @e[type=riftstrata:eater_segment] run scoreboard players add #d rw 1
execute if score #d rw matches 40.. run tellraw @a ["WORM t=",{"score":{"name":"#t","objective":"rw"}}," parts=",{"score":{"name":"#n","objective":"rw"}}," spit=",{"score":{"name":"#s","objective":"rw"}}," hp10=",{"score":{"name":"#hp","objective":"rw"}}]
execute if score #d rw matches 40.. run scoreboard players set #d rw 0
execute as @a at @s if entity @e[type=riftstrata:eater_segment,nbt={WormRole:1}] run tp @s ~ ~ ~ facing entity @e[type=riftstrata:eater_segment,nbt={WormRole:1},sort=nearest,limit=1] eyes
execute if score #t rw matches 1..300 if entity @e[type=riftstrata:eater_segment,nbt={Locked:1b}] as @a[tag=!moved] run tp @s 0.5 64 12.5
execute if score #t rw matches 1..300 if entity @e[type=riftstrata:eater_segment,nbt={Locked:1b}] run tag @a add moved
execute if score #t rw matches 40.. if entity @e[type=riftstrata:vile_spit] as @a[tag=!deflected] at @s run function wormtest:deflect
execute if score #t rw matches 1 run say WORM_SUMMON
execute if score #t rw matches 65 as @p[tag=moved] run say WORM_EVADE
execute if score #t rw matches 165 run tp @p -11.5 64 0.5
execute if score #t rw matches 245 run tp @p 0.5 64 12.5
execute if score #t rw matches 320 run tp @p 9.5 64 1.5
execute if score #t rw matches 407 run tp @p -4.5 64 -10.5
execute if score #t rw matches 554 run tp @p 2.5 64 12.5
execute if score #t rw matches 635 run tp @p 12.5 64 0.5
execute if score #t rw matches 735 run tp @p -1.5 64 -8.5
execute if score #t rw matches 844 run tp @p -12.5 64 1.5
execute if score #t rw matches 900 run damage @e[type=riftstrata:eater_segment,nbt={WormSlot:1},limit=1] 50 minecraft:player_attack by @p
execute if score #t rw matches 915 run function wormtest:inspect
execute if score #t rw matches 355 run function wormtest:inspect
execute if score #t rw matches 580 run function wormtest:inspect
execute if score #t rw matches 750 run function wormtest:inspect
execute if score #t rw matches 340 run damage @e[type=riftstrata:eater_segment,nbt={WormSlot:33},limit=1] 50 minecraft:player_attack by @p
execute if score #t rw matches 560 run damage @e[type=riftstrata:eater_segment,nbt={WormSlot:52},limit=1] 50 minecraft:player_attack by @p
execute if score #t rw matches 960 run execute as @e[type=riftstrata:eater_segment] run damage @s 50 minecraft:player_attack by @p
execute as @a[tag=!gotworm,advancements={riftstrata:last_link=true},nbt={Inventory:[{id:"riftstrata:shadow_scale",Count:9b}]}] run say WORM_PICKUP
tag @a[advancements={riftstrata:last_link=true},nbt={Inventory:[{id:"riftstrata:shadow_scale",Count:9b}]}] add gotworm
