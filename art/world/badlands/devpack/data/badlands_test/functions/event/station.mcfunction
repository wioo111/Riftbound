data modify storage badlands_test:test pending.station set value 1b
execute positioned 106.5 107.5 60.5 run playsound badlands_test:wind ambient @a[gamemode=survival,distance=..33] ~ ~ ~ 2.1 1
schedule function badlands_test:cue/station_15 15t replace
schedule function badlands_test:cue/station_32 32t replace
