data modify storage badlands_test:test pending.cache set value 1b
execute positioned 110.5 74.5 8.5 run playsound badlands_test:latch ambient @a[gamemode=survival,distance=..25] ~ ~ ~ 1.6 1
schedule function badlands_test:cue/cache_9 9t replace
schedule function badlands_test:cue/cache_30 30t replace
schedule function badlands_test:cue/cache_45 45t replace
