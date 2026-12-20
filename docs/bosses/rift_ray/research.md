# 裂隙鳐 · 调研档案

这是基于 0.3.0 交付记录和已有工作区的回填。仓库保留了候选方案、试验和复测的部分依据；原始联网来源清单目前缺档。

| 依据 | 结论与应用 |
| --- | --- |
| [原型和完整报告](../../../TEST_REPORT.md) | 先在真实客户端验证巡航、锁定、俯冲、制动和剑击，再接入蜕变与调位连冲 |
| [0.3.0 任务记录](https://github.com/wioo111/Riftstrata/issues/2) | 可追溯的开发任务与版本范围 |
| [改动前后证据](https://github.com/wioo111/Riftstrata/tree/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.3.0) | 俯冲沿实际航迹检测，回转扩大离身距离，避免盾挡后同段再背击 |
| [飞行实现](../../../src/main/java/dev/riftstrata/combat/RayFlight.java) | 三维航点、阻挡截断和碰撞扫掠适配方块地形 |
| [生成器](../../../tools/bosses/rift_ray.py) 与 [音频生成](../../../tools/ray_audio.py) | 原创几何、像素图集、骨骼动作及合成音效，当前记录无外部美术或采样 |

新增机制前，按 [项目调研流程](../../BOSS_DEVELOPMENT.md) 记录可验证来源、技术适配和材料授权。
