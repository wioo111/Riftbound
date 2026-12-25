data modify storage badlands_test:test pending.chapel set value 1b
execute positioned 61.5 113.5 76.5 run playsound badlands_test:creak ambient @a[gamemode=survival,distance=..25] ~ ~ ~ 1.6 1
schedule function badlands_test:cue/chapel_16 16t replace
schedule function badlands_test:cue/chapel_37 37t replace
schedule function badlands_test:cue/chapel_54 54t replace
