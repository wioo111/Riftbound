# #319 腐蚀翼兽 · 实际新栖位行为与原战斗
- 新可编辑原创 Rig：不规则有缺口的宽翼膜与外翼骨、独立钩尾、明显真实黄绿腹囊、锐喙及两只后爪。保留实体注册原 .78×.60、血12、伤3及原碰撞，展开翼膜是可见外伸，不假造额外命中盒。独立CorrosionWingRenderer只扩大本种可见裁剪（额外1.15,.55,1.0及原距离），同UUID独立 torn_web 段可见变化，每次重设。倒挂实际折翼宽约11.73像素匹配原12.48px碰撞宽，但长喙钩尾前后伸至约14.6像素，生产栖位保守检查 yaw无关的 .95m水平半径实体折翼外形净空。
- 新模型原8段 fly12/warn12/dive8/recover18/hurt8/death20 原时序不变，新perched48循环（root倒转180度，翼收起，双爪实际9.6像素顶=注册高度.60），新unfold8tick。原WARNING/DIVE/RECOVERY/攻击速度.59、范围与盾牌/扫掠/伤害均未改变。实际 server 无玩家时90+错峰ticks候选9×7柱，只找已载真实坚实洞顶、两个空气纵格和真实保守折翼AABB，排水/相邻栖位/不够空间。优先现有真实 AcidBeetle（腐囊巨虫）在其下方的候选。最多60tick逐步移位，真实RayFlight.clear扫掠，无TP、未载区块不探索。精准进入距目标<=.02格后复验真实净空才设置PERCHED；支撑消失、敌人到来、附近同类或空间不合，真实UNFOLD（最多8t逐步向下.13，受阻安全退回），无额外伤害也无直接跳入DIVE。冷读原已有orbit默认，取消未完动作，没新NBT/票。
- 实际Perched每70tick错峰才找7格内真实地面。已有阻挡/水/未载取消。真实滴水状粒子，绿色淡蚀尘加嘶声共用原版COLLIDER垂直射线实际朝上接触处（拒假方块中心/漏碰部分形状）（短期视觉，不改玩家方块/不掉物/无真实伤害），明确真正攻击只走旧红警告-锁线俯冲。暂存地面析出的持久在线腐蚀痕未实现，勿称完整。真实扇膜声音在松爪以及旧飞行每24t错峰。两个音源仅原创程序合成。
## 根共享接线
CorrosionWingSounds.register(bus) 在 UndergroundEcology.register(IEventBus) 一次注册（必须在运行前完成，RegistryObject.get依赖它）。sounds JSON 增 wild.corrosion_wing.membrane -> riftstrata:wild/corrosion_wing/membrane，字幕「破翼拍响」/“Torn membranes flap”；wild.corrosion_wing.drip -> riftstrata:wild/corrosion_wing/drip，字幕「酸滴嘶响」/“An acid drop hisses”。专属资源独立 tools/immersion/corrosion_wing.py；原旧 CorrosionWing 资产无当前Python生成入口，请把此model纳入万物有灵统一生成链，不覆盖其他资源。无需修改 shared AI、注册实体或掉落。
## 当前证据
实际独立生成BYTE相同/UV/骨/10段clip时长、2OGG解码、离线真实骨位置检查；专属AI及renderer已写，但无Java/Forge实际运行。自然腐洞顶/两类栖位/实际爬升与镜头可见/酸滴提示与原伤害分离/狭窄退位及冷读还要实际验证；不允许把源码或静态姿势充当玩家原生记录。
