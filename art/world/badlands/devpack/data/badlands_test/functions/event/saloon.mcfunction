data modify storage badlands_test:test pending.saloon set value 1b
execute positioned 99.5 104.5 116.5 run playsound badlands_test:creak ambient @a[gamemode=survival,distance=..25] ~ ~ ~ 1.6 1
schedule function badlands_test:cue/saloon_13 13t replace
schedule function badlands_test:cue/saloon_19 19t replace
schedule function badlands_test:cue/saloon_28 28t replace
schedule function badlands_test:cue/saloon_52 52t replace
