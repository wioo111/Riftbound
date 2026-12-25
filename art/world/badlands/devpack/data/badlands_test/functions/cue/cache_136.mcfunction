execute if data storage badlands_test:test active in minecraft:overworld run execute positioned 94.5 73.5 14.5 run playsound badlands_test:chain ambient @a[gamemode=survival,distance=..25] ~ ~ ~ 1.6 1
execute if data storage badlands_test:test active in minecraft:overworld run execute if block 94 75 11 minecraft:candle[candles=3,lit=false] run function badlands_test:effect/cache136
