execute if data storage badlands_test:test active in minecraft:overworld run function badlands_test:spawn/pit
execute if data storage badlands_test:test active in minecraft:overworld run data modify storage badlands_test:test passed.pit set value 1b
execute if data storage badlands_test:test active in minecraft:overworld run data remove storage badlands_test:test pending.pit
