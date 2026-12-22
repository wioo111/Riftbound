# 探险地图维护与考古 / Expedition charts & archaeology

继续使用原版制图台、普通指南针和刷子。没有新增物品、菜单、快捷键或玩家数值。现有地图和已生成的区块不会在升级时改写。

Use the vanilla cartography table, ordinary compass and brush. No new items, menus, keys or progression tracking are required. Upgrading does not rewrite existing maps or already-generated structures.

| 编号 | 输入和用途 / Inputs and use |
| --- | --- |
| I16 | 探险图＋空地图 → 同一份地图的两份副本，可分给队友。 / Chart + empty map → two copies to share. |
| I17 | 探险图＋纸 → 放大一级覆盖范围，保留目的地。已锁定或已到最大比例的图不再缩放。 / Chart + paper → one wider scale, same destination; locked and maximum-scale charts are unchanged. |
| I18 | 探险图＋玻璃板 → 锁定现有地形与标记。 / Chart + glass pane → lock the existing terrain and destination. |
| I19 | 入口确实损毁的未锁定探险图＋普通指南针 → 同类新地图。先找到可核实的替代入口。入口堵塞或尚未加载时，原图仍可保留，不消耗材料。 / Unlocked chart to a destroyed entrance + a plain compass → a new route once another entrance is verified. A blocked or unloaded route is insufficient; without a replacement there is no charge. |

刷取废井、住宅、铁路旁、沉船和冰庙的可疑方块。其它地方的原版考古掉落不变。线索找不到可信目的地时会转成实用物资，始终只出一份。

Brush the suspicious blocks at the abandoned well and house, beside the rails, in the wreck and in the ice temple. Vanilla sites are unchanged. A clue without a verified destination becomes useful supplies. Each brush block yields a single item.

| 编号 | 玩家短提示 / Player clue | 自然来源及资源 / Source and resources |
| --- | --- | --- |
| I44 | 刷一刷废井和旧屋的灰砾。 / Brush the gravel at the dry well and old house. | 失落村庄 long_night/lost_village 两点，riftstrata:archaeology/village。铁粒、鸣响箭、另一处失落村庄地图或钟楼唱片。 |
| I45 | 铁轨旁的砾石里埋着旧东西。 / There are remnants in the gravel beside the tracks. | 巨型矿坑两自然变体共用 riftstrata:archaeology/mine，远古驿站 riftstrata:archaeology/ancient。铁粒、废旧铜件或锈蚀铁件、矿道图或矿工遗灯。 |
| I46 | 顺着沉船残木找那片细沙。 / Look for fine sand among the wreck timbers. | 海沟沉船 abyss/trench_living 与 abyss/thermal_living，riftstrata:archaeology/wreck。海晶碎片、海晶砂粒、沉船图或深海唱片。 |
| I47 | 冰庙地面的碎砾没有冻实。 / The rubble on the temple floor hasn't frozen solid. | 冰封神庙两自然变体共用 riftstrata:archaeology/ice。蓝冰、银辉箭、冰原图或雪线唱片。 |

四类都按 65/25/8/2 权重。四地只在原模板中新增九个带支撑的考古点，不替换既有结构入口或机关；冰庙两版主箱使用独立战利品表保留原版雪屋奖池和新增唱片，不改变全局雪屋战利品。

No remote chunk loads, no preview map allocation and no reroll on copies: the replacement is saved in the existing per-dimension wayfinding directory. The optional records keep at most 4,096 fixed replacements per dimension.

Reproduce with python -B tools/generate.py, then check the overlay with python -B tools/generate_crafts_archaeology.py. tools/tests/CraftsChartBytecodeCheck.java checks the actual Forge 1.20.1 SRG server bytecode. tools/fixtures/crafts288/ is testing only; no QA classes or generated QA state belong in the distributed mod.

## C2 dedicated evidence / 专服回执

Exact candidate SHA-256: ef292f302f41cc8fdd7ae0293bff1a7cad6f96d6c2cd067ebae7dc9309bd10f9.
Log SHA-256: a1bcc60714bcf35c34318fa6a16e69ba192473785f82a7d782dc439c72f5aff9.
Normal exit after saving all four dimensions. Nineteen checks passed, including
actual vanilla inventory output and input costs, locked-map rejection, no
change for an ordinary untouched chart, and no loss for a saved blocked
entrance. In a controlled persisted-evidence fixture, two old map copies
became the same replacement map. Disk readback confirmed original ID 4 →
replacement ID 5 at (640, 68, 0) in the existing Wayfinding directory. The
original item retained its old anchor. In 960 actual Forge brush tile trials
(192 per loot table), every block returned one result; the synthetic area had
no reliable chart targets so the clue rolls fell back to supplies. Three
records, the lamp, both metals and ordinary/useful items were observed.

这些是受控 Forge 专服证据，不代替真人客户端、四地皆新自然生成、
实际客户端声音或在另一名真人账号上的物品传递验证。实际替代入口证据
在这一轮由隔离测试档预置；不能将坐标报作游戏自然找到的地点。
