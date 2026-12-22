# 技术架构

## 固定环境

| 组件 | Riftstrata 基线 |
| --- | --- |
| 游戏与加载器 | Minecraft Java Edition 1.20.1、Forge 47.3.0 |
| Java 与映射 | Java 17、official 1.20.1 mappings |
| 构建 | Gradle Wrapper 8.8、ForgeGradle 6.0.54 |
| 动画运行库 | GeckoLib Forge 4.8.6（正式合体包内置；开发中间包另装） |
| 资源制作 | Blockbench 兼容 Bedrock/GeckoLib JSON、Python 3.11+、Pillow 和 NumPy |
| 主要场景 | 单人生存，本地集成服务端 |

配置见 [gradle.properties](../gradle.properties)、[build.gradle](../build.gradle)、[mods.toml](../src/main/resources/META-INF/mods.toml) 和 [Wrapper](../gradle/wrapper/gradle-wrapper.properties)。运行时元数据的接受区间用于依赖加载。验收始终使用上表精确版本。

## 模块边界

长期边界为注册与初始化、独立 Boss 内容、最小公共战斗/空间/运动能力、必要世界遭遇调度与持久化、客户端渲染与资源、离线开发与测试工具。按职责演进现有包结构，避免为目录形式迁移已经稳定的实现。

| 原版能力 | 采用方式 |
| --- | --- |
| Entity、Attributes、GoalSelector、MobEffect、冻结、火焰、伤害 | 实体行为和状态以原版语义运行，Boss 只定义独特决策和时序 |
| 天气、生物群系、时间、月相、标签和游戏规则 | 用于遭遇资格、环境判定和世界影响，与 Forge 事件共同约束副作用 |
| Advancement、Recipe、LootTable | 玩家进度、配方、奖励和首次击杀 |
| 实体 NBT、世界 SavedData | 分开持久化实体自身状态与维度内事件，保留旧字段兼容 |

| 位置 | 职责 |
| --- | --- |
| `Riftstrata.java` | Forge DeferredRegister 管理实体、物品、音效，绑定属性和创造标签页 |
| `FroststoneGuardian`、`RiftRay`、`RayPup` | 实体、目标选择入口、属性、同步数据、Boss 条、死亡和召唤物管理 |
| `combat/Action`、`Decision`、`Strike`、`Encounter` | 霜岩守卫技能表、选招、几何判定和服务端调度 |
| `combat/RayAction`、`RayFlight`、`RayEncounter`、`RiftWave` | 裂隙鳐动作、飞行碰撞、状态机与波带几何 |
| `combat/AerialPursuit` 与克苏鲁之眼实体 | 飞行追击的锁向、扫掠及制动，克苏鲁之眼独立选择阶段和连冲 |
| `*Animations`、`client/*Renderer`、`client/Warnings` | GeckoLib 资源绑定、骨骼播放、材质、预警和表现 |
| `src/main/resources/assets/riftstrata`、`data/riftstrata` | 客户端资源和服务端数据包 |
| `tools`、`src/probe` | 资源生成、归档检查、专用客户端探针及日志断言 |
| `encounter/EncounterScheduler`、`EncounterSavedData` | 低频轮询、警告、生成频率、重复生成保护、结束及维度内状态 |

## 公共能力审查与迁移

| 能力 | 现有边界与处理 |
| --- | --- |
| 攻击时间轴、命中追踪 | 守卫 `Action`、`Encounter`、`Strike`，裂隙鳐各波段接触掩码，巨鹿本地动作表。保持各自的判定语义 |
| 空间几何、高速扫掠、飞行 | `Strike` 的地面几何、`RiftWave` 的局部坐标和 `RayFlight` 的碰撞与移动；`AerialPursuit` 提供锁向和追击。两者优先复用，各 Boss 保留独立选招 |
| 身体轨迹历史 | 世界吞噬怪功能分支维护分节运动历史；第二个真实使用者出现后评估最小可复用表示 |
| 召唤物归属 | 幼鳐和克苏鲁之仆保持独立的主人 UUID、寿命、清理及读档规则。有相同生命周期要求时再提取 |
| 动画同步 | 保留动作标识、已过 tick 和阶段的实体同步字段。服务端结算，GeckoLib 据同步状态表现 |

维护新 Boss 时新增自己的内容及档案、注册和数据，接入适用公共能力并增加独立测试。公共模块接受当前动作、几何或调度规则，不按 Boss ID 路由。拒绝万能父类和无使用者的预制模块。

## 世界遭遇与持久化

