# 验收与复现

## 加招复测 8cf7d1a

同下方隔离实例，版本 SHA-256 为 `9d8e3498ebb51707ef3119c7e9300a1ca704b8635108b4109f72c2e14b46227d`。两个独立旧档副本均以普通难度、铁甲、铁剑、盾和原版自然恢复开局。用 `duel mobile` 生成 linear，保留原来的后撤脚本。用 `duel mobile flank` 生成 flank，冰裂第 13–29 tick 左移，回到面前后遇扫角第 10–27 tick 后退。第三次使用 `duel mobile flank early`，在重击第 11–34 tick、扫角第 5–28 tick 后退。对照每次命中与前一 tick 的生命，观察两招是否能打中直退玩家、能否横移或撤离规避。用 `python tools/check_deer.py --client` 分别检验这批记录和以下旧包记录。

## 加招前六组记录

源码 404bef2，构建环境 Minecraft 1.20.1、Forge 47.3.0、Java 17、GeckoLib Forge 4.8.6，生产 JAR SHA-256 `371991a833476fcddc05679fb8d107cd818c90e37f83be0bc9a6128bbb7c9fc1`。使用 `python tools/verify_bosses.py build`、`python tools/verify_bosses.py history`、`python tools/check_deer.py --client`。最后一项读取保存的客户端日志。录像按需提供。静态和历史检查不会启动游戏。

## 更早的主线原型记录

原版雪夜分项探针在 Forge 47.3.0 与 GeckoLib 4.8.6 的独立客户端运行，测试包版本标记为 `0.6.0-dev`，档案记录的 SHA-256 为 `f65791050ab21549d6f7a0430e1558e0de351461c0b5967f3b72d9b19a698391`。数据包预设雪地、天气、位置和装备，并用命令触发低血阶段及玩家来源击杀。清天对照、雪夜入侵、`mobGriefing=false` 保护测试栅栏与箱子、首次击杀进度和实际右键复活均有 [原始日志](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.6.0-dev/architecture.log)。退出重进保留复活状态，手持紫水晶碎片从两枚减到一枚。

[原型铁剑盾战的日志节选](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.6.0/legacy-duel-excerpt.log)来自另一场独立的 0.6.0 测试。自动操作先离开区块并确认实体卸载，返回后校验同一 UUID，随后记录铁剑盾击杀和存档保存。完整日志及同快照中的 JAR 保留在原始 stash；日志未给出运行时 JAR 校验和。统一历史检查可复核上述两组原型记录。

## 隔离实例

[测试工具](../../../tools/fixtures/winter/) 只用于可丢弃的本地测试档，修改物品、地形、游戏规则和玩家位置。复制 0.5.0 的超平坦测试存档至专用实例的 saves/Milestone，移除副本中的旧 verifyworm 数据包。空白世界重建时使用 Y=63 平面。游戏目录放空标记 winter.lab。mods 只装上述两份 JAR，使用 1120×700，保持失焦继续运行、渲染及模拟距离 5、最大帧率 50、界面比例 2。各用例使用不同副本，只有 restore 从 forest 的保存结果加载。

从仓库根执行 `python tools/fixtures/winter/scenario.py <实例目录> <参数>`。Java 17 编译 Lab.java，在实例目录以含 Premain-Class: Lab 的 manifest 将 Lab.class 打包成 lab.jar。客户端 JVM 增加 `-javaagent:lab.jar`，游戏参数 `--quickPlaySingleplayer Milestone`。把客户端标准输出重定向到实例的 client.log，在该目录同步运行 `python <仓库>/tools/fixtures/winter/drive.py <参数>`。Lab 只注册 Forge 渲染监听并通过原版键位、攻击和配方菜单驱动操作，不改类字节码，不在模组包内。使用 drive.py 的 `--record` 时，探针读取 GL 4.5 纹理，frames/ 为上下翻转的 RGBA 原始帧，times.csv 依次为 Unix 毫秒、帧间隔毫秒、累计已截帧数。按采样时长计算帧率，FFmpeg 以 vflip、libx264、yuv420p 编码，无音轨。输入日志与现场日志同名。跨版本映射变化需改工具。系统日志从本地 GB18030 转成 UTF-8。

|参数|历史观察点与日志|
|---|---|
|duel|[站桩对照](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.6.0/guard.log)。召唤后定位至雪块试验场，玩家移出 1024 格，实体卸载，再返回核对 UUID。进攻时仅向前补距离，所有招式都举盾，玩家死亡。|
|duel mobile|[剑盾移动](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.6.0/mobile.log)。相同前置，重击时后撤，记录狂暴和击杀。|
|crystal|[雪夜与复活](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.6.0/crystal.log)。人为布置雪原、夜间和天气。晴夜对照后开启降雪，观察自然入侵。生成后固定位置，核对拆栏保箱，设为 60 生命后触发狂暴，再以指令结算普通战。原版交互消耗一枚紫水晶碎片，晶体复活 330 生命，记录投晶、再生、狂暴与回响碎片。辅助效果及自动站位见平衡档案。|
|forest gallery|[森林与同场](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.6.0/forest.log)。人工树木与森林群系，关闭 breakStructures。弓箭、冻结、眼球伞、五 Boss 同场。第 810 tick 后退出。|
|restore|[重载与合成](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.6.0/restore.log)。重载相同 UUID、195.79999 生命，取消攻击。切换和平清场，预置材料打开工作台，通过原版配方书放置并取走两件物品，检查伞在雨中加速。|
|views|[多视角](https://github.com/wioo111/Riftstrata/blob/9c46ddda4fd68f3d28eccf7d44c10ac23c1053d6fce0995cc22f71ca63dd5088/evidence/v0.6.0/views.log)。困难模式静态检视后打开 AI，关闭 mobGriefing，指令结算玩家击杀，检查进度、眼球和 8 块生牛肉。连续两次使用信号弹仅扣一枚，并再次生成。|

录制的战斗脚本依赖物理时钟，实时输入可能偏移。旧档副本移除了旧测试数据包，Forge 提示缺失 verifyworm 和版本变更，实测六份客户端日志无 ERROR。当前证据保留逐 tick 日志。未做真人盲测、断电注入或从空背包采集全部原料。
