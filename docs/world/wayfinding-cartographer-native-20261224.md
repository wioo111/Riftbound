# Cartographer and Far Rift ring regression — 2026-12-24

Scope: observed Forge 1.20.1 dedicated-server behavior in cloned test worlds. No user world was modified. The integrated private candidate (source `7d93c2248e276aae5ac0f73ef6b9b79586c1aabeb6bcc21b801bc02aa8215419`, SHA-256 `f4dcbebe5a5029df3e39a695f63f02dc6280a359a9a6b9512a97776530ddfe77`) is not a published release.

| Scenario | Observed result |
| --- | --- |
| Novice purple-soil chart | Native purchase for 12 emeralds and one compass; naturally generated root later matched the chart. |
| Apprentice badlands chart | Native purchase for 8 emeralds and one compass; naturally generated root [351,50] later matched. |
| Expert Far Rift ring chart | Same natural cartographer from an actual prior trade: paper XP2→10, glass panes XP10→70, compass XP70→150, native tier4. Map3 purchased for 19 emeralds (base20) and one compass; persisted native START_PRESENT root [66,-121], marker [1064,-1928], old purple and vanilla trades retained. Exact entrance and fully generated destination not claimed. |
| New and previous rings | Actual missing-block particle feedback and native repair; new ring contained repair supplies and supported actual entry and return. Existing structures were not rebuilt. |
| Previously generated abyss root | Stored true FULL root [22,-34], native chart issued at [360,64,-536]. Supplemental native controlled tier3 menu sale for 15 emeralds + one compass on the latest candidate 3d430c2…; original map0 remains unchanged, fresh map2 and exact native stored root verified. Natural merchant acquisition and human exploration remain unverified. |

The expert test resumed the same saved actor and merchant after a test-observer false hold at a real 1/16-block dirt-path height transition. Native collision movement settled the actor and traversed the real doors and steps. It used the existing inventory; no direct profession, level, XP, position, clock or payment changes. World and merchant were verified after a normal shutdown; no forced chunks. Controlled actor operations and map-derived technical checks are not unassisted human play.

The abyss test was separately repeated with read-only asynchronous region-file preflight and native scanner polling. Seven preflights, three absent and four native scans, no new region files, loaded chunk count unchanged at 2209, original donor and cold root unchanged, four dimensions saved. Whole-server p95 55.8ms, maximum 369.7ms for that 110-tick sample only: not an isolated latency guarantee.

Evidence hashes:
- Expert native log: `140281f79f3d0b51bd04b3b4e5e4a9e3ae4eaa483a228277891819d22f5e6f21`; receipt `aee5090616499a325e65a228a6255554d75eb35278761fb6f025c5ff8d8503c6`.
- Abyss asynchronous R5 log: `4e52da010753e5187f77db0ef249de00c6be7fea49e9b21536c09af6482f2364`; receipt `00858ed6ea4d8de248633bd1d093230afd95f0822458a426a7872d733c844638`.

The controlled abyss sale used an adult tier3 test villager, ordinary payment, original natural shore and actual warm job; no test-provided chart or forced root. Its log is f60dae7a9f63d136f20d88d878dd5370b047c97cc5d083658d60ed273331d1c1 and cold receipt a197bfaebc07e06512a65fb002e053a96ab501a186bb7d85729714b4d0eb2df4. The cold target root and old map0 remained unchanged. Independent whole-region diff after the controlled merchant run found 27 newly created zero-byte region files, and one 16,384-byte distant region containing only a native minecraft:mansion STRUCTURE_STARTS chunk (-206,-50). The merchant also had native vanilla explorer trades. The isolated Abyss R5 query itself created no files; the full merchant warm/stock path still needs attribution and correction of avoidable module-generated empty files without altering vanilla stock.

Same open native menu A/B: stock waited after real AREA and still had only 2 rows/1 packet; revised merchant held original compass payment and result for 85 ticks after real AREA with old prices/slots unchanged, then returned compass. After idle, same menu id1 received one real append-only native packet with exact old wire prefix and current new session discount; one actual Abyss map bought at 10 emeralds (base15, controlled Hero II) + 1 compass without reopening; normal close reset discount. Native packet/cold map/target and original donor verified, no graphical client claim.

Additional verified cases: controlled Lost tier2 menu sale (5 emeralds+compass) and controlled Crimson tier2 menu sale (12+compass, exact verified physical entrance [-526,81,43]); cold maps, native offers and source roots verified. The natural saved cartographer jobsite [1297,71,-1826] had no trusted map with the previous 25-candidate stored-only search; the bounded third ring found the actual Lost root at candidate40 after 408 ticks (no new region files or loaded chunks, no natural checkout in this no-player test).

A separate purple-only no-player/no-merchant lookup originally created two zero-byte region files. The new conservative candidate ordering and pruning retained the exact same stored root/site and 67-tick completion, but created neither file and no other region. Both root NBT values differ only by the normal native save-time LastUpdate; original strict A receipt remains held, independently audited. The optimizer never drops unloaded higher-rank candidates or live loaded entrance checks. Untouched original native vanilla map behavior and other exact virgin lookup limitations remain.

Coverage remains incomplete for other trade routes and full integrated graphical/natural-play validation. Do not close the associated issue or publish the candidate on the strength of these tests alone.
