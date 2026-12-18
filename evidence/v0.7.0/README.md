# Riftbound v0.7.0 实机记录

交付源码 `9d7896a`，基线 `bb6a192`。Minecraft 1.20.1、Forge 47.3.0、Java 17、GeckoLib Forge 4.8.6，安装包的 SHA-256 为 `269c901fbd8902dc90c04b5eba75bef524c4ab00d5f176efbb6fd366f06706a8`。

- [安装 JAR](../../artifacts/riftbound-0.7.0.jar) · [散列](../../artifacts/riftbound-0.7.0.jar.sha256) · [构建日志](build.log) · [历史回放](history.log)
- [连续录像](survival-assisted.mp4) · [Forge 运行日志](forge-runtime.log) · [连续录像探针](recorded-probe.log) · [自然资源路线](natural-route.log) · [霜岩守卫与凛冬裂刃](guardian-route.log)
- [天然生命水晶](natural-crystal.png) · [原版工作台](crafting.png) · [法杖与 HUD](hud.png) · [凛冬裂刃](rimeblade.png)
- [最终版旧档](final-legacy.log) · [末地出口重测](end-portal-retest.log) · [成功睡眠](sleep-retest.log)
- [旧版首次迁移、成长上限及双法杖验证](legacy-probe.log) · [酿造、精准采集及护甲样本](functional-probe.log)。这两份记录来自最终末地修复前的 v0.7.0 构建。
- [三种子生成位置与密度](worldgen.json)。该生成样本来自成长分支首次运行的同一套世界生成配置，早于独眼巨鹿主线同步。最终 JAR 的新版洞穴模型在录像中可见。
- [验收矩阵](../../docs/progression/test_plan.md) · [数值平衡](../../docs/progression/balance.md) · [已知问题](../../KNOWN_ISSUES.md)

录像由正式包的单人集成服务端运行，游戏内渲染帧连续采集，1120×700、10 fps、77.8 秒、无音轨。自动输入完成正常采集、拾取、合成与施法。指令提供铁镐、其他原版材料、护甲、测试场地和传送，以及霜岩守卫的收尾伤害。生命水晶、坠星和冰川核心来自实际生成或掉落。退出重进另用最终包的旧档日志复核，保留 188/200 MP。
