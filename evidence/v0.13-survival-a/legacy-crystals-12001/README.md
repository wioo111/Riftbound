# Real old-player dual-crystal migration

Exact Forge 47.3.0, MC 1.20.1 and Java 17 world, seed 12001, named QA player Dev with unchanged native UUID. Old package SHA-256 10935785719739f890c215ed6c6ff909d0532041239a3f2b5e34f74cb91ddd06. It used normal survival and real right-click item interactions after controlled inventory grant. No NBT crystal count edits, creative consumption, or player-specific production data were used. Ten life crystals and nine mana crystals were consumed; both out-of-cap extra crystals remained one each; opening HP/MP20 became HP40/MP200. Old package normally saved all dimensions at 16:44:35. Frozen source: 137 file SHA-256 values, literal player capability counts 10/9 and persisted current mana 200, player.dat SHA 709dd767e1530dab8666030f03b6d1426fd6dd55fd7f125c8464e9a9be448631, level.dat SHA f0848c4d4a5dca598dcd077a7acfd1f6ae70eb79690a33081d559cddfe4d2a3a. The migration copy matched every frozen source byte before launch; the source stayed separate.

Candidate SHA-256 ed3a969f2db8fcc9b34824bc66d01ca14667668b8844e6feceaec1bf0008a63b. All 513 pre-existing ZIP entries were byte-identical, and exactly two entries matched the two Git source data files byte for byte: recipes/rimeblade advancement cb872c46d28a2d87a364d0ee086c2401c9035d3955f759fcb4288de3465bdb55 and recipes/prism_lance advancement fd4c8cb272750c5e79d4b648e31456f973c9e79c81af57132d1b55decb5c846f. This is the #38 resource overlay candidate; an exact final integrated artifact still needs its smoke test.

| Candidate gate | Tick | Current/max HP | Current/max MP | Crystal counts |
| --- | ---: | --- | --- | --- |
| First load from byte-verified old copy | 2291 | 40/40 | 200/200 | 10/9 |
| Normal restart and re-login | 2332 | 40/40 | 200/200 | 10/9 |
| Fixture /kill Dev, normal death and respawn (new player instance) | 2371 | 40/40 | 200/200 | 10/9 |
| Final shutdown and re-login | 2401 | 40/40 | 200/200 | 10/9 |
| Attempt additional life crystal | 2459 | 40/40 | 200/200 | 10/9; one retained |
| Attempt additional mana crystal | 2489 | 40/40 | 200/200 | 10/9; one retained |

Each actual game process was the only Forge runtime and stopped normally with all dimensions saved before the next client. This tests full-mana persistence and native death/clone, not preservation of a partly spent mana bar across reload.
