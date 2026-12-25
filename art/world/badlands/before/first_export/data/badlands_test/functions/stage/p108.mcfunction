execute store success storage badlands_test:test placed byte 1 run place template badlands_test:c5_1_2 160 128 32
execute if data storage badlands_test:test {placed:1b} run schedule function badlands_test:stage/p109 3t replace
