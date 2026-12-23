# 夜婆 #298 · 万物有灵
基线 b6a8afea5e270。专属29骨46三维盒体：极高驼背、垂低头、六束稀疏灰发、破披肩、分节长指、开口藤篓和提把、一脚赤裸一脚布裹，保留已有 ID、属性和0.66×1.84 碰撞。UUID稳定三种视觉材质，不改实际大小。九动画包括轻摇背坐（80t）、两段式弯膝真实起身18t（并非站立换贴图），站立与短步，独立听/蓄/咒/受击/死亡。原有28t蓄力、18t释放、13t攻击、9t受击、19t死亡完成时间和旧关键轨道保留，惟重建后的死亡根高度用真实变换采样贴地，原角度与其余轨道均不改。采样模型坐/起/待机/死亡Y最低≥0，实体原碰撞包络未改。

## 自然行为
- 既有村庄、血月行为不改。额外六森林原版群系仍维持原权重4、原版夜间资格，只有真实木树和已加载失落/受诅村，或真实附近木板、苔石、蛛网的废屋边缘新资格，禁止全图查找/强制加载。
- 休坐目标优先级1，在真正夜晚地面且无近玩家、非血月突袭、非受伤/攻击恢复，从四格内真实原木旁选择有真实地面支撑、可达且≤16节点的原版路径。转向原木，远望背影，果真坐稳才播放低哼；玩家进入10格或真实伤扰、树毁、天亮触发18刻站立再交回原 Hunt；原版碰撞，无传送。火、水优先立即退出。没有树不会假坐。
- 真坐后旁边真实地面同步一个开放藤篮视觉坐标，客户端以实际 compost block model 缩放展示，不添加物品、实体、方块或掉落。300刻/距12格/地面失效/卸载清理，坐处原木路线真实有效才出现，无全局标记。
- 蓄咒声音为0.14秒起咒，后每5刻播放0.13秒短脉冲；阻挡/脱战停止后不会再播，最大在途尾音2–3刻，无无限音频实例。原8组透明/石墙/铁栏/双层/中断测试保持，实际 visibleForAction 及 Hag.toleratesGlass/release 不改。停止原 listen trigger，视觉恢复与服务端中断对应。
- 夜婆实际行走/站立，6格内真实无遮挡闲村民，非血月/袭击，醒着不交易，才尝试原版可达远离3–5格站点，设置有45t过期的WALK_TARGET，单次最多3人、100t冷却，不覆写原有逃跑/工作/恐惧路径或村民攻击机制。离场不持久写入，村民保持自主。
- 7原创本地合成Vorbis mono 24kHz，滤波噪音、声带微调和1.34秒低哼，含藤篓、施咒原有声音ID和真实短脉冲；无外部素材。低哼16格、其它12格衰减。静音替代：身体坐、起、双袖抬手、藤篮明确可见。

## Super 统一接线（此分支不写共享文件）
1. LongNightBeast.Hag 专有新增实例 private NightHagImmersion immersion; 两个同步 EntityDataAccessor: Integer POSE (INTEGER,0), Optional<BlockPos> BASKET(OPTIONAL_BLOCK_POS,empty)。defineSynchedData 调 super 后 define。提供包级 int immersionPose() / void setImmersionPose(int) / Optional<BlockPos> immersionBasket() / void setImmersionBasket(Optional<BlockPos>)。客户端从同步值读；初始/重载0、空，不持久化坐/篮。
2. 注册现有 Hag.registerGoals 保留 super.registerGoals()及原透明玻璃目标代码后 addGoal(1,immersion().sitGoal(this))。注意 registerGoals 会在 Mob 构造中调用、实例字段 immersion 尚未初始化：必须采用 lazy getter if(immersion==null) immersion=new NightHagImmersion(); return immersion; 字段无 final/initializer。customServerAiStep 调原 super 后 immersion().tick(this)。movementAnimation override 调 NightHagImmersion.movement(this,moving)。announce override super.announce(target); immersion().beginWindup(); duringWindup override immersion().windup(target)。勿改变原 release 和连贯视线判断。
3. LongNightHabitat switch 把 night_hag 单列 village(level,pos)||NightHagImmersion.woodedRuin(level,pos)；原 coffin 单独 village。LongNightCreatures.sound switch night_hag 7 cues：hurt,death,alert,action,hum,basket,curse。生成器 base 后调用独立 generate()、habitat()、fragments()（with_audio时 audio()），合并三fragment仅本物种键。独立 JSON 扩群系源随 habitat()重建。
4. WildCreatureRenderers getTextureResource route Hag UUID variant 1/2 -> textures/entity/night_hag_variant_N.png；Renderer.render 调 NightHagTrace.render(g,pose,buffers,partial)（实体局部坐标）。shouldRender 若原剔除，检查普通距离与 basket 真实 AABB。客户端函数不得由服务端注册类引用。

## 已执行与待验
PYTHONDONTWRITEBYTECODE=1 python tools/immersion_night_hag/verify.py：UV、几何/纹理/动画/群系位级确定重生、原有战斗关键轨道逐项相同（仅死亡根贴地修正），真实模型多视角、坐起关键帧、名隐剪影对红衣幽魂、四姿势接触地面采样，七声音真实 codec/时长/hash。静态/离线证据见同目录收据图片，无Java/客户端。

需用正式统一候选实际森林废屋自然正例、已有旧村普通正例；真实玩家远察背坐/哼、实际近行起身后到窗前透明和实体挡墙（原8臂玻璃/铁栏/双层旧证可复用但当前姿态/声音重验），真实坐树被破坏/TPS/冷却/卸载篮消失，村民正常Brain避让与已有任务/危险/离场负对照，字幕及低粒子、正侧背、长指碰撞、受击死亡，全存档兼容。不能把静态当游戏通过。
