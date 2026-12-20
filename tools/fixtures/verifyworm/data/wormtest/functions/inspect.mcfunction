execute store result score #h rw if entity @e[type=riftstrata:eater_segment,nbt={WormRole:1}]
execute store result score #b rw if entity @e[type=riftstrata:eater_segment,nbt={WormRole:2}]
execute store result score #tail rw if entity @e[type=riftstrata:eater_segment,nbt={WormRole:3}]
tellraw @a ["CHAIN heads=",{"score":{"name":"#h","objective":"rw"}}," bodies=",{"score":{"name":"#b","objective":"rw"}}," tails=",{"score":{"name":"#tail","objective":"rw"}}]
