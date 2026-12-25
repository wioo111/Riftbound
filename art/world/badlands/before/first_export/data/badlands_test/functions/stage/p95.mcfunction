execute store success storage badlands_test:test placed byte 1 run place template badlands_test:c4_6_1 128 96 192
execute if data storage badlands_test:test {placed:1b} run schedule function badlands_test:stage/p96 3t replace
