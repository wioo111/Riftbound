# 可编辑资源

用户提供的 rig.glb 和三张 PNG 存在 [art](../../../art/eye_of_cthulhu/)，许可与署名随 JAR 分发。运行 python -B tools/generate.py 读取高精度网格、采样三角形与 UV，建立 22 根骨骼、2786 个立方体、五条分节触须、独立虹膜和上下颚。Blockbench 可打开 assets/riftstrata/geo 下的 eye_of_cthulhu.geo.json，导入同名动画 JSON 与对应 PNG。三套 1024² 主材质各配一张 glowmask。九条动画覆盖待机、飞行、蓄力、冲刺、制动、恢复、转阶段、受击及死亡。

## 0.15.0 出场

眼球旋正，瞳孔先扩张后收缩，血管回弹。独立片段 `arrival.eye`，30 tick，配套声音 `riftstrata:arrival_eye`（湿润颤音和两次搏动）。沿用本档案的既有模型与骨架。新增关键帧和单声道合成音由 [arrivals.py](../../../tools/arrivals.py) 定义，未引入外部录音或新模型。[玩家指南](../../ARRIVALS_0.15.md)。

## 0.15.1 召唤光效

赤色眼睑张开，金色虹膜向瞳孔收缩。直视巨眼可获得速度 I，持续 7 秒。见[回应召唤](../../SUMMON_EFFECTS.md)。

## 0.15.2 空间出场

血色外膜分瓣剥落，眼球从内部张开。沿用已有出场骨骼、音效和[回应动作](../../SUMMON_EFFECTS.md)。
