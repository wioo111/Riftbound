execute if data storage badlands_test:test active in minecraft:overworld run execute if block 94 73 13 minecraft:chain run function badlands_test:effect/cache139
execute if data storage badlands_test:test active in minecraft:overworld run data modify storage badlands_test:test passed.cache set value 1b
execute if data storage badlands_test:test active in minecraft:overworld run data remove storage badlands_test:test pending.cache
