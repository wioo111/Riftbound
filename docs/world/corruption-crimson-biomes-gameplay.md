# 0.13 cave interactions and client restart

Tested on production Forge package
33c808ddf5206f1c5aa8f2f6a801915b8543e3a4d1c1d22cfb7f8adf7fec6c7e,
normal seed 12001. A disposable copy of the actual naturally generated
world was opened and later reopened in the Forge client. The two processes
ran serially, saved all three dimensions and exited 0. QA key presses invoked
native Minecraft forward and use input. Nothing was placed by a structure
command. This is automated reproduction, not unguided player discovery.

## Crimson hall route

From one scripted positioning at (-533.5,-30,27.5), a normal survival player
walked by native forward input to (-526.5963,-30,27.5) and back to
(-533.5,-30,27.5). This covers a short hallway-to-hall segment in both
directions. There was no intermediate teleport, creative flight, modified terrain
or status effect. It does not cover the full climb from surface or the eastern
shaft seen waterlogged in the separate 948123 fixture.

## Eater seal: live use, save, restart, retry passed

Two native use inputs at the real seal (-211,49,257) produced exactly one
Eater root [604671078,1543913782,-2133266505,-833919353] and the stored block
changed to spent=true. No summon command or boss item was used. On the same
world's next launch the live root had the same UUID. Another native use
left it unchanged and the real seal still tested spent=true. This did not
test killing, loot, or false seal production rejection again.

## Crimson Brain: summon and duplicate consumption passed; initial live restart incomplete

In the real dry hall at (-527,-30,33), the fixture gave the player two
ordinary bloody spines. Two real use inputs produced exactly one root
[1804618762,-1363063483,-1665621114,-1872624679]. Item count was two before
and one after, confirming only one consumed item; this did not test crafting
the spine in this run.

The initial live query after joining the same save found no Brain. A later
query was launched after the player had already moved to the Eater seal, so
it cannot establish an absent nearby loaded boss. This first attempt did not establish live persistence or post-reload use.
Read-only inspection of the final Anvil entity regions after the second
fully saved exit did find the original root UUID, in Overworld chunk (-33,2)
at approximately (-525.353,-29.867,36.085), with 148 health and 16 persisted
guard entities. The save preserved the root. A follow-up must wait in the
hall for local entity visibility before checking the original UUID, the
remaining item, and another actual use.

## F3 screenshot scope

The second run captured a real Forge desktop framebuffer at 1120×700
showing a readable Biome: riftstrata:corruption at block (-224,0,272);
PNG SHA-256 bcc41e9b58862817914aec1441a3fac124ab8f6c4a0aaa6a9e0905d1575372cb.
The screenshot was visually checked. The separate Crimson screenshot did
not complete because the capture driver read an asynchronous PNG too early
and exited this stage after Corruption. The earlier client debug and
saved biome proof stand. The focused follow-up below captured the missing PNG.
This is not a performance benchmark.

## Focused follow-up: live Crimson reload and real framebuffer passed

The same test world and same production JAR were reopened again. The fixture
remained in the real hall in survival and waited for the actual nearby loaded
entity instead of leaving after the first query. The first-spawn UUID
[1804618762,-1363063483,-1665621114,-1872624679] resolved unchanged.
After another real use input there was still only one Brain with that UUID;
the same single remaining bloody spine was still in hand. The previous
early/too-distant unsuccessful queries remain recorded above.

After this interaction, a spectator-mode shot of the actual Forge F3
renderer showed a readable Biome: riftstrata:crimson at (-527,-30,33), the
Brain of Cthulhu bar, and the actual target entity. The 1120×700 PNG was
visually inspected. SHA-256 2f5453b2b01fdef45b2b9307cdeb6f6efe260e580ae076a8e102212ba1d0acf6.
The client/integrated server saved all dimensions and exited 0. This supports
a real reload/no-duplicate interaction at this site; no full fight, crafting,
or human unguided route was tested.
