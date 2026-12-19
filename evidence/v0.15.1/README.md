# 0.15.1 召唤光效与动作回应

基于 7026454，Minecraft 1.20.1、Forge 47.3.0、Java 17。正式单包 riftbound-0.15.1-complete.jar，3467450 字节，SHA-256 为 `188c832220d36259a11f3af1b804b6dd9498af911b74c443aaa8533819ccbe77`。以下日志为筛选摘录。

- [构建与资源](build.log) · 执行 python tools/verify_bosses.py build，检查十套动作、时长、光效绑定、双语提示、资源再生成及正式归档。压缩后比较 77 张 PNG 与 219 份 JSON。
- [服务端](server.log) · tools/test_rituals.ps1 的隔离 Forge 测试。25 次道具调用，FakePlayer 检查六种姿态初始条件、转身、隔墙遮挡、抬头、潜行、疾跑和潜水。
- [客户端](client.log) · 独立实例只装上面的整合包，粒子最少。用 tools/performance/create_lab.py 加专用测试世界 level.dat 和 --effects 复现场地。各阶段看见 RITUAL_STAGE 后约一秒使用道具，收到 Manifestation 后约 0.67 秒按 F2。场地用命令控制时间、地形、物品、视角和保护效果，自动输入右键。测试世界头保留开发环境 GeckoLib 示例注册项，载入时有未识别映射提示，十场均完成并正常保存。
- 十次出场均收到对应客户端事件。裂隙鳐、巨眼、巨脑、海妖龙、月亮领主共五次记录到服务端增益生效。其余五场未执行潜行或疾跑，无额外奖励。两种按键条件由服务端模拟测试覆盖。未测多人、长时间帧率或真人反应难度。

[玩法说明](../../docs/SUMMON_EFFECTS.md)

## 原始截图

![霜岩守卫](frost.png)

![世界吞噬怪](eater.png)

![裂隙鳐](ray.png)

![克苏鲁之眼](eye.png)

![毁灭者](machine.png)

![史莱姆王](slime.png)

![独眼巨鹿](deer.png)

![克苏鲁之脑](brain.png)

![成年幻海妖龙](abyss.png)

![月亮领主](moon.png)
