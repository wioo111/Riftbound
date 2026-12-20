# 可编辑资源与打印模型适配

本地来源见 [调研](research.md)。安装 NumPy、SciPy、Pillow 后执行 `python tools/measure_deer.py <zip路径>`。脚本跳过 Base，按共享顶点构图拆分两臂两腿，在被 Git 忽略的 .local/deer.png 输出正交检查图。毫米计，原打印坐标 Z 向上，口鼻向 −Y，肢体分别平放。正面画面从左到右对应原件 X 递增，按画面顺序标 L/R。

|文件|三角面数|实测外包尺寸 mm|
|---|---:|---|
|Body|3884008|119.50 × 100.58 × 115.72（抽样）|
|Head|689802|143.18 × 75.84 × 122.08（抽样）|
|Harms|331244|28.92 × 36.24 × 50.47 与 28.48 × 37.72 × 52.09|
|Legs|206590|22.46 × 28.74 × 31.59 与 20.36 × 29.75 × 31.76|
|Base|1013382|排除展示台|

打印件没有关节。依据肩宽、脚尖方向、躯干前上方颈接头和头部后倾鹿角独立装配，缩短后倾幅度、拉长前臂便于读招。Bedrock 前方 −Z，Y 向上，16 单位/格。髋 (0,16,0)，肩 (±21,51,0)，肘 (±26,37,−4)，腕 (±30,24,−10)，膝 (±10,10,1)，踝 (±10,4,0)，头 (0,63,−18)，角根 (±7,74,−19)。体积毛束逐层收尖，单独的眼睑、瞳孔、下颌、前爪和蹄部。模型含角高约 6.7 格，主体碰撞 2.65 × 4.35，角尖不参与碰撞。

`python tools/generate.py` 重建资源，无须商业素材。生成器 [deerclops.py](../../../tools/bosses/deerclops.py) 与 [survival.py](../../../tools/survival.py)。Blockbench 打开 [几何](../../../src/main/resources/assets/riftstrata/geo/deerclops.geo.json)，导入 [动作](../../../src/main/resources/assets/riftstrata/animations/deerclops.animation.json) 和 [像素图集](../../../src/main/resources/assets/riftstrata/textures/entity/deerclops.png)。26 骨、938 个方块，独立 1024² UV 图集，虹膜与眼部高光有 glowmask。17 条动作含躯干待机、呼吸、眨眼、观察、走、转、吼、挥、砸、拆、受击、死亡、尸体、晶体复活、投晶、双臂砸出冰裂与低头回旋扫角。原版监守者、劫掠兽与玻璃音效。尸体复用实体类型，关闭 AI，独立保持倒地姿势。晶体形态使用 deerclops_crystal.png 与独立发光层，左右背晶随存量显示。

首轮尖角断缝与抬臂反向已改为沿折线连续体素与统一俯仰转换。见[视角检查日志](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.6.0/views.log)和[森林场景日志](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.6.0/forest.log)。三维近战仍有视野遮挡。

## 0.15.0 出场

交替踏步，转头抬颈，张口扬臂。独立片段 `arrival.deer`，42 tick，配套声音 `riftstrata:arrival_deer`（踩雪与分层低吼）。沿用本档案的既有模型与骨架。新增关键帧和单声道合成音由 [arrivals.py](../../../tools/arrivals.py) 定义，未引入外部录音或新模型。[玩家指南](../../ARRIVALS_0.15.md)。

## 0.15.1 召唤光效

紫白色光枝从两侧长成鹿角。保持潜行可获得速度 I，持续 8 秒。见[回应召唤](../../SUMMON_EFFECTS.md)。

## 0.15.2 空间出场

巨鹿踏出旋雪，脚边溅起碎雪。沿用已有出场骨骼、音效和[回应动作](../../SUMMON_EFFECTS.md)。
