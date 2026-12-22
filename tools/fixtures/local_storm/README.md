# PRIVATE #284 Forge observer

Compile `StormObserver.java` with Java 17 against the exact candidate's mapped classes and the real Forge 47.3.0 classpath. Build a private separate JAR from its class files and the adjacent `META-INF/mods.toml`, and remap it with the existing FART pipeline. Never put it inside the player's production JAR.

Use a disposable normal or flat localhost Forge 47.3.0 world. This fixture sets verified thunder and opts out of fire spread only in that test world, sets a standard lightning rod, supportive and sheltered vanilla item frame, and a synthetic, open-channel ServerPlayer. It spawns genuine non-visual lightning into the rod; actual Forge events process the shard and then the compass, not a reimplementation. The next local storm is scheduled by production; its particles-only pulse converts the second shard. Expected log:

- `CRAFTS04_NATIVE_REAL_LIGHTNING_AND_REPAIR_PASS`
- `CRAFTS04_NATIVE_COMPASS_FRAME_PASS`
- `CRAFTS04_NATIVE_SCHEDULED_PULSE_AND_DISSIPATION_PASS`
- `CRAFTS04_NATIVE_COMPLETE`

Allow at least 90 seconds after the dedicated server reports ready to sample the actual phase, and save/stop normally. Failures are `CRAFTS04_NATIVE_FAIL`. A pass supports a command/fixture-assisted experience, not a natural player client, graphical rendering, unrelated claim plugins, all failure cases, or unobserved weather.
