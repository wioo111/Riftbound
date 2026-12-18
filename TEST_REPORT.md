# Riftbound v0.1.0-alpha 验收报告

2026-12-18，Windows 11 x64，Zulu JDK 17.0.21.1，Gradle 8.8，ForgeGradle 6.0.54，Minecraft 1.20.1，Forge 47.3.0，GeckoLib Forge 4.8.6。开发客户端使用 AMD Radeon 780M，OpenGL 4.6。普通难度，生存玩家无甲，关闭自然恢复。

## 验收结果

| 检查 | 实测结果 | 证据 |
| --- | --- | --- |
| 构建 | Gradle build 成功，执行 reobfJar。安装包包含模型、动画、语言与贴图，未打入测试记录器 | [构建日志](evidence/build.log) |
| 客户端 | runClient 启动并进入世界，正常退出后 Gradle 成功。中文血条、岩甲、眼睛和胸部晶体可见，未发现缺失贴图 | [单人游戏截图](evidence/singleplayer/idle.png) |
| 独立服 | 官方安装器创建的 Forge 进程加载正式 JAR 和 GeckoLib，监听本机回环，启动到 Done，已停服 | [独立服日志节选](evidence/server.log) |
| 指令和索敌 | summon 成功。创造玩家切换生存后，守卫从 (0.5,64,0.5) 追到约 (1,64,8.74)，玩家生命 20→14→4 | [移动及血量记录](evidence/combat.log) |
| 六段动画 | 读取实际渲染器的右臂、躯干、右腿、根骨骼，确认待机起伏、行走摆腿、挥击抬臂、砸地举臂和俯身、受击后仰与死亡倒地 | [七张实机截图](evidence/combat/) |
| 死亡和移除 | 第一轮验收通过命令击杀，后续单人验收用 135 点伤害杀死 123 HP 守卫。死亡计时结束后在本地 tick 6676 记录移除 | [本地逐 tick 记录](evidence/local.log) |
| 保存与重新加载 | 执行 save-all flush，停服后复制该世界到单人存档 RiftboundLab，重新启动客户端读档，UUID 四个整数与存档前相同，生命 123，SlamNext=true。读档后第一招确为砸地 | [保存](evidence/server.log) · [读档](evidence/local.log) |
| 刷怪蛋 | 单人世界用玩家主手物品调用原版刷怪蛋 useOn，返回 CONSUME，点击处生成 1 只 240 HP 守卫 | [RIFT_EGG 记录](evidence/local.log) |

## 伤害时刻

以下取自单人世界内置服务端每个 tick 结束时的实际状态。RIFT_SERVER 的三列是世界时间、同步帧、玩家生命。正帧为挥击，负帧为砸地，经过时间等于绝对值减一。

| 招式 | 起手 tick | 扣血 tick | 差值 | 关键帧 | 实际生命 |
| --- | --- | --- | --- | --- | --- |
| 砸地 | 6557 | 6577 | 20 | 1.00 秒 | 20→10 |
| 挥击 | 6625 | 6635 | 10 | 0.50 秒 | 10→4 |

RIFT_DATA 依次记录客户端世界时间、游戏模式、距离、玩家生命、守卫生命、同步帧、受击计时、死亡计时、右臂 X 旋转、躯干 X 旋转、躯干 Y 位移、右腿 X 旋转、根骨骼 X 旋转。角度单位为弧度。实际客户端在 6577 和 6635 收到扣血，下一次采样分别读到 -21 和 11。砸地时躯干已从 -6.496 下沉至 -7。服务端命中与资源时间轴精确一致，客户端采样存在约 1 tick 差异。未测试公网或多名真人同时受击。

## 修复记录与复现

首次编译的仓库过滤阻止了 GeckoLib 映射产物解析。放开本地 flatDir 限制后通过。首次 runClient 的 TextureManagerMixin 注入失败，已为开发环境启用 refmap 重映射。第一次战斗录到正确伤害但动作仍在播放行走或待机，已保留 GeckoLib 过渡帧零点，仅在 RUNNING 状态对齐服务器进度。修复后重新构建并实测，检查脚本增加了攻击姿势断言。首次超平坦生成提示缺少 layers，补齐配置后后续加载正常。有一次本机握手超时，重新启动开发客户端后成功连接，未确定超时原因。

使用 `python tools/check.py build/libs/riftbound-0.1.0-alpha.jar evidence/combat.log` 验证资源、归档及战斗采样。evidence 中的日志为保留原始数据行的节选。判定服务器伤害时刻以 local.log 中 RIFT_SERVER 为准。

日常本地游玩直接运行 `gradlew.bat runClient`。验收专用的 `-Pprobe` 选择单人存档 RiftboundLab，仅带 riftbound.probe 标记的测试副本启用自动战斗。使用一次性平地测试世界，先铺设 y=63 的平台，在 (0.5,64,7.5) 召唤带 {Health:123.0f,SlamNext:1b} 的守卫并保存。该脚本会改变测试玩家的模式、位置和手持物品。独立服辅助脚本 tools/encounter.py 不参与常规运行。
