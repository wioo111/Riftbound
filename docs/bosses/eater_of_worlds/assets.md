# 资源生产

python tools/sample_eater.py <Eater-V2.glb> 将四组顶点沿局部 Y 轴切片，取截面半径，保留 art/eater_of_worlds/profile.json。原件由用户提供，未检出许可声明，不附原始 GLB。无需原件即可运行 python tools/generate.py 重新生成。

tools/bosses/eater_of_worlds.py 将轮廓映射到负 Z 朝向的立体甲片，独立构造眼球、四钳与尾刺。头 59、体 38、尾 49、魔唾液 3 个方块，共用 512² 图集和自发光层。aim 骨跟随切线，plate 在游动时扭转，eyes 伸缩，upper 与 lower 反向开合。GeckoLib 播放 swim、bite 和 flinch，死亡用碎裂粒子与音效。复用裂隙鳐的锁定和冲刺音，辅以原版声音。

## 0.15.0 出场

可见头节带动躯干钻出地面，上下颚张开后咬合。独立片段 `arrival.eater`，38 tick，配套声音 `riftstrata:arrival_eater`（岩层撕裂和颚齿撞击）。沿用本档案的既有模型与骨架。新增关键帧和单声道合成音由 [arrivals.py](../../../tools/arrivals.py) 定义，未引入外部录音或新模型。[玩家指南](../../ARRIVALS_0.15.md)。

## 0.15.1 召唤光效

紫色尖牙绕头节旋转收拢。保持疾跑可获得速度 I，持续 8 秒。见[回应召唤](../../SUMMON_EFFECTS.md)。

## 0.15.2 空间出场

头节破土，碎岩从钻出点向外抛落。沿用已有出场骨骼、音效和[回应动作](../../SUMMON_EFFECTS.md)。
