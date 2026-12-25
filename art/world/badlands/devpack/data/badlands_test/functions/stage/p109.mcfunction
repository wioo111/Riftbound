execute store success storage badlands_test:test placed byte 1 run place template badlands_test:c6_1_2 192 128 32
execute if data storage badlands_test:test {placed:1b} run schedule function badlands_test:stage/p110 3t replace
