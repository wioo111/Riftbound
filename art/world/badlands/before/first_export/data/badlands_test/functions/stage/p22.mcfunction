execute store success storage badlands_test:test placed byte 1 run place template badlands_test:c1_3_0 32 64 96
execute if data storage badlands_test:test {placed:1b} run schedule function badlands_test:stage/p23 3t replace
