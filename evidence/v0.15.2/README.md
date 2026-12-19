# Riftbound 0.15.2 · 实机分帧

从 bbdcb1f 接续。Minecraft 1.20.1，Forge 47.3.0，Java 17。两个专用客户端均只安装 riftbound-0.15.2-complete.jar，3,478,167 字节，SHA-256 为 `6b14914de4437d5f27051d216a28706838814c18d8a1363a6c7034d0831ae459`。

- [构建](build.log) · 155 个生产类，22 个合成配方，既有资源再生成检查通过。单包压缩比对 77 张 PNG 和 219 份 JSON。
- [服务端测试](server.log) · Forge 开发服务器在临时世界运行。25 次召唤道具调用、六类动作、天然遭遇和两个俯冲场景。无遮挡时从 Y=132 降到 128.85，再拉至 129.73。插入石块后最低 131.1833，逐步验证没有进入碰撞体。此后只修改客户端和文档。
- [正面日志](client.log) · [侧面日志](side-client.log) · 均为摘录。测试数据包搭建场地、调整视角、提供测试保护，自动右键触发生存道具并用 F2 截图。低粒子设置。世界头带有开发环境 GeckoLib 示例注册项，进入时有未识别映射提示。复现方式见[测试说明](../../docs/TESTING.md)。
- 裂隙鳐按服务端位置俯冲。翅膀穿越、冰壳、碎屑及其他 Boss 的附加姿态在客户端绘制。没有可传送的门、可采集冰块或额外伤害。未做第三方光影包、多人同步和持续帧率验收。

十场主测试均记录到动作片段和特效事件，其中五场实际获得增益。侧视两场均收到事件。切换到末地时日志出现一次 2053 ms 的服务器落后警告，两套测试实例当时并行运行。不能据此分离世界加载、抓图或绘制的开销。

## 原始 F2 截图

点击编号查看对应帧。各组按时间排列，间隔不等，侧视来自独立场次。保留聊天提示和测试 HUD。

| 场景 | 早期 → 后期 |
| --- | --- |
| 裂隙鳐 · 破空 | [1](ray-1.png) · [2](ray-2.png) · [3](ray-3.png) · [4](ray-4.png) · [5](ray-5.png) |
| 裂隙鳐 · 侧面 | [1](ray-side-1.png) · [2](ray-side-2.png) · [3](ray-side-3.png) · [4](ray-side-4.png) · [5](ray-side-5.png) · [6](ray-side-6.png) |
| 霜岩守卫 · 破冰 | [1](frost-1.png) · [2](frost-2.png) · [3](frost-3.png) · [4](frost-4.png) |
| 霜岩守卫 · 侧面 | [1](frost-side-1.png) · [2](frost-side-2.png) · [3](frost-side-3.png) · [4](frost-side-4.png) · [5](frost-side-5.png) |
| 裂隙鳐 · 织浪与推进 | [1](wave-1.png) · [2](wave-2.png) · [3](wave-3.png) · [4](wave-4.png) |
| 世界吞噬怪 | [1](eater-1.png) · [2](eater-2.png) |
| 毁灭者 | [1](machine-1.png) · [2](machine-2.png) |
| 克苏鲁之眼 | [1](eye-1.png) · [2](eye-2.png) |
| 克苏鲁之脑 | [1](brain-1.png) · [2](brain-2.png) |
| 史莱姆王 | [1](slime-1.png) · [2](slime-2.png) |
| 独眼巨鹿 | [1](deer-1.png) · [2](deer-2.png) |
| 成年幻海妖龙 | [1](abyss-1.png) · [2](abyss-2.png) |
| 月亮领主 | [1](moon-1.png) · [2](moon-2.png) · [3](moon-3.png) · [4](moon-4.png) |
