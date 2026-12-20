# Mine north-side aperture: fixed-point diagnostic

This branch keeps the production structure-set placement disabled. The optional side piece never replaces the original entrance. It binds a two-wide opening to the original mine_0 template, local x=18/z=14–15; one fresh chunk and one verified structure owner are required. It confirms both dry approaches and the original frame before removing four template bricks. It does not write to the surrounding cave.

The isolated Forge 47.3.0 server used Java 21 for this diagnostic, with Java 17-targeted classes. The test used seed 12001, a local diagnostic datapack, and 12 FULL chunks around the fixed start. Comparison to the same-seed frozen control: four doorway brick states became air; all 192 checked exterior, wet, frame and interior control cells matched. The northern supported dry component measured 50 cells to a distance of 13 blocks within the frozen area; this is not a route to the surface. Dedicated-server stop and subsequent cold save both completed. Tested single JAR also included the independent #242 changes; the draft's files are intentionally outside this branch.

Private paired diagnostic, not a release, not a graphical-client or human-walk result. Remaining: Java 17 official client, player traversal both ways, suitable additional seeds and unchanged older worlds, and approval to enable natural placement. No broad seed search was run.

## Regression follow-up

- Exact R7 single JAR: `6d284b899ec31fec6d7e24a8d7a3a7e7c0656fddf37f7d70eeeb352ae64f2e21`. In a separate fresh, fixed seed 948123 fixture, 9 FULL chunks, the six supported dry route columns, original two levers, iron gate and loot barrel persisted; all four dimensions saved and server exited normally. This is Java 21 dedicated-server diagnostic evidence only.
- Both exact changed source files compiled on Windows with Zulu JDK 17 (`--release 17`, pinned locally available mapped Forge/classpath) in an isolated output directory. This checks Java 17 compiler compatibility, not the installed Forge graphical client.
