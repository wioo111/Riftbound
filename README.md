# Riftbound · 0.6.0 独眼巨鹿

[安装 JAR](artifacts/riftbound-0.6.0.jar) · [校验值](artifacts/riftbound-0.6.0.jar.sha256) · [新版前后移动](evidence/v0.6.0/linear.mp4) · [新版横移](evidence/v0.6.0/flank.mp4) · [新版提前撤离](evidence/v0.6.0/early.mp4) · [旧版剑盾对照](evidence/v0.6.0/mobile.mp4) · [旧版晶体复活](evidence/v0.6.0/crystal.mp4) · [测试报告](TEST_REPORT.md)

在 Minecraft Java 1.20.1、Forge 47.3.0 和 Java 17 下，将本版 JAR 与 GeckoLib Forge 4.8.6 放入 mods，只保留一份 Riftbound。先备份存档。雪夜会有巨鹿入侵，也可合成敌对信号弹，在露天地面右键召唤。听到低吼后远离营地。盾能挡爪，脚下小圈后撤，双排冰裂横移，巨鹿低头扫角时退出大圈。剩余 30% 生命时它会狂暴。

![雪夜独眼巨鹿](evidence/v0.6.0/screenshots/winter.png)

普通击杀掉眼球，配合幻翼膜和木棍制作眼球伞。想再战可对尸体使用一枚紫水晶碎片。观察背部晶体数量，躲开投晶，用眼球伞抵御近身寒域。[配方与破坏配置](docs/bosses/deerclops/design.md) · [招式与时机](docs/bosses/deerclops/combat.md) · [模型和授权范围](docs/bosses/deerclops/assets.md)

## 0.5.0 世界吞噬怪开发预览

[安装 JAR](artifacts/riftbound-0.5.0.jar) · [普通模式实机录像](evidence/v0.5.0/normal.mp4) · [困难片段](evidence/v0.5.0/hard.mp4) · [机制与模型来源](docs/bosses/eater_of_worlds/research.md) · [实测范围](TEST_REPORT.md)

Minecraft Java 1.20.1、Forge 47.3.0、Java 17、GeckoLib Forge 4.8.6。先备份世界，只安装一份 Riftbound。蠕虫诱饵的配方是中心黏液球，上下腐肉，左右红蘑菇。非和平难度站稳右键，或使用 `/summon riftbound:eater_of_worlds ~ ~ ~`。看紫线横移，留意血条旁的虫体数量。中段打断会增加攻击方向。困难模式可以击碎魔唾液。九枚暗影鳞片可合成钻石。

![出土后的世界吞噬怪](evidence/v0.5.0/screenshots/body.png)

`python tools/generate.py` 从已提交的 GLB 轮廓参数生成资源。运行 `gradlew clean build` 和 `python tools/check.py build/libs/riftbound-0.5.0.jar` 校验打包，运行 `python tools/check_worm.py` 复核日志。测试数据包仅用于可丢弃存档。

## 历史版本 · 0.4.0

[下载 Riftbound 0.4.0](artifacts/riftbound-0.4.0.jar) · [双形态六视角](evidence/v0.4.0/forms.mp4) · [铁甲第一人称战斗](evidence/v0.4.0/duel.mp4) · [困难四连冲](evidence/v0.4.0/hard.mp4)

