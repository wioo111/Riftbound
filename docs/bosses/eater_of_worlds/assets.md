# 资源生产

python tools/sample_eater.py <Eater-V2.glb> 将四组顶点沿局部 Y 轴切片，取截面半径，保留 art/eater_of_worlds/profile.json。原件由用户提供，未检出许可声明，不附原始 GLB。无需原件即可运行 python tools/generate.py 重新生成。

tools/bosses/eater_of_worlds.py 将轮廓映射到负 Z 朝向的立体甲片，独立构造眼球、四钳与尾刺。头 59、体 38、尾 49、魔唾液 3 个方块，共用 512² 图集和自发光层。aim 骨跟随切线，plate 在游动时扭转，eyes 伸缩，upper 与 lower 反向开合。GeckoLib 播放 swim、bite 和 flinch，死亡用碎裂粒子与音效。复用裂隙鳐的锁定和冲刺音，辅以原版声音。
