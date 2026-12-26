# 重塑诸界 #329：常见原版怪物实际自然占用整改（第一候选）

## 已实测问题（不是整改后验收）

原生 Forge 47.3.0 / Java 17，原正式源码 `d6756a052457d102555f10d12cd763bc2a87c2fc477b387b100dcad8b209377d`，JAR `fb87b3b8b5d234b664a00ac7f4fd45445f81d8a271c0be97d73dbb87977b13ea`，原生固定 seed `7105814753089342048`。同生存观察者、同正常难度、289 可刷新区块、每窗口 2400 实际 tick /24 样本、无漂移重置、无出生归因缺失、不修改地形。唯一控制数据包覆盖 `riftstrata:ordinary_hostile_weights` 为 `forge:none`。测得平原僵尸权重 95→29；权重不是最终出生数。

四类顺序固定：僵尸、骷髅、蜘蛛、苦力怕；存量为每100tick真实范围内活体采样之和，出生必须原生 NATURAL finalize + UUID live join 实证。

| 场景/实际层 | 四类候选尝试 | 四类placement允许 | 四类真实出生 | 四类存量积 | 模组真实出生/存量积 |
| --- | --- | --- | --- | --- | --- | --- |
| 白地洞 (0,-33,0)，地下 | 157→129 | 122→99 | [24,39,4,30]→[26,33,5,17]，97→81 | [416,590,126,487]→[389,553,130,375]，1619→1447 | 4→13 /61→205（含非自然原守卫） |
| 夜地表 (0,101,0)，地表 | 83→81 | 13→15 | [3,3,1,5]→[0,5,4,5]，12→14 | [86,87,66,83]→[70,113,38,117]，322→338 | 4→13 /81→175 |
| 同夜地表窗口，地下 | 108→134 | 90→102 | [20,32,6,18]→[15,24,9,30]，76→78 | [394,437,114,297]→[162,346,101,431]，1242→1040 | 1→3 /36→108（含非自然原守卫） |

白天地下四类实际平均67.458→60.292，−10.624%，绝非目标−60–75%；全敌对总存量积恰为1718→1718，确认 NATURAL 活体存量积1690→1694，均值70.417→70.583。原生共享 MONSTER cap 持续填满。白天地下模组候选49→158，其中非尖啸43→141、均未过placement；尖啸通过5→13，真实出生4→13。地表四类平均13.417→14.083，不降反增，模组出生增多并不足以完成绝对减量。两件固定位置试验原生32格LOS、敌对实际锁定均无数据，故不把它们等同真实移动探索体验。夜地下独立窗口仍等待原始正式测量。

原始记录哈希：

| 固定原生场景 | control native.log SHA-256 | modified native.log SHA-256 | control/modified receipt SHA-256 |
| --- | --- | --- | --- |
| underground_day | f51ad91992ea80bf1d968c781a8604992b72fc667ed4609816f7eaeb76976d02 | 7779adb30abd2f0a3aaa5101353e77f812a7ead0f976a8d5a6d869a7219cf632 | e7c54121db289f2ac321a19f17d3369d2bcb16d0226fe413f48b56788550e49e / 34892352de0fabad54f388d1dc6c26750370130633f7e521b88a58f839a0fbc3 |
| surface_night | bf77ea0fe7a70a27be552bb4c452923f0c87e1d01909c3fa600b26d240920537 | 24505a16971d9df87e0c038cef66c1d62ed62cd75506288226ada70ab995a27f | 93b9c0a03cc689794a73d045ceaaac0ca59600636a9762a9a3de7d91e5bd5e6e / 63c26cff0bbc3b33f5ed2d338376b0e70cf2427e9b6037e4e2c53507287ae |

## 根因及本轮有限改动

原生 NaturalSpawner 的每区块 `canSpawnForCategory` 使用共享 MONSTER 槽位，随后反复从真实 `WeightedRandomList` 抽取候选，失败并不占槽；四类权重约30%无法单独约束实际存量。Forge 47.3.0 原始补丁的 `getPotentialSpawns` 接收原生 biome/structure 实际表，构造复制列表但保存每个 SpawnerData 原对象。固定映射 classfile `ChunkGenerator.getMobsAt` 分别直接返回 structure override 的 `spawns()` 或 biome 当前 `getMobs()` 对象。NaturalSpawner 选取后对真实候选位置再次调用该表做成员检查，再调用 `SpawnPlacements.checkSpawnRules`。实际 Forge 事件依序 PotentialSpawns、SpawnPlacementCheck、PositionCheck、FinalizeSpawn、EntityJoinLevel。

