execute store success storage badlands_test:test placed byte 1 run place template badlands_test:c0_2_2 0 128 64
execute if data storage badlands_test:test {placed:1b} run schedule function badlands_test:stage/p111 3t replace
