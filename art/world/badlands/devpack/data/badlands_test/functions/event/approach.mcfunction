data modify storage badlands_test:test pending.approach set value 1b
execute positioned 96.5 102.5 170.5 run playsound badlands_test:wind ambient @a[gamemode=survival,distance=..33] ~ ~ ~ 2.1 1
data modify storage badlands_test:test passed.approach set value 1b
data remove storage badlands_test:test pending.approach
schedule function badlands_test:cue/approach_33 33t replace
schedule function badlands_test:cue/approach_78 78t replace
