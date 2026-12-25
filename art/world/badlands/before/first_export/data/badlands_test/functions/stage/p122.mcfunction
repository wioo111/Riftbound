execute store success storage badlands_test:test placed byte 1 run place template badlands_test:c6_5_2 192 128 160
execute if data storage badlands_test:test {placed:1b} run schedule function badlands_test:stage/p123 3t replace