在 Minecraft Java 1.20.1、Forge 47.3.0、Java 17 的单人实例中安装本版与 [GeckoLib Forge 4.8.6](https://modrinth.com/mod/geckolib/version/l8N3pwg6)。先备份存档，移出旧版模组。只保留一份 Riftbound。

工作台中央放紫水晶碎片，上下放金锭，左右放蜘蛛眼。非和平难度的露天夜晚，面向空旷处右键使用可疑晶状体。也可用 `/summon riftbound:eye_of_cthulhu ~ ~6 ~` 或刷怪蛋。第一阶段用弓处理克苏鲁之仆。旋转露齿后，听锁定音横移，等待三连冲结束。困难模式剩余四分之一生命时会变成红色巨口，连冲上限增加至四次。击杀奖励夜视虹膜，右键获得一分钟夜视。

[资产署名与 CC BY 4.0](art/eye_of_cthulhu/ATTRIBUTION.md) · [原作与适配范围](docs/bosses/eye_of_cthulhu/research.md) · [参数](docs/bosses/eye_of_cthulhu/balance.md) · [验证](TEST_REPORT.md) · [已知问题](KNOWN_ISSUES.md)

运行 `python tools/check_eye.py` 复核本版证据。开发者使用 `python tools/generate.py` 从 GLB 与 PNG 重新生成资源，执行 `gradlew clean build` 后运行 `python tools/check.py build/libs/riftbound-0.5.0.jar`。

## 历史版本 · 0.3.1

裂隙鳐加入单人生存。抬头看翼姿，顺着青色通道走过双尾划出的裂隙，再追向低空落点出剑。霜岩守卫的技能、物品和旧存档仍可用。

![裂隙鳐召援](evidence/v0.3.1/screenshots/weave.png)

[第一人称生存战](evidence/v0.3.1/duel.mp4) · [测试报告](TEST_REPORT.md) · [验收证据](evidence/v0.3.1)

## 安装

Minecraft Java 1.20.1、[Forge 47.3.0](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.20.1.html)、Java 17。在游戏实例的 mods 目录放入 [Riftbound 0.3.1](artifacts/riftbound-0.3.1.jar) 和 [GeckoLib Forge 4.8.6](https://modrinth.com/mod/geckolib/version/l8N3pwg6)。升级时移出旧版 Riftbound JAR，保留世界备份。单人游戏直接进入存档。

## 裂隙鳐

工作台四角放羽毛，上下两格放铜锭，中央放紫水晶碎片，得到「引空哨」。非和平难度下，在露天开阔的平地使用。上方需留出约 7 × 9 × 7 格空间，附近约 40 格内不能已有裂隙鳐。成功才消耗。创造模式可搜索「裂隙鳐刷怪蛋」，开启命令可输入 `/summon riftbound:rift_ray ~ ~5 ~10`。

### 看双尾、穿缺口、追落点

- 第一阶段提前 32 tick 显示两条青色边界。沿提示移动，看到 ✓ 时保持通道内的位置。橙色三角波从前方 4 格开始推进，32 tick 走完 8 格。每道基础伤害 5，同一道最多一次。掠过身边的鳐本体无接触伤害。
- 幼鳐在两侧标记边界，生命 6，不再攻击。击落一只可将该侧缺口扩宽 1.5 格。基础通道宽 4 格，即使没有幼鳐或把粒子调到最少也会显示。
- 半血折翼蜕变，金色翼脉展开。第二道粉色交叉纹比第一道晚 36 tick，方向相差 60°，音高更高。通过第一道后沿第二组青线调整站位。残血改变起手方向，取消连续锁人冲刺。
- 有效攻击结束后分别低飞 36 / 44 tick，追近用剑。狭窄地形、水面或断崖没有可用通道时，鳐会尝试一次无伤掠飞或重新寻找航点。躯干碰撞箱为 2.8 × 1.5 格，翼尖与双尾只做视觉提示。

玩家击杀掉落「流光鳐翅」，首次获得「折翼长空」进度。鳐翅暂无后续装备配方。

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
python tools/verify_bosses.py build
python tools/verify_bosses.py history
```

- `combat/RayEncounter` 管理阶段、动作、锁定和存档。`RayFlight` 选择航点并截断受阻位移。`RiftWave` 为服务端与客户端共享局部坐标、波前推进、地形和通道边界。`RayAnimations`、`client/RayRenderer` 和 `tools/bosses/rift_ray.py` 独立负责动作播放、模型绑定和资源生成。替换外观时保留骨骼及动画名。
- 四种音效由 `python tools/ray_audio.py` 合成，需要 PATH 中的 FFmpeg 支持 libvorbis。脚本直接生成波形，无外部采样。已有 OGG 随源码提交，日常构建无需 FFmpeg。
- `combat/Action` 定义稳定标识、动画、阶段、可选距离、独立冷却、收招等待和多个 Strike 事件。`Decision` 过滤地形与视线并按最近两招、距离、阶段和连招加权。`Encounter` 执行技能、保护时间、冷却和存档迁移。
- `FroststoneGuardian` 同步动作名、经过 tick、锁定朝向与阶段状态。`GuardianAnimations` 对齐 GeckoLib 播放进度。`client/Warnings` 用相同的事件尺寸绘制预警和晶体，客户端不结算伤害。
- `tools/generate.py` 为每个 tools/bosses 下的 Python 模块启动隔离进程。每个 Boss 独享 rig.py 的骨架、UV 图集和动画集合。增加 Boss 时新增模块、独立文件名和语言条目。生成器会覆盖同名文件，手工修改前请另存。
- Blockbench 中打开 geo 下的 .geo.json，导入 textures/entity 中的 PNG 和 animations 下的 .animation.json。模型、像素材质、物品图标及骨骼动作均由原创程序生成，未引入外部美术资源。

工程从 [Forge 官方 MDK](https://maven.minecraftforge.net/net/minecraftforge/forge/1.20.1-47.3.0/forge-1.20.1-47.3.0-mdk.zip) 初始化，保留其 LICENSE.txt 和 CREDITS.txt。Gradle Wrapper 遵循原许可。GeckoLib 4.8.6 采用 MIT 许可，独立下载并校验 SHA-512。Riftbound 自有代码与美术资源保留全部权利。

[验收报告](TEST_REPORT.md) · [已知问题](KNOWN_ISSUES.md)

## 长期开发

[仓库开发规范](AGENTS.md) · [Boss 注册表](docs/BOSS_REGISTRY.md) · [测试入口](docs/TESTING.md) · [路线图](docs/ROADMAP.md)

当前工作区的版本和对应证据见 Boss 注册表。
