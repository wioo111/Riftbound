# Issue #34 official v5 b05: Eye of Cthulhu remainder, seed 12001

The same exact A-only candidate overlay, Java agent, driver set and v5 journal used by b02–b04 were reused. Launch log is distinct, and no prior result was rescored. Three cases began with a fresh stable grounded player at 20/20 HP and MP, no prior damage attribution or active cooldown. The Gear tuple for each case is fixed in the v5 driver.

| Remaining Eye kit | Observed result | Server ticks | Wall seconds |
|---|---|---:|---:|
| Netherite | Victory | 587 | 28.954 |
| Mod melee | Victory | 512 | 25.129 |
| Mod magic | Policy timeout; neither death nor a credited kill observed | 938 | 46.431 |

Both victories were accepted only after three distinct server-tick scoreboard observations. The 900 nominal tick cap plus observed polling and termination overhead produced the 938 recorded tick duration. A strategy timeout counts as a completed censored record and is not a loss. No particular Eye phase is inferred. Across the six Eye kits in b04/b05 this seed has five wins and one timeout; the v5 matrix cumulatively has 19/180 (12 victories, 3 player deaths, 4 policy timeouts). The separate old interrupted entry is not counted. One seed is insufficient to justify gear rebalancing.

Forge PID 10300 and supervisor 47672 both disappeared. Launcher exit 0; all dimensions saved at 16:00:20 local. Original source CSV SHA-256 `d06424ac40f163fb425461948fe4a3a588ede899a848618d9e250848cafb087c` (Git normalizes line endings); raw game log `ee0466932aefd41c0c789ed9c2d3b4b0b205c859eb3a507f28dd02553e93cf39`; launch receipt `b191fb5a2f3d0e2cd12b4e333e293e3637fa69a1139e8ffd79098028d555a88d`; exit receipt `2007a39675bd4d53710030b69c5ff03ed46b1d73bd02325ec456b014fdd2bfcb`.
