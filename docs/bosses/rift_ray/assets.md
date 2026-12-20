# 裂隙鳐 · 资源

| 资源 | 源文件与证据 |
| --- | --- |
| 几何、骨架、UV | [Blockbench 兼容几何](../../../src/main/resources/assets/riftstrata/geo/rift_ray.geo.json)，0.3.0 为 24 骨骼、227 立方体，具有分段翼与双尾 |
| 阶段材质与发光 | [实体贴图目录](../../../src/main/resources/assets/riftstrata/textures/entity/)，常态与金纹两套像素图集及各自的发光遮罩 |
| 动画 | [GeckoLib 动作](../../../src/main/resources/assets/riftstrata/animations/rift_ray.animation.json)，0.3.0 记录 10 段，0.3.1 新增 `weave` |
| 音效 | [声音定义](../../../src/main/resources/assets/riftstrata/sounds.json)，锁定、召援、蜕变、俯冲共四种；[波形生成](../../../tools/ray_audio.py) 需要 FFmpeg libvorbis |
| 生成源 | [裂隙鳐生成器](../../../tools/bosses/rift_ray.py)、[骨架与图集工具](../../../tools/rig.py)、[生存资源脚本](../../../tools/survival.py) |

建模、贴图和动画为原创程序生成，音频为合成波形，仓库记录无外部采样。项目保留自有资源全部权利。

[第一人称战斗日志](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.3.0/duel.log)

## 0.15.0 出场

收翅下沉，从翼根到翼尖依次展开。独立片段 `arrival.ray`，32 tick，配套声音 `riftstrata:arrival_ray`（风切声和上扬长鸣）。沿用本档案的既有模型与骨架。新增关键帧和单声道合成音由 [arrivals.py](../../../tools/arrivals.py) 定义，未引入外部录音或新模型。[玩家指南](../../ARRIVALS_0.15.md)。

## 0.15.1 召唤光效

青紫裂口斜向撕开，碎光向外飞散。仰头可获得缓降 I，持续 9 秒。见[回应召唤](../../SUMMON_EFFECTS.md)。

## 0.15.2 空间出场

空中先撕开裂口，鳐鱼俯冲穿出，展翼拉起。沿用已有出场骨骼、音效和[回应动作](../../SUMMON_EFFECTS.md)。
