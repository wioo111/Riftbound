data modify storage badlands_test:test pending.pit set value 1b
execute positioned 131.5 82.5 40.5 run playsound badlands_test:stone ambient @a[gamemode=survival,distance=..25] ~ ~ ~ 1.6 1
schedule function badlands_test:cue/pit_14 14t replace
schedule function badlands_test:cue/pit_30 30t replace
