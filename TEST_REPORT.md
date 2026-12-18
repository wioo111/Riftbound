# Riftbound 0.2.0 单人生存验收

2026-12-18，Windows 11 x64，Zulu JDK 17.0.21.1，Minecraft Java 1.20.1，Forge 47.3.0，GeckoLib Forge 4.8.6，ForgeGradle 6.0.54，Gradle 8.8。客户端使用 AMD Radeon 780M，OpenGL 4.6。普通难度，单人世界，未开放局域网，未启动独立服。

## 构建与证据

- [完整构建](evidence/v0.2.0/build.log)执行 clean build 和 reobfJar，8 个任务成功。Gradle test 显示 NO-SOURCE，测试由 Python 断言和开发客户端中的单人验收脚本执行。
- [安装 JAR](artifacts/riftbound-0.2.0.jar) 的 SHA-256 为 `7f7c9eb20fc7503d1cde7b98d0e3d61541071696f22041b9943faf1b01e25e3d`。已检查归档和资源内容，未包含验收类及 GeckoLib 本体。
- [单人战斗逐 tick 日志](evidence/v0.2.0/suite.log)、[重启读档日志](evidence/v0.2.0/reload.log)、[实机截图目录](evidence/v0.2.0/screenshots/)。日志保留 QA 行、启动与存档结果。旧版证据仍在 evidence 根目录。
- 运行的客户端来自 runClient 的开发类路径。打包产物做了归档检查，未另装进第三方启动器。测试使用单人世界内置服务端，记录实际玩家生命、实体位置、动画骨骼和掉落。

## 基线审查与回归

审查基线 main 的 3aeb02c，检查 Java、构建配置、生成器、资源文件、原报告和限制。复核旧版 combat.log、local.log、独立服历史日志及两组共 14 张截图。旧日志中第一次遭遇的实际扣血为 6、10 点。旧版固定交替、单个命中点和按正负号选动画限制了扩展。第一人称近拍也会遮挡落拳和倒地。新测试额外使用第三人称并在动作截图时隐藏镜头前的玩家模型，保留原始游戏画面与 HUD，铁甲段使用第一人称。

复用上一版本保存的世界副本，在当前客户端读到守卫 42a2df92-b1cc-4f4b-9cda-23bd79b88d3f、生命 123。保留原实体和 SlamNext 偏好，进入生存后首招砸地，命中后生命从 20 降到 10。普通 /summon、创造刷怪蛋对应的 useOn、中文 Boss 条、索敌、追击、受击、死亡及移除均有运行记录。

## 技能与闪避

单项用例通过设置距离、起始生命和其他技能的冷却来控制首招，使用真实选招、计时和伤害代码。闪避用例在指定时刻移动测试玩家，测的是空间判定，不代表真人反应速度。下表统计每个用例的首个动作，后续追击单独记录。

| 动作 | 实测 | 证据 |
| --- | --- | --- |
| 挥击 | 第 10 tick 损失 6 点。起手后绕到背面未命中 | [预警](evidence/v0.2.0/screenshots/swing-warn.png) · [挥击](evidence/v0.2.0/screenshots/swing10.png) |
| 砸地 | 第 20 tick 损失 10 点。离开半径 5 格后未命中 | [举臂](evidence/v0.2.0/screenshots/slam-rise.png) · [砸地](evidence/v0.2.0/screenshots/slam20.png) |
| 冰晶突刺 | 8 格外第 23 tick 损失 8 点。横移出冰道未命中 | [冰道](evidence/v0.2.0/screenshots/spike-warn.png) · [冰晶](evidence/v0.2.0/screenshots/spike23.png) |
| 冲锋 | 第 18–28 tick 移动检测，8 格目标第 25 tick 损失 9 点，全程只命中一次。侧移未命中 | [路径](evidence/v0.2.0/screenshots/charge-warn.png) · [冲锋](evidence/v0.2.0/screenshots/charge23.png) |
| 震荡波 | 2.5、4.5、7 格三个起点分别在第 18、24、30 tick 首次损失 6、7、8 点。内圈击退进入中圈另掉 1 点。第 20 tick 从 5 格移回 2.3 格可避开整轮 | [内圈](evidence/v0.2.0/screenshots/wave18.png) · [中圈](evidence/v0.2.0/screenshots/wave24.png) · [外圈](evidence/v0.2.0/screenshots/wave30.png) |
| 冰甲强化 | 第 19 tick 生效。相同 10 点输入伤害，强化前实际损血 8.80，强化后 4.35 | [冰甲](evidence/v0.2.0/screenshots/armor.png) |
| 连续重击 | 第 12、26、45 tick 独立结算，生命依次 20→15→10→1。提前退远后全段未命中 | [第一击](evidence/v0.2.0/screenshots/combo12.png) · [第二击](evidence/v0.2.0/screenshots/combo26.png) · [终击](evidence/v0.2.0/screenshots/combo45.png) |
| 觉醒 | 119 点生命时进入转换，第 24 tick 切换晶体材质和紫色血条。第 1336 tick 起手，第 1389 tick 自动接震荡波 | [转换前](evidence/v0.2.0/screenshots/awaken-warn.png) · [觉醒后](evidence/v0.2.0/screenshots/awaken.png) |

