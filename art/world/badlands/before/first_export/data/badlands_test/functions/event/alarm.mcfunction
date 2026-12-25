data modify storage badlands_test:test pending.alarm set value 1b
execute positioned 108.5 100.5 121.5 run playsound badlands_test:bell ambient @a[gamemode=survival,distance=..33] ~ ~ ~ 2.1 1
schedule function badlands_test:cue/alarm_14 14t replace
schedule function badlands_test:cue/alarm_17 17t replace
