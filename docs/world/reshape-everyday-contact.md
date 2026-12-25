# #329 / #336 — daily survival contact, candidate source audit

No new creature or encounter spawn loop, event storage, UI, configuration, currency, recipe,
block, or item. Existing encounter slots, saved data, natural caps and actual creature AI remain.
These hooks describe nearby existing witnesses. They do not imply a creature or structure must exist
at every action, create a fake signal if one is absent, or replace the native spawn-frequency acceptance.

| Ordinary activity | Actual source path | Candidate changes / remaining evidence |
|---|---|---|
| Tree cutting | `FirstTrail.breakBlock` already witnesses a successful log break with actual mined statistic; `WendigoPresence` existing physical tree contact | `EverydayWildContact.chopped` checks the real axe and counted break, then one already-present quiet Wendigo/werewolf within 12 blocks and actually loaded wool-ray. Existing creature looks toward the sound and emits its own appropriate breath/growl. Never stamps an artificial claw mark. Command-assisted and natural-client encounter not yet run. |
| Mining | `FirstTrail` uses counted pickaxe extraction, actual work wall and directional cue or existing local structure. `SilentMiner` already receives actual BLOCK_DESTROY and nearby real `CragBurrower` digging-vibration listeners; `WorldEvents` existing tremor site/slot | No second mining listener and no extra artificial noise. Repeated real mining contact is provided by the existing natural mob listeners; needs native ordinary-mining observation after new density rules. |
| Water collection | `DrownerImmersion` existing actual surface ripples only when currently wet | `EverydayWildContact.filled`: original source water and actual successful native bucket-use statistic; nearby real Drowner only (water cell or genuine shallow water), three surface particles and existing voice, no forced attack. No event if peaceful/natural-spawn disabled, unloaded terrain, creative, fake or spectator. |
| Fishing | Stock fishing pools previously unmodified | Real native fish retrieval in current loaded ocean, only one existing copper scrap for a player. A second separate first discovery can contain the existing bilingual sea-city clue book only near a verified native large-wreck mast pair within 36 by 16, with exact source, native completion, and actual two blocks. No chart for a guessed position. Original vanilla drops remain; hidden observations awarded only after genuine fish stat increase, so a canceled catch cannot consume the observation. |
| Forest night / walking | Existing mimic actual footfalls, Hag real wooded habitat/rest, `FirstSurfaceTrail` actual visibly loaded tower/farm, native Wendigo contact tracks | `EverydayWildContact.walked`: actual short horizontal normal section move with real grounded non-stealth motion, nighttime and an eligible existing creature. No duplicate mimic playback. The separately authored native forest hunting camp provides a real cold hearth, bones, hunter cache and two independent shelter entrances; see the exact source/audit, with natural occurrence still awaiting Forge evidence. |
| Boat / coast | Existing `TideHint` real diving events, natural marine structures, wreck original masts | `EverydaySeaContact.boat`: actual ridden moving watercraft in ocean, ordinary chunk change, current native wreck with exact mast+yardarm block pair, actual exposed mast and unobstructed current eye line. Only the transient sighting text. No fake floating debris, hidden target position, permanent HUD or chunk generation. |
| Looking for villages | Existing native village loot, Cartographer maps and clue books, `LongNightRouteReaders`; #330 Worker explicitly owns further work. | No duplicate locator, trade listener, or new maps. |
| Desert/badlands | #331/#332 authored road and rail trails, #330 mapper, #336 existing actual badlands atmosphere writer. | No invented road or extra block writes. Needs final natural survival traverse. |

**Resource evidence.** Current native source `abyss/large_wreck_hull.nbt` SHA256
`a7ea3f364d28553cc235832bfd295436cafb6c07449a26df5dbc8564788d8f58`.
The independent NBT readback verifies all three exact source pairs:
```
(20,30,16) stripped_spruce_log AXIS=Y; (20,28,17) stripped_dark_oak_log AXIS=Z
(49,32,16) stripped_spruce_log AXIS=Y; (49,30,17) stripped_dark_oak_log AXIS=Z
(81,27,16) stripped_spruce_log AXIS=Y; (81,25,17) stripped_dark_oak_log AXIS=Z
```
Rotation changes the yardarm's horizontal axis; mast remains vertical. Source witness alone is not
a native successful generation: each queried proof must match the original loaded native start/root
and exact `MarinePlacementWitness` for both local clips; block state and two actual typed positions
must still match, then the boating observer must see the above-water mast.
Independent readback of the final strengthened wreck source reconfirmed all three mast pairs, all existing source residents and eight real caches; source geometry results do not establish natural placement. No native result has been attributed to this new feature yet.

**Budgets.** One player-local probe per 160 ordinary ticks (successful action/walk only;
failed local probes also consume cooldown), maximum eight already-loaded candidate creatures,
one creature response every 240 ticks; no per-tick listener or player/global entity traversal.
Ocean notes use only nine nearby already-loaded chunk references, at most four exact native roots
and three mast pairs per root; one successful boat sample at most every 200 ticks and no repeat
on the same current session wreck. Transient online player maps clear at logout/server stop.
The two new no-display impossible-criterion advancement IDs reuse the existing hidden
FirstTrail format; names/IDs of all existing advancements and saved data remain unchanged.

**Integration requirement.** Add the bilingual transient key `riftstrata.daily.wreck_sighting`:
zh: 断桅露出水面，水下或有沉船。 en: Broken masts mark a wreck below.
Shared localization ownership remains Integration. No source-only check establishes a PASS for
natural discovery frequency, player-facing text, combat, boating, survival or screenshots.
