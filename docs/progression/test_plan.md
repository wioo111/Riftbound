# 玩家成长验收

基线 `bb6a192`，交付源码 `9d7896a`，Minecraft 1.20.1、Forge 47.3.0、Java 17 与 GeckoLib 4.8.6。历史日志回放与本轮客户端实验分别登记。所有自动输入在专用副本运行，Java 探针与触发标记文件独立于安装包。

| 场景 | 证据与状态 |
| --- | --- |
| 构建、资源、归档、历史 Boss 日志 | `python tools/verify_bosses.py build` 与 `history`。专项检查配方与解锁、标签、战利品、生成注册和 JAR 内容 |
| 旧档首次加载、生命与魔力满阶、上限保护 | 旧版裂隙鳐存档副本，初始 20 HP / 20 MP，探针使用 11 颗生命水晶和 10 颗魔力水晶，各剩余一颗。生命提升 I 与吸收并存，最大生命 44 |
| 死亡与重生 | 实际死亡数据复制，40 HP 与 200 MP。启动期捕获过 Forge 旧 Capability 句柄异常，修复后重测 |
| 维度与保存 | 传送至下界、末地及回主世界保持计数。真实末地出口经制作人员名单返回成功。退出并重进在零饥饿条件下恢复退出前精确的 188/200 MP |
| 两种法杖、恢复及装备扩容 | 僵尸实扣伤害和单次施法成本通过，金质扩容 III 胸甲将上限增至 230。零饥饿从 188 MP 连续完成 15 次星辉施法，余 8 MP；再次施法保持 8 MP，耐久记录为 15。创造模式施法保持原 MP |
| 自然生存流程 | 新种子在 20 HP / 20 MP 开始，铁镐采天然晶簇后升至 22 HP；自动拾取 3 颗自然星，在原版合成台制作并使用魔力水晶，升至 40 MP。合成紫晶法杖后命中真实僵尸。探针传送玩家并预置铁镐、常规材料和录制地形 |
| 奖励链 | 用信号物品召唤霜岩守卫，紫晶弹命中。使用指令结束战斗，随后拾取掉落的冰川核心并使用原版配方制成凛冬裂刃。实测强化霜风由 40 MP 降至 5 MP 及命中尸壳。寻影虹瞳和流风鳐翅另有服务端消耗及效果记录 |
| 酿造与采集规则 | 原版酿造台输出普通、强效、再生、扩容和普通喷溅魔力药水；饮用瞬回 40 MP，牛奶清除魔力病。对天然晶簇调用原版采掘掉落，时运 III 给一颗水晶，精准采集给一个完整方块 |
| 恢复与性能 | 成功睡眠实测 54.615 → 200 MP。零饥饿测试在长时间施法和耗尽阶段停止恢复。录像场景的两次 Forge TPS 样本均为 20 TPS、平均 Tick 约 3.8–4.7 ms，取自最终末地修复前的版本，未建立大型长期存档的性能基线 |
| 地下自然晶簇 | 三个种子、1,587 区块，见[数值报告](balance.md)及各位置采样 |
| 待补齐的覆盖 | 所有饥饿与移动档位的量化实测、附魔台/铁砧/砂轮组合、全部 GUI Scale 和坐骑组合、真人无辅助整条生存路线、同甲条件下的弓和两把法杖对照、所有 Boss 的本轮全技能回归、内存长跑与实测网络包频率 |

世界扩展的装备减负新增 [物品与配方核对、模式和边界验收](equipment-usability.md)。静态入口：`python tools/check_equipment_usability.py`。正式实例中的寻影虹瞳双模式、存档回归和三区生存验收另记。

## 运行

```powershell
python tools/verify_bosses.py build
python tools/verify_bosses.py history
python tools/check_progression.py build/libs/riftstrata-0.7.0.jar
python tools/fixtures/progression/sample_world.py <world1> <world2> <world3>
```

生成抽样脚本使用 `nbtlib` 解析存档。客户端探针需要专用实例根目录下的空文件 `riftstrata-progression-test`，将 `ProgressionProbe.java` 和 `ProgressionRecording.java` 用 Java 17 编译并打成 `Premain-Class: ProgressionProbe` 的外置 agent JAR，启动时使用 `-javaagent:probe.jar` 并输出 `probe-console.log`。启动旧档副本后可运行 `drive.py <实例> growth` 与 `drive.py <实例> reload`。测试会修改这个实例中的玩家、游戏规则及地形。

可运行 `drive.py <实例> portal` 利用独立测试区的真实末地出口复测。录像使用 `record_start` 和 `record_stop` 指令启动外置探针帧采集，FFmpeg 写入无声 MP4。

[安装包及运行文件索引](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.7.0/README.md)。
