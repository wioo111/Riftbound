# Issue #34 official b01: seed 12001

This batch used the A-only candidate QA overlay, Minecraft 1.20.1 / Forge 47.3.0 / Java 17.0.21.1, and the exact driver/agent in [launch.json](launch.json). It is separate from both the earlier one-case pilot and any future final combined release regression.

| Test | Result | Direct evidence |
|---|---|---|
| King Slime, full iron | Victory, 476 ticks / 23.313 s | Start 20/20 HP, 20/20 MP, zero cooldowns; kill credited by the server. |
| Moon Lord, spell kit | Invalid fixture; no boss spawned | Fresh End transfer succeeded but the chunks under the proposed floor were unloaded, Dev fell before the floor existed, and the gate rejected setup. The death message carried the previous King Slime attribution. |
| Adult Eidolon Wyrm, full iron | Killed by the Wyrm, 788 ticks / 38.881 s | Actual vanilla Water Breathing consumption/effect; real deep-ocean biome checks; start 20/20 HP and MP, cooldown zero. 15 attack inputs; actual Wyrm HP 280→248.32, observed phase 1. The final player HP sample shows automatic respawn and is not the combat-ending health. |

Two valid combat outcomes; one retained invalid attempt. These three attempts do not justify any production balance change. A fixture follow-up must use a distinct launcher and driver identity; this cohort stays archived and cannot be appended to with modified code. The corrected cohort starts separately and does not silently absorb either of these results. Final v0.13 single-package regression is also separate.

The client exited normally (zero), PID 46884 no longer existed, and all three dimensions saved. Original log SHA-256 `68a05ba4cdee2151013f28b41d0475568e88f2b62c408dbf669a7dd31cdc3176`; original Windows CSV SHA-256 `a3549722ac181e2775357697f34fdb71bc9d80bc8be9b780e8e027448942e286`; launch receipt SHA-256 `78b60f0194a744273008f002272fa2dc8cc933d71e522c86799b86ed5bf097cc`. Repository CSV may use normalized LF.
