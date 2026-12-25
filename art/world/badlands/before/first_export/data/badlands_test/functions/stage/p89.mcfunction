execute store success storage badlands_test:test placed byte 1 run place template badlands_test:c5_5_1 160 96 160
execute if data storage badlands_test:test {placed:1b} run schedule function badlands_test:stage/p90 3t replace
