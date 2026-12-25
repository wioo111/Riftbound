execute store success storage badlands_test:test placed byte 1 run place template badlands_test:c1_3_1 32 96 96
execute if data storage badlands_test:test {placed:1b} run schedule function badlands_test:stage/p72 3t replace
