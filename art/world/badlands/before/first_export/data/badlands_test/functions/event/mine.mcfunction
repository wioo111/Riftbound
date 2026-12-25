data modify storage badlands_test:test pending.mine set value 1b
execute positioned 100.5 81.5 84.5 run playsound badlands_test:stone ambient @a[gamemode=survival,distance=..25] ~ ~ ~ 1.6 1
schedule function badlands_test:cue/mine_28 28t replace
schedule function badlands_test:cue/mine_46 46t replace
schedule function badlands_test:cue/mine_49 49t replace
