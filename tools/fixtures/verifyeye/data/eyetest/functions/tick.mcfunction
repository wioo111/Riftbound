execute as @a[tag=!readyEye] at @s run function eyetest:setup
execute as @a[tag=readyEye,tag=!fightEye,gamemode=survival] if entity @e[type=riftstrata:eye_of_cthulhu] run say RIFT_SURVIVAL_SUMMON
execute if entity @e[type=riftstrata:eye_of_cthulhu] run tag @a add fightEye
execute as @a at @s if entity @e[type=riftstrata:eye_of_cthulhu] run tp @s ~ ~ ~ facing entity @e[type=riftstrata:eye_of_cthulhu,sort=nearest,limit=1] eyes
execute if entity @e[type=riftstrata:eye_of_cthulhu] run scoreboard players add #ticks rbEye 1
execute store result score #hp rbEye run data get entity @e[type=riftstrata:eye_of_cthulhu,limit=1] Health
execute if score #ticks rbEye matches 100.. run tellraw @a ["RIFT_HP ",{"score":{"name":"#hp","objective":"rbEye"}}]
execute if score #ticks rbEye matches 100.. run scoreboard players set #ticks rbEye 0
execute as @a[tag=fightEye,tag=!pickupEye] at @s if entity @e[type=item,nbt={Item:{id:"riftstrata:night_iris"}}] run tp @s @e[type=item,nbt={Item:{id:"riftstrata:night_iris"}},limit=1]
execute as @a[tag=fightEye,tag=!pickupEye,advancements={riftstrata:end_gaze=true},nbt={Inventory:[{id:"riftstrata:night_iris"}]}] run say RIFT_PICKUP_ADV
tag @a[tag=fightEye,advancements={riftstrata:end_gaze=true},nbt={Inventory:[{id:"riftstrata:night_iris"}]}] add pickupEye
