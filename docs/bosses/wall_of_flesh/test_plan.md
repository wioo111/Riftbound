# 血肉墙｜验收计划与当前结果
已执行实际 Java 17 独立规则测试：32 项覆盖普通/半血预警、双发时序、恢复、半血切换保持已承诺的预警、朝向、阻挡、失联、射线边界。新增“同一地面站定仍能中弹”及低位蹲姿、一步侧移、砌体遮挡、最大射程对照；Forge 实机需重新固定同一包。墙角纯数学反例覆盖原有容差可命中但躯干在墙后的情况，该修订仍待同包 Forge 和实机复测。UV／图层／九动作静态一致性检查通过。Minecraft Forge 编译、运行、自然下界入口、奖励、重登与实机均待测。

1. 干净 Forge 1.20.1、Forge 47.3.0、Java 17、同 JAR 的 Nether 测试副本。三种子各有一条原版可达可退的熔岩边走廊。测试未持道具、和平、堵路、自取消与正常开始；验证仅实际生怪扣 1。
2. 记录锁向、速度、两光束时间、原生墙遮挡和盾、受阻退场、越界/区块卸载不会追写方块，至少一组全套普通生存闭环。
3. 对照站位、恢复期有效伤害与掉落。分别重载预警中和恢复中，不能多打一发，退场后可重复开始。
4. 观察所有动作、音效、实际造型和手段的避让反馈。守住旧十 Boss，内嵌 GeckoLib、单一安装 JAR，正式整合前附真实日志。

需集成：
- `dev.riftstrata.wall.WallContent.register(modEventBus)`
- `entity.riftstrata.wall_of_flesh`: 血肉墙 / Wall of Flesh
- `riftstrata.wall.warning`: 熔岩边开始震动，沿开阔通道后撤。 / The lava bank trembles. Fall back along the open lane.
- `riftstrata.wall.unavailable`: 这里暂时无法开战。确认熔岩旁有开阔退路，恶魂之泪未消耗。 / This lane is not ready. Leave a clear route beside the lava; your ghast tear was not consumed.
- `riftstrata.wall.victory`: 熔岩安静了 / The Lava Falls Silent
- `riftstrata.wall.victory.description`: 击败血肉墙。 / Defeat the Wall of Flesh.


当前文件保留原始验收设计。涉及旧开发包的样本，不能替代当前单 JAR 的真实生存路线、连续战斗、奖励、保存和重登。
