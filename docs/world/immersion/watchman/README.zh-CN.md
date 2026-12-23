# #315 无灯巡夜人 · 万物有灵
基线 4fa464636958。原已有0.66×2.03碰撞、19生命、3伤害、移动.23、自然古图书馆0号模板居民、掉落和 ID 均保留。旧点触发的原版火把声音侦查（LIGHT类别）仍优先级3；普通可见玩家近战及失去视线取消不变。真实警钟改为专属一次40t驻足，而非原来持续朝声源调查，符合本次审核的专属机制。

## 原生真实路线
- 基于实际最初已有自然 library_courtyard_0.nbt（原居民本体14,1,6）。在两面实际同一东壁(18,2,4),(18,2,9)精确替换两块原深板岩砖为原版 redstone_lamp(lit=false)，其上空挂架(17,4,4),(17,4,9)只增加两块x轴空链（水不含）。原墙保持实心碰撞，整条站位17,1,z4–9原地面/躯干三层空间验证；挂链高于碰撞及原有火把。原模板尺寸、所有其它方块、NBT箱、居民仍逐项等同；不改变 variant1，不改已生成世界，不增任何刷怪或结构，actual #259 空架在此处可辨识。生成 overlay 幂等，只能在基线匹配时改上述四格，无旧档修改。
- WatchmanRoute 只读取自身坐标真实已加载原生 shallow_library 结构 start/≤8引用，利用原 Piece rotation 取得实际四格、站位和面向。两个实际空支架均须存在、真实灯灭、支撑通路有效才会尝试各自；不修改灯或工具，不承诺不存在的灯。原版真实 Path canReach，≤25节点且验证 loaded；无传送、无世界搜索或区块票。12格局部行动，120t有界移动。到灯前停步14t举起，58t等待（第7t另一手擦火、声音从真实灯所在方块、2粒灰烟，无火光），14t落下并低头，间隔35t继续另一盏。被警钟/原火把/伤害/敌人/缺灯等中断，只还原姿态；后续检查同盏或继续另一真实有效灯。两灯缺失则原 wander，不会生成假灯。未新增长期 NBT 协议。
- 真实 LocalSound.BELL 另一个独立动态 listener，与原LIGHT调查并存（没有全图/常驻原版实体处理）。接受原 SoundMemory 遮挡和距离限制，单一声响时间去重；40t驻足、转头，恢复巡路，不压制玩家先前战斗。
- 真实铜制巡守者在2.4格近处（实际 isPatrolling 或最近20t原生机械脚步，面向路线前方有实体视线），20t短停，80t冷却；若仍堵窄口则从当前相邻可达安全侧格主动错行，或回到原路径，最多24t，原铜巡守已有等待/返程逻辑仍生效。不瞬移、无永久锁定、没有铜时不触发。
- 全程原版实体碰撞；玩家破坏/点亮、战斗、卸载、目标消失无永久状态、不增加任何物品/掉落/奖励或对话。

## 真实模型、动作、音效
15骨37盒，高瘦空兜帽凹入黑面（无眼面），单手拎真正空心有缺口的三维金属灯笼，没有任何发光贴图；拖地披风细切不平。三稳定UUID材质，两个变体分别真实透明去掉不同独立灯架栏和衣摆尖端，非仅换色。11 clips：14/58/14实际升灯、等待、落灯，以及40t错行等候，原13/16/19/9/19警觉/攻击/action/受击/死亡时长；抬灯臂+灯架反向摆保持重力，另一手擦火在第7t，失败放下、披风二级滞后。旧4声 ID 保持，加真实 clink/failure，共6原创 mono24k Vorbis，本地合成短衰减金属撞声及三次燧石刮擦、无第三方素材。12格声音衰减，移动时每28刻至多一次轻响，真实失败每盏一次。无光仍可看动作，低粒子2尘反馈。

## Integration 接线
- WildCreatures.lampless_watchman cues 添加 clink、failure，保留旧 hurt/death/alert/action；WildCreatureRenderers.Model.getTextureResource LamplessWatchman.textureVariant() 返回 1/2 -> textures/entity/lampless_watchman_variant_N.png，默认旧ID。
- 共享美术生成 base 后运行本独立 generate()+fragments()，with_audio 时 audio()；按键合并3 fragment；不得添加发光层。
- 原 #259/#260 共享模板生成已完成后调用本独立 tools/immersion_watchman/route.py 的 generate(target=src/main/resources/data/riftstrata)。只对自然旧图书馆variant0的四个确切方块 overlay。勿改变模板池/居民/历史发布和旧生成区块。
- 本分支 LamplessWatchman.java 及 WatchmanRoute.java 为专属，实际铜接口 isPatrolling/lastMechanicalStep 已存在且只读，不改共享铜制巡守或调度。

## 实测边界
PYTHONDONTWRITEBYTECODE=1 python tools/immersion_watchman/verify.py：实际原四格NBT精确差、完整实体和其余布局不变、原模板可重生幂等、原两灯明确灭、路径三层空气/原高火把、UV无重、三变体含透明剥落、十一时序和升/等/落核心轨连贯、五姿态实际模型最低Y≥0、六音频实际codec和哈希。实际模型关键帧和铜巡守同尺度名隐剪影离线图附；不等同 Minecraft 渲染。
需要在最终真实候选新自然 library_courtyard_0 生存无需指令触发旁观两盏，记录同一居民实际路线、连两盏相同灯灭、真实7t刮擦独立音量/位置、实体背侧空罩、灯架变体、披风、原火把调查、缺灯、玩家视线追击；实际同处铜窄口等待/错行/退出；已生成母本缺灯不假巡；原真实警钟事件打断/恢复；冷重登无永久状态和原居民保存、TPS/客户端低粒子/双语字幕。当前只离线静态，未开JVM，无实机通过声明。
