# #314 负碑者独立开发、真实根接线
原创巨大偏置厚碑从背部垂直负重、暴露压低尸头而非另一棺甲。实体躯体约23px（本体最高，实际骨采样），碑高30px/宽16px，比不负碑约1.3倍、肩宽12px的兽躯明显过肩。腕向后固定石体、实物锁链、宽重腿/分膝底脚。独立碑块真实体积和雕刻/裂纹，不仅贴背板；浅色安山岩体参考现有真实墓碑材质，稳定旧磨损贴图+可隐藏chipped_corner。后背实物在整个动作偏出原1.05×2.15实体碰撞是已存在的饰装语义，保留原碰撞与战斗，窄巷实际可达需测，不伪称新碰撞已验。
- 全共享generator维护者在 tools/wildlife_assets.py 的 generate() 中只对 name=="stele_bearer" 使用 stele_immersion.model() 替代walker+save；必须仍生成原语言、掉落等。独立脚本 tools/immersion/stele_bearer.py 是源。
- 共享renderer stable UUID变体（getTextureResource 只该种选择 stele_bearer_worn.png，alpha逐像素同，另一 bit在setCustomAnimations隐藏chipped_corner并每个实例显隐重置）。既有原尺寸不变。
- 本种7段原时长恪守：idle50、walk22、listen13、hurt9、death19、attack16、action19。模型双膝颤、一步挪重心、碑与链错拍。真实独立半tick骨采样见stele-pose.json。死先本体倒，石在t10仍高3.60px、t12高2.80px、t14高1.70px、t15高0.60px、t16约0.08px到达地面、t19保持0.08px。现SteleBearer.tickDeath() deathTime原值15时发fall后正常super tickDeath增至16，纯声音无第二伤害与石落实体。保留原右侧防反dot>.66、damage*.22、原伤害/属性/道具/掉落不变。
- 新声音3个程序原创Vorbis：wild.stele_bearer.drag（「石碑拖地」/“Stone scrapes the ground”），chain（「锁链绷紧」/“A chain strains”），fall（「巨碑砸地」/“A heavy stele falls”）。共享WildCreatures只需注册这3cue及声音索引与两语词条，原4cue不改。专属SteleBearer.customServerAiStep实际地面+位移+loaded而12t个体错峰产生原版安山岩物质粒子与拖音，24t附加较轻链音，停步不继续。没有放方块/掉落/跨区。瞬时拖屑不是长时物质拖痕，墓碑与原建筑共用石材但未制作共享字纹块，自然长拖痕/碑文复现仍须更深验证。
- 专属SteleGraveGoal优先级5（实际玩家战斗2优先）；仅从九个当前已载入LevelChunk获取原有wild_badlands_settlement的真Start/refs，最多16个root×8件，校自然模板局部(15,8,26)/(18,8,26)/(15,8,29)/(18,8,29)真实旋转并当前安山岩壁+磨制安山岩底尚存。源为 tools/generate_wild_badlands.py 第138段真实墓园；不以任意手摆石板冒充结构。每100+错峰tick只选14格内已载入点，最多2条实际原版path.canReach，目标点需真三格足空与支撑，拒同族附近争位。阻塞实测后原地120tick休息，站驻、争位不强载/破坏/传送，不做永久路线或添加NBT；玩家进入战斗后正常Goal中断。实际Quest不需要新的交互面板。
## 已验 vs 未验
独立静态生产资源字节稳定、UV/真实骨层级、原7片段时长、3原创声音decode、变体alpha与骨地面采样实现；真实墓园精确模板坐标来自实际生产源。尚未Forge Java编译、自然墓园加载/寻路正负/无路停休/同时争位/真实声音与下落/旧档、玩家斧剑盾防反、低粒子/帧耗，故不标完整#314。勿以源码或离线样本声称原生行为通过。
