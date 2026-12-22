## 0.19.1 · 正式版本补充实机验收

[真实补验报告](docs/crafts/QA-0.19.1.zh-CN.md) · [0.19.0 实际验收](docs/crafts/QA.zh-CN.md) · [正式 Release](https://github.com/wioo111/Riftstrata/releases/tag/v0.19.1)。生产棱晶弩缺陷已修复，39 项专项断言通过；117 条配方与 46/47 项完整交互证据、八种异种攻击和实际生成链、真实图形客户端与测试旧档已有回执。I39 自然箱仍无中奖正例、部分自然遭遇频率、完整真人生存及声音实听仍在对应 Issue 跟踪。所有历史测试记录保持原样。

## 0.18.0 · 诸界寻踪 × 长夜无归

[本轮九项逐项验收、实际新/旧测试存档、自然路线和独立证据](docs/world/WAYFINDING_LONG_NIGHT_QA.zh-CN.md)；[选取的实际日志与结构读盘回执](docs/world/evidence/0.18.0/README.md)。服务端实测、资源/代码静态验证、受控输入、真人与图形客户端证据分别标记。

> [0.15.2 出场分帧、破空轨迹与障碍测试](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.15.2/README.md)

> [0.15.1 实机截图及召唤回应测试](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.15.1/README.md)

## 0.15.0 开发候选

[0.15.0 实机和性能证据](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.15.0/README.md) 收录十个出场、四处真实结构、旧存档副本、服务器调用、资源校验、轨迹逐位差分和分场景 JFR。

## 0.14.0 开发候选

[服务端道具检查与单人客户端实机记录](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.14.0/README.md) 覆盖十个 Boss 的主动召唤。未将自动操作计为真人通关。

## 0.6.0 · 追击复测 · 2026-12-18

生产提交 8cf7d1a。交付包 SHA-256 为 `9d8e3498ebb51707ef3119c7e9300a1ca704b8635108b4109f72c2e14b46227d`。Forge 47.3.0、Minecraft 1.20.1、Java 17、GeckoLib 4.8.6。每场均重新复制 0.5.0 测试存档，重载区块后再接战。普通难度，铁甲、铁剑和盾，保留自然回血。自动输入按日志读招，不代表真人胜率。[复现](docs/bosses/deerclops/test_plan.md) · [数据](docs/bosses/deerclops/balance.md)

原来能满血击杀的[前后移动组日志](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.6.0/linear.log)在巨鹿余 118.03 生命时死亡。[横移组日志](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.6.0/flank.log)躲过前两轮，第三轮扫角命中后进入狂暴阶段，巨鹿余 30.14 时玩家死亡。[提前撤离组日志](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.6.0/early.log)按动作时钟提前后撤，横移避开五次冰裂并躲过四次扫角，满血击杀。

本轮针对剑盾近战复测。build、history 和 check_deer.py --client 分别检查构建、历史数据与实机证据。下方原六组录像来自加招前的包，晶体和环境场景未在新包重跑。

## 0.6.0 · 加招前 404bef2 · 2026-12-18

生产代码 404bef2，基线 d6caa68，SHA-256 `371991a833476fcddc05679fb8d107cd818c90e37f83be0bc9a6128bbb7c9fc1`。Java 17、Minecraft 1.20.1、Forge 47.3.0、GeckoLib Forge 4.8.6。build、history、check_deer.py --client 通过。六组 [正式实例测试](docs/bosses/deerclops/test_plan.md) 均由外部自动操作运行，使用专用旧档副本。无真人胜率结论。

铁甲玩家持续架盾，第一记脚下重击由 20 降至 12.32，第四次时死亡。移动组躲过八次重击，击杀前生命 20，盾损耗 63。雪夜触发、复活、投晶、再生、死亡与回响碎片均留有[实测](https://github.com/wioo111/Riftstrata/tree/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.6.0)。正式录像六组共约五分半，1120×700，约 10 fps，无音轨。

AMD Radeon 780M，最大 50 FPS，渲染与模拟距离 5，默认画质和粒子。取 forest.csv 第三列 [80,340) 和 [380,460) 对应单巨鹿与五 Boss 同场，分别 1292 和 264 帧。平均 FPS 为 49.23 / 31.63，平均帧间隔 20.31 / 31.62 ms，P95 为 23.58 / 46.41 ms，P99 为 25.72 / 53.12 ms。监听器、截图、测试数据包和后台负载均计入。短时采样仅供复现。

# 0.5.0 · 世界吞噬怪开发验证

基于 main 7ef2755。Forge 47.3.0、Java 17、Minecraft 1.20.1、GeckoLib 4.8.6。已执行 clean build 与 reobfJar、确定性资源及 JAR 检查，python tools/check_worm.py 已通过。正式启动使用 forgeclient 和两个独立目录，mods 仅含上述依赖及 [0.5.0 JAR](https://github.com/wioo111/Riftstrata/tree/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/artifacts)。两份实测 JAR 与交付文件一致，SHA-256 为 `25bbf2a0c3117e8d2b095e0c3cadc2ebede45c0a320392da450ef1a4338a21f4`。[构建记录](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.5.0/build.log)含历史 Eye 日志复核，未重跑旧 Boss 实战。

|测试|实测结果|
|---|---|
|[普通难度日志](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.5.0/normal.log)|67 → 66 → 65 → 63，分裂为三条，无唾液样本。|
|[困难难度日志](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.5.0/hard.log)|72 → 71 → 70 → 68。两次分裂得到 2 头 67 身 2 尾和 3 头 64 身 3 尾。1 点玩家来源攻击清除魔唾液。|
|击杀与重进|两次均检测到 9 鳞片与斩尽千节。困难重进已验证进度、物品和已加载区域无残留体节，后遇 [GLFW 原生异常](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.5.0/native-crash.log)。单独重启同一世界[再次验证并正常保存退出](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.5.0/reload.log)。|

两次均以生存模式右键召唤。录像为窗口采集，最高 12 fps，无音轨。困难场次录制窗口起初最小化，仅保留后半段。测试数据包提供场地、装备、抗性、再生、传送和跟镜，以 /damage 施加玩家来源伤害，包含定点断节与最后一轮清场。WORM_EVADE 表示完成脚本位移，无法单独证明玩家正常走位规避。测试方式见[实验说明](docs/bosses/eater_of_worlds/test_plan.md)。

# Riftstrata 0.4.0 · 克苏鲁之眼

代码基线 `d4ecb3a`。Forge 47.3.0、Minecraft Java 1.20.1、Zulu 17、GeckoLib 4.8.6。安装包 [riftstrata-0.4.0.jar](https://github.com/wioo111/Riftstrata/tree/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/artifacts) 的 SHA-256 为 `51ef2566091522e01cf8bcf6201f6fc1b85eeace8b6f0a6eb5f6bdf985f1aa53`。隔离副本执行 clean build runClient -PeyeTest，归档排除探针。后续只调整困难探针录制时长、源码末尾空行、检查脚本与文档。[构建记录](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.4.0/build.log) · [全部证据](https://github.com/wioo111/Riftstrata/tree/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.4.0)

## 正式包单人生存

独立游戏目录仅安装上述两份 JAR，用 forgeclient 打开超平坦 Milestone 测试世界。核对 mods 内文件与交付包逐字节相同。[日志节选](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.4.0/production.log)

[测试数据包](tools/fixtures/verifyeye/) 在专用世界设定午夜、普通难度、钻石荆棘 III 套装、夜视、饱和与再生。它提供晶状体、跟踪视角、定时采集血量，并在战后把玩家移到掉落物处。不要在日常存档安装，setup 会清空背包和铺设场地。首次尝试自定义使用键未触发，恢复默认右键重启后开始本次记录。09:26:07 生存右键实际召唤，荆棘反击将生命值从 160 降至死亡。51 个定时样本覆盖两个阶段。09:30:27 触发进度，09:30:28 同时检测到背包中的夜视虹膜和进度，09:30:34 保存全部维度。重新启动游戏，09:31:13 检测到 RIFT_RESTORED，物品和进度均保留，已加载区域无残留克苏鲁之眼。

## 开发客户端

- [双形态六视角](https://github.com/wioo111/Riftstrata/tree/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.4.0/screenshots)。修复 GLB 纵向 UV 和牙齿发光层空白后复拍。虹膜、口腔、齿列、背面和触须能辨识。指令测试使用 NoAI 定姿。
- 铁甲生存测试使用弓、盾、铁剑和 64 箭。探针在战前配置装备和饱食度，服务端调用物品使用，战中自动控制客户端。第 331 tick 露齿，403、455、509 三次冲刺，559 进入死亡，604 确认移除及进度，余 52 箭、20 HP。见[铁甲生存日志](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.4.0/duel.log)。
- 困难模式测试设置 101 HP 触发提前变身，28 HP 验证红色巨口，使用抗性保护测试玩家。第 157、199、241、283 tick 起冲，日志与血量变化见 [hard.log](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.4.0/hard.log)。采样会漏帧，动作时刻以服务端为准。
- 白天拒绝、午夜消耗、重复召唤拒绝。巨口冲刺第 1 tick 保存，重进同一 UUID 保留 78 HP 和巨口，重置为 idle。玩家改为创造后停止攻击，强制致死后移除。见 [gallery](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.4.0/gallery.log) 和 [reload](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.4.0/reload.log)。
- 另跑裂隙鳐 12 组场景，含霜岩守卫同场。WEAVE 存档重进同 UUID 从 CRUISE 恢复。未重测守卫的全部独立技能。[场景](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.4.0/waves.log) · [重进](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.4.0/resume.log)

复核命令为 `python tools/check.py artifacts/riftstrata-0.4.0.jar` 和 `python tools/check_eye.py`。前者重建并核对资源及归档，后者检查已记录日志。两者均不启动游戏。

# Riftstrata 0.3.1 双 Boss 里程碑

2026-12-18，Windows 11，Radeon 780M，Java 17，MC 1.20.1，Forge 47.3.0，GeckoLib 4.8.6。只测单机。[构建与包检查](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.3.1/build.log)包含 reobfJar、生成一致性和探针排除检查。最终 main 的正式实例记录、提交和附件见 [v0.3.1](https://github.com/wioo111/Riftstrata/releases/tag/v0.3.1)。

## 战斗实录

- [裂隙鳐逐刻战斗记录](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.3.1/duel.log)。普通难度铁套 15 护甲，铁剑、弓、64 箭、盾，命令召唤。开发客户端自动瞄准并使用移动键、原版攻击和射箭，战斗中无指定招式、传送或调血。第一阶段三次单波，第二阶段完成两轮双波，第三轮刚起手时在第 846 tick 击杀，按 20 TPS 为 42.3 秒。消耗 8 箭、盾损 0、玩家全程 20 生命，891 tick 确认移除及进度。222 张采样，5 fps。
- 霜岩守卫以铁甲铁剑交锋。有[场景与姿势](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.3.1/suite.log)和[重载](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.3.1/reload.log)断言。震荡波从 2.50 格起步，在 18 tick 损失 6，击退至 3.34 格后在 24 tick 再损失 1。三段重击、绕背、出圈、旧档和奖励均通过。
- 录像由真实客户端连续采样合成，无音轨。普通 FOV，最少粒子，输入自动化。未验证真人操作、听辨、帧时间、完整采集和工作台路线。正式实例只做安装、召唤与共存检查。

## 机制验证

[首轮场景](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.3.1/waves.log) · [落点与隔墙复测](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.3.1/tune.log)

| 项目 | 观测 |
| --- | --- |
| 危险区与通道 | 原地裸装 20 → 15，单波只扣一次。移动键走入 4 格缺口及双波斜向路线均为零伤。击落靠近中心的一侧标记后区间从 [-4.5,-0.5] 扩至 [-4.5,1]，原地零伤 |
| 反击 | 36 / 44 tick 制动。一阶段剑击 180 → 174.24。两次侧移后原落点距离 4.91 格，改为补偿第一段侧移，复测距离 3.12，铁剑 75 → 69.24 |
| 障碍 | 首次墙体只挡侧列，站在另一列仍受伤。复测移到正前，截断同列且零伤。人工树阵、一级石坡均无嵌入，可步行避让。树丛遮挡时可能只生成一个标记。水面退回单次无伤滑翔 |
| 保存 | [旧版](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.3.1/legacy.log)保留金色阶段并转入新动作。[波中存读](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.3.1/resume.log)保留 UUID，清空旧波与幼鳐，安全 30 tick 再起手。切创造后下一刻清空 |
| 时间轴 | 两波起手相隔 36 tick，各预警 32、移动 32。橙色三角与粉色交叉形使用不同音高。预警、地形和判定均使用 RiftWave |

分项可调整生命、布景及玩家状态，标记击落使用直接玩家伤害事件。首轮测试指令末尾空格造成召唤失败，改用显式空 NBT 后重跑。WAVE 字段依次为场景、tick、动作、年龄、玩家与 Boss 生命、局部横坐标、左右边界、幼鳐数、扩宽掩码、距离及 Boss XYZ。DUEL 第 5 个数值位置沿用旧段号字段，现为缺口方向。旧报告中的俯冲说明只适用于历史版本。

复核用 README 中脚本。仅在可丢弃平地副本 run/saves/RayLab 中写 ray.probe，执行 `gradlew runClient -PrayTest`。waves 保存后自动写 resume，再启动一次验证。tune、legacy、duel31 分别用隔离副本。守卫使用旧入口 -Pprobe。脚本会改写测试世界与背包。

---

# Riftstrata 0.3.0 单机验收

2026-12-18。基于 [PR #1](https://github.com/wioo111/Riftstrata/pull/1) 的 e366368，范围见 [Issue #2](https://github.com/wioo111/Riftstrata/issues/2)。Windows 11、Zulu 17.0.21.1、Gradle 8.8、ForgeGradle 6.0.54、Minecraft 1.20.1、Forge 47.3.0、GeckoLib 4.8.6、Radeon 780M。只测本地单机。

## 生存战

[逐刻数据](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.3.0/duel.log) · [控制脚本](src/probe/java/dev/riftstrata/client/DuelProbe.java)

**自动操作实机通过，真人体验未验证。** 旧世界副本扩建平台，普通难度，铁套 15 护甲，铁剑、弓、64 支箭、副手盾。战前恢复饱食度，玩家从旧存档的 4 生命自然恢复到 20，再执行 `/summon riftstrata:rift_ray ~ ~5 ~10`。战斗中客户端自动瞄准并通过正常移动、使用物品和攻击输入操作，无强制选招、改血、传送或额外补给。视角为正常 FOV、最少粒子，录像按每 4 个服务端 tick 一张、5 fps 合成，179 张连续帧，无音轨。程序瞄准和转身速度高于一般玩家，耗时不代表真人难度。

- 180 生命到击杀共 675 tick，按 20 TPS 为 33.75 秒。第 720 tick 已移除并完成进度。消耗 15 箭，10 次箭伤和 20 次剑伤。首轮用移动键横移躲过，其余轮次举盾，盾损 46。三次单冲、二连冲、三连冲对玩家实际扣血均为 0，幼鳐在第 213、284 tick 分别造成 0.88，生命自然恢复到 20。
- 五个制动窗口内，眼睛到碰撞箱小于 3 格且有视线的时间依次为 23、32、16、40、16 tick。第三次因半血蜕变提前结束，末次因击杀结束。无生命阈值中断的场景分别保留 32、40 tick 制动。
- [首次尝试](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.3.0/platform-failure.log)中玩家追出旧平台跌入虚空。将脚下平台扩大到 91 × 106 格后从新副本重跑。失败记录不计入通关数据。

## 分项实机

1. [最小原型日志](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.3.0/m1.log)先于完整美术和阶段。召唤、巡航、锁定、俯冲、制动、剑击、再次起飞、避让、击杀和移除均已运行。分项脚本会移动玩家、调整生命和布置地形，和完整生存战分开统计。
2. [场景日志](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.3.0/trials.log)中平地第 125 tick 起手，139 锁定，149 俯冲，157 命中，裸装 20 → 13，仅一次。回转期剑击 180 → 174.24。召援从 226 开始，244、256 各产生一只，追加召唤封顶 3，蜕变清零。召唤物在低顶、和平、露天、重复使用下余量依次为 1、1、0、1。击杀移除、专属掉落和进度均成功。
3. 侧移、正面盾、插墙、低顶均无损血。Z=6 墙面前包围盒止于 5.999424。人造树林与阶梯石坡均可调位，无实体箱嵌入方块，受阻时未强行出招。低顶保持悬停。额外调用实际扫掠函数，斜向贯穿命中、外接矩形空角未命中，横向偏移 1.69 命中、1.71 未命中。几何样例单列，未当作玩家实战。
4. [修复前记录](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.3.0/fixed-regressions.log)显示盾挡后仍有背击、立即重生延续旧锁定和载入期蜕变抢跑。改为一次接触即消耗该段判定，盾损从 16 降为 8、生命保持 20。切创造或玩家死亡重生后下一刻回巡航，清除锁定，重生后重新蓄力。
5. [冲刺后加载](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.3.0/before.log)、[蜕变 16 tick 后](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.3.0/after.log)、[蜕变 36 tick 后](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.3.0/finish.log)均为同一 UUID。旧冲刺取消，幼鳐为 0，30 tick 安全期。无玩家时暂停蜕变，重进分别从 17、37 继续，第 25 tick 换色一次，最终可再连冲。
6. [调位复测](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.3.0/arc.log)中二段、三段逐次重锁，蓄力各 16 tick，调位至少 12 tick。三冲命中刻为 401、438、475，生命 20 → 15 → 10 → 5，480 开始制动。为减少近景遮挡，将越过距离从原型 2.65 调至 3.2 格，离开近身区域时优先向外拉升。三次调位第 8 tick 中心距离从 1.88、2.64、1.83 格变为 4.37、4.45、4.40 格，航点有随机性。直接穿越镜头仍会短暂遮屏。
7. 同场日志显示守卫挥击、砸地冷却独立于鳐的巡航和蓄力。[旧档和技能](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.3.0/suite.log)与[重载](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.3.0/reload.log)通过原有断言。旧档 123 生命，刷怪蛋、印记、挥击、重击 12/26/45 tick、武器与掉落正常。震荡波第 18 tick 距离 2.50 格扣 6，第 24 tick 距离 3.34 格再扣 1，符合跨圈预期。

## 画面与构建

[裂隙鳐场景日志](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.3.0/trials.log)

抽查第一人称连续帧，蓝绿腹纹、紫金翼脉、三段翼、双尾和变色血条可辨，未见缺图或整模瞬间翻转。24 根骨骼、227 个立方体、10 段动画、两套贴图和发光遮罩通过资源检查。4 种合成声音检查文件和绑定，未做真人听辨。未手动逐格合成或测试每种整合包。

[clean build](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.3.0/build.log)完成 reobfJar。Gradle test 无独立测试源。Python 校验生成一致性、UV、动画、数据文件及 JAR 内容，确认无 Probe 和内嵌 GeckoLib。[正式实例](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.3.0/solo.log)只安装交付 JAR 与 GeckoLib，Forge 正式客户端两次进入并保存同一单人世界。首次导入开发世界报告缺少 GeckoLib 示例注册项，无 Riftstrata 缺项，保存后再次进入未重现。录像来自 runClient。正式包 SHA-256 为 `1ca3d5bc80b4ce09099fbc67d6d4650d0c7f60bc0b63f39cf90bd027f29780f6`。

### 复核

按 README 执行三个检查脚本。日志仅提取测试行、构建结果与启动关键行。RAY 字段依次为运行名、tick、动作、年龄、二阶段、段号、坐标 XYZ、锁定 XYZ、实际位移 XYZ、玩家与 Boss 生命、中心距离、原版水平碰撞标记和移除标记。自定义截断发生在原版移动前，隔墙结果另记 wallStop。DUEL 省略运行名，生命后记录能否近战和玩家坐标。HIT 记录伤害事件、目标、直接来源、伤害及当时的主 Boss 动作。

仅在一次性测试世界中使用 `gradlew runClient -PrayTest`。将平坦世界副本放入 run/saves/RayLab，确保原点附近地面 Y=63，在其根目录创建 UTF-8 无 BOM 的 ray.probe。写 trials 后依次启动四次，标记自动推进到 before、after、finish。另用新副本分别写 arc 或 duel 运行调位与完整生存战。脚本会改动测试世界、清空背包及更改规则。m1 录像对应开发早期原型。旧验收记录保留如下。

---

# Riftstrata 0.2.0 单人生存验收

2026-12-18，Windows 11 x64，Zulu JDK 17.0.21.1，Minecraft Java 1.20.1，Forge 47.3.0，GeckoLib Forge 4.8.6，ForgeGradle 6.0.54，Gradle 8.8。客户端使用 AMD Radeon 780M，OpenGL 4.6。普通难度，单人世界，未开放局域网，未启动独立服。

## 构建与证据

- [完整构建](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.2.0/build.log)执行 clean build 和 reobfJar，8 个任务成功。Gradle test 显示 NO-SOURCE，测试由 Python 断言和开发客户端中的单人验收脚本执行。
- [安装 JAR](https://github.com/wioo111/Riftstrata/tree/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/artifacts) 的 SHA-256 为 `7f7c9eb20fc7503d1cde7b98d0e3d61541071696f22041b9943faf1b01e25e3d`。已检查归档和资源内容，未包含验收类及 GeckoLib 本体。
- [单人战斗逐 tick 日志](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.2.0/suite.log)、[重启读档日志](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.2.0/reload.log)。日志保留 QA 行、启动与存档结果。旧版证据仍在 evidence 根目录。
- 运行的客户端来自 runClient 的开发类路径。打包产物做了归档检查，未另装进第三方启动器。测试使用单人世界内置服务端，记录实际玩家生命、实体位置、动画骨骼和掉落。

## 基线审查与回归

审查基线 main 的 3aeb02c，检查 Java、构建配置、生成器、资源文件、原报告和限制。复核旧版 combat.log、local.log、独立服历史日志及两组共 14 张截图。旧日志中第一次遭遇的实际扣血为 6、10 点。旧版固定交替、单个命中点和按正负号选动画限制了扩展。第一人称近拍也会遮挡落拳和倒地。新测试额外使用第三人称并在动作截图时隐藏镜头前的玩家模型，保留原始游戏画面与 HUD，铁甲段使用第一人称。

复用上一版本保存的世界副本，在当前客户端读到守卫 42a2df92-b1cc-4f4b-9cda-23bd79b88d3f、生命 123。保留原实体和 SlamNext 偏好，进入生存后首招砸地，命中后生命从 20 降到 10。普通 /summon、创造刷怪蛋对应的 useOn、中文 Boss 条、索敌、追击、受击、死亡及移除均有运行记录。

## 技能与闪避

单项用例通过设置距离、起始生命和其他技能的冷却来控制首招，使用真实选招、计时和伤害代码。闪避用例在指定时刻移动测试玩家，测的是空间判定，不代表真人反应速度。下表统计每个用例的首个动作，后续追击单独记录。

| 动作 | 实测 | 证据 |
| --- | --- | --- |
| 挥击 | 第 10 tick 损失 6 点。起手后绕到背面未命中 | [日志](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.2.0/suite.log) |
| 砸地 | 第 20 tick 损失 10 点。离开半径 5 格后未命中 | [日志](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.2.0/suite.log) |
| 冰晶突刺 | 8 格外第 23 tick 损失 8 点。横移出冰道未命中 | [日志](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.2.0/suite.log) |
| 冲锋 | 第 18–28 tick 移动检测，8 格目标第 25 tick 损失 9 点，全程只命中一次。侧移未命中 | [日志](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.2.0/suite.log) |
| 震荡波 | 2.5、4.5、7 格三个起点分别在第 18、24、30 tick 首次损失 6、7、8 点。内圈击退进入中圈另掉 1 点。第 20 tick 从 5 格移回 2.3 格可避开整轮 | [日志](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.2.0/suite.log) |
| 冰甲强化 | 第 19 tick 生效。相同 10 点输入伤害，强化前实际损血 8.80，强化后 4.35 | [日志](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.2.0/suite.log) |
| 连续重击 | 第 12、26、45 tick 独立结算，生命依次 20→15→10→1。提前退远后全段未命中 | [日志](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.2.0/suite.log) |
| 觉醒 | 119 点生命时进入转换，第 24 tick 切换晶体材质和紫色血条。第 1336 tick 起手，第 1389 tick 自动接震荡波 | [日志](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.2.0/suite.log) |

石墙场景中，守卫未隔墙冲锋。它绕过 z=4 的墙，到 z=6.93 后于第 1478 tick 开始挥击，第 1488 tick 命中。测试按守卫与墙的位置区分遮挡和绕行后的合法攻击。

## 生存、死亡与存档

- **铁甲铁剑**。玩家 15 点护甲，关闭自然恢复，不走位、无盾，3 格内攻击冷却完成时用铁剑还击。选招不设限制。第 1525、1587、1640、1690 tick 依次受到突刺、冲锋、挥击、砸地，生命 20→15.52→10.30→7.18→1.18，守卫由 240 降至 201.60。测试在低血量停止。该结果表明站定换血代价高，不能据此推断真人胜率。
- **召唤与奖励**。刷怪蛋和印记分别消耗一次并生成一只守卫，附近再次使用印记返回 FAIL，物品保留。两条配方均在 RecipeManager 中找到。首次收尾测试把守卫设为 5 点生命，铁剑实伤 4.8，剩 0.2，未触发错误奖励。第二轮单独将守卫设为 4 点生命，玩家铁剑致死，死亡计时至 20，实体移除，掉落 1 个冰川之心，首次击杀进度完成。使用测试发放的凛冬裂刃命中僵尸，目标余血 13.224，缓慢生效，立即再用返回 FAIL。
- **重启**。在连续重击第 16 tick 退出客户端，保存时 UUID 为 422b66ed-c34a-4b2e-a842-efa0d7339095，110 点生命，二阶段，写入 20 tick 恢复。再次 runClient 加载同一世界，UUID、生命和阶段一致，动作 NONE，连击冷却剩 85 tick，未重演剩余伤害。玩家首次载入后采样时公共恢复已归零，未逐 tick 测定读档前的 20 tick。
- **画面**。检查 14 骨骼、135 个立方体、12 段动画与四套图集。对照截图和实际骨骼曲线检查抬臂、躯干下沉、步态、倒地与收招。未看到缺失贴图或持续的肢体错位。逐 tick 断言检查同一动作连续采样的右臂和躯干变化，未见异常突跳。手部和肩甲仍有近景遮挡。

## 复核

```powershell
python tools/check.py artifacts/riftstrata-0.2.0.jar
python tools/check_encounter.py
```

QA T 各列为场景、测试 tick、动作、经过 tick、玩家生命、守卫生命、距离、守卫 Z、二阶段、冰甲、死亡计时。QA C 各列为场景、动作、经过 tick、右臂 X 旋转、躯干 X 旋转、躯干 Y 位移、右腿和根骨骼 X 旋转、受击和死亡计时。角度为弧度，死亡动作覆盖记录中的技能。

如需复现实机测试，使用一次性平坦世界副本 run/saves/Riftstrata02。准备 y=63 平台和位于 (0.5,64,7.5)、Health=123、SlamNext=1b 的旧版守卫，存档根目录写入内容为 suite02 的 riftstrata.probe。运行两次 `gradlew.bat runClient -Pprobe`，第一轮结束会将标记改为 reload02，第二轮完成后移除。该模式重置背包、场地、进度和实体，严禁在个人存档启用。普通 runClient 不编译这段代码。


## 0.7.0 玩家成长

[专项覆盖与证据索引](docs/progression/test_plan.md)记录 JAR、存档、客户端及驱动方式。[数值与世界生成抽样](docs/progression/balance.md)区分理论输出、真实命中与历史 Boss 回放。

## 月亮领主分支验证

映射 Forge 47.3.0 / Java 17 编译通过；`python tools/check_moon.py` 通过 201 条生产纯规则断言及 20 项资源验证；历史 Boss 日志复核通过。历史结果不能证明月亮领主实机表现。[分支专项验收](docs/bosses/moon_lord/test_plan.md)区分程序化、正式 JAR、真实生存和性能。

## 0.19.0 · 三个里程碑统一验收

[百工奇术完整验收表](docs/crafts/QA.zh-CN.md) · [117条配方](docs/crafts/recipe-matrix.csv) · [47项交互](docs/crafts/interaction-matrix.csv) · [诸界寻踪与长夜无归](docs/world/WAYFINDING_LONG_NIGHT_QA.zh-CN.md)。真实 Forge 专服、静态验证、程序驱动原版输入、自然生成及未运行的客户端均分开标识；旧版发布保留。
