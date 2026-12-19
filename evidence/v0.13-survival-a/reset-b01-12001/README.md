# Issue #34 clean-reset cohort b01, seed 12001

Exact A-only candidate QA JAR SHA `ed3a969f2db8fcc9b34824bc66d01ca14667668b8844e6feceaec1bf0008a63b`; external reset agent SHA `987792ca8c631100eab81ae3bf2dea4f2843e92b2da1c36186a0da2e58ca3544`. Old b01 was a separate fixture identity; its rows stay archived and are not included here. This is not the final combined v0.13 JAR.

| Case | Automated outcome | Actual observation |
|---|---|---|
| King Slime × iron | Victory, 439 ticks / 21.456 s | Server kill credit = 1, actual health at end 16.573332/20. |
| Adult Eidolon Wyrm × iron | Player death, 748 ticks / 36.919 s | Potion of Water Breathing actually consumed. Adult Wyrm health 280→258.88 in sampled data, phase 1 only. Native game says Dev was slain by the Wyrm. |
| Moon Lord × Starlight Staff and diamond armor | `root_absent` (unscored), 1806 ticks / 89.925 s | End arena corners loaded, stably grounded; the battle started and both palm eyes broke. Last observations: forehead 70, both palms 0, core HP 170. Dev was slain by Moon Lord. |

The third case illustrates a race: poll returned death count 0; the real death immediately followed; automatic respawn returned Dev to the Overworld, so the next Moon root selector was empty. Later, after the normal save, a read-only parse of the disposable world's scoreboard showed Dev `bdeath=1`, `bkill=0`, `bdamage=312` (raw statistic units). Scoreboard data SHA-256: `0cd6cabd66943f6fdbbfdf88e1de1c7b8aadd8df6f45feb7a98ff9e482165c7b`. This separately confirms an observed player loss, with no core-open or victory claim; it does not replace the immutable CSV result.

Each fight used a fresh server player object with no old loadout residue, read grounded neutral velocity, HP/MP 20 and cooldown zero. The native exit for PID 38460 returned zero and saved all dimensions. No other clients ran. This identity has exactly two automatically scored rows out of the planned 180; the two valid older rows remain historical, and the Moon loss remains disclosed but unscored. No production balance conclusions are warranted.

- [Unmodified results (line endings normalized by Git)](combat-matrix.csv); original Windows SHA-256 `ce306cf3b745e9585b388294b502dfe9584422ade914315dbd4a88b1fc1a9ecb`.
- [Launch receipt](launch.json); SHA-256 `cdd9720732efbfccd89802bcabc79046158033d48753d4658a48655cb0d2fee1`.
- [Selected original server lines](server-excerpt.log); full source log SHA-256 `fdc6ae4a73d788128aef7c3cbf267402bd73e6ec91b183e932184b3f2af84a9c`.
