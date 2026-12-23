# #293 温迪戈独立实现和合流契约
原版与旧实体ID、原profile、掉落、原24t前摇/36t恢复/11t冲刺、碰撞时STOP保留。现分支不写公共LongNightBeast、LongNightCreatures、renderer、生成器入口或共享lang。
- `tools/immersion/wendigo.py` 独立可编辑模型工序：从已认可旧rig追加垂落黑毛、脊节、黑眼窝、连枝断角、独立远端角骨；根缩放使44.5px基础模型达到约54.7px=3.42格，所有七段均保留原长度，观察、撑地、追扑、恢复重构为具体时间点，新增黑毛摆动。公共生成器在Wendigo原g.save前执行 enhance(g,windup)，保存时 visible_bounds_height=4.5 width>=3.6；不可重复调用。
- 公共实体基准宽 .82/高3.45；潜伏/四足可在专属同步状态中切到宽.82/高约1.7，眼高约1.1，直立眼高约2.67。原碰撞移动与攻击距离保持；扩高前用实际世界 collision shape 检查是否有容身余地，站起失败必须保留蹲态/取消动作而不可挤进墙。此分支尚未接尺寸动态同步，不标通过。
- Renderer stable variant 仅 Wendigo：根据实体现有UUID低位选择是否隐藏 antler_variant（两个远端角块），固定一侧截断仍保持主枝连接。无新网络/随机存档；动态碰撞与异构比例需统一接线和实测。现有视觉生成器未写共享代码。
- 新声音 branch（干枯断枝）、breath（原创低频粗喘）、impact（撞墙低沉瞬态）三份代码合成单声道 Vorbis，无外部素材；根赋 `night.wendigo.branch/breath/impact` 注册和映射 `riftstrata:wild/wendigo/{cue}`，双语字幕「枯枝折裂」「温迪戈粗喘」「沉重撞响」/“A branch snaps”, “Wendigo pants”, “Heavy impact”。每次真实观察起点 branch，呼吸至接近（低频限每80t），撞墙走 Charger.brake(true) 原物理回调时 impact；保持旧 alert/action 的真实时机、旧停止恢复，对其他种无影响。Forge variable-range distance（现有注册）。
- `WendigoPresence.disturb` 只从Wendigo服务端customServerAiStep接一次；类内按ID/80错峰、目标存活并可见，最多对4只当地非驯化、非牵引、非乘骑、非繁殖、原来空闲动物选择原版远离导航。同一只忙于原版导航时不重复。最多局部树皮候选范围5×2×5，未加载先跳过，不修改方块或刷骨头掉落。只在确有树干的实际猎食活动发送高位树皮碎屑、真实地面附近浅色骨片粒子；这只是有界瞬时提示，不等同已经制作永久木纹痕迹，也不产生残余世界资源。无对象、离开目标时自动不触发。关联 #297 同场生态需共享协议验证，未接入之前此类不算运行。
## 验收边界
当前独立脚本 check_wendigo.py 验证重复生成三资源原字节、UV/骨名/7段长度/合法分支、三个原创音频解码正常。未完成：真实状态同步、稳定个体变体、实际碰撞/窄树林、实际生态/声画、新原生自然场景、低粒子替代、遮挡反例/冷读、与拟声者在场/缺失及动物恢复。不得把旧#275 exact b245图像回归当新#293通过。
