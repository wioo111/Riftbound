# 可编辑资源

用户提供的 rig.glb 和三张 PNG 存在 [art](../../../art/eye_of_cthulhu/)，许可与署名随 JAR 分发。运行 python -B tools/generate.py 读取高精度网格、采样三角形与 UV，建立 22 根骨骼、2786 个立方体、五条分节触须、独立虹膜和上下颚。Blockbench 可打开 assets/riftbound/geo 下的 eye_of_cthulhu.geo.json，导入同名动画 JSON 与对应 PNG。三套 1024² 主材质各配一张 glowmask。九条动画覆盖待机、飞行、蓄力、冲刺、制动、恢复、转阶段、受击及死亡。
