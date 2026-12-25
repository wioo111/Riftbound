execute store success storage badlands_test:test placed byte 1 run place template badlands_test:c2_2_2 64 128 64
execute if data storage badlands_test:test {placed:1b} run schedule function badlands_test:stage/p112 3t replace
