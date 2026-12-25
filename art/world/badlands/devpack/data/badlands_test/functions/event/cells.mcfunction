data modify storage badlands_test:test pending.cells set value 1b
execute positioned 130.5 91.5 103.5 run playsound badlands_test:chain ambient @a[gamemode=survival,distance=..25] ~ ~ ~ 1.6 1
schedule function badlands_test:cue/cells_13 13t replace
schedule function badlands_test:cue/cells_22 22t replace
schedule function badlands_test:cue/cells_35 35t replace
schedule function badlands_test:cue/cells_44 44t replace
