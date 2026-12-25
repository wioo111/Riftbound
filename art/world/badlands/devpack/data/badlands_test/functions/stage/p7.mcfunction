execute store success storage badlands_test:test placed byte 1 run place template badlands_test:c0_1_0 0 64 32
execute if data storage badlands_test:test {placed:1b} run schedule function badlands_test:stage/p8 3t replace
