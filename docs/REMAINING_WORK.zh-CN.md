# 待办与历史开发归档（统一追踪入口）

**完工规则：未完成的功能继续开发、修复与真实验收。** 历史归档只用于备份和恢复；所有尚未完成的事项保持活跃，只有实际完成并满足验收条件才结项。不得将行政关闭当成完成。

当前正式发布：[v0.19.1](https://github.com/wioo111/Riftstrata/releases/tag/v0.19.1)，唯一生产 JAR SHA256 `a0eb564ab5e5f2636f559e4c88e92bb7cf9761ab69c702d05767c543a42cf2e4`。该 JAR、发布标签和历史包保持原字节。补验和实际修复继续在统一源码上进行，新的玩家包只在生产修复通过验收后重新构建。

归档前 main：`8ae004673ea820a49f01797dd1d79125085dd328b90c39b31ea5ae564f0195bf`。完整归档路径和校验：[`archive/pre-cleanup-20261223`](https://github.com/wioo111/Riftstrata/tree/archive/pre-cleanup-20261223) → `c0c72643514df73fc4ed27a77f744a315fa9b0cc652dec6b6b6206fb256e06ff`；[分支恢复映射](archive/20261223-branches.csv)；[工单索引](archive/20261223-work-items.json)。本地完整 Git bundle 314,152,052 字节，SHA256 `18d8dde8c87ed92428c02860b856f623e8fb5794fee36a02c94877668e076078`，独立完整恢复及 fsck 已通过，全部168远端头与186原始refs核对成功。完整119个工单正文、评论、审查及差异数据保存在私有 A 盘归档，原GitHub记录亦可查。所有原PR/Issue及原提交 SHA 永久保留，原始正文和历史评论保留。

## 本轮已满足功能验收（等待远端确认关闭）

- [#15](https://github.com/wioo111/Riftstrata/issues/15)：在既有六种破眼顺序、部位独立状态、死亡与冷读专项证据上，追加真实末地祭坛召唤（消耗一枚）、普通钻石防护IV生存角色原版力量IV弓23次充能释放，三真眼先后释放、核心170HP保持封锁直到三眼均破坏，实际击杀、拾得原生4夜明碎片，原版合成菜单消耗3制作月华护符，再实际施展12魔力、耐久1、冷却与抵抗生效。独立冷进同UUID、同末地位置、护符耐久和1剩余碎片一致，九实际区块无原Boss/真眼/重复掉落。两次真服零强加载、四维保存exit0；晚期装备与场地系受控前置，非真人完整游程，图形和综合性能仍由统一回归覆盖。[完整闭环](world/evidence/0.19.1/moon-death-closure/survival-ritual-reward/receipt.md)。

- [#257](https://github.com/wioo111/Riftstrata/issues/257)：十类恶地聚落实际结构与真实战利品；真实 seed12001 马车五列支撑由原0/1格补齐为7格、105点112米双向路线，seed735 实走183点189.95米，seed−50119 原生矿井马车、14台阶与703刻潜行，受幽灵攻击中断后同一玩家与损耗原样冷续，从真实击杀、铁镐破上下两层墙到返回原街，16.13HP。三种子存盘区域记录、地形适配与路线实际验收；密度为有条件局部占有率及候选下界，不声称无偏全局密度。全部参与的专服正常四维保存退出；非真人/客户端体验。[三种子链证据](world/evidence/0.19.1/badlands-multiseed-257/final-receipt.json)、[马车地基真实修复](world/evidence/0.19.1/wagon-ground-mine-route/final-receipt.json)。

- [#14](https://github.com/wioo111/Riftstrata/issues/14)：真实天然深海神殿外，原版三叉戟生存战两次蜕变与击杀；冷读同一玩家、同一三鳞片掉落实体后真实拾取；第二个海螺实际消耗生成另一280HP成年妖龙，同一实体再冷启，原版船真实乘坐后458刻撤退并正常移除，无新增掉落且原3鳞片保留。三个原生服四维保存、exit0，浮空输入夹具失败保留并以真实船修正。图形动作与真人体验由综合回归区分。[真实证据](world/evidence/0.19.1/boss-death-commit-closure/wyrm-native/trident-survival/receipt.md)。

- [#13](https://github.com/wioo111/Riftstrata/issues/13)：真实原版白天拒绝且不耗机械蠕虫、夜间供能露天灯具消耗1召唤330HP毁灭者；真正39次原版弓释放/26次根伤害，头身尾都扣同一血池；372个蓄力样本、实际探测怪，另一条世界吞噬怪30+体节同场769刻且击杀毁灭者后仍活、归属体节正确清除，3普通+1充能棱镜均实际拾取。另一Boss为控制夹具置入，未声称自然双Boss召唤；4维保存exit0、零强加载。[真实证据](world/evidence/0.19.1/boss-death-commit-closure/destroyer-stock/receipt.md)。

- [#12](https://github.com/wioo111/Riftstrata/issues/12)：真实猩红地形困难生存控制场，脊椎正常扣1，20个真守卫均计入玩家击杀且不掉奖、本体148HP未绕过保护；735刻开核、761刻暴露、原生安全瞬移、六阶段及三个镜像位置无额外受击实体；真实弓51次释放/19次本体伤害，击杀后同玩家拾取全部3份神经组织，20HP，四维保存退出0。剩余法器与画面细审交由战斗/综合回归，不将本轮宣称真人或自然装备收集。[详细证据](world/evidence/0.19.1/boss-death-commit-closure/brain-stock/receipt.md)。

- [#258](https://github.com/wioo111/Riftstrata/issues/258)：七武器五弹药剩余原版附魔、换手、穿透与音效功能实测；真实多箭旧重复触发8.1→修复6，普通首次仍8.1；深井原版铁砧节流III实测12→9；67项其余原生行为和46项破防/Boss及体节对照；真实两语正常与Shift共48屏，拉弓、弩装箭/烟花、发射、耐久；[原生闭环](world/evidence/0.19.1/wild-weapons-258-closure/receipt.json)与[实机补验](world/evidence/0.19.1/wild-weapons-258-native-gui/README.zh-CN.md)。苍白弓短文后继由#261最终包复验。未声明逐帧精确弦态或真人全程。

- [#11](https://github.com/wioo111/Riftstrata/issues/11)：剩余普通铁装生存完整战在真实Forge服的隔离天然沼泽通过，20HP角色原版弓射21箭命中19次，击杀、唯一弹跳器掉落拾取与使用、再次消耗皇冠唤战均有证据。为隔离前两场原版僵尸干扰，第三场关闭额外自然刷怪；无战斗中传送、无Boss数值替换。未声称真人或开放混战。[真实三轮日志](world/evidence/0.19.1/boss-death-commit-closure/king-slime-stock/receipt.md)。

- [#62](https://github.com/wioo111/Riftstrata/issues/62)：四群系原生FULL、独立气流、双玩家配对/破门回退、实际末影珍珠同维位移保留返回、固定UUID独立两进程冷读与空手返程同样真实通过，2枚碎片与配对保留。[原生证据](world/evidence/0.19.1/far-rift-62-final-native/README.zh-CN.md)。最终统一包仍做增量回归。

- [#177](https://github.com/wioo111/Riftstrata/issues/177)：真实更名前0.16.1官方单包与本地构建输入706文件匹配历史两生产等同提交；当前0.19.1原生Forge旧合成档28项、两个原有Boss UUID/HP、4277数字注册ID与三原方块位置、同一玩家跨维往返均通过，外部迁移工具及失败守卫测试通过；历史证据保持原字节，现行源码和完整JAR扫描零旧标识。
- [#251](https://github.com/wioo111/Riftstrata/issues/251)：双语13节点、真实改键K、首入、GUI缩放及构造旧状态重登补九篇；历史旧版二进制档未重新加载（按用户此前要求停止旧档专项）。
- [#276](https://github.com/wioo111/Riftstrata/issues/276)：C12真实远床冷重启17项、正常睡眠4项，并在正式0.19.1追加31项双玩家/换手/毁床/战斗/超时/重复/消耗；均完成。
- [#281](https://github.com/wioo111/Riftstrata/issues/281)：原C1高炉及手动回收54暖/3冷，原版配方和箱子去重，正式0.19.1真实受控掉落53项、七类天然生物入世及真实击杀/掉落全部取得证据，最终两类真实保存并正常冷启保存退出。
- [#282](https://github.com/wioo111/Riftstrata/issues/282)：28配方，20食物，实际食用/营养/魔力及满背包原版容器归还、冷重启；正式0.19.1实证。
- [#285](https://github.com/wioo111/Riftstrata/issues/285)：既有36–41配方、I32–36发射器、漏斗/投掷器和实际C7/C8传送共鸣；追加真实守村电路及冷重启7项、5类弹药连续脉冲与空弹20项、实际1200刻超时，正式0.19.1真服保存退出0。
- [#286](https://github.com/wioo111/Riftstrata/issues/286)：既有C3/C5锻造、铁砧、砂轮主流程；正式0.19.1原生追加25项及真实客户端30样本精确15%空中转向。
- [#287](https://github.com/wioo111/Riftstrata/issues/287)：十药、九特殊交互在既有C5实测基础上补齐正式0.19.1全变体、效果、旧药、失败及重载。
- [#288](https://github.com/wioo111/Riftstrata/issues/288)：永久失效地图修复 c923b142 合入；两个真实天然入口旧图 id2→新图 id3、同副本替代目标不漂移、原版两玩家复制拾取、锁定/满包/最大缩放拒绝，五处天然考古刷取、半刷破坏与冷重启、20,480 次实际战利品表调用均有证据。[完整实测](crafts/evidence/0.19.1/cartography-archaeology-native/RESULTS.md)。
- [#277](https://github.com/wioo111/Riftstrata/issues/277)：七法器真实正负对照；骨笛危险提示生产修复 2f1eea55、双角色 23 项；天然衰败村墓门与真实虚灵蜡烛驱散 24 项，本地完成。保留最终统一包回归。[证据](world/evidence/0.19.1/night-tools-closure/INTEGRATION.md)。

- [#284](https://github.com/wioo111/Riftstrata/issues/284)：自然雷暴首遇、原版搭针和框、冷重登双玩家共享、实际维修84点、正常天气变化和172格步行后一场新事件自动重锁、实际第7600刻双框同刻真实雷及调度只出1份，均真实验证；[完整日志及夹具](crafts/evidence/0.19.1/storm-route-native/README.zh-CN.md)。

- [#289](https://github.com/wioo111/Riftstrata/issues/289)：五唱片天然实物来源、完整播放与比较器/漏斗，八旗141原生菜单、贡献发放及冷读、实际八旗渲染；修复唱片缓存失效续播，真实PCM和播放实例确认离区停、返回静音、重新插入可播，原版cat对照照常续播且正常弹出。保留最终统一包回归。[GUI与音频实测](world/evidence/0.19.1/gui-supplement-20261223/README.zh-CN.md)。

- [#240](https://github.com/wioo111/Riftstrata/issues/240)：14 Boss实际原生反馈55项，SkyLure四失败两成功实机精确时间/高度边界，加8项原生正负/取消及四边界真实修复。双语普通和Shift实屏、潜行真实操作保留1件、301文案源对照及完整资源再生中英1370逐字节相同；[原生证据](world/evidence/0.19.1/sky-lure-border-closure/receipt.json)，[完整再生](world/evidence/0.19.1/contextual-copy-regeneration/README.zh-CN.md)。最终统一包保留增量回归。

- [#66](https://github.com/wioo111/Riftstrata/issues/66)：八类设施159项真实功能断言，补给流水安全、观测塔真实冷OMEN与黎明、双自然中继安全返回/破门、矿车真实双向跨区及原版4铁轨存取、四设施45项均有原生证据，各轮正常退出及冷读；[验收详情及限制](world/evidence/0.19.1/facilities-rest-66-closure/README.zh-CN.md)。全局性能及统一包回归由总控保留。

[补验日志、截图散列](crafts/evidence/0.19.1/closure-supplement/sha256.json)，[当前包真实GUI说明](crafts/evidence/0.19.1/supplement-journal/summary.json)。血肉墙真实冷重启带伤UUID保留已通过，但多种子和客户端完整战斗仍待补。

- [#274](https://github.com/wioo111/Riftstrata/issues/274)：历史C9真实双玩家12600刻自然整夜、峰值6，睡眠跳夜、原版袭击让位及冷重载既有实证。当前真实客户端修复红月透明遮罩，前兆实音RMS1642.798，黎明后0，六阶段日志与同相位图像保留；[客户端补验](world/evidence/0.19.1/gui-supplement-20261223/README.zh-CN.md)。最终统一包回归仍保留。

- [#278](https://github.com/wioo111/Riftstrata/issues/278)：自然新旧制图、流浪商人真实15绿宝石+指南针限售、无图/毁入口撤售、双人原版交易竞争、连续敲钟与原版袭击、村民安全集合及铁傀儡13格追击限制、天然地图可见走到入口均有实际证据。追加f973同UUID天然制图师真实血月整夜至次日WORK，原版24纸实扣换1绿宝石；48df原版空失落村0活居民，玩家真实原钟敲响统计+1、明确受控虚灵逃离40刻，冷存档原钟/零村民/统计仍在。两次正式服四维/零票/EOF/exit0。证据分包与适用边界完整列明，保留最终整体回归。[原文逐项闭环](world/evidence/0.19.1/village278-empty-bell/full-contract.zh-CN.md)；[R7复工实测](world/evidence/0.19.1/village278-native-work/README.zh-CN.md)。

- [#52](https://github.com/wioo111/Riftstrata/issues/52)：同距离原生武器33场、盾牌6对照，十Boss×五演员170断言；当前统一候选新角色真实主副手持杖蓝星、初始满蓝背包隐藏、四次5点耗蓝、实际空蓝差5点拒绝、晶体真实消耗与40上限、比率1/2与饥饿条不重叠，冷存档40、再进双蓝星、四维保存/正常退出及此前实际死亡重生。已验证当前出场动作/范围/时机/更强效果的因果闸门，历史五次原始记录缺失，不编造逐场原因。[原生武器对照](world/evidence/0.19.1/weapon52-equal-distance/paired-receipt.md)；[出场响应](world/evidence/0.19.1/arrival-response-native-52/README.zh-CN.md)；[真实HUD](world/evidence/0.19.1/gui-478aa3/README.zh-CN.md)。保留统一回归及 #65/#253 残余视觉、碰撞、性能。

- [#256](https://github.com/wioo111/Riftstrata/issues/256)：十二副手遗物收益、代价、切手、盾牌/图腾、真实药水和夜视归属对照；新增候选 a895 实机中英48张有效Tooltip、实际星辰残片死亡/重生跨维以及羽骨原版物理A/B/A。灰烬怀表真实冷暖同一UUID、死亡与原物拾回、完整1200刻冷却仅在g1290再次触发且无叠加，四维保存exit0；独立冷盘回读仍唯一原表，均有生产源码和真实日志证据。自然获取完整路线继续由#260追踪；最终统一JAR再复验，不声称真人全程或自然传送门对照。[图形与药水](world/evidence/0.19.1/relic261-final-gui-a895/README.zh-CN.md)、[羽骨](world/evidence/0.19.1/rel256-feather-native-jump/README.zh-CN.md)、[怀表暖冷生命周期](world/evidence/0.19.1/rel256-watch-native-cold/README.zh-CN.md)。

## 现有未完成验收 / 开发工单（30）

逐项以原正文为验收合同。此表是仍须继续完成的工作。原 #283 完成结项，#19–21 的未验收要求归并入 #36/#35/#33。

| 原任务 | 原标题 | 主要剩余事项 |
|---|---|---|
| [#18](https://github.com/wioo111/Riftstrata/issues/18) | World Super｜三个区域并行开发、成长与装备减负、统一生存验收 | 跨三区无攻略。 |
| [#33](https://github.com/wioo111/Riftstrata/issues/33) | D｜深海海沟、沉没城市与可往返潜水路线 | 已真通过普通铁装无药完整海沟往返、冷续同玩家用旧奖修潮涌（生效260刻、再游310格满血返海面），底部遗迹/双巨藻天然生成、强化热液支路亦通过。[回访](world/evidence/0.19.1/abyss-conduit-revisit/)；继承#21已追加实际破损气室：原版START持40刻后玻璃真破、10刻自然水流入相邻FULL区块、控制砖不变、同角色第三干室撤离并游回海面满血/气300（[完整失败与复测](world/evidence/0.19.1/abyss-breach21-native/README.zh-CN.md)）；真新旧接缝已通过普通玩家296.920米游程、北CARVERS自然FULL、旧两FULL逐格不变、连续源水与南未载对照；冷位置0.02格在预声明0.07容差内且满血满氧，保留首个过严浮点回执（[独立证据](world/evidence/0.19.1/abyss-seam21-native/README.zh-CN.md)）。仍缺随机种子和客户端水下能见度、长期游泳帧时。 |
| [#34](https://github.com/wioo111/Riftstrata/issues/34) | A｜十 Boss 生存引导、成长与装备平衡 | 19场缺失基准已真实补齐（历史总180组合键；新19为0.19.1，15死4超时）；统一f77d独立单JAR实际续档、原版采4粗铁1煤、制炉冶炼4铁锭、铁镐及盾、副手装备、睡眠与原床重生、四维保存退出0；回程两次蜘蛛死亡，冷存档保留掉落物，尚未回收并首杀及使用奖励。[实际进度](world/evidence/0.19.1/fresh-survival-948123-f77d/README.zh-CN.md)。 |
| [#35](https://github.com/wioo111/Riftstrata/issues/35) | B｜腐化与猩红双群系、地下路线与旧档兼容 | 双群系真实旧seed948123进出重登曾通过；发现猩红另两种子井口覆土。最小生产候选在−50119产生真新增短梯，普通剑盾奶生存147点下井、真召唤再原路返岸；旧已生成巢现场加载与4FULL完整状态不变。独立12001实际初版无新井，最小背墙修复后新井真生成、148点实际普通生存召唤往返始终满血；生产合入10bd9067（生成资源一致性通过）。旧#20东笼实际铁镐拆除、采掘统计与耐久各变1、原路退回中心后340刻东笼增援0，原生西北笼及70母本文件保留；[实机和冷盘](world/evidence/0.19.1/crimson20-native-cage-r4/README.zh-CN.md)。仍补其他腐化/群系边界与最终同包回归；[完整真实源/负例/兼容证据](world/evidence/0.19.1/crimson-mouth-native-35/README.zh-CN.md)。 |
| [#36](https://github.com/wioo111/Riftstrata/issues/36) | C｜远古驿站、可修复矿车线与地下遗址 | 无提示连续铁路路线性能；旧#19原版声控机关多解、档案室及大王都、双向线路和重启。 |
| [#49](https://github.com/wioo111/Riftstrata/issues/49) | v0.16.0 A｜地下生态 · 腐化与猩红四种普通生物 | 地下、海洋、遗迹相关生物的三种子行为及全路线，按原文逐条验收。 |
| [#50](https://github.com/wioo111/Riftstrata/issues/50) | v0.16.0 B｜深海生态 · 发光水母、潜鲨与沉船寄居蟹 | 地下、海洋、遗迹相关生物的三种子行为及全路线，按原文逐条验收。 |
| [#51](https://github.com/wioo111/Riftstrata/issues/51) | v0.16.0 C｜远古探险 · 三类铁路遗址与两种遗迹生物 | 地下、海洋、遗迹相关生物的三种子行为及全路线，按原文逐条验收。 |
| [#53](https://github.com/wioo111/Riftstrata/issues/53) | v0.16.0 E｜生存引导与发布验收 · 新手路线、旧档、性能和单包 | 同#34及全量真人引导。 |
| [#59](https://github.com/wioo111/Riftstrata/issues/59) | v0.17｜异象降临 · 五种可跳过的世界事件 | 真雪地原生随机两臂NO_SAMPLE/HOLD；复用真实雪地及原版时钟，在私有QA中两臂仅控制一次原生随机输入，真实Cold与Blood OMEN重叠在旧版复现；最小修复使t2060清旧槽、保留正确冷却和一次blood.warn、无旧cold.end。纯生产修复本地ebaec949；[实际原生对照](world/evidence/0.19.1/blood-primary-conflict-controlled-7504/README.zh-CN.md)。独立新获取期受控原生对照亦通过：A真RISING后t1800新Cold.warn/新槽，B同候选t1800/2000均无Cold或额外冷却，真实血月正常。[获取对照](world/evidence/0.19.1/blood-primary-conflict-controlled-7504/fresh/README.zh-CN.md)。其他普通触发、全生命周期仍待。 |
| [#60](https://github.com/wioo111/Riftstrata/issues/60) | v0.18｜失落地牢 · 六类可自由探索的大型建筑 | 六地牢跨种子及完整路线；沉没宫殿 seed2029 天然入口修复，原生铁装无药往返及实物奖励已验证。 |
| [#61](https://github.com/wioo111/Riftstrata/issues/61) | v0.19｜荒野奇观 · 八种局部地貌 | 八地貌全频、流体。 |
| [#63](https://github.com/wioo111/Riftstrata/issues/63) | v0.21｜星海遗民 · 八种异界生物与五类遗迹 | 八生物均有原生生成正例（五种普通刷怪，三种加速或新区块）。五类自然遗迹均有实际生存路线正例：精确98d新造船厂69路点、悬空村落75路点，两处实际跨另一出口再返回，满血，共71件原生战利品，四桶重开为空和冷读、母盘不变、四维保存退出0；另三类崩塌王宫、星象塔、巨鲸骨骸保留精确f77d真实原路往返证据。普通浮空鲸生成频率、三处独立异向出口、无提示真人探索及客户端表现仍须补齐。[五遗迹真实证据](world/evidence/0.19.1/farrift63-natural-routes-98d/RESULT.md)。 |
| [#64](https://github.com/wioo111/Riftstrata/issues/64) | v0.22｜异界君王 · 三场原创大型 Boss 战 | 三Boss完整自然战及奖励。 精确470e三原创Boss同真实活体冷读均通过：巨鲸83.84HP/phase3保持，晶簇锁束REFLECT2重启安全回IDLE，王庭FEINT受伤167.7435HP重启RECOVER3；三者玩家离场真实移除、0陈旧伤/原生掉落，五次原生四维EOF0，独立冷盘暖在/冷退后无。精确98d母体真实原版弓7次释放/6次实际正伤害，172→71.04255HP、箭58→51，破壳保活OPEN停盘剩51刻；真冷读同UUID/HP/破壳及51刻全一致、真实50次递减观察至正常IDLE、退出后411刻移除无伤无奖，两服四维EOF0、冷盘原Boss无残留且母本不变。仍待巨鲸跨岛、母体与王庭真实战斗声画和无提示初见。[五臂证据](world/evidence/0.19.1/original64-active-cold-470e/README.zh-CN.md)、[OPEN新冷读](world/evidence/0.19.1/matriarch64-open-native-98d/README.md)。 |
| [#65](https://github.com/wioo111/Riftstrata/issues/65) | v0.23｜战斗革新 · 近战、弹道、施法与大型生物反馈 | 动作及性能。 新真实发现霜刃隔墙0伤但旧包仍发5个墙后粒子中心，单类视觉修复后墙后0、墙前2；开旷7中心、6.8880005伤、减速和耐久2全保持，两独立四维EOF0，未声称粒子扩散完全遮挡或强化GUI验证。[真实A/B](world/evidence/0.19.1/rime65-wall-trace-470e/README.zh-CN.md)。 |
| [#67](https://github.com/wioo111/Riftstrata/issues/67) | v0.25｜世界的回响 · 局部变化与终局探索 | 世界演化各前后对照。 |
| [#68](https://github.com/wioo111/Riftstrata/issues/68) | v0.25+｜第二批内容 · 房间变体、生物行为与环境细节 | 星辉林、破碎王庭原创环境声已有真实客户端随机播放、录音匹配及中文字幕证据；其余变体与行为仍需验收。 |
| [#79](https://github.com/wioo111/Riftstrata/issues/79) | 两次原岸开启、普通实际击杀与奖励拾取、同角色冷读撤退和42实际路径点原路返岸（20HP、7烈焰粉、无Boss重现）通过；另真实seed948123原生岸错面不扣、顶面扣1召唤、原属主退出后同一实体退场无掉落、独立冷读无残留已通过。同一生存角色已原版实际建门/点火、真实自动下界门、95点天然到岸（去程实际受伤）、冷续95点原路返回无额外受伤、经同门回主世界并真拆6临时圆石；四维保存和独立冷盘核，三母本不变。[完整真实门岸往返](world/evidence/0.19.1/wall79-portal-native-7504/closure/README.zh-CN.md)。第三种子、独立弱点倍率、阶段音画和匹配帧时仍待。[第二种子证据及首轮HOLD](world/evidence/0.19.1/wall79-second-seed-12042/README.zh-CN.md)。 |
| [#253](https://github.com/wioo111/Riftstrata/issues/253) | P0 · 全局修复 H｜14 位 Boss 体型、贴身消失、穿模与实体接触反馈 | 全14逐阶段近景、碰撞、多人。 克苏鲁之脑真Forge客户端A/B复现Hard蓄力时本体在视锥外且合法镜像在视野内被漏画；B同坐标实际render=true及F2可见红镜像，合法受阻回false，非蓄力root-only保持，两臂真实保存/exit0。只改该renderer；正常难度及未加载块未动态验。[实际画面](world/evidence/0.19.1/brain253-native-frustum/README.zh-CN.md)。 |
| [#254](https://github.com/wioo111/Riftstrata/issues/254) | 荒野遗咒 A｜声音、潜行与诱敌 · 雪球落地引开矿工 | 矿工失联恢复及密集性能。 |
| [#255](https://github.com/wioo111/Riftstrata/issues/255) | 荒野遗咒 B｜十种原创普通怪物 · 动作预警与反制 | 四种子12真实自然实例/10物种均实际卸载、同UUID原盘新对象、和平移除、恢复普通不复出，均已正常保存退出（[全链与负例](world/evidence/0.19.1/wild255-native-lifecycle/README.zh-CN.md)）。追加实际控制场5项反制（矿工、守钟、负碑、巡夜、缝骨）通过；尸犬单一真实生存玩家也已复现：持续正常索敌/视线、双方实体刻，4格距离480实际犬刻位置未动、无伤害；NoAI非禁用、原速度.29、全路径石底三格干空。同场实际原版僵尸移动2.717格、真实攻击1次，犬0；官方映射字节码定位犬.91宽度的两条节点中心公式浮点边界（差2.98e−8），真MeleeGoal运行而nextIndex0不推进。犬专属只推进已实际到达的原生节点最小修复B真实通过：同场原生移动、7同犬真实攻击、实际生存死亡、真正腐肉调查，3钻石和3腐肉原死亡UUID在160真实刻均未被吞且独立终盘仍存在。生产合入58ef0b26（[真实B及原生掉落实证](world/evidence/0.19.1/wild255-dog-centered-path-native/)），最终统一包再回归（[首失败](world/evidence/0.19.1/wild255-negative-v3/)、[独立复现](world/evidence/0.19.1/wild255-dog-alone-hold/)）；仍缺天然生存绕行取得战利品和守钟死亡动画有效画面。 |
| [#259](https://github.com/wioo111/Riftstrata/issues/259) | 荒野遗咒 F｜环境叙事 · 从钟楼、矿镐声和遗留物读懂路线 | 十类真实线索夜间、静音、低粒子条件。 |
| [#260](https://github.com/wioo111/Riftstrata/issues/260) | 荒野遗咒 G｜既有地牢融合 · 遗物去向、生态投放和生存收益 | 已真天然礼拜堂空面具及新宫殿A完整五段原版铁装无药往返、满血/最低余氧42、原生开桶24栈27件、再开空、冷盘同角色和库存通过；A及独立新宫殿B均真通过五段原版铁装无药往返（B满血、最低余氧54、实得46件、再开空及冷读同角色库存通过），第三独立天然宫殿C也真五段原路往返、满血/最低余氧72，原生无名匕首实际取出冷读保留；前三次自然随机无心后，第四独立天然宫殿D实际取出溺亡之心与无名匕首、5段满血返原地表、最低余氧66、再开空及冷盘同UUID两物确证。D的真实冷启动复登已完成：同UUID、同地表、全部8栈同槽位/耐久，真实五段重游原桶仍空、没有复制、满血返回、四维保存。已完成宫殿原生获取及冷存档闭环，矿井B原生14去+14返实际取得矿工灯及腐蚀瓶，再开空，满血；真实同角色冷重登重走28点仍空、原库存不复制、原剑额外正常损耗2、母盘270文件不变。新自然矿井A实际横链axis=z，复用首次生成且未开桶的272文件母本，原版铁镐3次清除实际天然钟乳、34点原路往返满血、原生一次普通随机掉落34件、再开空、独立冷读原横链与母本完整；不重抽稀有物。[A实测](world/evidence/0.19.1/mine260-native-A-7504-first/continue/README.zh-CN.md)。[矿井B真实暖/冷](world/evidence/0.19.1/mine260-native-B-7504/README.zh-CN.md)。[D真实冷启证据](world/evidence/0.19.1/palace260-native-D-12042/cold-rejoin/README.zh-CN.md)。[宫殿A证据](world/evidence/0.19.1/palace260-native-A-12042/README.zh-CN.md)、[宫殿B证据](world/evidence/0.19.1/palace260-native-B-12042/README.zh-CN.md)、[宫殿C证据](world/evidence/0.19.1/palace260-native-C-12042/README.zh-CN.md)、[宫殿D证据](world/evidence/0.19.1/palace260-native-D-12042/README.zh-CN.md)。 新增两天然图书馆、两监狱及王庭/星塔/鲸遗骸七路原生往返 7/7，304 段碰撞移动、56 楼梯样本，原生实际获取六种新模组物品（累计15/24），七桶重开空与独立冷盘同UUID库存全部核实，三次四维正常保存退出；未抽中的随机项不重抽。[真实证据](world/evidence/0.19.1/archive-far260-seven-f77d/README.zh-CN.md)。 精确98d同种子735独立四个原生未开箱（猎屋、钟塔、礼拜堂、墓室）真实路往返、原版菜单、1132碰撞刻/256梯刻，最低14.48HP，返16.16HP。真实取得苍白猎弓1，累计16/24；鸣响箭、圣盐瓶、掘墓铲未抽中，既有概率保留、不重复刷箱；四箱重开空、独立冷读同UUID库存含无损猎弓和所有实际获得物、母本38文件不变、无强加载、四维EOF0。[四路真证据](world/evidence/0.19.1/wilderness260-four-caches-98d/README.zh-CN.md)。 |
| [#261](https://github.com/wioo111/Riftstrata/issues/261) | 全模组中英文文案精修｜物品悬浮、工作台与配方书、战斗提示及荒野遗咒全量覆盖 | 1397双语键与331召唤文案全静态通过；现已实机两语遗物48图、原版工作台/交易/创造/手记、差5魔力。已在统一2767b1f8包新增48张八召唤物双语普通/Shift和小窗两档缩放实屏、原版拾取/配方书解锁/2×2合成/容器转入取回、真实差5点、魔眼日拒保留/夜召/警示/死亡重生；剩石环真实双返及失败、安全回退、观星台同屏字幕、报晓床新逻辑客户端。[实际截图](world/evidence/0.19.1/unified-client-2767b1f8/README.zh-CN.md)。历史未调用 entered 键不计动态通过。 |
| [#271](https://github.com/wioo111/Riftstrata/issues/271) | P0 · 诸界寻踪｜制图师地图、召唤物感应、入口痕迹与跨维返程指引 | 失落村专名地图真实错售修复（受诅村实际错误成交→修复后撤报价、持有旧图NBT及map文件逐字保持；真正失落村原版制图师实际正常成交且唯一标记，三轮四维保存exit0），衰败村独立对照和无指令整旅程、所有定位目标仍须验收。[真实对照](world/evidence/0.19.1/lost-village-chart-specific-12042/README.zh-CN.md)。 新确证最近梯被拆时第一次替代寻路错失仍可通行的第二自然梯，A原生复现空→第二次找到；B最小修复同母本首次即返回真正备用梯，四维正常退出、零强加载、母盘不变。[真实A/B](world/evidence/0.19.1/wayfinding271-alternative-f77d/README.zh-CN.md)；原版制图台A/B独立均实际成功，预览不扣、取结果扣旧图及指南针，替换6与原图2/缩放5冷读一致；四轮独立四维保存退出，未声称GUI或独立无提示发现。 |
| [#272](https://github.com/wioo111/Riftstrata/issues/272) | [P0] 长夜无归 A｜原版生存融合 · 开局第一天与第一夜 | 旧档首日无手记、首夜。 |
| [#273](https://github.com/wioo111/Riftstrata/issues/273) | [P0] 长夜无归 B｜失落村庄 · 三类村庄变体与探索路线 | 失落村地图专名错售的受诅负例/真失落正例与旧图保持已实测修复；仍需衰败村独立对照、地图到村、墓室退出、昼夜居民重载。 已真实复现自然墓室低檐一格阻行并确认私有单格B 43站满血往返、同2居民昼夜真实作息、水密；新生成精确候选同样天然气隙及43站通过，居民观察盒边界HOLD后独立冷盘证实2健康原生居民；同新世界原UUID实际冷续，夜间410刻都返回原白床、次早30刻醒，正常四维停盘、独立冷读确认两人和未开墓室桶。同步修3模板与生成器，不覆写旧区块。[三轮证据](world/evidence/0.19.1/declining-village273-crypt/README.zh-CN.md)。 |
| [#275](https://github.com/wioo111/Riftstrata/issues/275) | [P0] 长夜无归 D｜荒野异种 · 八种生物与原版反制 | 其余五种普通tick自然正例、逐种反制近景。 |
| [#279](https://github.com/wioo111/Riftstrata/issues/279) | [P0] 长夜无归 H｜环境与声音 · 寻路反馈、血月与村庄异响 | 自然低粒子低音量/静音、两玩家远近、白天、屋内外及实际同夜重登复播修复、真实跨维和冷读已通过（[三臂证据](world/evidence/0.19.1/village-ambience-lifecycle-279/README.zh-CN.md)）；最新统一2767b1f8包已真睡572刻后原生次日、F3+T同夜不重复、自然次日再触发钟回响、同机位开闭屋檐血月差中差、天然内外两处及冷持久字段均有实际证据。已实际采集同机位三对同月相客户端原生帧时（均值变化−4.2/+18.3/+10.3%，p99增加37.8–71.0%）；存在尾部卡顿风险。后续同一血月DEEP、同机位四臂ABBA真实只开关绘制+雾色，实际A有绘制/B=0，0/17实体及客户端区块一致；配对均值方向相反（+20.69/−42.69%），最慢OFF比另一OFF慢3.01倍；尚不能归因给绘制、也不能宣称整体性能达标。独立源码审查未见全图或无界扫描。[真实ABBA证据](world/evidence/0.19.1/blood-render-abba-native-0e22/README.zh-CN.md)。[帧时实测](world/evidence/0.19.1/blood-frame-native-2128/README.zh-CN.md)。天然空钟声音实际重新采集：重载修复QA音频设备静音后，198日原生提示及中文字幕同步，PCM与原版音源匹配0.955459，独立复算通过；其他声音/英文实机仍需覆盖。[真实声学证据](world/evidence/0.19.1/village-bell-native-2128/README.zh-CN.md)。[实机日志与图像](world/evidence/0.19.1/unified-client-2767b1f8/README.zh-CN.md)。 |
| [#280](https://github.com/wioo111/Riftstrata/issues/280) | 百工奇术 00｜开发总控 · 117 条配方、47 项交互与统一交付 | 百工奇术总控：所有子任务下述未验事项与统一完整验收。 精确新470e完整候选真实Forge加载105/105批准JSON配方：ID、序列化类型、产物与数量逐条完全匹配。另10酿造+2手工为117总路线，此前子项专项证据保留；不把加载视作全站或47交互本次重测。[原生105](world/evidence/0.19.1/crafts280-exact-native-470e/README.zh-CN.md)。新增I03真实GUI修复：原版单击圣盐3→1重复1→0；同源两类B首击3→2、重复/缺蜡烛两例均不扣、无误投掷，四种正常投掷控制均保留，真实完成并拾取2守灵蜡烛、独立冷盘确认，双客户端四维保存exit0。[真实A/B](world/evidence/0.19.1/salt287-native-client-ab-98d/README.zh-CN.md)；完整源已修，仍须最终统一验证。 |

## 历史 PR 归档与后继状态（63）

凡不存在全量等价证据的旧方案，不进入现行生产代码，原提交已归档；后续如需恢复，以对应原 SHA 或归档标签查出，不向 main 强行合并旧命名空间。表中的“后继”只代表当前已有相应实现，未证明的差异及原验收要求仍需核查。

| 原 PR | 原标题 | 原 head / base | 路径相同 / 变动总数 | 归档分类与后续 |
|---|---|---|---|---|
| [#69](https://github.com/wioo111/Riftstrata/pull/69) | W02｜6 类原版方块地牢与两套入口 #60 | `1f62e8b01002a79476c67d337e556561d182f233a8b6e56343533b49a9931012` / `stage/rift-expansion` | 0 / 33 | 旧地牢二进制模板不能仅凭文本证明等价，资源布局与原验收保留。 |
| [#70](https://github.com/wioo111/Riftstrata/pull/70) | #61 九类局部地貌：水晶巨窟、地下湖及探索补充 | `3c4324a5eb7ad6ad35aa83bf266497cf2f2612484b339c548921a065b4f1a6fc` / `stage/rift-expansion` | 0 / 34 | 地貌成套历史已覆盖；逐自然地貌、流体与性能仍缺验证。 |
| [#71](https://github.com/wioo111/Riftstrata/pull/71) | #59 五种世界事件、原版坠星与自然小陨坑 | `50c91275614689f532a5c2201e298116a013ce3bbc6df4eb8a34b6df2b2ea71e` / `stage/rift-expansion` | 2 / 31 | 事件成套已历史覆盖，五事件逐特征普通触发与验收仍缺。 |
| [#72](https://github.com/wioo111/Riftstrata/pull/72) | #68 水晶洞室变体与固定环境照明 | `d1eac4fd72b2386ed0e60a5b164cfc4b55a8b2fd4ae9d0d28f4478715f445862` / `feature/expansion-landforms` | 0 / 3 | 晶冠变体新增23行仅7匹配，原方案有未证差异。 |
| [#74](https://github.com/wioo111/Riftstrata/pull/74) | #63 裂隙彼岸生态｜八种生物、原创模型与群系配置 | `db7fe7bea28f3ccd403c1b5a2ddb69a3ae6d91f52d4a8adbe1d535ef5a99c5fa` / `stage/rift-expansion` | 0 / 58 | 八异界生物成套已历史覆盖；各生物全行为和自然反例仍需验收。 |
| [#75](https://github.com/wioo111/Riftstrata/pull/75) | #63 裂隙彼岸：五处可步行探索的空岛遗迹 | `df185ffdb23d2d6dead67b69d7d23a9912ca49235ac2d2a8cfdc35e7a73d48b8` / `stage/rift-expansion` | 0 / 26 | 五异界遗迹成套已历史覆盖；逐项实际路线仍有缺项。 |
| [#76](https://github.com/wioo111/Riftstrata/pull/76) | #61 双切片实机候选：水晶巨窟与地下湖 | `d300e53d89fdc7b3a5c8e5565bdca8267f358dd53f33c37ea80c3bab15a4e613` / `stage/rift-expansion` | 0 / 12 | 水晶巨窟、地下湖已有历史覆盖；原方案差异及逐特征验收保留。 |
| [#78](https://github.com/wioo111/Riftstrata/pull/78) | #67 世界的回响：地下暂时平息与探索后果 | `c810c6ecd0da64215ef0243bb207cabf56f72c2608088a78ca124a2baaa7e447` / `stage/rift-expansion` | 0 / 22 | 世界演化旧合集不完全等价，设施修复前后及长期证据仍追踪。 |
| [#80](https://github.com/wioo111/Riftstrata/pull/80) | #64 天穹巨鲸｜原版望远镜唤战、空中俯冲与地面反击 | `0b4d2644b63e75464aa92d36fdeac86d680b0ca8f9792481af319398226bd9a3` / `stage/rift-expansion` | 5 / 23 | 基础巨鲸专服闭环，现代码后继，未证明全部旧测试。 |
| [#82](https://github.com/wioo111/Riftstrata/pull/82) | 血肉墙｜下界单轴推进 Boss 与原创三维资产 | `14fb2ec4dbd56015d9844bee03e8cc627511d08fdf796bd771f236f3669486ec` / `stage/rift-expansion` | 5 / 27 | 基础血肉墙专服闭环，现代码后继，实际真人全程仍保留。 |
| [#83](https://github.com/wioo111/Riftstrata/pull/83) | [#65] Amethyst and starlight magic release, flight and quiet expiry | `75c3fcc73bdcb0d5045f3ab5a6e971b60ab43bd116687a923a0fd6302223bb3b` / `stage/rift-expansion` | 0 / 17 | 现役法术 release、trail、quietEnd、PrismCastGate 承接，原全部战斗与音画验收仍保留。 |
| [#84](https://github.com/wioo111/Riftstrata/pull/84) | #64 失落王庭之主｜可绕行王宫决斗、格挡与碎甲 | `72864bbd117ae868bf46e5d5a30caf1706281d0f75086a4738f8a24c8ff96ab6` / `stage/rift-expansion` | 4 / 22 | 王庭和天然王宫由#225后继，完整战斗与奖励不标为已验收。 |
| [#85](https://github.com/wioo111/Riftstrata/pull/85) | #66 废弃农场｜取水、修复双灌溉田并回访收获 | `6d001eafd4a53e3eb13361c6df956a897c34efb8d6a81aba8158ce528825feb8` / `stage/rift-expansion` | 0 / 11 | 农场主线后继有真实水井、干路和八麦，旧方案归档。 |
| [#86](https://github.com/wioo111/Riftstrata/pull/86) | #66 古代海岸灯塔｜登顶补入红石，夜航复用 | `49883d705158e979a2e911afa55d1cab236787c75e485c0f83f6fad350d56e86` / `stage/rift-expansion` | 0 / 10 | 窄塔主线天然正例；旧红石点灯/夜航待验证。 |
| [#87](https://github.com/wioo111/Riftstrata/pull/87) | #65 近战反馈｜独眼巨鹿挥爪与真实盾挡 | `604e1c6d41de924a1a4a81d8e8280bed39c333713255f5d73f80f54290937c99` / `stage/rift-expansion` | 0 / 4 | 现役LoadedSwipeSight/DeerSwipeFeedback继承，真人及声画未全验。 |
| [#88](https://github.com/wioo111/Riftstrata/pull/88) | #68 极寒风暴：短时可辨方向的掩体雪迹 | `70cc52f923e9f756d85979b79b03b99aa42920731330dc6aa8384c2559528e6c` / `stage/rift-expansion` | 1 / 30 | 旧ColdGustDetail雪迹路径现不存在；旧独有或后继未证，声画方向等需复验。 |
| [#90](https://github.com/wioo111/Riftstrata/pull/90) | #60 沉没宫殿｜水压守门、下潜入口与干换气室 | `927c7bebc9f4fbc886616b3cf0e1645d7d5c37d6db3b36ce7381e94816485ab1` / `feature/expansion-dungeons` | 0 / 9 | 旧沉没宫殿布局之一；当前两种换气布局已测，但未证明旧布局全部合入。 |
| [#93](https://github.com/wioo111/Riftstrata/pull/93) | #66 遗迹设施｜可修复原版水梯与独立干梯 | `5abde401bdc7775f5fccb20e2333fbc40acfa8b539d30c3c0d9a8944292dfd51` / `stage/rift-expansion` | 1 / 3 | 旧水梯模板方案，当前后继设施存在；二进制布局未证实等价。 |
| [#96](https://github.com/wioo111/Riftstrata/pull/96) | #66 观测塔｜原版磁石回航与可走通的双向观景 | `69958acd50ca4d5cec3903a70c28b6790563c8470acfff64369fd3cfbe2e35a5` / `feature/expansion-rift-life-structures` | 0 / 4 | 旧天文台磁石回航文档未见；保留具体原交互方案。 |
| [#97](https://github.com/wioo111/Riftstrata/pull/97) | #66 独立天然水梯站｜维修、干梯绕行和双向出入口 | `75702c429996559bf7d832b50ee9851bf5553c079af2fb9243705d9686c77aef` / `feature/expansion-facilities-water-lift` | 0 / 10 | WaterLiftStationStructure 71/73行继承，后继差2表达式；自然路线/性能仍追踪。 |
| [#100](https://github.com/wioo111/Riftstrata/pull/100) | [#61] QA preview: isolate dry Glacier Cave ribs | `b8f243c1cbeb404ddca4f50f61cfc39f29cd11d2459f02c49a9b9c97946a79c2` / `feature/expansion-crystal-cavern-worldgen-only` | 0 / 8 | 旧GlacierCave肋冰预览与当前Grotto不同，归档原实现，不宣称已合入。 |
| [#103](https://github.com/wioo111/Riftstrata/pull/103) | #66 裂隙中继站｜原版拉杆修复，只返回已配对入口 | `bbfa217fc0e67cbd7b3a49d92f885b22cbf30d4c1f95a40ff032e6ab8fba7dfa` / `stage/rift-expansion` | 0 / 13 | 当前中继装拉杆返原门有证，旧复杂失效场景待验证。 |
| [#104](https://github.com/wioo111/Riftstrata/pull/104) | 战斗表现｜克苏鲁之脑的 24 刻恢复动作 | `dc93235fcf9a878f074e4fd14b924671095066eb45d16055627f034bdc773039` / `stage/rift-expansion` | 0 / 5 | 脑24tick recover实际代码现存，原恢复动作继承，真人/声画未全验。 |
| [#107](https://github.com/wioo111/Riftstrata/pull/107) | 世界的回响｜远古铁路修好后响一声 | `0fa32244b928ef57faf5d67e1aca5142714970ee84e58b957ee4b6381fa0534e` / `stage/rift-expansion` | 0 / 6 | 旧RailSignalEcho路径现不存在；独有或后继未证实，保留重启与路线要求。 |
| [#108](https://github.com/wioo111/Riftstrata/pull/108) | 世界的回响｜潮涌恢复时复核天然原址 | `e1f7aaac74cc9d53b06930b8e88639edd2f1774b198dc498514b902e2023b194` / `stage/rift-expansion` | 0 / 7 | TidalEcho 134/157行保留，现役回源与冷到期；旧布局、长期验证未完成。 |
| [#109](https://github.com/wioo111/Riftstrata/pull/109) | 沉船变体｜仅在两侧水路合格时加入可选储物间 | `0ec5d22c2b1439863ed7c74b47930a3c16a9fd3699c9915d84a289d490566c32` / `stage/rift-expansion` | 0 / 6 | 独有旧AbyssTrench双侧水路储物间45条，当前同类0/45匹配；原方案归档，不能宣称进生产。 |
| [#110](https://github.com/wioo111/Riftstrata/pull/110) | 洞穴地貌｜保留干燥通道的小型封闭跌水 | `a7595d2340ae6dd65591d3ffdbc58447193b619bef3006913f43476766c2318f` / `stage/rift-expansion` | 0 / 9 | 旧跌水设计被主线独立封水替代，有原始差异保留。 |
| [#112](https://github.com/wioo111/Riftstrata/pull/112) | 深海地貌｜保留绕行通道的海底热泉 | `ccdf1c60c78e35c068b9664cf7314c1425b0deb2ab3ee437e5a0a0822b1b7b5a` / `stage/rift-expansion` | 0 / 9 | 旧HydrothermalVentShape类不存在，旧海底热泉形态需核实及复验。 |
| [#114](https://github.com/wioo111/Riftstrata/pull/114) | #60 地下监狱｜给两套路线的火把补上墙体支撑 | `6a900eb0926f3aa73f055f194997ec5baec258463f352eea969119dca9a9a3b7` / `feature/expansion-dungeons-prison-mouth-qa` | 0 / 3 | 旧监狱火把二进制结构不能文本证明等价，原路线与支撑差异保留。 |
| [#120](https://github.com/wioo111/Riftstrata/pull/120) | #61 海底热泉｜排除两头封死的短通道 | `b22ee41ff5e7a803b95eca01757b072f31d6c2143e9a1fe97bee6da254eb11b8` / `feature/expansion-hydrothermal-vents` | 0 / 4 | 旧HydrothermalVentShape类不存在，旧海底热泉形态需核实及复验。 |
| [#124](https://github.com/wioo111/Riftstrata/pull/124) | #65 独眼巨鹿｜墙后不再出现中心挥爪粒子 | `1b0e97193b51ae39a9ea838a892032619f67afe7ba4acda59edbc631a233cb52` / `feature/expansion-combat-art-deer-melee` | 0 / 5 | 现役LoadedSwipeSight/DeerSwipeFeedback继承，旧遮挡场景及音画仍保留。 |
| [#128](https://github.com/wioo111/Riftstrata/pull/128) | #60 沉没宫殿｜用暖灯标出后门和回程 | `3b0d8edbd07aef5c18a3b2e0ec9a08a633f9ef219960868e92acf8b93844c34e` / `feature/expansion-dungeons-sunken-palace` | 0 / 3 | 旧沉没宫殿布局之一；当前两种换气布局已测，但未证明旧布局全部合入。 |
| [#130](https://github.com/wioo111/Riftstrata/pull/130) | #60 沉没宫殿｜为入口和撤离通道预留海底空间 | `2fe1b03aae006456955c67546c630a0b63bfad3f9ee84b62ee161170212f3d71` / `feature/expansion-dungeons-sunken-palace` | 0 / 2 | 旧沉没宫殿布局之一；当前两种换气布局已测，但未证明旧布局全部合入。 |
| [#133](https://github.com/wioo111/Riftstrata/pull/133) | #60 冰封神庙｜收住水道，保留干燥的滑冰通路 | `1e6a088778a9e2f8d05df8bf7693475abdf8339c1b353466640bb796dd79afc5` / `feature/expansion-dungeons` | 0 / 3 | 旧冰封神庙两模板二进制差异保留，干燥滑冰路线未证全等价。 |
| [#136](https://github.com/wioo111/Riftstrata/pull/136) | #60 废弃图书馆｜让原有火把挂在两侧砖墙上 | `af2ea556d9fb6996f239b35af15674ea892abec35552569685a3b9cc1871ffab` / `feature/expansion-ice-temple-dry-waterway` | 0 / 3 | 旧图书馆火把二进制模板差异保留；实际路线和支撑需核对。 |
| [#140](https://github.com/wioo111/Riftstrata/pull/140) | #60 沉没宫殿｜抬高正门，同门进出 | `800fb8ec1753855ec033d40c1484577880339b951ccaaa6ad50ad94631a31dd1` / `feature/expansion-palace-ocean-reservations-r2` | 0 / 4 | 旧沉没宫殿布局之一；当前两种换气布局已测，但未证明旧布局全部合入。 |
| [#145](https://github.com/wioo111/Riftstrata/pull/145) | #68 灯笼水母｜在安全水下静台短暂停歇 | `cb19df18437270d7460dbc50edc0024644e5f2a08d46a558e65af739c3e2b3b7` / `stage/rift-expansion` | 6 / 261 | LanternJelly新增103/103保留；主线已继承，真实生态余项仍追踪。 |
| [#147](https://github.com/wioo111/Riftstrata/pull/147) | #64 坍塌王宫｜补齐王庭之主的自然入口接线 | `3dcf40c41dda87ae3f03bb8d9d913e1ceac915e0a2eb2e78ede1f447c179781c` / `stage/rift-expansion` | 6 / 268 | 王庭和天然王宫由#225后继，旧布局差异保留。 |
| [#152](https://github.com/wioo111/Riftstrata/pull/152) | #61 海底矿物渗口｜小型海泡菜栖地与双向游路 | `5b566ff241440085094732e7de036e3e5db6d66417e8704ca99281577246f143` / `stage/rift-expansion` | 6 / 266 | MineralSeepPlan新增31/31保留；旧布局差异记录。 |
| [#154](https://github.com/wioo111/Riftstrata/pull/154) | #66 古代升降井｜原版水柱与双向干梯（模板待接入） | `eb0520735fdbe230affa4467ad9a2ba7e3009c27997774721565dfb95977f39b` / `feature/expansion-living-convergence` | 0 / 3 | 旧升降井模板方案，当前后继设施存在；二进制布局未证实等价。 |
| [#162](https://github.com/wioo111/Riftstrata/pull/162) | #60 / #68｜巨型矿坑：有绕行步道的原版安全闸（资源候选） | `133a8472fc34a5e71ef761726d3a3ff6050f36b2e478ad0611556942175c957b` / `feature/expansion-dungeons` | 0 / 2 | 第三个旧矿坑模板未进入生成池，独有旧方案归档，需要评估是否重新接入。 |
| [#164](https://github.com/wioo111/Riftstrata/pull/164) | #66｜废弃农场：排除会封住中央路的生成落点 | `22bc51dc1ed9951a5a07bb2b96a7f62ad2bb10a0ec7642fd3c20cf8eae933414` / `feature/expansion-facilities-abandoned-farm` | 0 / 2 | 农场主线后继有真实水井、干路和八麦，旧方案归档。 |
| [#167](https://github.com/wioo111/Riftstrata/pull/167) | #68｜天穹巨鲸 Boss：收窄颊腹、保留宽鳍和弱点甲板 | `50767ab4bffd8ae1b5d78d2e811ac4c45a8c5076fc36bfb21f5c497c57882a98` / `feature/expansion-integrated-candidate-rev2` | 0 / 4 | 两PNG精确同blob；现役巨鲸后继视觉承接，仍有旧文本或模型差异。 |
| [#168](https://github.com/wioo111/Riftstrata/pull/168) | #65｜王庭之主：让第二次真冲刺更容易辨认 | `bfad0d094181d2193c6e5ee45aaa78f60f8969a7519f0bc8b160d1d92064e261` / `feature/expansion-integrated-candidate-rev2` | 0 / 1 | 现役CourtLord FEINT0.75/OPENING1.25/REPRISE1.65及tick29已承接；旧全部真人/战斗验收不标完成。 |
| [#171](https://github.com/wioo111/Riftstrata/pull/171) | #61 洞穴跌水｜避开两端封死的干通道 | `f9a093a0b02c91c6e1d762e13157f6b3130337a703a4a93fcae7fb037524afca` / `feature/expansion-cave-cascade` | 0 / 1 | 旧跌水设计被主线独立封水替代，有原始差异保留。 |
| [#173](https://github.com/wioo111/Riftstrata/pull/173) | #63 悬空村落｜修正原入口检查的地表投影高度 | `c4f262813dbb7180a3e77fd951be48607041b08ac906a6d47e2bb088c19e898d` / `feature/expansion-rift-life-structures` | 0 / 1 | 主线分段悬空模板天然318格/双端，未证明旧投影差异已经合入。 |
| [#180](https://github.com/wioo111/Riftstrata/pull/180) | 天穹巨鲸｜让四种天然裂隙地表都能作为生存开战点 | `27e49da4b1408d9a32bcf8c053166ab672add671f7de5f5c2c6146fbde4dc5b5` / `stage/rift-expansion` | 0 / 1 | 巨鲸四种地表已在main后继；完整自然挑战仍追踪。 |
| [#182](https://github.com/wioo111/Riftstrata/pull/182) | 天穹巨鲸｜实际打中背部弱点后给出可辨识反馈 | `17d6191f1824e4804382919068ae43dddb83e56c87dc69f8cb6fee0da976e8fe` / `stage/rift-expansion` | 0 / 1 | 巨鲸6粒子反馈已在main后继；完整自然挑战仍追踪。 |
| [#188](https://github.com/wioo111/Riftstrata/pull/188) | 天穹巨鲸｜迁移后的天然召唤地面与弱点命中反馈 | `806ab3d842089c75effe7630d64fdd985f72be564794f3ef33d662ec8e3eaac1` / `refactor/riftstrata-namespace` | 0 / 3 | 巨鲸四种地表与6粒子反馈已在main后继；完整自然挑战仍追踪。 |
| [#196](https://github.com/wioo111/Riftstrata/pull/196) | #61 洞穴跌水｜迁移封闭水窗和干路出口检查 | `6afda48fbac12cef0732569a9f632190ec31b4acd09d22533cf3d2a6f630d1b1` / `main` | 1 / 10 | 旧跌水设计被主线独立封水替代，有原始差异保留。 |
| [#198](https://github.com/wioo111/Riftstrata/pull/198) | #66 废弃农场｜三格水井与双灌溉田迁入 Riftstrata | `f501e76b3fc9ad48e1a6a6269745f447ea2acb5300c15446b185c39b171d5175` / `main` | 8 / 11 | 农场主线后继有真实水井、干路和八麦，旧共享接线/测试差异仍保留。 |
| [#209](https://github.com/wioo111/Riftstrata/pull/209) | 法术弹｜迁移可区分的释放、撞墙与消散反馈 | `9b135d59ee9e135b168bf737fc4ceecb70835f8a836eb0509063349989efb07b` / `main` | 5 / 17 | 主线后继法术表现及实际 PrismCastGate WAIT_FOR_TERRAIN/hint；未证明完整动作与性能。 |
| [#210](https://github.com/wioo111/Riftstrata/pull/210) | #61 巨树遗林｜双树遗迹和保留自然绕行 | `db1c1b3872dc726066afe815a321872d6b8d681e0543f0a98803ecca14f3e3fa` / `main` | 3 / 7 | 主线22f3167 Step5后继且有天然实机；旧布局差异保留。 |
| [#219](https://github.com/wioo111/Riftstrata/pull/219) | #66 海岸灯塔｜Riftstrata 原样移植与选址复核 | `1504c3a0d81f5061d491d98ffbce90b44d87cbc6c8a0dcc2a6b5b516eb1e8bad` / `main` | 3 / 10 | 旧大型灯塔布局已由当前窄塔后继；旧模板未进入，现有旋转海陆配对与seed3069天然暖岸正例，冻岸拒绝。 |
| [#226](https://github.com/wioo111/Riftstrata/pull/226) | #219 后续试验｜窄海岸灯塔，保留原选址保护 | `115b9c56321bead561448a747d3c72fb0d39959dbfa52e2d6dc1de4fb9a7435b` / `feature/riftstrata-coastal-lighthouse` | 1 / 9 | 当前窄塔后继有自然暖岸与冻岸拒绝，旧全部布局不视完全合入。 |
| [#232](https://github.com/wioo111/Riftstrata/pull/232) | #63 悬空村落｜保留原模板与双向安全通路 | `a944cd6cf69b618e77512ac29f72e4c48bbe8b0659dff1802023c6932b226dc8` / `main` | 4 / 10 | 全部生产路径现存，后继天然318格悬空村/双端路线。旧投影及布局差异保留。 |
| [#233](https://github.com/wioo111/Riftstrata/pull/233) | #61 洞穴跌水｜安全短通路可跨洞穴群系边界 | `f716f1977af2868f60bbbae4a9c908981b60fc4d028edecbf52a0c19524da7cf` / `main` | 1 / 10 | 主线后继独立封水并有实际证据；旧具体布局非全等价。 |
| [#236](https://github.com/wioo111/Riftstrata/pull/236) | Allow all Far Rift surfaces and confirm genuine rear weak-point feedback | `3079499c85ede95d2061e4b30856e06230593e3573d90ce7a2507dcf4dba422a` / `main` | 0 / 5 | SkyWhale.java新增13/13行保留，地表四类/反馈后继#270，整场自然战仍见#64。 |
| [#239](https://github.com/wioo111/Riftstrata/pull/239) | 裂隙中继站｜只按原配对返回，失效时沿用安全回退 | `fb0eb462bd668f831f740abaefa233d690dababb0c6d6048d9b5c54497b109ef` / `main` | 8 / 13 | 全13路径现存，8一致；天然中继及原版返程后继5c87/#245，旧失效场景未全验。 |
| [#242](https://github.com/wioo111/Riftstrata/pull/242) | #240｜14 个 Boss 的情境召唤提示与双语探索指引 | `019d6c77502d46c4bc41c3aa1086a424909f8a188a346b4fca71ce9a9e0aad10` / `main` | 11 / 28 | 所有原生产路径现存，#240/#246后继情境提示；全14边界尚未验收。 |
| [#267](https://github.com/wioo111/Riftstrata/pull/267) | 荒野遗咒：十二件副手遗物与代价 | `d2e8d0a7ed0eca7ccba2ff351613adb89478d8066bf4de54dd64af15baf07ee3` / `stage/wild-relics` | 34 / 36 | 34/36 变更路径与 main blob一致；后继修改 Tooltip/语言生成。遗物实际效果验收仍见#256、#261。 |
| [#268](https://github.com/wioo111/Riftstrata/pull/268) | #258 荒野武器与五种投掷物 | `696fb07a70fa2de86d3b081190c4710f20bd460776858ff840c8d44158af954e` / `stage/wild-relics` | 59 / 67 | 59/67路径一致；7武器+5消耗品已发布，后继战斗修正；原草稿非完全同，#258专项保留。 |
| [#269](https://github.com/wioo111/Riftstrata/pull/269) | Add local sound cues and wildlife investigation goals (#254) | `f5442efe55ac371f422de51da535845a1baff3fc67ac1f1498c73ba7bf5e8dfa` / `stage/wild-relics` | 3 / 5 | 3/5路径一致；主线 InvestigateSoundGoal/SoundMemory 后继，声音和密集性能见#254、#279。 |

## 恢复与继续执行

- 先阅读本页、原工单及 [0.19.1 补验](crafts/QA-0.19.1.zh-CN.md)，逐项核对现行代码和真实结果。对于未经证明的不同实现不得覆写生产。
- 恢复历史分支前用归档标签/本地bundle找到原 SHA 并从当前 main 新建功能开发工作区；如需原分支，按映射 `git branch recovered/<name> <sha>`。
- 后续实测只允许据真实证据更新本页；已完成项必须附对应源码、测试、SHA及说明。