- 由 Boss 定义资格、自然触发、预警形态、出生点和事件表现。调度器只持有一次警告或一个活动 UUID、冷却、必要时间及退款信息。自然轮询有固定预算，每次只选一名候选玩家；仅查询已加载区块。生物群系、天气和时间直接读原版状态。
- 世界状态随所属维度的 SavedData 保存。实体 NBT 记录战斗阶段、归属和可恢复状态；个人进度走 Advancement。维度限制由 Boss 规则声明，禁止暂时卸载的实体因查询缺席被判死。仅实际销毁、死亡或确认加载后的到期实体释放记录。
- 独眼巨鹿原型沿用 `riftstrata_winter` 存档文件及已用字段。自然遭遇改为主世界雪地降雪夜晚，主动召唤沿用敌对信号弹。保留已有注册 ID、普通战斗和奖励。低血狂暴、冰冻与建筑标签、尸体和一次紫水晶复活与既有存档继续兼容。重击可衔接冰裂或扫角，晶体形态独立管理投射和晶体再生。原型设置文件可以留在旧存档中，运行代码不再读取这些开关。

存档 API 依据 [Forge 1.20.1 SavedData 文档](https://docs.minecraftforge.net/en/1.20.1/datastorage/saveddata/)。

服务端决定目标、移动、阶段、锁定、冷却和命中。客户端消费同步数据绘制动作、特效和预警。新技能应共享可复用的判定参数，音效和特效使用同一时间轴。先用现有组件解决需求。同一技术需求在两个 Boss 出现时评估公共实现，保留各自的选招、阶段和特色机制。

## 存档契约

- 保留 `riftstrata` 命名空间以及已发布的实体、物品、进度、配方和既有资源标识的兼容性。字段改名或语义变化时提供旧值读取、默认值和迁移断言。新增临时实体管理归属、数量上限、超时及主人消失后的清理。
- 守卫读取早期 `SlamNext`，保留生命、阶段、冰甲、动作历史和技能冷却。中途保存以恢复时间代替未完成动作，避免加载重播攻击。
- 裂隙鳐保存 `RaySecond`、`Molted`、可选 `MoltAge` 和 `Refocus`。0.3.0 的未完成冲刺在重载后取消，保留蜕变进度，清理旧幼鳐。后续状态变动须用真实旧档副本验证。
- 测试覆盖 UUID、生命、阶段、物品和进度，检查攻击中途、转换前后、召唤物存在时保存退出。检测重复伤害、重复发奖和孤立召唤物。


## 玩家成长

`progression/PlayerProgression` 持有玩家 Capability 和唯一的服务端魔力入口。Boss 奖励通过 `getMana`、`getMaxMana`、`getManaRatio`、`canConsumeMana`、`tryConsumeMana`、`restoreMana` 与成长计数取得状态。物品用 `cast` 统一应用附魔折扣、最低消耗和冷却。注册与协议见 [玩家成长架构](progression/architecture.md)。`EncounterScheduler.naturalCandidate` 为独眼巨鹿和坠星提供相同的低频候选轮转。

## 诸界寻踪与长夜无归

- `world/wayfinding/Wayfinding` 独占入口解析与有限缓存，将真实验证过的入口写入维度级 SavedData，原版地图及交易只消费有证据的入口。区分 AREA 与 ENTRANCE；不加载未探索地形。
- `encounter/BloodNight` 随现有 WorldEvents 低频调度，按世界日时钟与既有 EncounterSavedData 保持阶段，实际村庄外框共享活动预算。
- `world/longnight` 使用原版村民、钟、地图、藏书台、床、烛、时钟等。返程限已经生成的区块与玩家真实睡过的床，短期票释放且事务只扣一次。
- `world/wildlife/LongNightCreatures` 持有八种独立生物与原版刷怪入口，服务端负责动作和反制；Geo 资源和音效由独立生成器维护。
- 纯客户端渲染与网络视图隔离；玩家可主动忽略线索与夜晚事件。私有验收探针位于 tools 或独立测试目录，不进入发布 JAR。

## 0.19.0 三个里程碑接线

- 定位与已见证的入口统一由 `world/wayfinding`，原版地图和重新勘测使用同一份持久目录；自然村庄、真实墓门、路径线索和传送不得发出无法证实的目标。
- 长夜血月、雷暴和门环实际状态接入现有调度及玩家行程，红石设施读取真实状态。使用局部有界事件查询；无第二套世界调度或无条件全图扫描。真实返回时仅关闭同一旅程的门环感应，原门配对仍可留存。
- 百工奇术的普通制作、熔炼、烟熏、烹饪、锻造台和织布机尽量由原版数据与菜单执行。手动高炉回收的特殊交互不能被普通漏斗当可复制配方；魔力、武器修复、附魔及装备标记沿用既有物品与玩家成长。灵魂营火/炼药锅复用原版方块占槽与状态，并在服务端处理扣除、返还和中断恢复。
- 石材与考古位点为当前真实结构模板的有限替换，同一模板来源及原有外形保留；只有新生成区块会产生新内容。原版旧档不重新生成。资源生成器按固定顺序重建共享文件，之后按翻译键增量聚合双语资源。
- 编译、原生专服观察器与生产包相互隔离。验收矩阵、生成脚本和实际证据见 [百工奇术](crafts/QA.zh-CN.md)。不将私有测试类或日志打包入成品。
