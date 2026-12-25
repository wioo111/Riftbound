execute store success storage badlands_test:test placed byte 1 run place template badlands_test:c6_0_0 192 64 0
execute if data storage badlands_test:test {placed:1b} run schedule function badlands_test:stage/p7 3t replace
