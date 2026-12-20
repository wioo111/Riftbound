# 毁灭者：可编辑模型、纹理、动作与许可

用户参考 GLB SHA-256 84e151b47d539fd787fa892eeedc0ab721208ed5f0a81a800f1519d0af1a9208；GLB 2.0、1,986 节点、741 网格、8,892 三角面、1 材质、1 图像、0 骨骼、0 动画。仅检查指定 GLB 和 ZIP 白名单的 `source/model.gltf`、`textures/gltf_embedded_0.png`。局部组 `HEAD_13` 平移 (0,1,28.8125)，`TAIL_24` (0,0,88.25)，总节组 `SEGMANTS_1_80_1239` (0,0,29.5625)。两组分别组织 41–80 与 1–40。仅用于识别头、节、尾与灯位意义。原始文件版权未写入元数据；找到 [GGend 的同名 Sketchfab 候选](https://sketchfab.com/3d-models/the-destroyer-2576e274f05f4668bf2b8519d6789348)，但来源页当前没有核实到与供样同源，不能采用聚合目录展示的 CC-BY 作为这组文件的许可。仓库不含其网格、顶点、UV、原始像素、压缩包或游戏素材。

`tools/bosses/the_destroyer.py` 生成头、中段、尾和探测怪各一份 Bedrock 可编辑方块几何。使用自建板甲轮廓、关节、灯罩与三套状态纹理。以 GeckoLib 的 aim 骨骼应用每段三维俯仰，轮廓、下颚、背鳍和灯罩分骨；动画含行进、蓄力、受击、破坏动作。无地面步态，原因是钻地及浮空的机械运动。颜色：常亮红、蓄力橘、已释放深蓝灰；探测怪粉色透镜。声音来自 Minecraft 原版事件，未打包外部声音。Blockbench 导入四份 `geo/the_destroyer_*.geo.json`、贴图 `textures/entity/the_destroyer.png`、动作 `animations/the_destroyer.animation.json` 即可编辑；改生成器后用 `python tools/generate.py` 重建。实际视角、遮挡和帧时间仍需实机检查，未将静态 PNG 视为完成实机验收。

## 0.15.0 出场

机关头钻出，装甲错位锁定，脊刺与信号灯启动。独立片段 `arrival.machine`，40 tick，配套声音 `riftstrata:arrival_machine`（逐级齿轮和放电）。沿用本档案的既有模型与骨架。新增关键帧和单声道合成音由 [arrivals.py](../../../tools/arrivals.py) 定义，未引入外部录音或新模型。[玩家指南](../../ARRIVALS_0.15.md)。

## 0.15.1 召唤光效

分段线圈反转，电弧沿外缘跳动。保持潜行可获得急迫 I，持续 12 秒。见[回应召唤](../../SUMMON_EFFECTS.md)。

## 0.15.2 空间出场

机头顶开地表，石屑和火星留在钻孔周围。沿用已有出场骨骼、音效和[回应动作](../../SUMMON_EFFECTS.md)。
