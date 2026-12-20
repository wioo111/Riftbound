# 0.13 underground biomes: public 0.12 save upgrade and client evidence

The source world was the dedicated stopped seed 12001 acceptance world of the
public single-file 0.12 release 10935785719739f890c215ed6c6ff909d0532041239a3f2b5e34f74cb91ddd06.
We only opened a test copy. The candidate was the production Forge package
33c808ddf5206f1c5aa8f2f6a801915b8543e3a4d1c1d22cfb7f8adf7fec6c7e.
Forge 47.3.0, Java 17, GeckoLib 4.8.6, real single-player client with
automated inputs. No terrain edits or player save access. Both client and
integrated server exited normally after saving all three dimensions.

| Coordinates | Present on disk beforehand? | Real client F3 debug method after load |
|---|---|---|
| (-224,0,272) | Yes | minecraft:forest |
| (-512,0,48) | Yes | minecraft:lush_caves |
| (64,0,720) | None of the 25 old test-window chunks | riftstrata:corruption |
| (-1088,0,192) | None of the 25 old test-window chunks | riftstrata:crimson |

The native locate command found the last two sites. The loaded-world biome
command, client debug method and saved Anvil palettes agreed at both.
An early pre-load reading at (64,0,720) said plains; after loaded-world
confirmation the same position reported the new biome. Initial framebuffer
images still showed "Waiting for chunk..." instead of the Biome line and
do not count as visual verification. Actual client debug text was recorded;
this is not a human playthrough.

- The two old neighborhoods' 50 FULL chunks each retained their complete
  saved biome palette, original structure starts, pieces and references.
  All five old marker states and the stored generation settings/codec matched.
- Full comparison read 4,915,200 old block positions. Exactly 48 chunks were
  wholly equal; (-33,3) had 19 air→flowing lava changes, and (-30,1) had 12.
  Report the same-version control separately from candidate results.
- Five healthy scripted QA bosses were originally in force-loaded chunk
  (0,191). All had PersistenceRequired=1 and NoAI=1. Candidate retained the
  original King Slime and Moon Lord UUIDs; Destroyer, Brain and adult Wyrm
  were absent throughout all saved Overworld entity region files. The old
  fixture's 100 force tickets were unchanged, Easy difficulty persisted,
  and the world advanced 1,279 ticks within the same night while the player
  was too far away and used spectator mode. These bosses' existing custom
  tick methods remove their root after no eligible target for >90, ≥200
  and >460 ticks respectively. The relevant five entity class files
  were byte-identical in the old and candidate JARs. This is about the
  scripted fixture, not about persistence of a legitimately active natural boss.

Actual Boss activation, duplicate checks, full player route and controlled
runtime performance remain separate; no positive claim is made for them.

## Matched same-version control

A separate copy of that exact same source was reopened using only the original
public 0.12 single JAR. The client followed the same four spectator positions,
using Easy and the original 100 forced chunk tickets. It saved at +1,329 world
ticks (candidate +1,279); both runs remained in the same night. All three
dimensions saved and the client exited normally.

The old-to-old run independently reproduced precisely the same retained King
Slime and Moon Lord UUIDs and missing Brain, adult Wyrm and Destroyer UUIDs.
The 31 lava transitions also matched exactly across the runs, including every
XYZ and each full before/after state and liquid level (19 cells in (-33,3);
12 in (-30,1)). Neither change was unique to the upgrade in this fixture.
The result does not certify arbitrary old worlds, genuine active fights,
or pixel-visible F3 biome labels.
