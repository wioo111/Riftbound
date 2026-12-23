# Exact 470e unified candidate / both private fixtures
From the Dot cloud workspace root:

```bash
eval "$(python -B qa-farrift63-route-worker/pinned470.py --shell)"
```

This reads hashes and all archive members. The pinned loaded production A is exact 470e92; its mapped archive is bdc172ed. Compared to historical f77d: all 64 pertinent assets/classes match, exactly 5 Wayfinding classes and 3 Overworld Long Night village NBTs differ. Those are distinct from the Far Rift village. All paths below are private fixtures; no package is a release. The unchanged original Brain observer is retained as BrainWatch.original.java.txt.

**After an exclusive approved light build:** `bash qa-presence-brain-observer-253/build.sh "$EXACT" "$SHA" --confirmed-light-slot` makes B with only BrainRenderer.class swapped and one identical observer for A/B. Use frozen clone procedure in GUI.md; stock A unchanged, stock plus the private observer as separate QA-only mod, then B plus same private observer. Conditions and captures remain matched.

Additional observer witness: bit 2 case after natural phase3, HARD, distance=true, root=false; required `geom_mask & 2`, `loaded_mask & 2`, `!(blocked_mask & 2)`, `echo_mask & 2`. A renderer false, B renderer true, native visible echo frame. For invalid obstruction assert geometrically visible and loaded but blocked, no other eligible echo and renderer=false. For unloaded assert geometrically visible yet not loaded, exclude other candidates, no clipping claim unless realized. Null masks in non-HARD/non-WINDUP show phase exclusion, not a chunk proof. Observer does no collision query for an unloaded region. Verify photo/video and exact printed phase separately.

**After independent light slot:** `bash qa-farrift63-route-worker/build.sh "$EXACT" "$SHA" --confirmed-light-slot`. Exact runner examples (separate serial native slot):
```bash
FIX_SHA=$(sha256sum qa-farrift63-route-worker/build/NEVER-SHIP-FarRift63.jar | cut -d ' ' -f1)
python -B qa-farrift63-route-worker/run.py lost_shipyard --jar "$EXACT" --sha "$SHA" --fixture-sha "$FIX_SHA" --port <approved-free-port> --run-id pinned470 --confirmed-slot
python -B qa-farrift63-route-worker/run.py suspended_village --jar "$EXACT" --sha "$SHA" --fixture-sha "$FIX_SHA" --port <approved-free-port> --run-id pinned470 --confirmed-slot
```

Both `--verify` donor tests passed with no JVM. #63 source/runner and #253 product overlay are unchanged; compilation/actual gameplay still pending.
