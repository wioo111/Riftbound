execute store success storage badlands_test:test placed byte 1 run place template badlands_test:c5_2_0 160 64 64
execute if data storage badlands_test:test {placed:1b} run schedule function badlands_test:stage/p20 3t replace
