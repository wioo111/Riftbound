data modify storage badlands_test:test pending.hall set value 1b
execute positioned 105.5 71.5 18.5 run playsound badlands_test:drip ambient @a[gamemode=survival,distance=..25] ~ ~ ~ 1.6 1
schedule function badlands_test:cue/hall_18 18t replace
schedule function badlands_test:cue/hall_35 35t replace
schedule function badlands_test:cue/hall_44 44t replace
schedule function badlands_test:cue/hall_57 57t replace
