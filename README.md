# Riftbound · 0.3.0

裂隙鳐加入单人生存。抬头看翼姿，听到锁定短音后横移，等它掠过地面再回身出剑。霜岩守卫的技能、物品和旧存档仍可用。

![裂隙鳐召援](evidence/v0.3.0/screenshots/flat_0288.png)

[第一人称生存战](evidence/v0.3.0/duel.mp4) · [测试报告](TEST_REPORT.md) · [验收证据](evidence/v0.3.0)

## 安装

Minecraft Java 1.20.1、[Forge 47.3.0](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.20.1.html)、Java 17。在游戏实例的 mods 目录放入 [Riftbound 0.3.0](artifacts/riftbound-0.3.0.jar) 和 [GeckoLib Forge 4.8.6](https://modrinth.com/mod/geckolib/version/l8N3pwg6)。升级时移出旧版 Riftbound JAR，保留世界备份。单人游戏直接进入存档。

## 裂隙鳐

工作台四角放羽毛，上下两格放铜锭，中央放紫水晶碎片，得到「引空哨」。非和平难度下，在露天开阔的平地使用。上方需留出约 7 × 9 × 7 格空间，附近约 40 格内不能已有裂隙鳐。成功才消耗。创造模式可搜索「裂隙鳐刷怪蛋」，开启命令可输入 `/summon riftbound:rift_ray ~ ~5 ~10`。

| 观察信号 | 时机 | 应对 |
| --- | --- | --- |
| 蓝色血条、青色腹纹 | 180 生命、4 护甲，开场至少 40 tick 巡航 | 用弓瞄准躯干。薄翼和尾带在 2.8 × 1.5 格碰撞箱外 |
| 翼尖脉冲 | 36 tick 内第 18、30 tick 召援，冷却 240 tick | 幼鳐 6 生命，突进基础伤害 2，最多同时 3 只，15 秒内消失 |
| 收翼、方位提示从 ◇ 变为 ◆、锁定短音 | 首阶段蓄力 24 tick，最后 10 tick 停止追踪，俯冲基础伤害 7 | 保持横移或正面举盾。地面圆环标出锁定点，冲过后有 32 tick 低空反击时间 |
| 半血折翼，金色翼脉展开 | 蜕变 50 tick，第 25 tick 换色，撤回幼鳐 | 拉弓输出，留空间躲下一轮 |
| 黄血条、后掠翼、段号变化 | 二连冲，36 生命及以下最多三连冲。每段蓄力 16 tick，最后 8 tick 锁定，伤害 5 | 每次都要重新躲避。等最后一段结束再用剑，反击窗口 40 tick |

玩家击杀掉落「流光鳐翅」，首次获得「折翼长空」进度。当前版本保留材料，尚无后续装备配方。

## 霜岩守卫生存路线

![霜岩守卫](evidence/v0.2.0/screenshots/idle.png)

1. 收集两块雪块、两枚铁锭和一枚紫水晶碎片。拾取紫水晶碎片后，配方书解锁霜岩印记。
2. 在工作台中央放紫水晶碎片，上下放雪块，左右放铁锭。手持印记对准空旷地面的顶面使用。选择非和平难度，建议留出至少 5 格净空和 13 格退路。附近 32 格已有守卫或落点被占用时，召唤会失败并保留印记。
3. 装备铁甲，带好食物和盾牌。守卫锁定出招方向后，青色地面提示会在最后 5 tick 转为橙色。向侧方离开攻击区，再利用收招间隙近身。冰甲持续 6 秒，期间可先拉开距离。
4. 玩家击杀守卫获得一枚冰川之心，首次击杀解锁「破冰者」和凛冬裂刃配方。沿工作台左下到右上的对角线依次放木棍、钻石、冰川之心。
5. 凛冬裂刃右键向前方 7 格内可见的敌对生物释放霜风，造成 7 点基础伤害并施加 3 秒缓慢 III。每次消耗 2 点耐久，冷却 5 秒。

创造模式可搜索「霜岩守卫刷怪蛋」。允许命令时可直接使用 `/summon riftbound:froststone_guardian ~ ~ ~8`。

## 战斗时间轴

1 秒按 20 tick 计算。下表为起手后的判定时刻和基础伤害。距离从守卫中心水平计算，护甲、难度、格挡和受伤无敌时间均可能改变实际损血。

| 动作 | 判定 tick | 作用与应对 |
| --- | --- | --- |
| 挥击 | 10 | 前方 130°、3.5 格，6 点。绕到背面 |
| 砸地 | 20 | 半径 5 格，10 点。退出圆圈 |
| 冰晶突刺 | 23 | 前方长 13、宽 2.5 格，8 点。垂直于冰道横移 |
| 冲锋 | 18–28 | 每 tick 前进 0.83 格，接触半径 1.65 格，每目标最多 9 点。横移躲开 |
| 冰甲强化 | 19 | 生命不高于 78% 时可用，降低 45% 可被护甲抵御的来伤 |
| 阶段转换 | 24 | 生命不高于 120 时，在当前动作结束后觉醒。晶体与血条变色，追击加快，收招后的公共等待减半 |
| 震荡波 | 18、24、30 | 二阶段依次覆盖 1–3、3–6、6–10 格，6、7、8 点。跳过波面或在内圈通过后移入 |
| 连续重击 | 12、26、45 | 二阶段左右挥击各 5 点，最后砸地 9 点。退到 5 格外 |

## 开发

使用 JDK 17，Gradle Wrapper 8.8、ForgeGradle 6.0.54。Windows PowerShell 在工程根目录执行以下命令。首次构建需要联网。

```powershell
$env:GRADLE_USER_HOME = "$PWD\.local\cache"
python tools/dependencies.py
.\gradlew.bat build
.\gradlew.bat runClient
```

资源已经提交。修改资源脚本时使用 Python 3.11+ 和 Pillow。

```powershell
python -m pip install -r tools/requirements.txt
python tools/generate.py
.\gradlew.bat build
python tools/check.py build/libs/riftbound-0.3.0.jar
python tools/check_encounter.py evidence/v0.3.0/suite.log evidence/v0.3.0/reload.log
python tools/check_ray.py
```

- `combat/RayEncounter` 管理阶段、动作、锁定和存档。`RayFlight` 选择航点、截断受阻位移并按实际轨迹扫掠。`RayAnimations`、`client/RayRenderer` 和 `tools/bosses/rift_ray.py` 独立负责动作播放、模型绑定和资源生成。替换外观时保留骨骼及动画名。
- 四种音效由 `python tools/ray_audio.py` 合成，需要 PATH 中的 FFmpeg 支持 libvorbis。脚本直接生成波形，无外部采样。已有 OGG 随源码提交，日常构建无需 FFmpeg。
- `combat/Action` 定义稳定标识、动画、阶段、可选距离、独立冷却、收招等待和多个 Strike 事件。`Decision` 过滤地形与视线并按最近两招、距离、阶段和连招加权。`Encounter` 执行技能、保护时间、冷却和存档迁移。
- `FroststoneGuardian` 同步动作名、经过 tick、锁定朝向与阶段状态。`GuardianAnimations` 对齐 GeckoLib 播放进度。`client/Warnings` 用相同的事件尺寸绘制预警和晶体，客户端不结算伤害。
- `tools/generate.py` 为每个 tools/bosses 下的 Python 模块启动隔离进程。每个 Boss 独享 rig.py 的骨架、UV 图集和动画集合。增加 Boss 时新增模块、独立文件名和语言条目。生成器会覆盖同名文件，手工修改前请另存。
- Blockbench 中打开 geo 下的 .geo.json，导入 textures/entity 中的 PNG 和 animations 下的 .animation.json。模型、像素材质、物品图标及骨骼动作均由原创程序生成，未引入外部美术资源。

工程从 [Forge 官方 MDK](https://maven.minecraftforge.net/net/minecraftforge/forge/1.20.1-47.3.0/forge-1.20.1-47.3.0-mdk.zip) 初始化，保留其 LICENSE.txt 和 CREDITS.txt。Gradle Wrapper 遵循原许可。GeckoLib 4.8.6 采用 MIT 许可，独立下载并校验 SHA-512。Riftbound 自有代码与美术资源保留全部权利。

[验收报告](TEST_REPORT.md) · [已知问题](KNOWN_ISSUES.md)
