data modify storage badlands_test:test pending.bridge set value 1b
execute positioned 91.5 106.5 46.5 run playsound badlands_test:creak ambient @a[gamemode=survival,distance=..25] ~ ~ ~ 1.6 1
data modify storage badlands_test:test passed.bridge set value 1b
data remove storage badlands_test:test pending.bridge
schedule function badlands_test:cue/bridge_34 34t replace
schedule function badlands_test:cue/bridge_66 66t replace
