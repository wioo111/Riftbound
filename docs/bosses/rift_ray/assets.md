# 裂隙鳐 · 资源

| 资源 | 源文件与证据 |
| --- | --- |
| 几何、骨架、UV | [Blockbench 兼容几何](../../../src/main/resources/assets/riftbound/geo/rift_ray.geo.json)，0.3.0 为 24 骨骼、227 立方体，具有分段翼与双尾 |
| 阶段材质与发光 | [实体贴图目录](../../../src/main/resources/assets/riftbound/textures/entity/)，常态与金纹两套像素图集及各自的发光遮罩 |
| 动画 | [GeckoLib 动作](../../../src/main/resources/assets/riftbound/animations/rift_ray.animation.json)，0.3.0 记录 10 段，0.3.1 新增 `weave` |
| 音效 | [声音定义](../../../src/main/resources/assets/riftbound/sounds.json)，锁定、召援、蜕变、俯冲共四种；[波形生成](../../../tools/ray_audio.py) 需要 FFmpeg libvorbis |
| 生成源 | [裂隙鳐生成器](../../../tools/bosses/rift_ray.py)、[骨架与图集工具](../../../tools/rig.py)、[生存资源脚本](../../../tools/survival.py) |

建模、贴图和动画为原创程序生成，音频为合成波形，仓库记录无外部采样。项目保留自有资源全部权利。

[侧视实机](../../../evidence/v0.3.0/screenshots/side_0418.png) · [后视实机](../../../evidence/v0.3.0/screenshots/back_0535.png) · [第一人称录像](../../../evidence/v0.3.0/duel.mp4)