石墙场景中，守卫未隔墙冲锋。它绕过 z=4 的墙，到 z=6.93 后于第 1478 tick 开始挥击，第 1488 tick 命中。测试按守卫与墙的位置区分遮挡和绕行后的合法攻击。

## 生存、死亡与存档

- **铁甲铁剑**。玩家 15 点护甲，关闭自然恢复，不走位、无盾，3 格内攻击冷却完成时用铁剑还击。选招不设限制。第 1525、1587、1640、1690 tick 依次受到突刺、冲锋、挥击、砸地，生命 20→15.52→10.30→7.18→1.18，守卫由 240 降至 201.60。测试在低血量停止。该结果表明站定换血代价高，不能据此推断真人胜率。
- **召唤与奖励**。刷怪蛋和印记分别消耗一次并生成一只守卫，附近再次使用印记返回 FAIL，物品保留。两条配方均在 RecipeManager 中找到。首次收尾测试把守卫设为 5 点生命，铁剑实伤 4.8，剩 0.2，未触发错误奖励。第二轮单独将守卫设为 4 点生命，玩家铁剑致死，死亡计时至 20，实体移除，掉落 1 个冰川之心，首次击杀进度完成。使用测试发放的凛冬裂刃命中僵尸，目标余血 13.224，缓慢生效，立即再用返回 FAIL。
- **重启**。在连续重击第 16 tick 退出客户端，保存时 UUID 为 422b66ed-c34a-4b2e-a842-efa0d7339095，110 点生命，二阶段，写入 20 tick 恢复。再次 runClient 加载同一世界，UUID、生命和阶段一致，动作 NONE，连击冷却剩 85 tick，未重演剩余伤害。玩家首次载入后采样时公共恢复已归零，未逐 tick 测定读档前的 20 tick。
- **画面**。检查 14 骨骼、135 个立方体、12 段动画与四套图集。对照截图和实际骨骼曲线检查抬臂、躯干下沉、步态、倒地与收招。未看到缺失贴图或持续的肢体错位。逐 tick 断言检查同一动作连续采样的右臂和躯干变化，未见异常突跳。手部和肩甲仍有近景遮挡。见 [待机](evidence/v0.2.0/screenshots/idle.png)、[移动](evidence/v0.2.0/screenshots/walk.png)、[受击](evidence/v0.2.0/screenshots/hurt.png)、[死亡](evidence/v0.2.0/screenshots/death.png)。

## 复核

```powershell
python tools/check.py artifacts/riftbound-0.2.0.jar
python tools/check_encounter.py
```

QA T 各列为场景、测试 tick、动作、经过 tick、玩家生命、守卫生命、距离、守卫 Z、二阶段、冰甲、死亡计时。QA C 各列为场景、动作、经过 tick、右臂 X 旋转、躯干 X 旋转、躯干 Y 位移、右腿和根骨骼 X 旋转、受击和死亡计时。角度为弧度，死亡动作覆盖记录中的技能。

如需复现实机测试，使用一次性平坦世界副本 run/saves/Riftbound02。准备 y=63 平台和位于 (0.5,64,7.5)、Health=123、SlamNext=1b 的旧版守卫，存档根目录写入内容为 suite02 的 riftbound.probe。运行两次 `gradlew.bat runClient -Pprobe`，第一轮结束会将标记改为 reload02，第二轮完成后移除。该模式重置背包、场地、进度和实体，严禁在个人存档启用。普通 runClient 不编译这段代码。
