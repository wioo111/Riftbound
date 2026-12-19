# 0.14.0 召唤候选验证

基线为主线 4cb7c9f，样板 f3dbc2b，十个 Boss 运行代码 bc18612。Minecraft 1.20.1，Forge 47.3.0，Java 17，GeckoLib 4.8.6。合体包 riftbound-0.14.0-complete.jar 的 SHA-256 为 `e26ace069da29788e00f2ed78b422ded10b3f219d14478955f41445b8b5c0d70`。安装副本与交付文件一致。

## 验证步骤与结果

1. [三个样板](pilots.log) 先通过 11 次 Forge 服务端调用，再扩展至其余七个。样板覆盖非寒冷地区、缺少冰雪、非腐化群系、红石灯未通电、成功与重复召唤。
2. [服务端探针](forge.log) 在专用超平坦世界用 FakePlayer 调用道具。共 25 次，10 次成功从两件减至一件，15 次失败保留两件。信号弹成功表示入队，客户端另查延迟出场。自然遭遇直接检查黄昏、满月、生命水晶门槛、原版刷怪规则、三种落点及远离取消。未等待随机概率完整触发或跑完两天冷却。
3. [构建与资源](build.log) 运行 python tools/verify_bosses.py build。资源重新生成、143 个正式类、22 个配方、进度、模型、动画、归档检查通过。使用 tools/package_riftbound_single.py 打包并核对内嵌依赖。
4. [旧测试服存档副本](client.log) 在独立 Forge 单人实例中只安装合体包。数据包铺设平台，设置夜晚并发放材料。客户端自动选择道具并右键。可见[普通地形拒绝诱饵](wrong-biome.png)与[通电红石灯召出毁灭者](powered-lamp.png)。画面还保留了旧存档已有的守卫血条。
5. [第二个专用世界](routes.log) 从开发服超平坦 level.dat 创建新区域。数据包根据选中槽布置场地、切换群系和时间、清除上个测试的实体、发放道具与保护效果。玩家处于生存模式。用窗口消息操作快捷栏和右键，数据包只在检测到对应实体后记录 RITUAL_ENTITY。九个实体均有记录，未用 summon 或刷怪蛋替代。部分截图只有血条或出场后的检测消息。世界头来自开发服，Forge 报告的[缺失映射](fixture-mappings.log)属于 GeckoLib 开发样例。两个世界均正常保存退出。

[守卫](guardian.png) · [吞噬怪](eater.png) · [裂隙鳐](ray.png) · [眼](eye.png) · [史莱姆王](king.png) · [巨鹿](deer.png) · [脑](brain.png) · [幻海妖龙](wyrm.png) · [月亮领主](moon.png)

## 复现及边界

在仓库根目录使用 Java 17、已缓存的 Gradle 和 Forge 依赖、已接受 EULA 的本机测试环境运行 `./tools/test_rituals.ps1`。每次在 .local/ritual-test 下新建独立世界，完整日志位于 .local/full14.log。本目录保存筛选记录及原始游戏截图。按[玩家指南](../../docs/SUMMONING_0.14.md)复现单人交互。

范围限于召唤。未验证完整无指令采集与通关、长时性能、多人兼容和自然遭遇的实际平均频率。已沿用原有出场表现，新制作的独立动画与声音不在此版。
