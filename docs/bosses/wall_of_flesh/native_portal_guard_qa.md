# Wall of Flesh native Nether portal regression

Refs #79. Only an encounter-owned Wall in the Nether denies ordinary portal admission. In vanilla 1.20.1 / Forge 47.3.0 mapped bytecode, NetherPortalBlock.entityInside asks canChangeDimensions before calling Entity.handleInsidePortal. Native entity ticking and its ordinary PortalForcer still decide the actual destination. This avoids letting the restrained boss leave the dimension where its reservation is stored, without introducing another state or cancelling administrators' separate API/command behavior.

Test only inside a private Forge GameTest sandbox on fresh or byte-identical sealed synthetic worlds, with the standard empty template. Install the companion fixture in mapped sources, not in any player JAR. It makes a real pair of vanilla Nether portals, then checks same-UUID transfers for a vanilla pig and an unowned Wall. Through the same origin, the old owned Wall must arrive in the Overworld while the new owned Wall must stay in the Nether. Both compared owned entities are loaded from their actual vanilla entity data and must retain the owner and entity UUID separately. The test does not call changeDimension to simulate a portal.

A short fixture-only loop resets the registered levels' idle timers and uses existing scoped tickets. The same restored UUID must advance by two actual native entity ticks before touching the portal; after contact, a retained candidate must accumulate at least two more native entity ticks during at least 30 source game ticks with zero portal cooldown. The exact opposite baseline outcome requires a distinct live copy in the Overworld and removal from the Nether lookup. The log records source tick/cooldown at contact, then the elapsed source game ticks and destination cooldown or retained entity tick delta/cooldown. Setup and assertions are guarded by idempotent cleanup, with finite fixture ticket TTL as a backstop.

This scope does not prove a cold full-world restart, scheduler lease clearance, real chunk unloading, administrator behavior, or an organic survival victory. The persisted scheduler active UUID is separate from the entity's WallOwner tag. In particular, the preexisting scheduler must keep unloaded encounters; explicit administrator migration and its source reservation are a separate diagnostic. The paired run below establishes the narrow portal behavior. It does not close the full #79 scope.

## Paired native run (R4)

R2 stopped before either site reached FULL; R3's synchronous readiness request stalled before contact on Linux. R4 polls FULL and native entity-ticking separately at the same two fixture coordinates, with finite temporary tickets. The R4 old cold world did not reach Nether readiness and does not count as reproduction.

A stopped synthetic donor with verified FULL at Nether chunk (1,0) and Overworld chunk (10,2) was cloned byte for byte into both controlled arms, with the same preinstalled vanilla frames and R4 fixture. The production comparison changes only WallOfFlesh.java.

| Native result | Prior code | Corrected code |
|---|---|---|
| Vanilla pig and unmanaged Wall | Same UUID in the Overworld after one tick | Same UUID in the Overworld after one tick |
| NBT-restored encounter Wall | Same UUID in the Overworld after one tick; Nether origin absent | Same entity in the Nether after 30 actual entity ticks, zero cooldown, no Overworld copy |
| Terminal outcome | Expected targeted regression failure, exit 1; four dimensions saved | One required GameTest passed, exit 0; four dimensions saved |

Fixture SHA-256: `8b31ab65d5f2ba3a7c78d5f8068acb5f1a00f8ab89d5ab41632b9abe0bd7ee5e`. Common donor manifest SHA-256: `5381a5996350910d064b628f5adb26fc773cee3fba1f509eae0b7d8915da77c3`.

Old stdout: `1598f6d3e94ebe83ac14ffea3e7b6583080d50fe695a873a74e7dd075136c053`; old native log: `9d2fc5102be0746468b62741e89ebfa41e61570f8d218819d6dbba1be55d6fd8`.
New stdout: `726fc15a92e75712c67384e1d82e3983759af2c7d28a3a380e7750feebcb6751`; new native log: `420c437391a36b3c65ec03c4c76b92ff71da4a9e42d0981e4bcc3ba18d2c5098`.

Independent review confirmed the Nether/encounter-owner scope and the two positive controls. This controlled pair does not establish natural discovery, full combat, multiplayer or administrative teleport behavior.
