data modify storage badlands_test:test pending.window set value 1b
execute positioned 95.5 105.5 127.5 run playsound badlands_test:step ambient @a[gamemode=survival,distance=..25] ~ ~ ~ 1.6 1
schedule function badlands_test:cue/window_8 8t replace
schedule function badlands_test:cue/window_14 14t replace
schedule function badlands_test:cue/window_38 38t replace
