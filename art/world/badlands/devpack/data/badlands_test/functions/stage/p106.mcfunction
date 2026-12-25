execute store success storage badlands_test:test placed byte 1 run place template badlands_test:c1_1_2 32 128 32
execute if data storage badlands_test:test {placed:1b} run schedule function badlands_test:stage/p107 3t replace
