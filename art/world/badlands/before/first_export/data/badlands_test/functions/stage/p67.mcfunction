execute store success storage badlands_test:test placed byte 1 run place template badlands_test:c4_2_1 128 96 64
execute if data storage badlands_test:test {placed:1b} run schedule function badlands_test:stage/p68 3t replace
