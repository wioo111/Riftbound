execute if data storage badlands_test:test active in minecraft:overworld run execute positioned 110.5 71.5 23.5 run playsound badlands_test:step ambient @a[gamemode=survival,distance=..25] ~ ~ ~ 1.6 1
execute if data storage badlands_test:test active in minecraft:overworld run execute if block 94 75 11 minecraft:candle[candles=3,lit=false] run function badlands_test:effect/cache30
execute if data storage badlands_test:test active in minecraft:overworld run data modify storage badlands_test:test passed.cache set value 1b
execute if data storage badlands_test:test active in minecraft:overworld run data remove storage badlands_test:test pending.cache
