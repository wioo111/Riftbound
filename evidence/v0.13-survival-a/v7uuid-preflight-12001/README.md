# v7 UUID pilot rejected an open-arena start before combat

Seed 12001, disposable copy, 0 valid battles and 1 failed preflight. The probe actually loaded two old tagged Froststone roots and read their native UUIDs: 35b39b95-2bdf-4c39-935e-5218c8e07fed and 5336861f-ddff-4a7c-9621-044477e1ce03. The scoped tagged-root kill returned 2; no new battle root was spawned. Individual derivative-entity checks then repeatedly reported 3 Deerclops even after the native kill command had matched 3. This explains why the earlier combined condition could not pass.

After normal exit, read-only Anvil inspection found three exact untagged Deerclops at (0.5,120,9.5), with Corpse=1, NoAI=1, HP=220, and distinct historic CorpseUntil values. The vanilla-style /kill acknowledgement counts selector matches, not successful expiry for this corpse type. Production Deerclops refuses damage while a corpse; a verified corpse is only discarded by its tick when gameTime reaches CorpseUntil. No production source or world generation changed. No second pilot session or formal matrix was started.

Game PID 40928, launcher 38116 and supervisor 47740 were confirmed gone after all dimensions saved at 16:40:12, launcher exit 0, and independent acquisition/release of the QA lock.

Full raw log SHA-256 e897864287c7a4804775fa6459d6afbe5f733b190e68d2034cbdf03a219bbe1e; pilot CSV 74da3178c33b4c01b5565e7b934d5202c2149dcff311259314d2529b86149cd3. The corpse audit lists id, UUID, chunk, position, tags, HP, death-time, Corpse, CorpseUntil, NoAI, in that order. Future cleanup must only mutate proven test-owned bodies. No mechanic telemetry was generated because combat never began.
