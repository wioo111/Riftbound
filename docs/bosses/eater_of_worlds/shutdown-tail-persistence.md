# Eater of Worlds: tail persistence during normal world exit

The normal/early difficulty chain contains 67 slots. Only the root is persisted;
segment entities remain transient. The existing `Chain` list carries each
surviving slot's original index, health and position. This change keeps the same
format and records healthy segments already removed specifically as
`UNLOADED_TO_CHUNK` when their root is serialized later in the same shutdown
sequence. The segment must still belong to that root and original slot.
Actual combat deletions (`die` discards parts), cleanup deletions, other removal
reasons, invalid records, and missing slots do not enter the list. Saving does
not spawn or heal anything.

## Reproduction on the preceding candidate

Forge 47.3.0 / Minecraft 1.20.1 / Java 17, production package SHA-256
`7360ceb661d28d131817ee5aeaf6f6db2a3b0fec4b156757bfb4231d7ea1f884`.
Fresh seed 12001, natural Corruption Rift seal at (-211,49,257), synthetic
ordinary Easy Survival player. Local client, no cheats, force tickets or terrain
changes at combat time. A single empty-hand click and no player attacks:

- Stock GUI showed one full boss bar; the cleanly closed root held 56 slots,
  missing 56–66, with every saved slot still at 6 HP.
- Independent GUI replay with a passive test-only observer had 67 true join
  attempts, no damage to the chain, and 67 slots in the actual pause-save MCA,
  during player logout and at server stopping. A neighbor chunk unload then
  removed living tail indices 52–66 before the root wrote its final record.
  Their retained entity references reported `UNLOADED_TO_CHUNK`. The final
  disk record had the same root UUID and active encounter but only 52 slots.
- A Forge leave notification can occur with no removal reason assigned yet;
  the fix uses the actual entity reference at serialization instead of trying
  to infer the reason from that notification.

## Verification gates for this patch

- Run `tools/world/EaterChainSaveChecks.java` on the mapped classpath;
  include the production classes when compiling/running the test. It tests
  unload vs. permanent reasons and never starts a game.
- On the freshly built candidate, repeat the native seal/pause/normal exit on
  the same sealed, unused natural-world source clone. Require one stable root,
  zero player attacks, real neighbor tail unload before root save, the same
  exact 67 positive HP records in the pause and final MCA, no new chunk tickets,
  and unchanged original fixture.
- Independently exercise a real damaged/split world: a missing slot stays
  missing and a partially injured slot keeps its original nonzero HP after
  unload/reopen. Do not synthesize a kill by editing NBT or present a pure
  predicate check as a real fight.
- In-world unloading followed by additional live ticks may discard an unavailable
  slot from the runtime array before it is saved. This patch addresses the
  reproduced ordinary shutdown serialization ordering only; it does not claim
  that live streaming or already shortened historical saves are recovered.
