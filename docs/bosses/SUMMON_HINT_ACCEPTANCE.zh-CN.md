# #240 召唤提示验收表

这里记录进入实际服务端分支后观察到的提示。附录文字取自成品语言资源同版源码。服务端调用不等于已看到游戏界面；中文与英文客户端截图、正常和 Shift 悬浮、全部成功路线另行验收。除标明成功扣除的场景外，受控拒绝均只发对应提示并保留原道具。

| Boss | 怎样触发 | 实际通过的受控检查与仍缺的证据 |
|---|---|---|
| 霜岩守卫 | 在主世界寒冷地带，拿霜岩印记点有支撑的石面顶面。 | 点侧面；在下界点有支撑的顶面。 |
| 裂隙鳐 | 在主世界黄昏，到够高、露天、起飞空间干燥开阔的地方使用引空哨。 | 维度、高度、时段两端、和平、已在场、遮天、碰撞、积水、世界顶、边界、实体加入被拒。黄昏起点与终点前一刻均真正生成一只、各扣一个。实体构造返回空仍未测。 |
| 克苏鲁之眼 | 主世界夜间，在露天、开阔的位置使用可疑晶状体并抬头。 | 入夜前；入夜后未抬头。 |
| 世界吞噬怪 | 在主世界腐化区域使用蠕虫诱饵；保留已有结构互动入口。 | 和平难度；没有站稳。 |
| 独眼巨鹿 | 主世界寒冷露天，夜间站稳使用敌对信号弹；保留原生天气遭遇。 | 错误维度；旁观者对照，两案调度状态不变。排队成功后扣除及后续退款待验。 |
| 史莱姆王 | 在主世界符合时段和群系要求时，拿史莱姆皇冠使用顶面。 | 点击侧面；错误维度。 |
| 克苏鲁之脑 | 主世界猩红地下，拿血腥脊骨在干燥、有顶部遮盖的地方使用。 | 错误维度；主世界 Y=36；普通木棍对照保持静默。 |
| 毁灭者 | 主世界夜间，站稳在露天、通电的红石灯上，朝向合适的地下空间使用机械蠕虫。 | 白天；夜间未站稳。 |
| 成年幻海妖龙 | 到合适深度的海区，潜入水中后使用深渊螺号。 | 测试旁观者；深度不够。 |
| 月亮领主 | 在末地站在黑曜石上，四向各放一块同高度紫珀块，使用天界符文。 | 错误维度；在末地未站稳。 |
| 血肉墙 | 下界熔岩岸边，潜行拿恶魂之泪点规定岸材顶面。 | 靠熔岩的箱子保持静默；错误岸材和无熔岩各提示一次；双手、未潜行共七项对照通过。真岸边起召唤与等待失败仍需本版复核。 |
| 天穹巨鲸 | 裂隙彼岸合适的原生平台上站稳、露天，用望远镜朝上看。 | 主世界使用静默；裂隙中平视双手静默；未落地仰视只提示先落地。7×7 正例和延后出现待验。 |
| 晶簇母体 | 主世界用主手紫水晶碎片点击符合仪式标记的晶簇；中央须干燥、无阻挡。 | 普通晶簇与副手静默；认可标记但中央受阻时提示清空。天然晶窟的成功召唤待验。 |
| 失落王庭之主 | 裂隙彼岸的破碎王庭，潜行持紫水晶碎片使用确切祭台。 | 标准模板合成祭台受阻，双手均只提示净空、不紧急返回；普通玄武岩主手仍能紧急返回，副手静默。清除障碍后，主手在同一合成祭台成功登记遭遇，碎片不扣且不紧急返回；天然祭台和延时出场待验。 |

已对表中 14 个 Boss 各做至少一项服务端受控检查；每行只代表列出的现象。普通玄武岩主手紧急返回是既有功能，对照保留它。

