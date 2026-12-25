# Boss 测试与实机验收

## Super 派工与空间体验复验

所有线程遵循[根目录约定](../AGENTS.md)。在各自的仓库根目录运行以下命令。第一行由 Super 获取全文和指纹，第二行由接收线程将 `EXPECTED_SHA256` 替换为 Super 给出的完整值后执行。第三行是工具本身的回归测试，修改检查工具或工作流时运行。

```powershell
python tools/check_playable_spaces.py --show
python tools/check_playable_spaces.py --expect EXPECTED_SHA256 --show
python tools/test_playable_spaces.py
```

指纹覆盖根指令、完整流程、两份参考文档、同形检查脚本及版本核对脚本，读取工作树里的实际内容，忽略 UTF-8 BOM 和换行差异。工作分支代码可以不同。缺文件、缺必读链接、空文件或指定指纹不符时命令返回非零。版本相同只说明这些文件一致。条件合适时，从仓库根用 `python .agents/skills/design-playable-spaces/scripts/compare_layouts.py layouts.json` 辅助比对真实结构格网，输入和局限见[结构复用与检查](../.agents/skills/design-playable-spaces/references/structure.md)。

涉及场景的任务保留以下证据。局部修改聚焦受影响的环节和相邻区域。审查问题及对应的返工办法见[执行与复验](../.agents/skills/design-playable-spaces/references/review.md)。

| 阶段 | 复验方法与应保留的记录 |
|---|---|
| 结构和逻辑 | 实际生成来源、种子或测例、角色碰撞与净空、连接和可达性、交互前后状态及失败恢复。按设计区分单向、可逆、可绕行和必须受限的路径。保留重复结构的判断依据。 |
| 作者走查与独立美审 | 默认第一人称连续经过关键位置，补充俯视、剖面和不利角度。给出同条件前后画面。独立评审者先看结果，指出影响判断的具体位置，作者修复后按原条件重拍。 |
| 真实生存与首玩 | 在专用世界从正常获取线索和进入方式开始。观察首次停顿、误入、改变决定、实际操作与后果。不给首玩者预读路线。单列隔离样板、指令定位、自动操作与真人结果，未执行的项目保留为待验。 |
| 统一整合 | 在同一构建、同一实例检查跨模块和跨区块接缝、变体、不利地形、重载与回归。验证最终 JAR 内实际加载的资源和审核版本相符，记录提交、JAR 散列、失败样本、修复和复测结果。 |

线程交接沿用项目已有的工作记录。在每处失败下写明场景版本、站位和方向、预期行动、实际偏差、修改位置、同条件复测与邻接影响。不得把工具成功、离线渲染、作者自审或旧版记录记作独立实机验收。

## 验证入口

使用 Java 17 和 Python 3.11+，依赖安装按 [README](../README.md)。从仓库根目录运行。

```powershell
python tools/verify_bosses.py build
```

