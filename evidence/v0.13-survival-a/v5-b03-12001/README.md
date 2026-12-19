# Issue #34 official v5 b03: Rift Ray, seed 12001

This is a continuation of the same candidate overlay, the same five driver files and external agent, and the same seed 12001 durable journal used in b02. The startup uses a distinct raw log. There was one isolated Forge client and one driver invocation across the six cases.

| Kit | Observed result | Server ticks |
|---|---|---:|
| Iron | Policy timeout; neither side was observed dead | 935 |
| Diamond | Victory | 822 |
| Enchanted diamond | Victory | 588 |
| Netherite | Policy timeout; neither side was observed dead | 937 |
| Mod melee | Victory | 745 |
| Mod magic | Policy timeout; neither side was observed dead | 938 |

The 900-tick budget was fixed. Actual logged elapsed server ticks include polling and termination overhead, which accounts for the three recorded values slightly beyond 900. Three wins had authoritative boss kill credit. Those three timeouts are valid censored policy outcomes, not player deaths or evidence of invulnerability. The b03 six cases add to 13/180 v5, with cumulative 7 wins, 3 losses, and 3 policy timeouts. The old interruption remains present and unscored. Older driver identities are not pooled. These singleton runs do not justify a balance change.

The new Forge process 3896 and ordinary supervisor 43812 both exited; exit code 0, and the log records all three dimensions saved at 15:45:27 local. Original b03 full log SHA-256 `84acb810af1181e269a65e41177325031b688f4ebaddf772d42a4f809fb9d000`; launch receipt SHA-256 `5cd2d239a87ff4dea0300ef43ede1c1bdd543f5a9fb19cf7e6ebbff15fcfb7d5`; original Windows CSV SHA-256 `dc838869cde876c26d4f3111321ef298c323baa20de83af532ef17ad900aea6e` (Git normalizes line endings). The project CSV in this evidence directory is the actual cumulative matrix snapshot, not a newly recalculated results table. No production code changed.
