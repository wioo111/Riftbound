execute store success storage badlands_test:test placed byte 1 run place template badlands_test:c6_4_2 192 128 128
execute if data storage badlands_test:test {placed:1b} run schedule function badlands_test:stage/p120 3t replace
