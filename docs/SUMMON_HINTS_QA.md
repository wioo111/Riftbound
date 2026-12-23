# #240 召唤文案验收矩阵

以下为候选源码使用的提示。源路径相对于 src/main/java/dev/riftstrata，保留的准确旧文案与新文案均按需列出。

当前证据：15 个修改或新增的 Java 文件使用 Java 17 Forge 映射类路径编译通过；真实客户端、专服和统一 JAR 的结果由独立 QA 记录，尚未验证的项目不标通过。


> 最新验收状态请以 [14 个召唤入口对照](bosses/SUMMON_HINT_ACCEPTANCE.zh-CN.md) 和 [PR #242 的闭合服务端回执、候选提交及日志校验值](https://github.com/wioo111/Riftstrata/pull/242#issuecomment-7886798073) 为准。已有标准构建、内部单 JAR 及无图形专服记录；真实客户端截图和普通／Shift 显示仍待验证。下方为测试矩阵及后续清单。

## 霜岩守卫

入口：冰雪旁石块顶面使用霜纹印记。源：FrostSigil.java。

| 键 | 简体中文 | English |
| --- | --- | --- |
| riftstrata.sigil.fail.cold | 这里不够冷，去会下雪的地方试试。 | It's too warm here. Try somewhere cold enough for snow. |
| riftstrata.sigil.fail.dimension | 回到主世界，再去找积雪的地方。 | Return to the Overworld and look for somewhere snowy. |
| riftstrata.sigil.fail.dry | 让石块上方保持干燥，再放印记。 | Remove any liquid from above the stone before placing the sigil. |
| riftstrata.sigil.fail.face | 把霜纹印记放在石块顶面试试。 | Try placing the Frost Sigil on the top of a stone block. |
| riftstrata.sigil.fail.ice | 在石块旁放上冰或雪，再刻下印记。 | Place ice or snow against the stone before using the sigil. |
| riftstrata.sigil.fail.near | 附近已有霜岩守卫，离远一点再试。 | A Froststone Guardian is already nearby. Try farther away. |
| riftstrata.sigil.fail.occupied | 石块上方有生物，等它让开再试。 | Something is standing above the stone. Wait for it to move. |
| riftstrata.sigil.fail.peaceful | 和平难度下，霜岩守卫不会现身。 | The Froststone Guardian will not appear on Peaceful. |
| riftstrata.sigil.fail.retry | 这次没能唤来守卫，印记还在。稍后再试。 | The Guardian did not arrive. You still have the sigil. Try again shortly. |
| riftstrata.sigil.fail.space | 守卫站不起来，清一清石块上方的空间。 | The Guardian needs room to stand. Clear the space over the stone. |
| riftstrata.sigil.fail.stone | 试试把印记刻在石头或深板岩上。 | Try placing the sigil on stone or deepslate. |
| riftstrata.sigil.fail.support | 这里撑不住印记，找一块结实的石头。 | This surface cannot hold the sigil. Find a solid stone block. |

## 裂隙鳐

入口：引空哨点方块，取点击方块上方的 Y。源：SkyLure.java。

| 键 | 简体中文 | English |
| --- | --- | --- |
| riftstrata.lure.near | 附近已有裂隙鳐 | A Rift Ray is already nearby |

## 克苏鲁之眼

入口：露天入夜仰头使用可疑镜片。源：SuspiciousLens.java。

| 键 | 简体中文 | English |
| --- | --- | --- |
| riftstrata.eye.clear_air | 面对前方和上方都无遮挡的空地再试。晶状体仍在。 | Face a clearing with open air ahead and above, then try again. Your lens was kept. |
| riftstrata.eye.look_up | 向上仰望至少 30° 后再使用。晶状体仍在。 | Look up at least 30 degrees before using the lens. Your lens was kept. |
| riftstrata.eye.near | 附近已有克苏鲁之眼 | An Eye of Cthulhu is already nearby |
| riftstrata.eye.nearby | 附近已有克苏鲁之眼，等这场战斗结束或走远再试。晶状体仍在。 | An Eye of Cthulhu is already nearby. Finish the fight or move farther away. Your lens was kept. |
| riftstrata.eye.non_peaceful | 将难度调到简单或更高再使用。晶状体仍在。 | Set the difficulty to Easy or higher. Your lens was kept. |
| riftstrata.eye.open_sky | 走到头顶无遮挡的室外再使用。晶状体仍在。 | Move outside with no roof overhead. Your lens was kept. |
| riftstrata.eye.overworld | 回到主世界再使用可疑晶状体。晶状体仍在。 | Return to the Overworld before using the lens. Your lens was kept. |
| riftstrata.eye.unavailable | 暂时无法召出克苏鲁之眼。晶状体仍在；过一会儿再试。 | The Eye of Cthulhu could not appear right now. Your lens was kept; try again shortly. |
| riftstrata.eye.wait_night | 等到夜晚再使用。晶状体仍在。 | Wait until night. Your lens was kept. |

## 世界吞噬怪

入口：腐化地使用诱饵，或点击生成的裂谷封印（延迟，无道具消耗）。源：WormFood.java; world/CorruptionSeal.java。

| 键 | 简体中文 | English |
| --- | --- | --- |
| riftstrata.corruption.approach | 离封印太远了。靠近后再试。 | You are too far from the seal. Move closer and try again. |
| riftstrata.corruption.border | 封印上方的出现区域越过了世界边界。 | The space above the seal extends beyond the world border. |
| riftstrata.corruption.busy | 封印暂不能开启：找宽敞干燥处、避开已有吞噬怪，并确认非和平难度。 | The seal will not open: use non-Peaceful difficulty, keep the space above it dry and clear, and wait for any nearby Eater to leave. |
| riftstrata.corruption.clear | 封印上方需要干燥、无阻挡的空间。清开上方再试。 | The seal needs dry, unobstructed space above it. Clear the space and try again. |
| riftstrata.corruption.eater_near | 附近还有世界吞噬怪。等它离开或被打败后再开启封印。 | An Eater of Worlds is nearby. Wait until it leaves or is defeated before opening the seal. |
| riftstrata.corruption.interrupted | 裂谷重归沉寂。封印仍在，可再试。 | The rift falls quiet. The unbroken seal can be tried again. |
| riftstrata.corruption.native_seal | 没有找到已加载的天然裂谷封印。等裂谷加载完，在原封印处再试。 | No loaded natural rift seal was found. Wait for the rift to load and use its original seal. |
| riftstrata.corruption.non_peaceful | 和平难度下封印不会开启。调到其他难度再试。 | The seal will not open on Peaceful. Switch to another difficulty and try again. |
| riftstrata.corruption.overworld | 封印只能在主世界的腐化裂谷开启。 | The seal can open only in an Overworld Corruption Rift. |
| riftstrata.corruption.request_wait | 这次没有开启封印。稍等片刻再试。 | The seal did not open this time. Wait a little and try again. |
| riftstrata.corruption.warning | 裂谷响起低鸣。五秒后封印破开，请后退到宽阔处。 | A low rumble fills the rift. The seal opens in five seconds; step out into open ground. |
| riftstrata.worm.corruption | 当前位置不在腐化地。进入主世界的腐化群系再使用。 | You are outside the Corruption. Use Worm Food in the Overworld's Corruption biome. |
| riftstrata.worm.near | 附近还有世界吞噬怪。离远一点再试。 | An Eater of Worlds is nearby. Move farther away before trying again. |
| riftstrata.worm.retry | 这次没能召出世界吞噬怪。道具还在，可以再试。 | The Eater of Worlds did not appear. Your item was kept; try again. |

## 独眼巨鹿

入口：站在露天雪地，夜里使用信号弹（延迟复查及退款）。源：DeerEncounter.java。

| 键 | 简体中文 | English |
| --- | --- | --- |
| riftstrata.deer.arrival_cancelled | 独眼巨鹿未能出现。找一片露天开阔地再试。 | Deerclops could not arrive. Try again in an open area under the sky. |
| riftstrata.deer.arrival_refunded | 独眼巨鹿未能出现。信号弹已退回；背包满时查看脚边。找露天开阔处再试。 | Deerclops could not arrive. Your flare was returned; check the ground if your inventory was full. Try again in an open area. |
| riftstrata.deer.player_unavailable | 请在存活且非旁观状态下使用信号弹。 | Fire the flare while alive and out of Spectator mode. |
| riftstrata.deer.unavailable | 暂时无法召唤独眼巨鹿。信号弹还在；等一等，或换一块开阔地再试。 | The Deerclops could not be summoned here right now. Your flare was kept; wait or try another open spot. |
| riftstrata.deer.warning | 远处传来低吼……快把它引离营地！ | Distant moaning… lead it away from camp! |
| riftstrata.ritual.non_peaceful | 把难度调为非和平后再试。 | Switch to a non-Peaceful difficulty and try again. |
| riftstrata.ritual.overworld | 回到主世界再使用。 | Return to the Overworld before using this. |
| riftstrata.ritual.stand | 先站稳再使用。 | Stand on solid ground before using this. |

## 史莱姆王

入口：夜间用王冠点击沼泽地块顶面。源：kingslime/KingSlimeContent.java。

| 键 | 简体中文 | English |
| --- | --- | --- |
| riftstrata.king_slime.crown_hint | 夜里把王冠放在沼泽里一块干燥平坦的地面上。 | Set the crown on dry, level swamp ground at night. |
| riftstrata.king_slime.crown_hint_detail | 主世界普通或红树林沼泽，夜间 13000–22999，非和平难度。点击地块顶面，须有干燥可落脚的空间，附近无史莱姆王。 | Overworld swamp or mangrove swamp, 13000–22999, non-Peaceful. Click the top of a block with dry, safe room for the King and no King already nearby. |
| riftstrata.king_slime.ground | 换一片宽敞、无积水的实心平地，把周围让空。王冠仍在。 | Choose a broad, dry, solid patch of level ground with room around it. Your crown was kept. |
| riftstrata.king_slime.nearby | 附近已有史莱姆王，等它离开或走远再试。王冠仍在。 | A King Slime is already nearby. Wait or move farther away. Your crown was kept. |
| riftstrata.king_slime.non_peaceful | 将难度调到简单或更高再使用。王冠仍在。 | Set the difficulty to Easy or higher. Your crown was kept. |
| riftstrata.king_slime.overworld | 回到主世界的沼泽再使用。王冠仍在。 | Return to an Overworld swamp before using the crown. Your crown was kept. |
| riftstrata.king_slime.swamp | 去沼泽或红树林沼泽，再点干燥地面。王冠仍在。 | Find a swamp or mangrove swamp, then use the crown on dry ground. Your crown was kept. |
| riftstrata.king_slime.top_face | 用王冠右击脚下方块的上表面。王冠仍在。 | Use the crown on the top face of a ground block. Your crown was kept. |
| riftstrata.king_slime.unavailable | 暂时无法召出史莱姆王。王冠仍在；过一会儿再试。 | King Slime could not appear right now. Your crown was kept; try again shortly. |
| riftstrata.king_slime.wait_night | 等到夜晚再使用。王冠仍在。 | Wait until night. Your crown was kept. |

## 克苏鲁之脑

入口：地下猩红洞室使用血腥脊骨。源：brain/BrainContent.java。

| 键 | 简体中文 | English |
| --- | --- | --- |
| riftstrata.brain.crimson | 去猩红群系的地下再试。 | Try underground in the Crimson biome. |
| riftstrata.brain.depth | 脊骨还没感到地下的脉动。沿着猩红地穴再往下走。 | The spine feels no pulse here. Go deeper into the Crimson. |
| riftstrata.brain.dimension | 脊骨只在主世界的猩红地下回应。 | The spine responds only beneath the Overworld Crimson. |
| riftstrata.brain.dry | 先从液体里出来，找一处干燥的洞室。 | Get out of the liquid and try in a dry chamber. |
| riftstrata.brain.near | 附近已有克苏鲁之脑，离远一点再试。 | A Brain of Cthulhu is already nearby. Try farther away. |
| riftstrata.brain.peaceful | 和平难度下，克苏鲁之脑不会现身。 | The Brain of Cthulhu will not appear on Peaceful. |
| riftstrata.brain.retry | 这次没能唤来克苏鲁之脑，脊骨还在。稍后再试。 | The Brain did not arrive. You still have the spine. Try again shortly. |
| riftstrata.brain.shelter | 这里还能见到天空，找一处有顶的洞室。 | The sky is still visible here. Find a covered chamber. |
| riftstrata.brain.space | 清出一片干燥的开阔地，让克苏鲁之脑和护卫进得来。 | Find an open, dry chamber with room for the Brain and its guards. |

## 毁灭者

入口：夜里站上露天通电的红石灯使用机械蠕虫。源：DestroyerContent.java。

| 键 | 简体中文 | English |
| --- | --- | --- |
| riftstrata.destroyer.above_bottom | 毁灭者的落点太低。把红石灯放到更高的位置再试。 | The Destroyer's spawn point is too low. Move the redstone lamp to a higher spot and try again. |
| riftstrata.destroyer.arrived | 地下响起了机械轰鸣 | Mechanical rumbling rises from underground |
| riftstrata.destroyer.face_inward | 毁灭者在前方的落点越过了世界边界。背对边界再试。 | The Destroyer's spawn point ahead is outside the world border. Face away from the border and try again. |
| riftstrata.destroyer.near | 先离开附近的毁灭者再召唤。 | Move away from the nearby Destroyer before summoning another. |
| riftstrata.destroyer.retry | 这次没有召出毁灭者，道具还在。可以再试。 | The Destroyer did not appear. Your item was kept; try again. |
| riftstrata.ritual.non_peaceful | 把难度调为非和平后再试。 | Switch to a non-Peaceful difficulty and try again. |
| riftstrata.ritual.overworld | 回到主世界再使用。 | Return to the Overworld before using this. |
| riftstrata.ritual.stand | 先站稳再使用。 | Stand on solid ground before using this. |

## 成年幻海妖龙

入口：在深海水柱内吹响海螺。源：wyrm/AbyssalConch.java。

| 键 | 简体中文 | English |
| --- | --- | --- |
| riftstrata.wyrm.call.column | 避开气穴和礁石，找一片头顶水柱不断开的深水。 | Move away from the pocket or ledge and find uninterrupted water above you. |
| riftstrata.wyrm.call.depth | 带上螺号去主世界的深海，再往下潜一些。 | Take the conch to a deep ocean in the Overworld and dive farther down. |
| riftstrata.wyrm.call.failed | 这次没能唤来妖龙，螺号还在。稍后再试。 | The wyrm did not appear. You still have the conch. Try again in a moment. |
| riftstrata.wyrm.call.near | 附近已经有一只成年幻海妖龙。 | An Adult Eidolon Wyrm is already nearby. |
| riftstrata.wyrm.call.peaceful | 切换到和平以外的难度，再召唤成年幻海妖龙。 | Switch off Peaceful before calling an Adult Eidolon Wyrm. |
| riftstrata.wyrm.call.spectator | 退出旁观模式再吹响深渊螺号。 | Leave Spectator mode before sounding the conch. |
| riftstrata.wyrm.call.submerge | 让头也没入水中，再吹响螺号。 | Get fully underwater before sounding the conch. |
| riftstrata.wyrm.call.water | 游到更开阔的深水里，给妖龙留出出现的空间。 | Swim into a wider stretch of deep water so the wyrm has room to appear. |

## 月亮领主

入口：在末地祭台上使用天界徽记。源：moon/MoonContent.java。

| 键 | 简体中文 | English |
| --- | --- | --- |
| riftstrata.moon.arena_clear | 祭坛四周没有合适的出现位置。找一片已加载的干燥空地，四周和上方都留出空间。 | There is no clear arrival spot around the altar. Use a loaded, dry clearing with room around and above it. |
| riftstrata.moon.land_on_altar | 先落到祭坛中央的黑曜石上，再使用天界符文。 | Land on the altar's central obsidian before using the Celestial Sigil. |
| riftstrata.moon.near | 附近已有月亮领主 | A Moon Lord is already nearby |
| riftstrata.moon.non_peaceful | 把难度调为非和平后再试。 | Switch to a non-Peaceful difficulty and try again. |
| riftstrata.moon.retry | 这次没能召出月亮领主。天界符文还在，可以再试。 | The Moon Lord did not appear. The Celestial Sigil was kept; try again. |
| riftstrata.moon.sigil_hint | 在末地，站上被紫珀块围成十字的黑曜石，再举起徽记。 | In the End, stand on the obsidian center of a purpur cross and raise the sigil. |
| riftstrata.moon.sigil_hint_detail | 末地，非和平难度。站在黑曜石上，东西南北同一高度各贴一块紫珀块；周围留出干燥开阔的场地，无其他月亮领主。 | The End, non-Peaceful. Stand on obsidian touching one purpur block on each of its four horizontal faces. Leave a dry, open arena with no Moon Lord nearby. |

## 血肉墙

入口：对着地狱熔岩岸持恶魂之泪潜行右键（延迟）。源：wall/WallContent.java。

| 键 | 简体中文 | English |
| --- | --- | --- |
| riftstrata.wall.shore_block | 拿恶魂之泪潜行右击地狱岩、玄武岩或黑石的顶面。 | Sneak and use the ghast tear on top of netherrack, basalt, or blackstone. |
| riftstrata.wall.shore_busy | 血肉墙战斗正在准备、进行或冷却。恶魂之泪未消耗。 | A Wall of Flesh encounter is pending, active, or on cooldown. The tear was not consumed. |
| riftstrata.wall.shore_clearance | 换一处熔岩上方有宽高通道的岸边。恶魂之泪未消耗。 | Find a shore with a tall, wide passage above the lava. The tear was not consumed. |
| riftstrata.wall.shore_lava | 岸块的四个侧面中，至少一面要紧挨熔岩。 | The shore block must touch lava on one of its four sides. |
| riftstrata.wall.shore_mode | 退出创造模式，再召唤血肉墙。 | Leave Creative mode before summoning the Wall of Flesh. |
| riftstrata.wall.shore_peaceful | 和平难度下不能召唤血肉墙。 | The Wall of Flesh cannot be summoned on Peaceful. |
| riftstrata.wall.shore_face | 把恶魂之泪用在熔岩岸块的顶面。 | Use the tear on top of the lava shore block. |
| riftstrata.wall.shore_stance | 在岸块四格内站稳，再对着顶面使用。 | Stand on solid ground within four blocks and use the tear on top. |
| riftstrata.wall.shore_unloaded | 岸边还没加载，等地形出现后重试。 | The shoreline is still loading. Wait for the terrain, then retry. |
| riftstrata.wall.unavailable | 血肉墙未能现身。主手拿好恶魂之泪，站在原岸块四格内，保持熔岩通道畅通。泪未消耗。 | The Wall of Flesh could not appear. Keep the tear in your main hand, stay within four blocks of the original shore, and keep the lava passage clear. The tear was not consumed. |
| riftstrata.wall.warning | 熔岩边开始震动，沿开阔通道后撤。 | The lava bank trembles. Fall back along the open lane. |

## 天穹巨鲸

入口：异界露天用望远镜仰望（延迟，不消耗望远镜）。源：boss/skywhale/SkyWhaleContent.java。

| 键 | 简体中文 | English |
| --- | --- | --- |
| riftstrata.sky_whale.summon.busy | 巨鲸已被呼唤、正在战斗，或仍在冷却。 | A Sky Whale encounter is pending, active, or on cooldown. |
| riftstrata.sky_whale.summon.floor | 站在7×7平地中央：末地石、苔藓块、深板岩圆石或平滑玄武岩。 | Center of flat 7×7: end stone, moss, cobbled deepslate or smooth basalt. |
| riftstrata.sky_whale.summon.headroom | 清空整个 7×7 平地上方的两格空间。 | Clear two blocks of headroom over the whole 7×7 platform. |
| riftstrata.sky_whale.summon.interrupted | 巨鲸未能现身。留在原位置十八格内，保持平台和上空畅通。望远镜未消耗。 | The whale could not appear. Stay within eighteen blocks of the original spot and keep the platform and sky clear. Your spyglass was not consumed. |
| riftstrata.sky_whale.summon.land | 落地站稳，再对着天空使用望远镜。 | Land first, then aim the spyglass at the sky. |
| riftstrata.sky_whale.summon.look_up | 要召唤巨鲸，把望远镜向上抬超过三十度。 | To call the Sky Whale, aim the spyglass more than 30 degrees above the horizon. |
| riftstrata.sky_whale.summon.peaceful | 和平难度下不能召唤天穹巨鲸。 | The Sky Whale cannot be summoned on Peaceful. |
| riftstrata.sky_whale.summon.player | 用生存或冒险模式召唤天穹巨鲸。 | Try calling the Sky Whale in Survival or Adventure. |
| riftstrata.sky_whale.summon.sky | 头顶要看得到天空。走出洞穴或建筑后重试。 | Move out from under cover so the sky is visible above you. |
| riftstrata.sky_whale.summon.unloaded | 平台还有地形没加载，等它出现再试。 | Part of the platform is still loading. Wait for the terrain. |

## 晶簇母体

入口：用紫水晶碎片右键晶洞的仪式紫水晶簇（延迟，普通晶簇交互无召唤提示）。源：matriarch/MatriarchContent.java。

| 键 | 简体中文 | English |
| --- | --- | --- |
| riftstrata.matriarch.busy | 共振正在准备、进行或冷却。紫水晶碎片未消耗。 | The resonance is pending, active, or on cooldown. Your shard was not consumed. |
| riftstrata.matriarch.interrupted | 共振中断。留在距离巨窟中央不到十五格的位置，保持晶簇和中央空地完整。碎片未消耗。 | The resonance stopped. Stay less than fifteen blocks from the cavern center and keep the crystal markers and central clearing intact. Your shard was not consumed. |
| riftstrata.matriarch.nest_clearance | 巨窟中央要干燥、无遮挡，脚下有结实的底座。换干燥洞厅或清理中央后重试。 | The cavern center needs a dry clearing and solid support. Try a dry chamber or clear the center. |
| riftstrata.matriarch.peaceful | 和平难度下晶簇不会回应。 | The crystals do not respond on Peaceful. |
| riftstrata.matriarch.player | 退出旁观模式后再触发晶簇。 | Leave Spectator mode before activating the cluster. |
| riftstrata.matriarch.sound.warning | 晶簇警响 | Crystal warning chimes |
| riftstrata.matriarch.warning | 晶簇开始共振。退开，给中央留出空间。 | The crystals resonate. Leave room at the center. |
| riftstrata.matriarch.wrong_cluster | 到主世界的水晶巨窟，找立在紫水晶块和方解石上的晶簇。普通晶洞不会回应。 | Find a cluster on amethyst blocks and calcite in an Overworld Crystal Cavern. Ordinary geodes do not respond. |

## 失落王庭之主

入口：在坍塌王宫用紫水晶碎片接触原有祭台（延迟，碎片不扣）。源：boss/courtlord/CourtLordContent.java。

| 键 | 简体中文 | English |
| --- | --- | --- |
| riftstrata.court_lord.summon.busy | 王庭战斗正在准备、进行或冷却。紫水晶碎片未消耗。 | The rite is pending, active, or on cooldown. Your shard was not consumed. |
| riftstrata.court_lord.summon.clearance | 祭台中央要保留 5×5 平滑玄武岩地面和四格净空；原有海晶灯可以保留。 | Keep the central 5×5 smooth basalt floor and four blocks of headroom clear. The original sea lantern can stay. |
| riftstrata.court_lord.summon.dais | 到裂隙彼岸的崩塌王宫，在中央的平滑玄武岩祭台上使用紫水晶碎片。 | Use the shard on the central smooth basalt dais in the Collapsed Palace in the Far Rift. |
| riftstrata.court_lord.summon.interrupted | 仪式中断。留在祭台十二格内，保持中央畅通，再试一次。碎片未消耗。 | The rite stopped. Stay within twelve blocks of the dais and keep its center clear. Your shard was not consumed. |
| riftstrata.court_lord.summon.peaceful | 和平难度下不能召唤失落王庭之主。 | The Court Lord cannot be summoned on Peaceful. |
| riftstrata.court_lord.summon.player | 用生存或冒险模式触发祭台。 | Activate the dais in Survival or Adventure. |
| riftstrata.court_lord.summon.range | 走到离祭台不到四格的位置，再潜行使用紫水晶碎片。 | Move closer than four blocks, then sneak and use the shard. |

## 实机清单

- 引空哨：Y 99/100、时间 10999/11000/13999/14000、低处且错时优先提示高度。逐一隔离十个失败条件，成功不报错；失败不扣，生存成功只扣一个。提供低处、高处错时、成功各一张截图。
- 核对 10 件召唤物普通/Shift 悬浮，中英文双语言切换，潜行共鸣不变。若入口使用原版物品或直接点结构，对照游戏现场和探险指引。
- 对每个延迟入口检查重复点击、改变条件、离开后复查，保持原实体插入、消耗和退款路径。
- 干净 Forge 1.20.1 客户端仅放最终统一 JAR。内部同版本单 JAR 的专服启动已另有记录。
