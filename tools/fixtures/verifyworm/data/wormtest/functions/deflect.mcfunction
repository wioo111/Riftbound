damage @e[type=riftstrata:vile_spit,limit=1] 1 minecraft:player_attack by @s
execute unless entity @e[type=riftstrata:vile_spit] run say WORM_DEFLECT
tag @s add deflected
