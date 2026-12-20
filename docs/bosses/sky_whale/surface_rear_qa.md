# Four Far Rift surfaces and recovery rear feedback

Candidate on frozen main `f0d888b8`. Keeps the #197 dimension admission guard and all combat damage math. The two merged Java blobs match the actual mapped-compiled candidate. The isolated original method harness passes 20 cases on this candidate; the baseline fails at the moss positive control (case 2).

## Native experiment: registered but not run

Install `WhaleSurfaceRearFixture.java` as a test-only source in a private mapped Forge 47.3.0 sandbox. Use an empty structure GameTest template named `riftstrata:polish_synthetic_empty` and Java 17. Do not package this test class in a player JAR. The candidate and original control share the same fixture, resources and #197 logic; only SkyWhale.java and SkyWhaleContent.java differ.

1. On the registered Far Rift server, each original terrain surface must admit a complete 7×7 platform. Missing corner, second-block obstruction, sand, lower build limit and unloaded chunk must be rejected. A rejected unloaded probe must leave the chunk unloaded.
2. On the generated, unmodified seed-0 terrain, identify the four biome surface materials within preregistered search bounds. Record the coordinate of a naturally valid 7×7 if found. A missing biome/material fails this observation; a missing flat site remains explicitly unverified, not a search-integrity check.
3. A real recovering rear hit must drop HP more than the same front hit and produce one native amethyst chime at the whale. A front, below-weak-point, closed-window, or rejected hit must not play the chime. The server test observes a sound event; it does not observe client particle delivery or a human survival run.

Until native runs and independent review: keep this Draft. This does not close the full natural summon, retreat, reward/retry, performance or client audiovisual checklist in #64.