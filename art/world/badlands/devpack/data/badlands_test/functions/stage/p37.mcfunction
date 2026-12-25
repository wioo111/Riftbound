execute store success storage badlands_test:test placed byte 1 run place template badlands_test:c2_5_0 64 64 160
execute if data storage badlands_test:test {placed:1b} run schedule function badlands_test:stage/p38 3t replace
