execute store success storage badlands_test:test placed byte 1 run place template badlands_test:c4_0_1 128 96 0
execute if data storage badlands_test:test {placed:1b} run schedule function badlands_test:stage/p54 3t replace
