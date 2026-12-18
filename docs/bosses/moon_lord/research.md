# 月亮领主：原作与改编边界

- 机制出处：[Terraria 官方 Wiki：Moon Lord](https://terraria.wiki.gg/wiki/Moon_Lord)。头与掌的三个眼位独立开闭、额眼使用幻象死亡射线；眼位破坏后释放克苏鲁真眼；三个眼位全部破坏后才可攻击核心。触手从受影响玩家取得治疗机会。专家和大师模式提高眼位与核心耐久，且多项攻击威胁增加；原作的数值、射弹群及治疗限制没有照搬到 Minecraft。
- 选取 Minecraft 玩家能识别的行为：原版箭矢和方块遮挡、白色预警 及青色伤害轨迹、单一 Boss 总血条。天界符文可用末地下界材料重复合成。临时抗性用原项目魔力扣费，玩家不需要新属性、工作台或装备系统。
- 近战付出接近和观察的代价。额眼基本高度在地面步战触及范围内；攻击一个眼或恢复期任一活眼；需要现场验证高度差、不同 FOV 和第一人称准星。
- 主机源码对照：固定 Forge 47.3.0 映射下，EnderDragon 预留并同步连续子部位 ID，Level 查询同时纳入 PartEntity。原版 Forge 部件没有独立出生包；父实体负责存档和时序。参见 [Forge 1.20.x PartEntity](https://github.com/MinecraftForge/MinecraftForge/blob/1.20.x/src/main/java/net/minecraftforge/entity/PartEntity.java)。
- 肖像素材见 [资源说明](assets.md)。原作权利归 Re-Logic 等权利方；此为社区改编。
