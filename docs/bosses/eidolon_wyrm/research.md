# 成年幻海妖龙：源版本与移植选择
核查日期 2026-12-18。采用灾厄 1.4.4 主仓的 Primordial Wyrm 战斗作为机制基线，保留与本地模型一致的 Adult Eidolon Wyrm（成年幻海妖龙）名称。幼体 Eidolon Wyrm 是另一生物，成年曾经使用过 Adult Eidolon Wyrm 的正式名称。1.5.0.001 的历史重做不等同于当前战斗；没有采用 Infernum 重做或其他模组的行为。

- [CalamityTeam：PrimordialWyrmHead.cs，1.4.4](https://github.com/CalamityTeam/CalamityModPublic/blob/1.4.4/NPCs/PrimordialWyrm/PrimordialWyrmHead.cs)：原版分段追击、快速冲锋、雷雨、冰雾、幻火盘旋和定点召唤的独立动作枚举。实现使用从零编写的 Java，仅对照行为。
- [灾厄官方 Wiki：成年行为与版本史](https://calamitymod.wiki.gg/wiki/Primordial_Wyrm)；[幼体](https://calamitymod.wiki.gg/wiki/Eidolon_Wyrm)：成年身体不独立受击，主要攻击来自头部、弹幕、召唤。原作的四层深渊与压力状态没有在 Minecraft 重造；用深海、水柱、原版氧气、低速下潜和离水回退表达同一地理约束。困难适度加速，保留音画避让线索。未复制 2D 逐帧数值、掉落和贴图。
- [1.5.0.001 原作更新记录](https://calamitymod.wiki.gg/wiki/1.5.0.001)：确认 Adult 的历史名称及重做，与现行资料区分。
- [作者页：PatMat / StlMaster，Adult Eidolon Wyrm](https://sketchfab.com/3d-models/adult-eidolon-wyrm-6c54d71cbc0b472689bc4e5c908ec058)：同名约 1.7M 面，与本地 1,683,772 三角面导出吻合，作者页标记 CC Attribution。现代 Minecraft 像素设计只参照轮廓、鳍和蓝橙色线索。没有使用自然人肖像、原作角色 sprite 或原作者的网格/映射/纹理作为分发资源。低面数同名模型和 Infernum 素材均未使用。

玩家常见失误是面向头直游或只维持单一水深。判定锁定后横移，正在冲刺时留出向上/下绕行空间，头部在收势阶段可被近战或三叉戟命中。玩家可能提前持三叉戟、带盾/水肺药水，或利用神殿周围遮挡；无需先取得成长等级才可召唤。

| 原作机制族 | Riftstrata 的具体选择 |
| --- | --- |
| ChargeOne / ChargeTwo / FastCharge / LightningCharge | 用下俯冲和横切区分垂直选择、横向穿越。锁向后不再锐追玩家，让横移和遮挡真实有效。 |
| LightningRain / IceMist | 改为局部水柱、寒流；以三处读得懂的水下空间替代穿透整个海沟的天空弹幕。寒流沿用原版缓慢。 |
| ShadowFireballSpin / AncientDoomSummon | 漩涡在中心与上下左右形成有限冲击点，低血版提高该类压力；不复制自动追尾火球或持续驻场命运实体。 |
| EidolonWyrmSpawn / EidolistSpawn | 集中为一只有归属、无奖励、会过期的幼体；资源和遮挡设计不支撑原作同时大量空域施法者。 |
| FinalPhase | 第三阶段缩短技能组合并强化次数/速度与伤害变化；场地限制、可预警的水层与反击窗口持续。 |
| 深渊层外狂暴 / 脱离 / Halibut Cannon 等奖励 | 浅水保留有限速度变化，继续出水则回潜或撤退，以避免追到岛上；战利品改为能沿用魔力机制的推进器，适应原版水肺、三叉戟、海底神殿场景。 |