版本和边界：双语修复 `97deb641`，王庭优先处理 `23c723cc`。[PR #242 的闭合服务端回执、候选提交及日志校验值](https://github.com/wioo111/Riftstrata/pull/242#issuecomment-7886798073)。所有验收包仅用于内部 QA；这里没有最终发布、客户端渲染或整仓完成的声明。

## 召唤文案对照

每项链接到验收清单的实际翻译键。共享场景（错误维度、和平难度、未站稳、等待区块）由实际召唤入口复用；提示按当时第一条不满足的条件显示。

### 霜岩守卫

| 翻译键 | 简体中文 | English |
|---|---|---|
| `riftstrata.sigil.fail.face` | 把霜纹印记放在石块顶面试试。 | Try placing the Frost Sigil on the top of a stone block. |
| `riftstrata.sigil.fail.peaceful` | 和平难度下，霜岩守卫不会现身。 | The Froststone Guardian will not appear on Peaceful. |
| `riftstrata.sigil.fail.support` | 这里撑不住印记，找一块结实的石头。 | This surface cannot hold the sigil. Find a solid stone block. |
| `riftstrata.sigil.fail.dimension` | 回到主世界，再去找积雪的地方。 | Return to the Overworld and look for somewhere snowy. |
| `riftstrata.sigil.fail.cold` | 这里不够冷，去会下雪的地方试试。 | It's too warm here. Try somewhere cold enough for snow. |
| `riftstrata.sigil.fail.ice` | 在石块旁放上冰或雪，再刻下印记。 | Place ice or snow against the stone before using the sigil. |
| `riftstrata.sigil.fail.stone` | 试试把印记刻在石头或深板岩上。 | Try placing the sigil on stone or deepslate. |
| `riftstrata.sigil.fail.retry` | 这次没能唤来守卫，印记还在。稍后再试。 | The Guardian did not arrive. You still have the sigil. Try again shortly. |
| `riftstrata.sigil.fail.space` | 守卫站不起来，清一清石块上方的空间。 | The Guardian needs room to stand. Clear the space over the stone. |
| `riftstrata.sigil.fail.dry` | 让石块上方保持干燥，再放印记。 | Remove any liquid from above the stone before placing the sigil. |
| `riftstrata.sigil.fail.occupied` | 石块上方有生物，等它让开再试。 | Something is standing above the stone. Wait for it to move. |
| `riftstrata.sigil.fail.near` | 附近已有霜岩守卫，离远一点再试。 | A Froststone Guardian is already nearby. Try farther away. |

### 裂隙鳐

| 翻译键 | 简体中文 | English |
|---|---|---|
| `riftstrata.lure.overworld` | 这里听不到风的回应。回到主世界再吹响哨子。 | The wind cannot answer here. Return to the Overworld and try again. |
| `riftstrata.lure.altitude` | 这里的风太弱了，试试更高的山峰。 | The wind is too weak here. Try a higher peak. |
| `riftstrata.lure.dusk` | 等到黄昏再吹哨，那时高空的风最活跃。 | Blow the lure at dusk, when the winds high above are strongest. |
| `riftstrata.lure.peaceful` | 和平难度下，裂隙鳐不会现身。 | Rift Rays do not appear on Peaceful difficulty. |
| `riftstrata.lure.near` | 附近已有裂隙鳐在回应哨声。 | A Rift Ray nearby is already answering the call. |
| `riftstrata.lure.sky` | 哨声被挡住了，去露天的地方试试。 | The call is blocked overhead. Try somewhere under open sky. |
| `riftstrata.lure.ceiling` | 这里太高了，往下找一处开阔的山脊。 | This is too high. Find an open ridge farther down. |
| `riftstrata.lure.space` | 裂隙鳐展不开双翼，换一片开阔的干地试试。 | The Rift Ray has no room to spread its wings. Try open, dry ground. |
| `riftstrata.lure.border` | 离世界边界远一些再吹哨。 | Move farther from the world border before blowing the lure. |
| `riftstrata.lure.failed` | 这次没能唤来裂隙鳐，引空哨还在。稍后再试。 | The Rift Ray did not appear. You still have the lure. Try again later. |

### 克苏鲁之眼

| 翻译键 | 简体中文 | English |
|---|---|---|
| `riftstrata.eye.overworld` | 回到主世界再使用可疑晶状体。晶状体仍在。 | Return to the Overworld before using the lens. Your lens was kept. |
| `riftstrata.eye.wait_night` | 等到夜晚再使用。晶状体仍在。 | Wait until night. Your lens was kept. |
| `riftstrata.eye.look_up` | 向上仰望至少 30° 后再使用。晶状体仍在。 | Look up at least 30 degrees before using the lens. Your lens was kept. |
| `riftstrata.eye.unavailable` | 暂时无法召出克苏鲁之眼。晶状体仍在；过一会儿再试。 | The Eye of Cthulhu could not appear right now. Your lens was kept; try again shortly. |
| `riftstrata.eye.non_peaceful` | 将难度调到简单或更高再使用。晶状体仍在。 | Set the difficulty to Easy or higher. Your lens was kept. |
| `riftstrata.eye.open_sky` | 走到头顶无遮挡的室外再使用。晶状体仍在。 | Move outside with no roof overhead. Your lens was kept. |
| `riftstrata.eye.nearby` | 附近已有克苏鲁之眼，等这场战斗结束或走远再试。晶状体仍在。 | An Eye of Cthulhu is already nearby. Finish the fight or move farther away. Your lens was kept. |
| `riftstrata.eye.clear_air` | 面对前方和上方都无遮挡的空地再试。晶状体仍在。 | Face a clearing with open air ahead and above, then try again. Your lens was kept. |

### 世界吞噬怪

| 翻译键 | 简体中文 | English |
|---|---|---|
| `riftstrata.worm.near` | 附近还有世界吞噬怪。离远一点再试。 | An Eater of Worlds is nearby. Move farther away before trying again. |
| `riftstrata.worm.corruption` | 当前位置不在腐化地。进入主世界的腐化群系再使用。 | You are outside the Corruption. Use Worm Food in the Overworld's Corruption biome. |
| `riftstrata.worm.retry` | 这次没能召出世界吞噬怪。道具还在，可以再试。 | The Eater of Worlds did not appear. Your item was kept; try again. |
| `riftstrata.corruption.overworld` | 封印只能在主世界的腐化裂谷开启。 | The seal can open only in an Overworld Corruption Rift. |
| `riftstrata.corruption.non_peaceful` | 和平难度下封印不会开启。调到其他难度再试。 | The seal will not open on Peaceful. Switch to another difficulty and try again. |
| `riftstrata.corruption.request_wait` | 这次没有开启封印。稍等片刻再试。 | The seal did not open this time. Wait a little and try again. |
| `riftstrata.corruption.approach` | 离封印太远了。靠近后再试。 | You are too far from the seal. Move closer and try again. |
| `riftstrata.corruption.native_seal` | 没有找到已加载的天然裂谷封印。等裂谷加载完，在原封印处再试。 | No loaded natural rift seal was found. Wait for the rift to load and use its original seal. |
| `riftstrata.corruption.spent` | 这处封印已经碎裂。蠕虫诱饵仍可再次挑战。 | This seal has already broken. Worm Food can still summon another fight. |
| `riftstrata.corruption.border` | 封印上方的出现区域越过了世界边界。 | The space above the seal extends beyond the world border. |
| `riftstrata.corruption.clear` | 封印上方需要干燥、无阻挡的空间。清开上方再试。 | The seal needs dry, unobstructed space above it. Clear the space and try again. |
| `riftstrata.corruption.eater_near` | 附近还有世界吞噬怪。等它离开或被打败后再开启封印。 | An Eater of Worlds is nearby. Wait until it leaves or is defeated before opening the seal. |

### 独眼巨鹿

| 翻译键 | 简体中文 | English |
|---|---|---|
| `riftstrata.deer.player_unavailable` | 请在存活且非旁观状态下使用信号弹。 | Fire the flare while alive and out of Spectator mode. |
| `riftstrata.deer.arrival_refunded` | 独眼巨鹿未能出现。信号弹已退回；背包满时查看脚边。找露天开阔处再试。 | Deerclops could not arrive. Your flare was returned; check the ground if your inventory was full. Try again in an open area. |
| `riftstrata.deer.arrival_cancelled` | 独眼巨鹿未能出现。找一片露天开阔地再试。 | Deerclops could not arrive. Try again in an open area under the sky. |
| `riftstrata.deer.warning` | 远处传来低吼……快把它引离营地！ | Distant moaning… lead it away from camp! |
| `riftstrata.deer.fail` | 需要主世界寒冷夜晚、露天平地、空旷周边，且无其他入侵。 | Requires a cold Overworld night, open ground, space nearby and no other invasion. |
| `riftstrata.deer.unavailable` | 暂时无法召唤独眼巨鹿。信号弹还在；等一等，或换一块开阔地再试。 | The Deerclops could not be summoned here right now. Your flare was kept; wait or try another open spot. |
| `riftstrata.deer.open_sky` | 走到露天处再发射信号弹。 | Move under open sky before firing the flare. |
| `riftstrata.deer.busy` | 召唤还在准备、战斗尚未结束，或还有信号弹待退回。稍后再试；信号弹还在。 | A Deerclops call, fight, or flare refund is still in progress. Wait and try again; your flare was kept. |
| `riftstrata.deer.nearby` | 附近已有独眼巨鹿。等它离开或走远再试；信号弹还在。 | A Deerclops is already nearby. Wait for it to leave or move away; your flare was kept. |
| `riftstrata.deer.clear_site` | 附近没有安全的出场地。换一片宽敞、干燥的露天平地；信号弹还在。 | There is no safe arrival site nearby. Try a wide, dry clearing under open sky; your flare was kept. |

### 史莱姆王

| 翻译键 | 简体中文 | English |
|---|---|---|
| `riftstrata.king_slime.non_peaceful` | 将难度调到简单或更高再使用。王冠仍在。 | Set the difficulty to Easy or higher. Your crown was kept. |
| `riftstrata.king_slime.top_face` | 用王冠右击脚下方块的上表面。王冠仍在。 | Use the crown on the top face of a ground block. Your crown was kept. |
| `riftstrata.king_slime.overworld` | 回到主世界的沼泽再使用。王冠仍在。 | Return to an Overworld swamp before using the crown. Your crown was kept. |
| `riftstrata.king_slime.wait_night` | 等到夜晚再使用。王冠仍在。 | Wait until night. Your crown was kept. |
| `riftstrata.king_slime.swamp` | 去沼泽或红树林沼泽，再点干燥地面。王冠仍在。 | Find a swamp or mangrove swamp, then use the crown on dry ground. Your crown was kept. |
| `riftstrata.king_slime.unavailable` | 暂时无法召出史莱姆王。王冠仍在；过一会儿再试。 | King Slime could not appear right now. Your crown was kept; try again shortly. |
| `riftstrata.king_slime.ground` | 换一片宽敞、无积水的实心平地，把周围让空。王冠仍在。 | Choose a broad, dry, solid patch of level ground with room around it. Your crown was kept. |
| `riftstrata.king_slime.nearby` | 附近已有史莱姆王，等它离开或走远再试。王冠仍在。 | A King Slime is already nearby. Wait or move farther away. Your crown was kept. |

### 克苏鲁之脑

| 翻译键 | 简体中文 | English |
|---|---|---|
| `riftstrata.brain.dimension` | 脊骨只在主世界的猩红地下回应。 | The spine responds only beneath the Overworld Crimson. |
| `riftstrata.brain.depth` | 脊骨还没感到地下的脉动。沿着猩红地穴再往下走。 | The spine feels no pulse here. Go deeper into the Crimson. |
| `riftstrata.brain.crimson` | 去猩红群系的地下再试。 | Try underground in the Crimson biome. |
| `riftstrata.brain.dry` | 先从液体里出来，找一处干燥的洞室。 | Get out of the liquid and try in a dry chamber. |
| `riftstrata.brain.shelter` | 这里还能见到天空，找一处有顶的洞室。 | The sky is still visible here. Find a covered chamber. |
| `riftstrata.brain.peaceful` | 和平难度下，克苏鲁之脑不会现身。 | The Brain of Cthulhu will not appear on Peaceful. |
| `riftstrata.brain.near` | 附近已有克苏鲁之脑，离远一点再试。 | A Brain of Cthulhu is already nearby. Try farther away. |
| `riftstrata.brain.retry` | 这次没能唤来克苏鲁之脑，脊骨还在。稍后再试。 | The Brain did not arrive. You still have the spine. Try again shortly. |
| `riftstrata.brain.space` | 清出一片干燥的开阔地，让克苏鲁之脑和护卫进得来。 | Find an open, dry chamber with room for the Brain and its guards. |

### 毁灭者

| 翻译键 | 简体中文 | English |
|---|---|---|
| `riftstrata.destroyer.face_inward` | 毁灭者在前方的落点越过了世界边界。背对边界再试。 | The Destroyer's spawn point ahead is outside the world border. Face away from the border and try again. |
| `riftstrata.destroyer.above_bottom` | 毁灭者的落点太低。把红石灯放到更高的位置再试。 | The Destroyer's spawn point is too low. Move the redstone lamp to a higher spot and try again. |
| `riftstrata.destroyer.wait_night` | 等到晚上再使用。 | Wait until night before using this. |
| `riftstrata.destroyer.near` | 先离开附近的毁灭者再召唤。 | Move away from the nearby Destroyer before summoning another. |
| `riftstrata.destroyer.open_sky` | 把红石灯放到露天处。 | Move the redstone lamp under open sky. |
| `riftstrata.destroyer.stand_lamp` | 站到红石灯上。 | Stand on a redstone lamp. |
| `riftstrata.destroyer.power_lamp` | 给脚下的红石灯通电。 | Power the redstone lamp beneath you. |
| `riftstrata.destroyer.retry` | 这次没有召出毁灭者，道具还在。可以再试。 | The Destroyer did not appear. Your item was kept; try again. |
| `riftstrata.destroyer.spawn_space` | 换到远离边界和世界底部的位置再搭灯。 | Move your lamp away from the world border and bottom. |
| `riftstrata.destroyer.arrived` | 地下响起了机械轰鸣 | Mechanical rumbling rises from underground |

### 成年幻海妖龙

| 翻译键 | 简体中文 | English |
|---|---|---|
| `riftstrata.wyrm.call.spectator` | 退出旁观模式再吹响深渊螺号。 | Leave Spectator mode before sounding the conch. |
| `riftstrata.wyrm.call.peaceful` | 切换到和平以外的难度，再召唤成年幻海妖龙。 | Switch off Peaceful before calling an Adult Eidolon Wyrm. |
| `riftstrata.wyrm.call.depth` | 带上螺号去主世界的深海，再往下潜一些。 | Take the conch to a deep ocean in the Overworld and dive farther down. |
| `riftstrata.wyrm.call.submerge` | 让头也没入水中，再吹响螺号。 | Get fully underwater before sounding the conch. |
| `riftstrata.wyrm.call.column` | 避开气穴和礁石，找一片头顶水柱不断开的深水。 | Move away from the pocket or ledge and find uninterrupted water above you. |
| `riftstrata.wyrm.call.near` | 附近已经有一只成年幻海妖龙。 | An Adult Eidolon Wyrm is already nearby. |
| `riftstrata.wyrm.call.failed` | 这次没能唤来妖龙，螺号还在。稍后再试。 | The wyrm did not appear. You still have the conch. Try again in a moment. |
| `riftstrata.wyrm.call.water` | 游到更开阔的深水里，给妖龙留出出现的空间。 | Swim into a wider stretch of deep water so the wyrm has room to appear. |

### 月亮领主

| 翻译键 | 简体中文 | English |
|---|---|---|
| `riftstrata.moon.go_end` | 前往末地再使用天界符文。 | Take the Celestial Sigil to the End. |
| `riftstrata.moon.non_peaceful` | 把难度调为非和平后再试。 | Switch to a non-Peaceful difficulty and try again. |
| `riftstrata.moon.land_on_altar` | 先落到祭坛中央的黑曜石上，再使用天界符文。 | Land on the altar's central obsidian before using the Celestial Sigil. |
| `riftstrata.moon.stand_obsidian` | 站稳在祭坛中央的黑曜石上。 | Stand on the central obsidian block. |
| `riftstrata.moon.altar_unloaded` | 祭坛旁的区块尚未加载。等区块加载后再试。 | Wait for the chunks beside the altar to load before trying again. |
| `riftstrata.moon.add_purpur` | 在中央黑曜石的同层四边各紧贴一个紫珀块。 | Place a purpur block against each horizontal side of the central obsidian. |
| `riftstrata.moon.near` | 附近已有月亮领主 | A Moon Lord is already nearby |
| `riftstrata.moon.retry` | 这次没能召出月亮领主。天界符文还在，可以再试。 | The Moon Lord did not appear. The Celestial Sigil was kept; try again. |
| `riftstrata.moon.arena_clear` | 祭坛四周没有合适的出现位置。找一片已加载的干燥空地，四周和上方都留出空间。 | There is no clear arrival spot around the altar. Use a loaded, dry clearing with room around and above it. |

### 血肉墙

| 翻译键 | 简体中文 | English |
|---|---|---|
| `riftstrata.wall.shore_unloaded` | 岸边还没加载，等地形出现后重试。 | The shoreline is still loading. Wait for the terrain, then retry. |
| `riftstrata.wall.shore_block` | 拿恶魂之泪潜行右击地狱岩、玄武岩或黑石的顶面。 | Sneak and use the ghast tear on top of netherrack, basalt, or blackstone. |
| `riftstrata.wall.shore_lava` | 岸块的四个侧面中，至少一面要紧挨熔岩。 | The shore block must touch lava on one of its four sides. |
| `riftstrata.wall.shore_stance` | 在岸块四格内站稳，再对着顶面使用。 | Stand on solid ground within four blocks and use the tear on top. |
| `riftstrata.wall.shore_clearance` | 换一处熔岩上方有宽高通道的岸边。恶魂之泪未消耗。 | Find a shore with a tall, wide passage above the lava. The tear was not consumed. |
| `riftstrata.wall.shore_peaceful` | 和平难度下不能召唤血肉墙。 | The Wall of Flesh cannot be summoned on Peaceful. |
| `riftstrata.wall.shore_mode` | 退出创造模式，再召唤血肉墙。 | Leave Creative mode before summoning the Wall of Flesh. |
| `riftstrata.wall.shore_busy` | 血肉墙战斗正在准备、进行或冷却。恶魂之泪未消耗。 | A Wall of Flesh encounter is pending, active, or on cooldown. The tear was not consumed. |
| `riftstrata.wall.warning` | 熔岩边开始震动，沿开阔通道后撤。 | The lava bank trembles. Fall back along the open lane. |
| `riftstrata.wall.unavailable` | 血肉墙未能现身。主手拿好恶魂之泪，站在原岸块四格内，保持熔岩通道畅通。泪未消耗。 | The Wall of Flesh could not appear. Keep the tear in your main hand, stay within four blocks of the original shore, and keep the lava passage clear. The tear was not consumed. |

### 天穹巨鲸

| 翻译键 | 简体中文 | English |
|---|---|---|
| `riftstrata.sky_whale.summon.peaceful` | 和平难度下不能召唤天穹巨鲸。 | The Sky Whale cannot be summoned on Peaceful. |
| `riftstrata.sky_whale.summon.player` | 用生存或冒险模式召唤天穹巨鲸。 | Try calling the Sky Whale in Survival or Adventure. |
| `riftstrata.sky_whale.summon.look_up` | 要召唤巨鲸，把望远镜向上抬超过三十度。 | To call the Sky Whale, aim the spyglass more than 30 degrees above the horizon. |
| `riftstrata.sky_whale.summon.busy` | 巨鲸已被呼唤、正在战斗，或仍在冷却。 | A Sky Whale encounter is pending, active, or on cooldown. |
| `riftstrata.sky_whale.summon.land` | 落地站稳，再对着天空使用望远镜。 | Land first, then aim the spyglass at the sky. |
| `riftstrata.sky_whale.summon.sky` | 头顶要看得到天空。走出洞穴或建筑后重试。 | Move out from under cover so the sky is visible above you. |
| `riftstrata.sky_whale.summon.unloaded` | 平台还有地形没加载，等它出现再试。 | Part of the platform is still loading. Wait for the terrain. |
| `riftstrata.sky_whale.summon.floor` | 站在 7×7 平地中央，地面用末地石或平滑玄武岩。 | Stand in the center of a flat 7×7 area of end stone or smooth basalt. |
| `riftstrata.sky_whale.summon.headroom` | 清空整个 7×7 平地上方的两格空间。 | Clear two blocks of headroom over the whole 7×7 platform. |
| `riftstrata.sky_whale.summon.interrupted` | 巨鲸未能现身。留在原位置十八格内，保持平台和上空畅通。望远镜未消耗。 | The whale could not appear. Stay within eighteen blocks of the original spot and keep the platform and sky clear. Your spyglass was not consumed. |

### 晶簇母体

| 翻译键 | 简体中文 | English |
|---|---|---|
| `riftstrata.matriarch.peaceful` | 和平难度下晶簇不会回应。 | The crystals do not respond on Peaceful. |
| `riftstrata.matriarch.player` | 退出旁观模式后再触发晶簇。 | Leave Spectator mode before activating the cluster. |
| `riftstrata.matriarch.busy` | 共振正在准备、进行或冷却。紫水晶碎片未消耗。 | The resonance is pending, active, or on cooldown. Your shard was not consumed. |
| `riftstrata.matriarch.nest_clearance` | 巨窟中央要干燥、无遮挡，脚下有结实的底座。换干燥洞厅或清理中央后重试。 | The cavern center needs a dry clearing and solid support. Try a dry chamber or clear the center. |
| `riftstrata.matriarch.interrupted` | 共振中断。留在距离巨窟中央不到十五格的位置，保持晶簇和中央空地完整。碎片未消耗。 | The resonance stopped. Stay less than fifteen blocks from the cavern center and keep the crystal markers and central clearing intact. Your shard was not consumed. |

### 失落王庭之主

| 翻译键 | 简体中文 | English |
|---|---|---|
| `riftstrata.court_lord.summon.range` | 走到离祭台不到四格的位置，再潜行使用紫水晶碎片。 | Move closer than four blocks, then sneak and use the shard. |
| `riftstrata.court_lord.summon.clearance` | 祭台中央要保留 5×5 平滑玄武岩地面和四格净空；原有海晶灯可以保留。 | Keep the central 5×5 smooth basalt floor and four blocks of headroom clear. The original sea lantern can stay. |
| `riftstrata.court_lord.summon.peaceful` | 和平难度下不能召唤失落王庭之主。 | The Court Lord cannot be summoned on Peaceful. |
| `riftstrata.court_lord.summon.player` | 用生存或冒险模式触发祭台。 | Activate the dais in Survival or Adventure. |
| `riftstrata.court_lord.summon.busy` | 王庭战斗正在准备、进行或冷却。紫水晶碎片未消耗。 | The rite is pending, active, or on cooldown. Your shard was not consumed. |
| `riftstrata.court_lord.summon.interrupted` | 仪式中断。留在祭台十二格内，保持中央畅通，再试一次。碎片未消耗。 | The rite stopped. Stay within twelve blocks of the dais and keep its center clear. Your shard was not consumed. |

## 共享提示和普通／Shift 说明

| 翻译键 | 简体中文 | English |
|---|---|---|
| `item.riftstrata.abyssal_conch.hint` | 在深海水下吹响螺号，可呼唤成年幻海妖龙。 | Sound it under the deep ocean to call an Adult Eidolon Wyrm. |
| `item.riftstrata.abyssal_conch.hint_detail` | 主世界深海群系内，潜到海平面下至少 10 格并完全入水。你所在的方块及其正上方 15 格都须有水。难度须高于和平；附近已有成年妖龙，或周围没有开阔深水时，无法召唤。 | Dive into an Overworld deep-ocean biome, at least 10 blocks below sea level and fully submerged. The block you occupy and all 15 blocks directly above it must contain water. Use a difficulty other than Peaceful. An adult already nearby or a lack of open deep water can prevent the summon. |
| `item.riftstrata.bloody_spine.hint` | 在猩红地穴深处，找一处干燥宽敞的洞室唤醒它。 | Wake it in a spacious, dry chamber deep in the Crimson. |
| `item.riftstrata.bloody_spine.hint_detail` | 主世界猩红群系，Y≤35，非和平难度。站在干燥且看不见天空的洞室内，周围需能容下克苏鲁之脑及其护卫；48 格范围内不得已有活着的克苏鲁之脑。 | Overworld Crimson at Y ≤ 35, non-Peaceful. Stand under cover, out of liquid, with room for the Brain and its guards. No living Brain may be within the nearby 48-block search area. |
| `item.riftstrata.hostile_flare.hint` | 入夜后，在会下雪的开阔地使用信号弹。 | Use the flare at night in an open, snowy place. |
| `item.riftstrata.hostile_flare.hint_detail` | 主世界夜间（13000–22999），非和平难度。 | Overworld, night (13000–22999), non-Peaceful. |
| `item.riftstrata.hostile_flare.hint_detail_stance` | 存活且非旁观状态，双脚落地，站在冷到能降雪的露天地点。 | Use while alive and grounded, under open sky where it can snow. No Spectators. |
| `item.riftstrata.hostile_flare.hint_detail_site` | 附近留一片高度相近、干燥空旷的平地；发出信号后会再检查。 | Leave a dry, level clearing near your height. It is checked again after firing. |
| `item.riftstrata.hostile_flare.hint_detail_busy` | 附近有独眼巨鹿，或已有待处理的遭遇或退款时，暂不能再召唤。 | A nearby Deerclops, active or queued encounter, or pending refund blocks the call. |
| `item.riftstrata.mechanical_worm.hint` | 入夜后，站上露天通电的红石灯，再用机械蠕虫。 | After nightfall, stand on a powered redstone lamp under open sky and use the Mechanical Worm. |
| `item.riftstrata.mechanical_worm.hint_detail` | 主世界夜间 13000–22999，非和平难度。站在露天、收到相邻红石信号的红石灯上使用。前方约 7 格的出场点须已加载，在世界边界内且距世界底部至少 2 格；附近无毁灭者。 | Overworld, 13000–22999, non-Peaceful. Stand on an open-sky redstone lamp receiving a neighbor signal. The arrival point 7 blocks ahead must be loaded, within the border, at least 2 blocks above world minimum, with no Destroyer nearby. |
| `item.riftstrata.sky_lure.conditions` | 主世界黄昏（11000–13999），非和平难度。 | Overworld, dusk (11000–13999), non-Peaceful. |
| `item.riftstrata.sky_lure.conditions_position` | 被点击方块的正上方一格须达到 Y≥100，且上方露天。 | The block above your click must be at Y ≥ 100 and under open sky. |
| `item.riftstrata.sky_lure.conditions_space` | 留出干燥的起飞空间；整个空间须低于世界高度上限，且位于边界内。 | Leave dry takeoff space below the build limit and inside the world border. |
| `item.riftstrata.sky_lure.conditions_nearby` | 附近若已有裂隙鳐（幼鳐除外），这次无法召唤。 | A nearby Rift Ray other than a pup blocks another call. |
| `item.riftstrata.sky_lure.hint` | 黄昏时，山巅的风会把哨声带向远方。按住 Shift 查看条件。 | At dusk, the wind from the peaks carries the call far away. Hold Shift for requirements. |
| `item.riftstrata.suspicious_lens.hint` | 把镜片对准露天的夜空。 | Point the lens up at the open night sky. |
| `item.riftstrata.suspicious_lens.hint_detail` | 主世界夜间 13000–22999，非和平难度。露天抬头至少 30° 使用；方向前上方需留出干燥的飞行空间，附近无克苏鲁之眼。 | Overworld, 13000–22999, non-Peaceful. Look up at least 30° under open sky. Keep the air ahead and above clear and dry, with no Eye nearby. |
| `item.riftstrata.worm_food.hint` | 站稳后，在腐化之地使用蠕虫诱饵。 | Stand on solid ground in the Corruption and use the bait. |
| `item.riftstrata.worm_food.hint_detail` | 主世界腐化群系，非和平难度。站稳使用，附近约 72 格内不得已有世界吞噬怪。腐化祭坛解除封印是另一条独立路线。 | Stand on the ground in the Overworld Corruption biome, on non-Peaceful. No Eater may be in the nearby 72-block search area. Unsealing a Corruption altar is a separate route. |
| `riftstrata.king_slime.crown_hint` | 夜里把王冠放在沼泽里一块干燥平坦的地面上。 | Set the crown on dry, level swamp ground at night. |
| `riftstrata.king_slime.crown_hint_detail` | 主世界普通或红树林沼泽，夜间 13000–22999，非和平难度。点击地块顶面，须有干燥可落脚的空间，附近无史莱姆王。 | Overworld swamp or mangrove swamp, 13000–22999, non-Peaceful. Click the top of a block with dry, safe room for the King and no King already nearby. |
| `riftstrata.moon.sigil_hint` | 在末地，站上被紫珀块围成十字的黑曜石，再举起徽记。 | In the End, stand on the obsidian center of a purpur cross and raise the sigil. |
| `riftstrata.moon.sigil_hint_detail` | 末地，非和平难度。站在黑曜石上，东西南北同一高度各贴一块紫珀块；周围留出干燥开阔的场地，无其他月亮领主。 | The End, non-Peaceful. Stand on obsidian touching one purpur block on each of its four horizontal faces. Leave a dry, open arena with no Moon Lord nearby. |
| `riftstrata.ritual.non_peaceful` | 把难度调为非和平后再试。 | Switch to a non-Peaceful difficulty and try again. |
| `riftstrata.ritual.overworld` | 回到主世界再使用。 | Return to the Overworld before using this. |
| `riftstrata.ritual.stand` | 先站稳再使用。 | Stand on solid ground before using this. |
| `riftstrata.ritual.wait_for_chunks` | 前方区块尚未加载。等一等，或朝已加载处再试。 | Wait for the area ahead to load, or face a loaded area and try again. |
| `riftstrata.sigil.hint` | 在会下雪的地方，把印记放到冰雪旁的石块顶面。 | Place it on stone beside ice or snow in a snowy place. |
| `riftstrata.sigil.hint_detail` | 主世界会下雪的地点，非和平难度。右键点击主世界石材的结实顶面；冰或雪须贴着石材任一面。上方需无液体、无活物且足以容纳守卫；附近须没有守卫。 | Overworld, cold enough for snow, non-Peaceful. Use on the sturdy top of Overworld base stone touching ice or snow on any side. Leave dry, unoccupied room above the stone, with no Guardian nearby. |

## 构建核验

运行 `python tools/check_contextual_summon.py <单 JAR>`，核对这次改动涉及的 157 个已核对的召唤提示键、普通/Shift 说明，以及 JAR 内双语资源与源码的一致性。旧包缺少七个引空哨失败键，必须被拒绝。

测试夹具和私有测试世界不进入玩家 JAR。
