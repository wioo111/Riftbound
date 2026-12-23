# #321 猩红猎手 · 万物有灵
基线 719349b32560。原有猩红地下群系（Y≤35、无遮天不生成）、实体 ID/注册、16HP/4伤害、速度.26、碰撞.90×.91、旧掉落和玩家机制原样保留。20骨42盒体独立暗红寄生组织、浅色不对称前肩外骨、低垂小头、两条真实长骨镰及内弯钩尖、分节后弹跳腿、短叉尾，三UUID稳定寄生组织材质无体型变化。没有狼人长尾/直立、血囊虫大血囊/八足或腐囊虫多腿巨囊。等尺度实际四物种剪影和正侧背、多关键帧见图片。

## 实际战斗与反馈
保持原版 Player 选择优先级1、真实正面/侧向追逐候选、13t蓄力、5t水平.58真实逐步扫掠、11t反向本地.39退回、55t原玩家冷却、9点真实脚下支撑/RayFlight加载安全边界完全不变。分开普通猎物冷却，不影响玩家原计时。玩家仍调用完全原有 RayFlight.strike 同一实际AABB/伤害/盾牌消耗，无其它额外伤害。只改变原 FOX_AGGRO 为实际原创镰刃刮擦，蓄力13刻仍完整，实际蹬地相位 onset 0.18秒，真实扑空/受阻/成功退回专属回收声。持续预警/接触期间优先实际权威相位，普通受击动画不遮掉已经开始的原玩法预警。静候低伏与真实移动单独clip。仅实际水平成功位移时根据真实脚下材质出双弧两点尘，最多4粒/真实步，瞬态、无方块/投射物/战利品变更，不画未实际移动之路径。伤害或侧避不产生虚假尸体。
9 clips 含30/14/20t旧站/走/潜行，以及真实低伏静候40t，原13/5/11与8/20t伤亡时序。实际模型蓄末连接扑首每轨逐项相同；前镰隆起分开，后腿分节预收与伸展，短尾和肩甲跟随、伤亡贴地；模型根补偿仅视觉，不改变服务端水平扫掠/地理位置。

## 真实有限猎食联动
为实现原Issue真实残骸，新增优先级3只针对实际现存 EntityType.ZOMBIE 成年普通僵尸，非无AI、非命名、非骑乘或牵绳，无自身目标或仅反击本猎手，双方真实猩红且Y≤35、原视线/10格、12格内没有有效生存玩家。猎程360t（既有撤退最多11t结束）、失败/离场后220t再次寻找，实际攻击仍为原4点 mobAttack 和原扫掠、真实单次接触，不创建猎物或额外掉落、不点写物品、玩家到场解除猎物追逐。实际非玩家扑击和玩家冷却独立。

真正 Forge LivingDropsEvent 最低优先级只接受真实被本猎手当前UUID僵尸击杀，排除近期玩家攻击、事件取消，仅观察实际原版掉落中一具腐肉 ItemEntity 的原UUID/数量/坐标和200t时限，Owner/Thrower必须空。不存在真实腐肉则空线索；玩家拾取事件最高优先级撤销同UUID，已拾取/消失、数量/所有权变化、坐标偏移>3格、冷重载或猎手离场不再推荐。不触碰掉落本人NBT、归属、数量和所有者，不复制/凭空补掉落。狗只观测以下本体API：
public static Optional<CrimsonHunter.CarrionClue> CrimsonHunter.findCarrion(Mob seeker);
record CrimsonHunter.CarrionClue(CrimsonHunter hunter,ItemEntity item,boolean waitForHunter).
必须实际活猎手及真实未变腐肉同维已加载、狗到原物≤12格，源实例200t以内；猎手离掉落≤4格或仍有战斗目标时 waitForHunter=true。#322只读线索、跟踪保持距离、等正例离开再嗅，不消费该猎手物品。接口已与对应Worker对齐；二者独立，禁止给不存在猎手和猎场补实体。无世界扫图、无强载、无跨维状态。

## Integration
- UndergroundEcology.register 共享入口增加 CrimsonHunterSounds.register(bus)，独立DeferredRegister六声 ID crimson_hunter.scrape,push,recover,hurt,death,step。独立 CrimsonHunterCarrion 已Forge 自动事件订阅，不重复注册。
- 新专属 CrimsonHunterRenderer 已UUID材质接线与死亡角度0（真实模型自己处理死亡）。旧实体/生境等其它共享代码不改。
- base资源生成完毕后调用 tools/immersion_crimson_hunter/generate.py 模块 generate()+fragments()（with_audio模式audio()）；三fragment按键仅本物种6声音/中英字幕。原创滤波噪音/骨摩擦/蹬地，24k mono Vorbis，12格衰减；无第三方素材。

## 真实证据边界
PYTHONDONTWRITEBYTECODE=1 python tools/immersion_crimson_hunter/verify.py 静态资源实际UV边界与无重复、重生逐位一致、警告/扑/退原时长、末首完整接续、三UUID纹理、真实模型实际9姿势采样最低>-0.1模型像素（约0.006方块，非游戏模拟），四种遮名同尺真实模型剪影、六音频真实解析和SHA通过。图片是真实资源的离线盒体投影，不是Minecraft正式渲染。
最终候选用实际猩红自然种群冷档：沿用原真实玩家警告/成功/盾牌/侧避/窄坑/墙/无玩家/冷重载旧机制，实测本次新模型和 音效；单独普通现存Zombie猎食真实健康变化/致死源、实际原版掉落与狗等待后接近、无物品/空猎场/玩家近处/持名牵绳或其它实体拒绝、玩家拾取及数量变化、冷卸载、360t超时；没有自然同场不冒称原生正例。真实客户端三变体/动作声音字幕/低粒子/碰撞与性能证据待总控实际统一包。
