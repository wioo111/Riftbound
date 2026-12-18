# Riftbound · 0.1.0-alpha

霜岩守卫是一只身披冰晶岩甲的近战 Boss。它有 240 点生命、8 点护甲，能从 36 格内索敌。生命降至 120 点及以下时，血条转紫，追击加快，技能冷却减半。

## 安装与召唤

使用 JDK 17、Minecraft Java 1.20.1、[Forge 47.3.0](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.20.1.html)。客户端和独立服务器各自的 mods 目录都要放入以下两个文件。

- `riftbound-0.1.0-alpha.jar`，构建产物位于 build/libs
- [geckolib-forge-1.20.1-4.8.6.jar](https://modrinth.com/mod/geckolib/version/l8N3pwg6)，项目本机副本位于 libs

在允许命令的非和平世界，选一块至少 5 格高的开阔平地。创造模式的刷怪蛋标签页有「霜岩守卫刷怪蛋」。也可以执行以下命令，最后再切换生存。

```mcfunction
/difficulty normal
/give @s riftbound:froststone_guardian_spawn_egg
/summon riftbound:froststone_guardian ~ ~ ~8
/gamemode survival
```

| 技能 | 伤害判定 | 基础伤害 | 动画长度 | 常态冷却 |
| --- | --- | --- | --- | --- |
| 挥击 | 起手后 10 tick，正前方 130°、3.5 格 | 6 点 | 22 tick | 18 tick |
| 砸地 | 起手后 20 tick，周围 5 格 | 10 点 | 36 tick | 32 tick |

每秒按 20 tick 计算。守卫靠近至 2.8 格后交替出招，起手时锁定朝向。绕到背后可避开挥击，看见双臂举起和雪花圈时尽快离开圆圈。命中要求视线无遮挡，双方脚下高度差不超过 2 格。护甲、盾牌和难度会影响实际损血。

## 构建

Windows PowerShell 使用 JDK 17 的 JAVA_HOME，从工程根目录执行。Gradle Wrapper 固定为 8.8，ForgeGradle 固定为 6.0.54。首次运行需联网下载工具链和 Minecraft 资源。

```powershell
$env:GRADLE_USER_HOME = "$PWD\.local\cache"
python tools/dependencies.py
.\gradlew.bat build
.\gradlew.bat runClient
```

已提交生成好的资源，常规编译无需 Pillow。修改模型或时间轴后执行以下命令。

```powershell
python -m pip install -r tools/requirements.txt
python tools/generate.py
python tools/check.py build/libs/riftbound-0.1.0-alpha.jar
```

修改资源后先重新 build 再检查 JAR。脚本按固定种子绘制像素图集，为每个立方体分配独立的盒式 UV。Blockbench 中打开 geo/froststone_guardian.geo.json，导入 textures/entity 下同名 PNG，并在动画工作区加载 animations 下的 animation.json。手工编辑请另存副本，重新生成会覆盖同名文件。

## 代码结构

- `Riftbound` 注册实体、属性和刷怪蛋。客户端渲染器只在 Dist.CLIENT 订阅注册事件。
- `combat/Strike` 定义技能时间与空间参数，在服务端对每个符合条件的玩家独立结算一次。新 Boss 可直接复用扇形和圆形判定。
- `FroststoneGuardian` 管理索敌、导航、阶段、血条、技能与存档。FRAME 同步整数的正负表示挥击和砸地，绝对值减一表示经过的 tick，零表示没有攻击。控制器按该值采样，服务端按同一时间轴结算。受击不会打断攻击，死亡优先级最高。
- 普通冷却和下一招写入 NBT。攻击中卸载时取消该次攻击，重新加载后保留 20 tick 缓冲，避免重复命中。
- `tools/generate.py` 直接读取 Java 中的 Strike 命中时刻和总长。没有使用 Blender 或外部美术素材。

## 来源与许可

工程从 [Forge 官方 MDK](https://maven.minecraftforge.net/net/minecraftforge/forge/1.20.1-47.3.0/forge-1.20.1-47.3.0-mdk.zip) 初始化，保留其 LICENSE.txt 和 CREDITS.txt。Gradle Wrapper 遵循 Gradle 原许可。GeckoLib 4.8.6 使用 MIT 许可，单独下载，工具按 Modrinth 发布记录校验 SHA-512，不打入模组 JAR。Riftbound 自有代码、模型、材质和动画保留全部权利。未随源码分发 Minecraft 游戏文件。

验收流程与证据见 TEST_REPORT.md，范围限制见 KNOWN_ISSUES.md。

