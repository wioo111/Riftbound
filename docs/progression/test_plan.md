# 玩家成长验收

基线 `bb6a192`，Minecraft 1.20.1、Forge 47.3.0、Java 17 与 GeckoLib 4.8.6。历史日志回放与本轮客户端实验分别登记。所有自动输入在专用副本运行，Java 探针与触发标记文件独立于安装包。

| 场景 | 证据与状态 |
| --- | --- |
| 构建、资源、归档、历史 Boss 日志 | `python tools/verify_bosses.py build` 与 `history`。专项检查配方与解锁、标签、战利品、生成注册和 JAR 内容 |
| 旧档首次加载、生命与魔力满阶、上限保护 | 旧版裂隙鳐存档副本，初始 20 HP / 20 MP，探针使用 11 颗生命水晶和 10 颗魔力水晶，各剩余一颗。生命提升 I 与吸收并存，最大生命 44 |
| 死亡与重生 | 实际死亡数据复制，40 HP 与 200 MP。启动期捕获过 Forge 旧 Capability 句柄异常，修复后重测 |
| 维度与保存 | 传送至下界、末地及回主世界保持计数。退出并重进保持永久成长 |
| 两种法杖、恢复及装备扩容 | 僵尸实扣伤害和单次施法成本通过，金质扩容 III 胸甲将上限增至 230。成长测试将装备增加的自然恢复与最大值分开记录 |
| 地下自然晶簇 | 三个种子、1,587 区块，见[数值报告](balance.md)及各位置采样 |
| 待补齐的覆盖 | 末地出口传送门的实际返回流程、所有饥饿与移动档位的量化实测、所有配方及附魔台/铁砧/砂轮组合、所有 GUI Scale 和坐骑组合、真人无辅助整条生存路线、铁/钻石/金与普通弓的对照、多 Boss 本轮全技能回归及性能采样 |

## 运行

```powershell
python tools/verify_bosses.py build
python tools/verify_bosses.py history
python tools/check_progression.py build/libs/riftbound-0.7.0.jar
python tools/fixtures/progression/sample_world.py <world1> <world2> <world3>
```

生成抽样脚本使用 `nbtlib` 解析存档。客户端探针需要专用实例根目录下的空文件 `riftbound-progression-test`，将 `ProgressionProbe.java` 用 Java 17 编译并打成 `Premain-Class: ProgressionProbe` 的外置 agent JAR，启动时使用 `-javaagent:probe.jar` 并输出 `probe-console.log`。启动旧档副本后可运行 `drive.py <实例> growth` 与 `drive.py <实例> reload`。测试会修改这个实例中的玩家、游戏规则及地形。
