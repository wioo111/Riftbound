execute store success storage badlands_test:test placed byte 1 run place template badlands_test:c0_5_1 0 96 160
execute if data storage badlands_test:test {placed:1b} run schedule function badlands_test:stage/p85 3t replace
