data modify storage badlands_test:test pending.court set value 1b
execute positioned 136.5 102.5 96.5 run playsound badlands_test:latch ambient @a[gamemode=survival,distance=..25] ~ ~ ~ 1.6 1
schedule function badlands_test:cue/court_13 13t replace
schedule function badlands_test:cue/court_28 28t replace
