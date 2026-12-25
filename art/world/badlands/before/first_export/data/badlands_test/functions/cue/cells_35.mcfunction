execute if data storage badlands_test:test active in minecraft:overworld run function badlands_test:spawn/cells
execute if data storage badlands_test:test active in minecraft:overworld run data modify storage badlands_test:test passed.cells set value 1b
execute if data storage badlands_test:test active in minecraft:overworld run data remove storage badlands_test:test pending.cells
