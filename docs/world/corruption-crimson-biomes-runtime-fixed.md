# 0.13 underground biomes: fixed candidate on three seeds

Production reobfuscated Forge JAR SHA-256:
`33c808ddf5206f1c5aa8f2f6a801915b8543e3a4d1c1d22cfb7f8adf7fec6c7e`.
Source commit `f73d292`, equivalent source tree
`03c5af226ea18642ed2e3ea3b3574e0594f874b5fb2de2dc3818df80bd7e88ef`.
Rebuild, historical Boss checks and specialist geometry passed. Forge 47.3.0,
Minecraft 1.20.1, Java 17 and GeckoLib 4.8.6. Earlier real failures are retained
in [the checkpoint](corruption-crimson-biomes-runtime-checkpoint.md).

Each cell count comes from a 49-FULL-chunk (7×7) Anvil sample per natural
structure, not a registration or coloring check. No /place was used. Each new
biome was found by the native locate command at the corresponding structure X/Z
and at Y=0, zero blocks from the scripted query origin.

| Seed | Corruption X/Z, quart cells, Y=0 coverage | Crimson X/Z, quart cells, Y=0 coverage | Crimson hall standing coordinates and saved nearest quart |
|---|---|---|---|
| 12001 | -224,272 · 2169 · 17.47% | -512,48 · 3329 · 23.85% | (-527,-30,33) · Crimson |
| 948123 | -320,-496 · 2162 · 17.47% | -288,1312 · 3323 · 24.74% | (-273,-41,1327) · Crimson |
| -50119 | -416,-448 · 2154 · 17.22% | -224,-496 · 3309 · 25.51% | (-209,-32,-481) · Crimson |

The saved samples are bounded: the three Corruption windows occupy Y=-52…43/47
and span 44×60 blocks horizontally; the Crimson windows occupy Y=-52…31
and span 68×68 blocks horizontally. Saved biome checks at the same structure
X/Z at Y=60 and at X+48/Y=0 returned only vanilla biomes in all six controls.
All three normal servers rejected a Corruption query in the Nether and a
Crimson query in the End. A separate Superflat server using the same JAR
rejected both queries; saved FULL spawn chunk (0,0) contained only plains.
All four servers stopped with code 0 after saving their dimensions.

Registered custom decorations were present again in final candidate seed 12001.
Compared to the earlier dedicated world at the same positions, the probe
found 12 blackstone and 12 red terracotta cells where the baseline was regular
stone substrate outside saved structures plus a two-block margin. This only
rechecks feature generation; it is not an upgrade test of the public package.

## Compatibility and actual route limits

- The 948123 cavern originally missed both criteria. The fixed Corruption
  query now matches the actual structure location (prior nearest target was
  678 blocks away), and the same Crimson standing point changed from savanna
  to Crimson. The other two seeds retained both successes.
- 948123 proves one dry route in saved geometry. The western shaft at X=-280/Z=1322
  had 90 consecutive dry ladder cells, Y=-41…48. In the eastern shaft,
  48 of 90 ladder cells were waterlogged at Y=-41…6. An offline walk/climb
  graph found a 127-edge dry route from the stand to the upper ladder exit
  (-274,63,1316) via the western shaft. This did not simulate a player or prove
  the eastern shaft safe.
- Lowering the Crimson ellipse's center trades shallow overlap for deep
  overlap. At the outer hall diagonal (|dx|=|dz|=16), the all-jitter
  guaranteed quart-height band moved approximately from -32…24 to -44…12.
  This validates the three deep halls sampled, not every valid shallow hall.
- Existing Corruption seals keep their position and behavior, even when the
  current rift room is above the local underground biome. The test fixtures
  did not activate either Boss or play the full route.

The six 7×7 command-to-ready times for Corruption/Crimson were 5.446/6.828,
6.915/6.461 and 6.570/5.159 seconds (listed in seed order above). This is only a
short readiness snapshot, excludes saves and startup, and has no matched baseline
or frame/tick performance claim. Exact public 0.12 copy-upgrade checks, client
F3 image/behavior, actual boss use/reload and full playthrough are pending.