第一候选：保留四类30%权重、原组规模、原有怪物/特殊来源；对仅能证明当前真实普通biome源的四类 NATURAL、原placement成功（DEFAULT、defaultResult=true）增加本地存量预算24。仅在事件中读取原生已加载空间实体索引，按实际非旁观者玩家原生128范围，对四类活体非持久实体计至24短路。每玩家20tick且移动<8格的缓存，以及真实许可候选的短暂保守预留，防止反复抽取和重叠玩家重复入选；无长期数据库、每tick扫描、全区块加载或删除。原版刷怪笼、指令、转化、袭击、特殊来源、固定守卫及所有其他类型的出生不被本门禁修改，原有非持久四类个体计入局部占用但自身既有行为不变。原生实际后续位置碰撞可能拒绝许可候选，预留在下一20tick快照更新。无需迁移存档，服务器停止/玩家离开清除弱引用快照。源证明不确定、修改器不是真实指定实例、异常或其他事件理由，回退原生。

新增既有裂岩潜虫 ordinary_cave_ecology 稀有1只/组、权24的 biome 行，原 corruption 行与所有 AI/攻击/掉落保留。新路径只在 Overworld NATURAL、真实加载、y≤35、地下遮天、真实岩面、原版怪物光照/难度 checks；明确排除 deep_dark。与既有权重修改器同一控制数据包开关，关闭后无新生物行和门禁。未增加实体注册、素材或机制。设计不等于新版真实出生或密度完成。

## 复测要求

精确同新版 release JAR、同原生观察器协议、固定同一 seed/锚点分别做三个全新的配对自然窗口；保留分种/分层原始候选、实际出生、所有来源与已证NATURAL存量、其他原版和模组绝对数。控制证明实际注册是 `forge:none` 且新普通Crag行不存在，处理组证明当前 exact modifier、新Crag行24/1/1并保持原生cap。实际加载岩洞和夜地表分开；旧种子失败不可改选。追加有限原生特殊来源、非白天暗处、普通与结构覆盖的身份对照以及两个重叠玩家/离线重登无持久修改；静态模型不替代原生。预算24仅首轮假设，不宣称两层已达标。独立评审后收紧原生来源证明与分层预算：

- `PotentialSpawns` 只记录实际第二次候选成员查询的最邻近 ForgeFactory → NaturalSpawner.mobsAt → canSpawnMobAt → isValidSpawnPostitionForType 的相邻类与 JVM descriptor；`SpawnPlacementCheck` 只在最邻近 ForgeFactory → SpawnPlacements → 同一个 native valid-position descriptor 成立时允许预算判断。不使用映射名；进一步锁定最邻近 EventBus 6.0.5 的真实双参 dispatcher `post(Event,IEventBusInvokeDispatcher)` → 单参 `post(Event)` → 紧邻 ForgeFactory，再检查原生类与descriptor。第三方直接嵌套 EventBus.post 即使没有额外 ForgeFactory、外层真实原生栈仍在，也必须在最近 post 后的外部监听处失败，不能跳过。cheap scope 通过后每次最多32栈帧。任何不匹配即消费/清理凭据、保留原生结果。Forge EventFactory 在所有监听返回后才读取未修改视图的背后实际列表，因此记录 live list，并在真实 placement 阶段重新验证实际 loaded biome 行的逐项对象身份和候选类型；后注册的监听修改列表也不会误触门禁。
- 同一个≤24个加载实体的空间查询。aggregate已满时无需分类；少于24时才对实际活体当前BlockPos通过 `getChunkNow`、已有 `hasPrimedHeightmap(MOTION_BLOCKING_NO_LEAVES)` 的FULL chunk，取原生 `chunk.getHeight(...,x&15,z&15)+1`，与QA原生 `Level.getHeight` 语义一致。`y >= top-2` 为地表（包含树荫真实地面），其余地下；缺失/越界不读取不priming，不拒绝分层，只使用已知aggregate。新候选按出生层为每个重叠玩家短预留，未知层使该快照回到aggregate。原生 noise generator 精确类和 OVERWORLD/LARGE_BIOMES/AMPLIFIED 正式设置才分层，非标准/flat保留aggregate24。
- 地表旧均值13.417的60–75%减量目标上限为5.367，首轮预算5；夜地表窗口地下旧均值51.75的剩余目标12.938–20.70、白天地下旧67.458的剩余目标16.865–26.983，交集16.865–20.70，首轮预算19。5+19=24，不把一个层级的额度借给另一个层级；这些是实测旧基线驱动的预登记假设，不是保证所有地形的绝对数量或实际密度。跨层运动、快照期间实体消亡/非自然进入、20tick保守预约等均可影响实际存量，必须留真实数据。
- 原生源、注册、实际岩面和低亮条件独立保留；普通Crag新分支同时核实 exact active ordinary modifier，控制forge:none或外部新增普通row不会无条件开启新栖息逻辑。原腐化、旧结构固定出生及其他特殊理由不受此新增gate触及。

原生 ABI 已直接读取固定 Forge 官方映射 classfile：`ChunkAccess.getHeight` 缺map会 `Heightmap.primeHeightmaps`，已加载存在则返回 firstAvailable−1；`Level.getHeight` 已加载返回该值+1；`LevelChunk.getStatus` 恒FULL。所有实际方法、类和descriptor已核；真实新包编译和原生运行、源证明实际开销、分层实际密度、旧档/多人及多种子自然体验均待独立真实验证。
