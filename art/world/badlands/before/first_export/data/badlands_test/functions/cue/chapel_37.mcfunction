execute if data storage badlands_test:test active in minecraft:overworld run function badlands_test:spawn/chapel
execute if data storage badlands_test:test active in minecraft:overworld run data modify storage badlands_test:test passed.chapel set value 1b
execute if data storage badlands_test:test active in minecraft:overworld run data remove storage badlands_test:test pending.chapel
