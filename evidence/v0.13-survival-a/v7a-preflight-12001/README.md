# v7a halted before combat, seed 12001

At 16:36:31–38 the open arena answered all sixteen bounded chunk-load checks and its stone floor check. The native cleanup then returned two for tagged roots and reached game tick 42359. The client delivered explicit 0 for the oversized conditional query; it did not deliver a confirmed zero-entity result. This distinguishes the failed query from lost acknowledgements or an unloaded arena. It does not tell which predicate caused the failed aggregate answer. The driver failed closed before the first combat, preserving one invalid pilot and zero valid battles. No second session ran. All dimensions saved at 16:36:54 and exit was 0; supervisor 10320, launcher 7808, and game 28828 were independently absent.

- Raw original log: bd0621383b50ac72d3a0809d20f598503b7d22eef0bb654ec342bbe4952aac6b.
- Pilot CSV: 963982d36bed20ae17272929fb56e23ebd2d00192fc64639ad9dcc30faae8ea1.
- The raw-command excerpt includes an actual loaded-coordinate response, command return for killing two roots, a direct time-query reply, and the complete failed aggregate query.

An offline candidate replaces the aggregate conditional with independent responses on two distinct sampled ticks, enumerates exact signed native UUID NBT, rejects unknown or stale UUID receipts, and ties the only new root to a per-attempt tag. Historical native inspection data do not by themselves validate this proposed driver on Forge.

## Original damage and resource sample audit

| Evidence | Native damage-taken scoreboard delta (raw) | Endpoint HP | Resources |
| --- | ---: | --- | --- |
| v5 King Slime iron victory | 133 | Same actor, 20 to 17.573332 | Same weapon/armour instances by slot and baseline inventory: weapon damage tag 0 to 25; four armour damage tags 0 to 7; bread 8 to 8. MP endpoints both 20; no evidence of total mana debits. |
| v6 Froststone iron death | 318 | Dead then rebuilt with different actor ID; terminal HP/MP unavailable | Post-respawn inventory cannot establish exact values at death. MP spend unavailable. |

The prospective pilot records tagged player-instance/HP/MP/inventory observations during combat, monotonic native damage counters and last sampled living tick. It reports post-respawn fields as unavailable and does not derive expenditure from final MP.
