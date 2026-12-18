# Issue #34 official v5: recovery batch b02, seed 12001

The fixed Issue #34 candidate is the A-only overlay `ed3a969f2db8fcc9b34824bc66d01ca14667668b8844e6feceaec1bf0008a63b`, not the final v0.13 combined package. Minecraft 1.20.1 / Forge 47.3.0 / Java 17.0.21.1; exact external agent and five driver files are in [the launch receipt](launch.json).

| Boss | Kit | Result | Server ticks | Wall seconds |
|---|---|---|---:|---:|
| Moon Lord | diamond armor + Starlight Staff | Player death | 1827 | 90.930 |
| Froststone Guardian | iron | Player death | 418 | 20.439 |
| Froststone Guardian | diamond | Victory | 744 | 36.766 |
| Froststone Guardian | enchanted diamond | Victory | 591 | 29.001 |
| Froststone Guardian | netherite | Victory | 668 | 32.908 |
| Froststone Guardian | mod melee | Victory | 669 | 32.927 |
| Froststone Guardian | mod magic | Player death | 771 | 38.071 |

Exactly seven automatically scored rows, four wins and three losses, in seed 12001 only. This is 7/180 in v5, and 7/60 on this seed. No earlier v4, reset, or pilot row was pooled. Every combat had the actual 20/20 HP and MP, grounded neutral movement, no stale attribution, and zero active cooldown gate in the raw log.

In Moon, both palm eyes reached zero; last forehead observation was 70 and core health 170. The core was not opened in this run. The root became unselectable after the actual death; the recheck read server tick 2569 with death score 1, kill score 0, and the same-fight native log line naming Dev and Moon Lord. The Diamond Guardian win exercised all three different post-disappearance server tick checks (4213/4239/4266; each death 0, kill 1).

The disconnected b01 attempt remains `interrupted_unknown` and unscored with its original log name, ending offset 39869, original log SHA-256 `559f6500b72399a923bab6841787be93812ffea7a0e85a37145cea5c9ea1bbe2`. Recovery created a new attempt (2), and appended subsequent cases in the same pinned journal. It never reused the old attempt or log. The ordinary hidden supervisor finished seven cases and the sole Forge process 47700 exited 0 after all three dimensions saved at 15:37:31 local. No changes to production balance were made.

Original b02 log SHA-256 `e7756add515aabc454538b73d54fc07aa692a389da8fce407061f81de14057de`; original Windows CSV SHA-256 `ea7ad9a040b13e7adb3bb1bec6db4f8b95c3de2ffc1ed9e0b5eaf8bcc14ac855` (repository line endings may normalize); launch receipt SHA-256 `5675950b0ef33853dba6eabb00ecdee58f31d162c3b89be711b103b1c7e49ca2`; normal supervisor finish receipt SHA-256 `0486491ec56d8d5a22690e76f27161900fb2196a6f39475dfa18fcf41942c13e`. Selected original server lines are included rather than system-specific initialization logs. This small batch is not evidence for final tuning, natural discovery, or human difficulty.
