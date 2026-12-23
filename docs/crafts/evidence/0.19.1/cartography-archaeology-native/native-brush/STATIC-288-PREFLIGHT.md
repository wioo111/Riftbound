# #288 静态预检（实际专服尚未执行的追加项）

已完成：生产工具 python -B tools/generate_crafts_archaeology.py（无写入；默认检查路径），9可疑方块、8模板、5份单roll表与幂等性全部PASS；0.19.0/0.19.1中17个相关归档成员逐字一致。所有目标注册（lost_village / expansion_mine / deep_sea_trench / ice_temple）与奖励注册存在。ArchaeologyLoot.tier 的边界为0–64、65–89、90–97、98–99，恰65/25/8/2，无有效入口证明的8%返回实用物。矿坑与驿站的实用奖励从实际两种金属中二选一。

| I | 区域 | 普通 | 实用 | 线索 | 稀有 |
|---|---|---|---|---|---|
| I44 | 失落村 | iron_nugget | ringing_arrow | 另一处lost_village（排除96格） | record_last_bell |
| I45 | 矿坑和远古驿站 | iron_nugget | scrap_copper_parts / rusted_iron_parts | expansion_mine排除64格 | miners_lamp |
| I46 | 常规海沟和热泉沉船 | prismarine_shard | prismarine_crystals | deep_sea_trench | record_sunken_ship |
| I47 | 两布局冰寺 | blue_ice | silverlight_arrow | ice_temple | record_snowline |

已有真实0.19.1独立天然刷取：seed12001古驿站(15,90,3061)和常规海沟沉船(360,38,-543)；seed2029天然失落村庄满包掉落及未刷完冷重启不重抽，两个方块(750,143,241)/(754,143,250)；seed−50119天然冰寺满包单实物掉落(5435,94,3644)。以上已有原始真实暖/冷日志，不再重复。

待实际运行（独立专服槽未获，不宣告通过）：
1. seed948123已知原生FULL矿坑Start(-68,-251)，expansion_mine_1原点(-1088,-13,-4016)，世界真实刷取(-1076,-12,-4008)，原版深板岩砖承托、四侧可接近；这一次刷子使用满包规则。
2. 同种子热泉沉船原生Start(-146,-26)，thermal_living原点(-2343,15,-422)，实际(-2328,38,-415)原版可疑沙子，先原版刷到已解包实物，再合法生存工具摧毁；20真实tick后零掉落/零库存、冷启动仍为空。属于额外失败路径，非重复常规沉船刷。
3. 私有测试原版LootTable五站各2048固定同种子near/far成对共20,480实际调用；有目录证明必须产生同维度有真实地图数据/锚点的地图；远处无证明必须把每一例线索精确回退实用奖励、不得空图。其他三组相同种子结果必须完全一致；核实数量与分布。所用目录记录是独立受控输入，非天然世界新生成。旧C2已有960原版实际刷取，权重测试集中于遗漏的定量权重/条件回退，避免重复。
4. I16–I19制图使用真实ServerPlayer生存身份、原版CartographyTableMenu；满包shift-click不能扣料、不能预分配新图，原版正常拿取保存相同替代图ID；冷读原图/替代图及其真实MapSavedData。永久失效目录功能修复由独立owner负责，本线不改Wayfinding生产源码；待总控提供最终候选SHA后，用可参数化驱动启动。

私有驱动：brush/run_mine_break.py 948123；cartography/run_cartography_weights.py（默认原正式包，CART_QA_JAR、CART_QA_SHA可明确指定候选，CART_QA_RECHART=1启用修复后制图满包/冷读）。BrushClosure V3 SHA4c0c90c69379bdf3d013aef4851e5f8f9b6da2fa88507cf8fb65ae81d4a5417b；CartographyClosure V4 SHA d538492cef8251b7a880ca6df58e46fb8e180a7012dbc09444faf955e36bc180。单服1CPU/1250MiB；启动前≥3GiB，运行低于1.5GiB正常保存停。
