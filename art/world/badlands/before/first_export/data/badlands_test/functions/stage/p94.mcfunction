execute store success storage badlands_test:test placed byte 1 run place template badlands_test:c3_6_1 96 96 192
execute if data storage badlands_test:test {placed:1b} run schedule function badlands_test:stage/p95 3t replace
