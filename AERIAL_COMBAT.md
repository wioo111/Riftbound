# v0.4.0 开发验证 · 空战

本阶段提交通用追击能力和可重复的单机测试，基线为 [v0.3.1](https://github.com/wioo111/Riftstrata/releases/tag/v0.3.1) 的 `8d8cb3792e218229dcacfbc79ea68c3b0ffd402d92657fedc6b616467afc7f55`。本分支没有第三只正式 Boss，也不替换霜岩守卫或裂隙鳐。正式发行版本保持 0.3.1。实验代码仅由 `-PaerialTest` 加载。

## 实机结果

2026-12-18，Windows 11，Java 17，Forge 47.3.0，Minecraft 1.20.1，GeckoLib 4.8.6。仅本地单机。测试脚本布置场地、重置生命、选择测试路径及操纵镜头与按键，测量游戏实际移动与伤害。真人体验未验证。

[逐段记录](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.4.0-dev/air.log) · [保存重进](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.4.0-dev/airload.log) · [构建](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.4.0-dev/build.log)

| 单机用例 | 观测 |
| --- | --- |
| 直冲、斜冲、高差、近身 | 分别在 114、200、287、369 tick 接触，裸装各扣 5。高差样例在 288 tick 截止于地面 Y=64 |
| 举盾、墙、侧移 | 格挡消耗盾牌 6 耐久，生命 20。墙面 Z=7，中心停在 6.4797，无墙后伤害。横移零伤 |
| 连续追击 | 693、747、801 tick 独立锁定，709、763、817 tick 各命中一次，20 → 15 → 10 → 5，未重复结算 |
| 连续横移 | 887、941、995 tick 分别锁定，方向变化后重新横移，全程 20。末段进入 32 tick 恢复 |
| 目标失效 | 创造切换和死亡均取消。冲刺中存档后，重载丢弃同 UUID 载体，50 tick 后生命 20，残留 0 |
| 低粒子 | 正常 FOV、最少粒子。16 次锁定对应 16 个客户端 ray_lock 声音源。未做真人听辨，录像为每 3 tick 采样合成，无音轨 |
| 现有 Boss | [裂隙鳐](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.4.0-dev/retune.log)双波步行无伤，低空剑击 75 → 69.24，墙、坡、树阵通过。[守卫](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.4.0-dev/suite.log)通过绕背、回避和跨圈命中断言，[重进](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.4.0-dev/reload.log)保留状态 |

首轮仅设置隐身标志时，原版载体有可见帧。改为隐身效果加测试专属渲染拦截后重跑，检查连续帧只见线框。首轮独立构建目录缺少检查脚本，补齐 tools 后重测通过。普通构建与带实验开关构建的 JAR 均无 aerial 或 Probe 类，两者 SHA-256 与 v0.3.1 发布物一致。实验没有引入新的可安装内容。

## 实现

[状态机](src/aerial/java/dev/riftstrata/aerial/AerialPursuit.java)接受目标、可移动碰撞体、参数和事件回调。集成服务端以实际移动量结算，使用 RayFlight 的限速、路径截断和扫掠检查。每段开头重新选择方向，锁定后不修正，沿锁定方向分成不超过 0.22 格的小段移动。接触即消耗该段，正面格挡后不会从身后再次尝试。遇墙只承认实际可走到的位置。死亡、失效、离开范围或切换创造会取消追击。

[开发场景](src/aerial/java/dev/riftstrata/aerial/AirProbe.java)使用原版无 AI、无重力、隐身的碰撞载体，客户端取消其角色渲染。在测试世界中只画调试线框和方向提示，距镜头 1.5 格内隐藏线框。通过现有合成音效区分预警、锁定与突进，记录 Forge 客户端声音源事件。没有注册新实体、模型、贴图、物品或进度。

| 配置 | 开发值 |
| --- | --- |
| 接近 | 每 tick 最多 0.85 格，进入 8 格水平范围开始预警 |
| 蓄力 | 共 22 tick，第 10 tick 锁定，余 12 tick 可横移 |
| 直线突进 | 每 tick 1.8 格，越过锁定点 2.35 格，单段 5 点基础伤害 |
| 制动与重新定位 | 8 tick 减速，18 tick 调位，单段或三段独立记录 |
| 反击 | 最后一段制动后留出 32 tick，单独统计实际剑距与视线 |

## 复现

只用可丢弃的测试副本。脚本会清理测试区域、修改背包和生命、调整游戏规则、设置墙体并测试死亡。把普通单人平地世界副本放在 `run/saves/AirLab`，地面上表面 Y=64，允许在原点附近布置测试。安装与依赖见 README。用 UTF-8 无 BOM 写标记，启动两次。

```powershell
Set-Content run/saves/AirLab/air.probe pursuit -Encoding ascii
.\gradlew.bat runClient -PaerialTest
.\gradlew.bat runClient -PaerialTest
python tools/check_aerial.py
```

首轮在突进第一刻写入 reload 标记并退出。重进时根据专用标签清除旧载体，验证 UUID、生命和零残留。不会恢复旧的攻击方向。测试用标签只对该实验存档生效。使用普通 runClient 或发布包不会启动脚本。

[原始记录](https://github.com/wioo111/Riftstrata/tree/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.4.0-dev)中 AIR 每行依次包含场景、服务器 tick、段号、阶段、年龄、XYZ、实际位移 XYZ、玩家 XZ、玩家生命、可近战接触、盾损。EVENT 包含场景、tick、段号、事件、XYZ、方向和生命。CONTACT 包含格挡，实际扣血由前后生命差判定。AUDIO 记录客户端声音源创建时看到的服务端快照，不能代表扬声器输出延迟。

### 回身追击对照

在单独副本写 `counter` 后运行同一开发客户端。先按与 side、evade 相同的时机横移，再于 RECOVERY 按前进键靠近。以眼睛距真实碰撞箱不超过 3 格且有视线作为近战机会。[追击对照](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.4.0-dev/counter.log)中，单次横移后有 29/32 tick 可以反击，连续三次横移后为 28/32 tick，两组都保留 20 生命。在主测试中，成功横移后原地不动则都超出剑距。此测试统计能接触的时间，未对载体执行武器伤害测试。

## 玩法区分

- 追击测试要求观察下一次来向，在锁定后横移。测试中以按键模拟侧移，原地站立作对照。
- 裂隙鳐以双尾推进波和安全通道为核心，击落标记拓宽通道，低空再反击。不会恢复锁人连冲。
- 霜岩守卫靠绕背、离开扇形和控制距离应对。震荡波跨圈再次命中继续保留。

## 角色素材待办

2026-12-18 查阅 Issue #4 所列两个 Sketchfab 条目的公开元数据。只做目录核查，没有下载或集成角色资源。

| 条目 | 页面元数据 | 处理 |
| --- | --- | --- |
| [Eye of Cthulhu Rig](https://sketchfab.com/3d-models/eye-of-cthulhu-rig-06664c90cf3e4d24a74a43dc771ae74f) | NO DONT EAT ME CASEOH (Ferris wheel)，CC BY 4.0，animationCount = 1 | 单条动画计数无法证明完整动作集 |
| [Eye Of Cthulhu Voxelart](https://sketchfab.com/3d-models/eye-of-cthulhu-voxelart-644289fc1f394a7e95e137ca0d6c1b9f) | Palurdas Arts，CC BY-NC-ND 4.0，animationCount = 0 | 未作为改编资产 |

第三只角色仍待用户提供对应源素材。完整三维模型、UV、动作、阶段外观、独立实体、生存闭环、多角度检查与正式 JAR 连续验收均未交付。Issue #4 保持开放。
