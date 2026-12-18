# Isolated real Forge pilot: King Slime × full iron

One pilot attempt, seed 12001, Normal survival, test player Dev. This run is excluded from the official 180-case matrix. Command-created 31×31 arena at Y120; commands set fixed gear and spawned the boss. During combat, only the external test client drove normal in-game movement and attacks. No command applied damage, healed, or moved the player during the fight.

The start gate read 20/20 HP, 20/20 MP, zero permanent crystals, zero active item cooldowns, food 20 and air 300. The client launched with Minecraft 1.20.1 / Forge 47.3.0 / Java 17.0.21.1 and the exact checked QA artifacts in the [launch receipt](launch.json). This was the 0.12.0 A-branch resource-overlay QA package, not the final v0.13 release.

The server credited one King Slime kill and the inventory contained one Gel Hopper. The controller recorded 29 attack inputs, zero spell/food inputs. HP ended at 18.66/20; the vanilla damage-taken score was 114 units and is reported independently of net HP. Mana remained 20/20. Iron sword used 26 durability and each iron armor piece used 6; all eight bread remained. The independently sampled clocks recorded 437 server ticks (841→1278) and 21.422 wall seconds, roughly consistent with 20 TPS; the measurement windows differ slightly and do not prove long-duration performance.

The client quit with exit code 0; all three dimensions were saved. Only one client and one attempt ran. This confirms the automation harness can execute and durably record a genuine win; it neither shows that players can naturally discover or summon the boss without commands nor supports retuning on its own.

- [CSV pilot receipt](combat-pilot.csv); repository LF SHA-256 `a48fb20a440f8ef801bf492834d5be9ba352d237e733cb4fd3666a28b34f0b29` / original Windows CRLF SHA-256 `454adb8382619b98fa2fbe3cf47c72b9663a6d16f9a99a23db3120ff6c63d7bf`.
- [Sanitized raw log excerpt](server-excerpt.log). Source full log SHA-256 `78680794f8166c76e06e767303062e23078fd6bf4ceb7094c27e7f7109a6bed1`.
- [Launch identity](launch.json); SHA-256 `2a0a40dc9befa27cc9d015518f9a66e5e9d82897b4314cf1117f559180dc128a`.
