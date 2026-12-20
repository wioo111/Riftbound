# #68 Star Deer moss-grazing polish

Source evidence: W04 Far Rift noise settings choose vanilla moss_block as the Starlit Woods surface material. A Star Deer already found naturally on dry, grounded moss may now stop, lower its head twice and move its ears. It probes only the floor immediately under its feet, and only after a 56–80 tick deadline. A successful graze lasts 30 ticks, with sparse six-tick local rechecks and 148 ticks between attempted grazes. No food item, altered block, new loot, effect, mana, sound, interaction action or shared data.

Float, panic, and existing flee goals outrank the optional graze. A visible upright survival/adventure player within seven blocks prevents or cancels the posture even if a safe flee route is unavailable. A cautious observer can crouch. This does not add a new attack or confuse crouching with taming. Force-loading, global scans and saved timers are absent. Restart begins a fresh inactive posture. The non-looping GeckoLib animation ties the render to the single server Boolean and blends back on interruption. No shared registration or language changes.

## Evidence and real acceptance

Scope stack: #74 first, then this isolated polish. The 17-bone deer gains one clip; the 7 other species stay byte-for-byte unchanged after regeneration. PYTHONDONTWRITEBYTECODE=1 python tools/generate_far_rift_creatures.py then python tools/check_far_rift_creatures.py verifies art references and exact 30-tick endpoint. Compile MossGrazeWindow.java plus tools/fixtures/far_rift_life/MossGrazeProbe.java with Java 17 into a temporary folder; run dev.riftstrata.world.riftlife.MossGrazeProbe with -ea. This executes production timing rules in a stand-alone test.

For the native ten-second comparisons use the same reference deer and same height, light, moisture and dry patch dimensions in a disposable authenticated QA world:
1. Starlit Woods moss patch with observer crouched outside the near edge: capture downward head and ears as the animal stays over one patch, with one complete 30-tick graze and long interval between repeats.
2. Adjacent basalt/non-moss patch and waterlogged fringe: no posture across the same window. For a natural positive, require documentary real moss under the deer, not only the biome label. A placed moss block or summoned deer is only a command/control case.
3. Stand within seven blocks while visible during the posture: observer alarm/flee or upright alert, not stuck in graze, no more than one short recheck interval plus normal GoalSelector scheduling. Crouch on the repeat without colliding with the deer. If it starts descending or the underlying moss is replaced, the posture should end with no altered blocks or dropped items.
4. Hit during the pose and check the original panic takes priority; repeat beside an island edge without claiming a new flight or force-load ability. Save/reload during grazing and check no stale pose or saved countdown.
5. Capture facing/camera alignment at low particles. No Forge admission, real animation screenshot, natural moss grazing or hazard result has been demonstrated by the JVM timing fixture.
