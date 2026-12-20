# 原创资源与模型验收
- 本地参考 GLB：32 nodes、26 meshes、1,683,772 三角面、4 个材质（深灰、深蓝、橙和次级深灰），无图片、skin、animation。SHA-256 `d686371532c59aa0b6f65566322d464de84640c01747c45dcbe768cc200da7a5`。
- 本地压缩包只读取 `source/eidolonwyrm.blend`。未跟踪原包/工程。Blender 2.93 文件头和保存块 DNA 检查：4 Scene Object 记录、3 Mesh、6 Material、6 NodeTree、3 Curve modifier、1 Array modifier；节点含五对 Principled 材质与输出，加世界背景与输出。没有 Armature、AnimData 或 Action 块、没有识别到程序噪声/着色纹理节点。一 Image 数据块不能证明有图像纹理绑定。该检查读取序列化数据，未用 Blender 渲染或评估修改器结果。
- [参考/许可出处与作者](research.md)。参考提供了长而暗色的主体、鳍和色彩方向。成品从零建立块状头颚、尾扇、两侧发光鳃、背板与独立鳍。未复制截图、顶点、UV、贴图、骨架或音效。
- 可编辑源 `tools/bosses/eidolon_wyrm.py`；以 Python + Pillow 重生 53 骨、252 方盒、64 独立 UV 片区、7 动作、两套 512×512 像素底图与相应独立透明发光层。Box UV 的正面经过尺寸和边界断言。Blockbench 可打开 `geo/eidolon_wyrm.geo.json`、动画 JSON、对应 PNG。默认计算移动方向，鳍可独立活动，游动/蓄力/啮咬/施法/蜕变/受击/死亡有独立动作。
- 使用原版 Guardian、Drowned 和 Conduit 音色，不分发外部声音。音画预警由服务端技能时序决定，蓝线/橙环相互区分，队友附近也能听见冲击前摇。低粒子应依靠发光鳃和不同音高识别，实测待补。

## 0.15.0 出场

头部侧倾张颚，鳃鳍与前四对侧鳍展开。独立片段 `arrival.abyss`，40 tick，配套声音 `riftstrata:arrival_abyss`（深水低频长吟）。沿用本档案的既有模型与骨架。新增关键帧和单声道合成音由 [arrivals.py](../../../tools/arrivals.py) 定义，未引入外部录音或新模型。[玩家指南](../../ARRIVALS_0.15.md)。

## 0.15.1 召唤光效

五道蓝紫潮流绕身上升。头部潜入水下可获得海豚的恩惠 I，持续 10 秒。见[回应召唤](../../SUMMON_EFFECTS.md)。

## 0.15.2 空间出场

龙头从深水抬起，躯干各节依次上浮。沿用已有出场骨骼、音效和[回应动作](../../SUMMON_EFFECTS.md)。
