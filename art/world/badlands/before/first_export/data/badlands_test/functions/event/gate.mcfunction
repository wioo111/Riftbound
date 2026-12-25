data modify storage badlands_test:test pending.gate set value 1b
execute positioned 108.5 104.5 158.5 run playsound badlands_test:creak ambient @a[gamemode=survival,distance=..25] ~ ~ ~ 1.6 1
schedule function badlands_test:cue/gate_15 15t replace
schedule function badlands_test:cue/gate_32 32t replace
schedule function badlands_test:cue/gate_37 37t replace
