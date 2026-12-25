execute store success storage badlands_test:test placed byte 1 run place template badlands_test:c3_0_2 96 128 0
execute if data storage badlands_test:test {placed:1b} run schedule function badlands_test:stage/p102 3t replace
