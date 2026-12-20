# 霜岩守卫 · 资源

| 资源 | 来源与维护位置 |
| --- | --- |
| 模型、骨架与 UV | [可导入 Blockbench 的几何 JSON](../../../src/main/resources/assets/riftstrata/geo/froststone_guardian.geo.json)，历史检查为 14 骨骼、135 立方体 |
| 材质 | [实体贴图目录](../../../src/main/resources/assets/riftstrata/textures/entity/)，常态、冰甲、觉醒和冰甲觉醒四套图集 |
| 动画 | [GeckoLib 动画 JSON](../../../src/main/resources/assets/riftstrata/animations/froststone_guardian.animation.json)，12 段，含待机、步态、受击、死亡及八种技能动作 |
| 生成源 | [守卫生成器](../../../tools/bosses/froststone_guardian.py)、[骨架与图集工具](../../../tools/rig.py)、[生存资源脚本](../../../tools/survival.py) |
| 声音 | `Encounter` 和 `FrostSigil` 调用原版 SoundEvents |

原创建模、贴图、动作和物品图标由程序生成，项目保留自有资源全部权利。当前资料记录了四套阶段图集，独立发光层和标准正背侧三视图缺少交付证据。[历史实机日志](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.2.0/suite.log)

## 0.15.0 出场

屈膝破冰，抬头点亮核心，双拳落地。独立片段 `arrival.frost`，36 tick，配套声音 `riftstrata:arrival_frost`（冰层碎裂和低沉冲击）。沿用本档案的既有模型与骨架。新增关键帧和单声道合成音由 [arrivals.py](../../../tools/arrivals.py) 定义，未引入外部录音或新模型。[玩家指南](../../ARRIVALS_0.15.md)。

## 0.15.1 召唤光效

冰棱破土，霜环向外扩散。保持潜行可获得抗性提升 I，持续 5 秒。见[回应召唤](../../SUMMON_EFFECTS.md)。

## 0.15.2 空间出场

冰壳包住躯干，守卫起身时冰片翻倒飞散。沿用已有出场骨骼、音效和[回应动作](../../SUMMON_EFFECTS.md)。
