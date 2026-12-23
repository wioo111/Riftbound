# #61 地貌验收：原版地形、热泉三种子、旧块保护候选

本目录无共享生产源写入、无 GitHub 操作。下列私有包不可给玩家发行，也不覆盖正式统一包。

## 实证

- MAP Mojmap→SRG 必须正向。R1 因错误映射在 Registry 抛出真实 CODEC 缺失，保留其日志/包；无地貌结论。R2 与现行候选 javap 都明确链接 NoneFeatureConfiguration.f_67815_ 与 BlockPos.m_123341_。
- 旧块保护候选只改四个顶层 Feature class、加一个 FreshLandformChunk。资源、ID、原版索引、生成掩码、随机数和 Lake 原匿名类不变。真实 Java17/Minecraft Codec 构造的 BlendingData 单独设置时 `isOldNoiseGeneration=true`、`isUpgrading=false`，旧检查放行，新检查拒绝；新鲜普通 ProtoChunk 新旧都接受，retrogen、已有 start/ref 继续拒绝。17 项通过，实际旧档被改写事故仍未复现。
- 12001：原版 (-728,35,-2342), rot2，9 个实际新 FULL。13 个写入格仍原样，唯一 (-725,35,-2343) 预期 tuff 被原版后置安山岩占据。实际引擎热泉在0:0、安山岩在6:6/7；原版 OreFeatures 使用的 BASE_STONE_OVERWORLD 标签确含 tuff。保留 72 格完整深水、18 个有支撑床格和精确四泡菜。stock A 与 guard B 的全部签名、72+18类位置/typed 状态及 166 个实际索引完全相同。两臂正常四维停止、JVM退出0、零残票。受控角色本轮未游。
- 948123：(-1097,37,-1941), rot0，9 个实际新 FULL，14/14 签名全部保留，72深水、18支撑。A/B 冷读 typed 完全一致，运行全166索引一致，正常四维STOP/exit0、零残票，两个真实 session.lock 可重新获取。未声称角色实游。
- -50119 历史正式样本另有两自然水道（13/14，后期铜矿允许），实际空手无药双道普通生存往返，详见已入仓 seep-closure。以上三独立种子证明自然存在，只有 -50119 具有真实合成角色往返。
- Glade本轮三处皆不算通过。seed12001 g1真实蕨与蘑菇，g2真实树叶，g3真实树叶与三个树干；当前设计避开它们。完整索引表显示原版树/蘑菇早于 Glade 9:80。另用精确的原版 place RNG 对四种子29,147去重存档槽取样，116个合规随机位置中26个实际FULL，两处满足六点宿主群系，原植物门禁通过0。无增加概率、绕过植物或伪造正例。
- 旧冰肋不是后来的开放Grotto。既有档4种子24,689槽有418个按原7:7准确通过的随机中心，83个FULL，满足三个原冰峰/雪坡宿主采样0。没有旧冰肋物理生成正例，不代表此地貌无法生成。12001开放Grotto的实机真实证据保留单列。

12001 B 原始摘要把带空格的 Forge save 行误漏读且严格未接收安山岩，原日志/报告均保持不变。 `recheck_seep_r2.py` 独立复核实际 STOP 后的四条维度日志、残票、原始 SHA 及相同位置写入并生成独立 `receipt-derived.json`。不是重复执行，也不改旧报告。948123两臂出口证据不涉及该误判。

## 待槽后执行，以下均未开启

每次只允许一个1CPU/1200MiB专服，启动前≥3.5GiB、低于1.5GiB正常STOP。原始存档只读。不存在预清区块、结构放置命令或制造旧档事故。

1. 晶窟+湖合用一套 seed2029 A/B 运行。已有自然扇形(-80,-28,416), rot3，湖(-11,6)已有15自然源水证据。母本湖窗口并非空，脚本自动创建整个全新同种子世界，不改母本；该两位置在一臂一次启动。
   - `python -B qa-landform61-guard-worker/batch.py B 2029 26674 guard-fan-lake-r1 cr lk`
   - `python -B qa-landform61-guard-worker/batch.py A 2029 26674 guard-fan-lake-r1 cr lk`
2. late Cascade 使用真正历史 B 正例 seed -50119，(-151,24,-135), chunk(-10,-9)；以前在(1,-15)早期阶段失败不重跑。
   - `python -B qa-landform61-guard-worker/batch.py B -50119 26674 guard-cascade-r1 ca`
   - `python -B qa-landform61-guard-worker/batch.py A -50119 26674 guard-cascade-r1 ca`
   - A为本轮 guard之前的已有 late Cascade生产包，不能用历史无此Feature的旧A代替；两值均须 B/A 同现封闭独立水源与落水、至少两保留自然源和真实五站干路。长期原生水更新/走路证据另验。
3. 旧冰肋仅有精确读档负例；不要盲跑 `ice` 单点并称通过。须先建立实际可复跑的天然正例，另核目前主特征 Grotto 或第二种子。

每臂实际 runner 生成 `receipt.json`、`raw.log`。配对命令：
`python -B qa-landform61-guard-worker/verify_pair.py <A receipt> <B receipt> cr lk`（或 ca/s2/t1）。核对相同种子、源母本、真实完整索引、终止、原生日志 SHA，以及各位置独立正例的 scoped typed payload；不声称全地图对照。

#60 的 `qa-dungeon60-worker/run.py` 本轮实测槽暂未分配，已按真实 Forge 保存行格式先验收其解析器，可合并 Seed2029 新门/图书/祭坛互动采集，正式档未改。#67 `qa-respite67-worker` 使用已证正向的观察器，补24实际区块就绪、首次真实死亡、重叠续期、过期和重启；也未实机启动，保留“实验室”与天然事件的证据边界。
