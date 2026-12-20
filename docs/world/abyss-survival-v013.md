# v0.13 · 深海海沟生存往返

承接 [#33](https://github.com/wioo111/Riftstrata/issues/33) 与 [v0.12 自然生成记录](acceptance-2026-12-18.md)。保留 `riftstrata:abyss_trench`、两种模板、旧档规则和深渊海螺。没有新增物品、独立群系、装备体系、HUD、门槛或世界监听器。

## 玩家看到什么

- 红白浮标上标明蓝灯向下、暖灯向上；近水面的开放气泡列和蓝灯相互可见。气泡列只作快速上浮的可选捷径，下降仍走旁边开放水道。
- 每座潜水钟水口有一对暖灯提示返程、一对蓝灯标记向深处，旧有侧面干燥平台保留。实际能站的是侧平台的两格空气，不能把中间水口当成换气点。
- 海面入水到第一潜水钟，沿第二站可横游进入沉船缺口，第三站贴近沉城，第四站能补给。暖灯与旧开放入口均可逆走，无门锁、闸门或强制战斗。
- 第四站普通补给箱保证一块原版海晶石。附近沉城外围的原版潮涌核心浸在水中，初始环缺一块；补回缺角后可复用原版潮涌效果。原有干燥站内红石灯谜独立保留，两者均不阻挡撤退。没有在宝箱中发放额外核心或海洋之心。
- 热液型深处才有可选小宝箱，仅用海晶碎片、海晶砂粒、鹦鹉螺壳和熟鳕鱼。偏离四站的安全路线会消耗更多正常空气；水肺等原版装备只提供犯错余量。

## 空间和旧档

世界生成注册 ID、候选种子盐、位置筛选、神殿排除和 31×53×29 体积均未改；不扫描或重写旧区块，不改召唤条件。现有深渊海螺仍主动右键并由服务端要求正常难度、深水、实体碰撞体全浸水、加载范围与空位以及附近无成年海妖龙；探索本身不会主动触发 Boss。旧海沟保留老路线与容器，不会因升级重置已拿走的战利品。

## 验证区分

`python tools/world/check_abyss.py` 核对资源和构造图，包括四处侧台、上下行可逆、独立气泡标记、潮涌环恰好缺一块、中央 26 格水与唯一原版热液宝箱。原版生存往返必须以同一角色位移、物品及空气变化证明；不能用传送到站点、中间施加效果、指令打开容器来代替。以玩家实验另外记录控制设置、路线脱离提示条件、失败以及重登。真实结果另附报告，不由此文档静态推断。

## Forge 自然生成：三种子已实测

测试用该分支正式构建（尚沿用 0.12.0 的公共版本号）SHA-256 `d4fb981661278c3ee7a59bfa1eb0a0192c9fb819609133439ffc6df39f90890d`，Forge 47.3.0、GeckoLib 4.8.6，三次独立普通世界，查找实际自然起点再读取 Anvil。使用指令定位仅用于隔离验证；未放置结构。每个种子确认四处干燥侧台及支撑、上层气泡列、暖色返程灯、潮涌核心、15 块环位与 26 格周围水；热液型额外箱实际存在。各服务端正常保存、退出。

| 种子 | 自然起点 X, Z | 变体 | 入水处群系（读已保存区块） | FULL 抽样区块 | 角区块就绪时长 |
| --- | --- | --- | --- | ---:| ---:|
| 12001 | 352, -544 | 普通 | deep_cold_ocean | 25 / 25 | 2.00 s |
| 948123 | -2336, -416 | 热液 | deep_cold_ocean | 25 / 25 | 2.14 s |
| -50119 | -1104, -1920 | 普通 | deep_ocean | 25 / 25 | 2.57 s |

计时从启动受限加载后开始，含单一目标角的游戏指令回执，非 FPS/MSPT，也不等价于全窗完成时间。FULL 通过正常保存后的 NBT 验证。还未做新旧同位置对照，也没有由此推断原版装备完整游泳或潮涌效果。原始汇总 JSON SHA-256 `223a302f00affd2b48b6b3fb506359a7e2f6131c21a917db47182839cdef6e92`。

### Actual survival input: first route trial (Forge)

On the naturally generated seed 12001 copy, the test used Normal Survival with an empty inventory and no equipment. It positioned the test player once at the surface before timing, then used vanilla movement keys without commands to move, replenish oxygen or grant an effect. Coordinates were supplied to the controller, so this does not substitute for unguided play.

- **Surface to air bell 1:** 11.658 seconds, minimum air 127/300, arrival at (350.762, 55.000, -534.431) with air naturally restored to 300/300 and health 20/20.
- **At air bell 2, before the wreck:** the controller stalled for 14 seconds at (358.529, 42.000, -536.700) with air 300/300 and health 20/20, trying to reach (358.500, 40.350, -536.500). A read-only check of the saved chunk identifies the adjacent open water shaft. The input controller needs to center in the opening before descending. This trial does not establish that the wreck route is inaccessible.
- The client stopped cleanly and saved all dimensions. The wreck and city visits, loot collection, return to the surface, conduit activation, matched performance, and old-save tests still need verification.

The tested branch JAR SHA-256 was d4fb981661278c3ee7a59bfa1eb0a0192c9fb819609133439ffc6df39f90890d.

A second trial with a fresh copy of the same world and candidate JAR tightened horizontal tolerance globally. It stalled earlier, at (353.299, 59.000, -535.500) en route to the first bell, and stopped automatically at 24/300 air with 20/20 health. No first bell, wreck, city or return was completed in that trial. All dimensions saved normally. The first trial's successful air recovery remains a distinct result.

Read-only collision check for the second bell: sweeping a conservative 0.60 x 1.80 block player volume from feet Y=43.0 to Y=40.3 identified the prismarine brick at (358, 41, -538) along the first trial's offset line. The centered line at X=358.50, Z=-536.50 produced zero solid intersections and kept the expected dry-to-water transition. This supports restoring the original tolerance outside this shaft and aligning horizontally before descending. Geometry is not a replacement for a successful in-game crossing.

### Fourth route trial: actual client reaches wreck and returns to bell 2

The same candidate on a fresh seed-12001 copy, on Normal Survival with no equipment or effects, completed the following with native input only after one setup position at the surface:

| Segment | Elapsed seconds | Minimum Air (out of 300) |
| --- | ---: | ---: |
| Surface to first air bell | 14.180 | 98 |
| First to second air bell | 10.855 | 149 |
| Second air bell to wreck wayfinding point | 9.853 | 171 |
| Wreck wayfinding point to second air bell | 9.311 | 52 |

Each successful air-bell stop then naturally refilled to at least 295/300 before departure. No actual wreck container was opened. On the next descent toward bell 3, the controller stopped at (358.2995,35.000,-535.5894) instead of (358.500,34.350,-535.500). Air 27/300 triggered the safety stop; health was 20/20. The complete route still failed. The client saved all dimensions before returning exit code 0. [Numeric trace](abyss-v013-evidence/client-run-4.json) and [first-bell game framebuffer](abyss-v013-evidence/bell1-real.jpg) are retained. Timing includes polling and a short capture at the first bell and should not be treated as a normal player's swimming speed.

The third trial failed earlier at (353.29982,59.000,-535.34135) with Air 24/300 and health 20/20; the fourth trial avoided the outer overhang with a wider water route. The game JAR and terrain remained unchanged across both trials.

[QA-only source and replay instructions](../../tools/world/client_abyss_qa/README.md) ship outside the game source/resources and do not belong in the mods directory.

### Rejoining inside the natural route: chest and second-bell exit

On a separate copy of trial 5's natural save, the offline QA player logged back in in place at (358.618,42.439,-536.653) with 300/300 air. No teleport, items, or effect grants were used. It returned to the dry side of bell 2, opened the native wreck reward chest and transferred **2 cooked cod, 3 iron ingots and 3 prismarine shards**. Actual inventory confirmed all three item IDs and counts. It then passed the bell's water mouth with native movement keys alone, reaching (358.544,38.738,-536.248) with Air 283/300 and health 20/20. The client saved all dimensions. [Bell 2 fragment](abyss-v013-evidence/resume-bell2.json)

The separate bell 3 lip test rejoined the prior low-air save at Air 23 and stopped on Air 15 before any movement. It therefore provides no evidence for or against the bypass. The appropriate next entry is from a naturally refilled bell. [Bell 3 safety stop](abyss-v013-evidence/resume-bell3.json)

Fragment proofs and the fourth-trial wreck round trip establish local behavior only. The continuous route to the sunken city, city loot, final surfacing, and conduit activation remain unverified.

### Rejoining after the second bell with high air: stone lip bypass

An independent copy resumed in place below the second air bell after the successful native exit. The logged first live Air reading was 277/300. Native keys carried the player around the previously blocking rock lip: (359.347,34.098,-535.464), Air 191, health 20. Progress continued to (363.573,30.949,-539.546) with Air 26 and health 20, where the fixture intentionally ended. All dimensions saved. This proves the local detour can be swum, but the controller did not reach the third air pocket. No teleport was used. See the [55-sample trace](abyss-v013-evidence/resume-bell3-high-air.json).

### Loot table compatibility (post-trial candidate)

The Abyss city loot-table key already exists in saved unopened chests. The v0.12 BASE asset at riftstrata:chests/abyss/city is restored byte-for-byte to the pinned BASE Git blob d4a3123eb6299c68350c23d698a92eba62e62e6337b55dae6586db736a361bcb. A read-only check of the disposable v0.12 seed-12001 region found its unopened chest at (369,28,-534) still references that original key. New trench and thermal templates instead use riftstrata:chests/abyss/city_v013, which preserves both legacy pools and adds exactly one guaranteed vanilla prismarine block for the conduit.

For each regenerated template, the decompressed NBT matched the pre-isolation version exactly after undoing just the LootTable string at relative (24,13,16). That comparison covers block positions, properties, water, ledges, entities and dimensions, including both placement variants. World-generation settings were not changed. The prior d4fb9816… runtime receipts apply to the pre-isolation candidate; the new isolated asset set needs candidate build and runtime verification.

### New isolated loot candidate: vanilla potion-assisted city approach

Offline Gradle build produced branch JAR SHA-256 6644eee191e829f60be890936d443115e37c7b58dd005c611bcbf2526fd38354. A ZIP entry comparison with d4fb9816… changed the legacy city table and both templates and added only city_v013; all other entry contents matched. The regenerated seed-12001 chest at (369,28,-534) carried city_v013, and the unopened v0.12 comparison chest still pointed to the base table.

The measured run used one test-supplied, vanilla eight-minute water-breathing potion consumed by the client before the surface start. The player then had a single empty glass bottle and 9,585 effect ticks. An earlier setup-only process also drank one potion, but never reached the route. The actual run cleared the earlier effects before providing and physically drinking its one fresh potion. After the single surface setup position there were no teleport or effect commands. This result is distinct from the empty-gear results above.

In one unbroken survival run the client swam from the surface through bells 1 and 2, reached the wreck, obtained 2 cooked cod, 3 iron ingots, and 3 prismarine shards, reached bells 3 and 4, descended to the sunken city at (371.482,21,-535.658), and climbed back to the bell 4 chamber. All sampled air and health remained 300 and 20, respectively. At the city reward attempt, the client inventory stayed unchanged; Quick Move reported no open container and the real saved chest retained its unapplied LootTable. The client did not capture the crosshair HitResult, so the reason the right click failed is still unknown. City loot and the final resurfacing are not verified. All dimensions saved. [Potion-assisted receipt](abyss-v013-evidence/potion-city-trial.json)

### City reward confirmed on same-world rejoin; conduit placement failed

In the exact 6644eee1… candidate, a same-world rejoin at bell 4 retained the earlier water breathing without new effect or teleport commands. The native crosshair hit the north side of the city chest at (369,28,-534). The vanilla screen opened with container ID 1. Transferring the actual items added **1 prismarine block, 4 redstone, and 10 copper ingots**, while the three earlier wreck shards remained separate. The chest then reported an empty inventory and no unapplied loot table.

The player swam around to the conduit, aimed at the top of the shroomlight immediately below the missing frame position, and used the recovered prismarine. The server-side block check returned 0. The saved gap (370,28,-542) still held water, the selected-slot prismarine remained in inventory, and the only live effect was the original potion (7,251 ticks remaining at save). No conduit effect or surface return occurred. A trailing position sample puts the player body very close to or overlapping the missing target, which may explain why the native placement was rejected. The client exited normally and saved all dimensions. [Same-world rejoin and actual item evidence](abyss-v013-evidence/potion-city-loot-reload.json)

### Vanilla conduit activation confirmed on rejoin; return still incomplete

A third same-world session rejoined in the natural conduit corridor with the prismarine previously looted from the city chest and the existing vanilla potion. No positioning or effect commands were used. The head and feet stabilized at Z=-540.482, and the player's real crosshair hit the support block (370,27,-542) on its upper face. Server block verification and the saved Anvil region independently confirmed the repaired block at (370,28,-542). The real inventory lost exactly one prismarine block. The actual player effect listing recorded **conduit power 257 ticks**, independently of the existing water breathing potion (7,154 ticks).

The controller swam back to bell 4, then failed its return waypoint while trying to go east at feet Y=24.977 from (370.430,24.977,-535.300). It stopped safely after 13 seconds with Air 300/300 and health 20/20; all dimensions saved. The surface return and continuous single-session full route are not verified. [Exact native placement/effect and return-limit receipt](abyss-v013-evidence/potion-conduit-reload.json)

For the next attempt, the saved region's former return line hits the low prismarine beam with the conservative upright 0.60 x 1.80 body. The revised line first lowers the player's feet to 23.50 under the beam, remains low until the open outside shaft, and uses a second low clearance position at Y=30.35 before the third bell. Ten segments pass the stored natural-region scan with a conservative 0.17-block extra horizontal margin on each side. This is an offline reachability check, not a successful swim. Reproduce on the same seed/orientation with python -B tools/world/client_abyss_qa/check_bell4_return.py <disposable-world-path>. This does not rewrite production geometry.

### Two later continuous trials (one real stock water-breathing potion each)

- With a 165-second route cap, a fresh seed-12001 run went from the surface through the wreck and actual wreck loot, swam to the city, transferred the real rewards, used its single recovered prismarine block to complete the frame, and independently measured 259 ticks of conduit power. It returned through the fourth-to-third low corridor, reaching bell 3 then bell 2. It was still moving west toward bell 1 when the entire trial timed out, last at (356.828,40.725,-535.315), 300 air and 20 health. No surfacing. [Continuous 165-second receipt](abyss-v013-evidence/potion-continuous-165s.json)
- Raising only the cap to 240 seconds did not fix early input drift. One fresh run reached bell 1 in 13.25 seconds, then failed the individual 14-second descent at (350.501,55.000,-535.192), with air and health intact. In its actual saved Anvil region, the offset body's vertical sweep intersects the dry platform lip; centering the line at Z=-535.50 removes those intersections. This is evidence of a steering limitation, not a verified route impossibility. Both tests saved all dimensions and shut down. [Continuous 240-second attempt receipt](abyss-v013-evidence/potion-continuous-240s-bell1.json)

The current test tooling retains a separate Bell 2-to-1 low return route. It uses Y=38.55 to pass the roof, then Y=39.05 to clear a floor block near X=353; all nine swept legs have no saved solid/unloaded intersections with 0.17-block extra lateral margin. Native traversal of this revised route remains unverified.

### Complete continuous survival return: verified on the isolated world candidate

Fresh natural seed 12001, branch JAR 6644eee191e829f60be890936d443115e37c7b58dd005c611bcbf2526fd38354, Normal Survival. In one uninterrupted login, the test player actually drank one vanilla eight-minute potion before starting and verified the remaining 9,591 ticks and empty bottle. Only the surface starting position was issued by command; all 206 seconds after setup used native input without any further teleports, gifts, or effect commands.

The player visited all four bells, swam to the wreck, acquired its actual items, reached the sunken city and took the genuine city items, placed the recovered prismarine in the conduit frame, and returned through bells 3, 2 and 1 to the sea surface. The server and saved chunk agreed on the repair at (370,28,-542). One recovered prismarine was consumed, and the player effect list independently reported Conduit Power 251 ticks. At the end the native standing eye was at Y=64.43709 near X=349.394, Z=-535.493, while the corresponding saved column contains water at Y=62 and air at Y=63 and 64. Health stayed at 20. The client closed normally and saved all dimensions. [Complete single-run receipt with 913 live position/air/health samples](abyss-v013-evidence/potion-complete-continuous.json).

This verifies the core route with one vanilla potion under coordinate-guided native input. It does not establish a full empty-inventory route, unguided human experience, other-seed playability, matched performance, or the final integrated JAR.

The [first-bell frame from the successful run](abyss-v013-evidence/potion-complete-bell1.jpg) is an actual in-game framebuffer, showing the empty bottle and active potion HUD. No surface screenshot was recorded; the surface result is supported instead by the runtime eye-height probe, the independent Anvil water/air column, and the terminal save receipt.