历史日志和当时的解析器保留在[冻结版本](https://github.com/wioo111/Riftstrata/tree/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088)。在当前源码目录运行下面两行，用独立目录回查已归档的记录。不要把旧日志拷回主线。

```powershell
git worktree add --detach ../riftstrata-history 9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088
python tools/verify_bosses.py history --archive-root ../riftstrata-history
```

| 层级 | 当前入口与证据 |
| --- | --- |
| 构建及静态检查 | `build` 调用 Gradle Wrapper 和 `tools/check.py`，按当前版本找正式 JAR，在工作区的临时副本验证资源可复现、骨骼、UV、动画、已覆盖的时间轴与数据，以及归档内容。 |
| 历史回放断言 | `history --archive-root` 使用冻结版解析器，复核 0.2.0 至 0.3.1 守卫、0.3.0 俯冲、0.3.1 裂隙波、0.4.0 飞行追击与克苏鲁之眼及 0.6.0-dev 独眼巨鹿的已有日志。 |
| 本轮行为验证 | `src/probe` 提供 opt-in 开发客户端探针。守卫日志可显式交给 `tools/check_encounter.py`；俯冲和裂隙波分别使用 `tools/check_ray.py` 和 `tools/check_waves.py`。克苏鲁之眼用例见其 [测试档案](bosses/eye_of_cthulhu/test_plan.md)。 |
| 正式包实机 | 使用独立 Forge 47.3.0 实例，正式合体候选只安装一个 JAR（Forge Jar-in-Jar 内置 GeckoLib Forge 4.8.6）；开发中间包仍另装对应依赖。进入一次全新专用世界并从旧版测试世界副本重载。保留正式实例日志、测试结果和关键截图。 |

自动化和探针只能使用专用、可丢弃的测试存档。复制旧版世界后再迁移，保留原始副本。当前探针使用专用存档和标记文件，可能重置实体、物品、场地或进度。使用前核对 `build.gradle`、对应探针和 [历史报告](../TEST_REPORT.md)；0.3.0 和工作区探针的模式不同。正式 JAR 排除开发探针，不将 GeckoLib 解包混入本模组类路径；经散列核验的完整依赖仅放入 Forge Jar-in-Jar 区域。

每个新增 Boss 都要把下列门槛接入本轮自动检查。当前现成脚本覆盖已列出的资源和历史日志；通用注册 ID 冲突检查、各 Boss 新鲜日志的统一断言、完整诊断矩阵随下一轮扩展。

| 类别 | 必查 |
| --- | --- |
| 构建与资源 | Gradle 与 reobfJar、资源完整性、纹理路径、骨骼层级和引用、动画引用与持续时间、技能事件与关键帧、JAR 内容 |
| 注册与数据 | 实体、物品、音效和数据路径的命名空间与 ID 无冲突，配方可解锁合成，掉落和进度可触发 |
| 行为 | 伤害命中和规避、格挡与重复结算、阶段转换、地形碰撞、异常目标、死亡和移除、召唤物回收 |
| 兼容与回归 | 旧版存档迁移、当前版本保存重载、旧 Boss 技能和召唤、同场运行 |

## 正式客户端验收

1. 从正常合成与召唤开始，验证成功、失败和重复挑战。
2. 看完整模型、前后侧和第一人称。检查贴图、阶段外观、碰撞箱、动作重量、视野遮挡和穿插。
3. 触发全部技能与阶段，逐项演示命中和成功闪避。检查伤害判定与预警一致，使用不同装备验证近战、远程和装备差异。
4. 测墙、低顶、台阶、高差、障碍和地形边缘，检查卡地形、无效追击、目标丢失和召唤物清理。
5. 查死亡、掉落、奖励用途、进度、退到标题并重载、多 Boss 同场。
6. 完成一次完整生存路线与战斗。记录硬件、分辨率、画质、粒子和测试时段，采样平均 FPS 及帧时间波动，比较单 Boss 和同场负载。
7. 保留关键截图与日志，注明视角、输入来源和预置条件。按观察结果修正模型、动作、预警或数值，并重跑相关用例。录像可按需提供。旧日志与相关截图保存在冻结版本中。重新读取历史日志不能替代当前 JAR 的实机验证。

测试报告写清构建与 JAR SHA-256、存档来源、客户端类型、版本、执行方式、预期、结果和证据路径。编译、静态检查、日志复核、开发客户端探针、正式 JAR 实机、自动操作战斗及真人体验分别记录。未执行和失败用例保持可见。

## 0.15.0 出场、结构与性能

专用测试环境使用 Java 17，运行 `./tools/test_rituals.ps1` 验证道具与自然遭遇，再用 `./tools/test_rituals.ps1 -Structures` 验证四个自然生成的结构。脚本只用 .local 下新建的测试世界。需在本机先接受 Minecraft EULA 并备好 Forge 离线缓存。两次测试共用运行目录，请顺序执行。

单人实机可用 `python tools/performance/create_lab.py <超平坦测试世界的level.dat>` 新建隔离实例目录。加 `--repeat` 可生成三场负载测试路线。工具只读取 .local/ritual-test 内的世界头，始终创建新目录。禁止把测试数据包复制到正常世界，测试会改动场地、背包、生命效果、已加载实体和游戏规则。用 Forge 47.3.0 加载生成的 Routes 世界，仅安装合体包。每见 RITUAL_STAGE 待场地就绪后右键，检查 RITUAL_ENTITY 和 debug.log 对应的声音、动画。不要在正常存档执行测试命令。

使用 `./tools/performance/path_parity.ps1` 编译 8bc833c 的旧实现与当前实现，校验采样、插值及存档快照。JFR 以 JDK 17 的 profile.jfc 为基础，设置 jdk.ThreadAllocationStatistics、jdk.ThreadCPULoad 的 period 为 1 s。战斗稳定后执行 20 秒 JFR.start。运行 `java -cp .local/bench15 SummarizeCombat <各个JFR文件>` 导出汇总。限制与实测结果详见[验证记录](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.15.0/README.md)。

## 0.15.2 空间出场测试

用 JDK 17 运行 tools/test_rituals.ps1。DIVE PASS 分别验证无障碍下降、拉起、上限步长和有障碍的扫掠碰撞。运行 python tools/verify_bosses.py build，按 0.15.0 的打包方法生成对应版本整合包。

用 python tools/performance/create_lab.py 专用测试世界的level.dat --spatial 生成十场测试，再用 --side 生成独立侧视场地。只在生成的临时实例中使用数据包，每次看到 RITUAL_STAGE 后约 1 秒使用一次当前物品。用 F2 记录空裂口、穿出、拉起和波浪推进。侧视场地只测试守卫和鳐鱼，检查冰壳有前后遮挡、破口位置固定、俯冲穿过开口。两次都保持粒子最少。日志中的 Manifestation 只代表事件到达，必须检查截图确认实际绘制。
