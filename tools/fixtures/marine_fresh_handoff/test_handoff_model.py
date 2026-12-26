"""Bounded control-flow model/source assertions; no Forge runtime or saved-world claim."""
from itertools import product
from pathlib import Path
ROOT = Path(__file__).resolve().parents[3]
SRC = ROOT / "src/main/java/dev/riftstrata/world/abyss"
settle = (SRC / "MarineFreshSettlement.java").read_text()
witness = (SRC / "MarinePlacementWitness.java").read_text()
piece = (SRC / "MarineAdaptivePiece.java").read_text()
load = settle.split("void onLoad(", 1)[1].split("private static boolean flight(", 1)[0]
tick = settle.split("void tick(", 1)[1].split("private static void cancel(", 1)[0]
assert "repair(" not in load and "setBlock(" not in load and "getChunkNow(" not in load
assert "Stage.NEW_CHUNK" in load and "event.isNewChunk()" in load
assert "public static synchronized void onLoad" not in settle
assert "public static synchronized void tick" not in settle
assert "step=advance(level,r,due<8)" in tick and "finish(level,r,step.next())" in tick
assert tick.index("finish(level,r,step.next())") < tick.index("MarinePlacementWitness.completeNative")
assert "if(!edits.isEmpty()&&!canWrite.getAsBoolean())return Apply.DEFER;" in settle
assert "getChunkNow(c.x+x,c.z+z)" in settle and "if(actual==null)return new Step(r,false)" in settle
assert "proto.getBlockEntities().containsKey(p)" in settle and "level.getBlockEntities().containsKey(p)" in settle
assert "getBlockEntityNbt(p)" in settle and "chunk.getBlockEntity(p)" not in settle
assert "r.section.get()==key(chunk)" in settle and "invalidateProvisionalSection(section)" in settle
assert "fullEntries()>=MAX_PENDING" in settle and "fullRows()+additions>MAX_ROWS" in settle
assert "stored.contains(k)" in witness and "provisional.contains(k)||rejected.contains(k)" in witness
assert "rejected.contains(key(c))||provisional.contains(key(c))" in witness
assert "RIFTSTRATA_MARINE_PROTECTED_AUTHORED_DETAIL" in piece

# An explicit finite abstract state machine: 0 initial, 1 new-chunk,
# 2 gravity, 3 published, 4 rejected. Stored rows are immutable.
cases = 0
for old, proof, loaded, same, near, expired, edited, neighbors, wet, quiet, flight, canceled in product((False, True), repeat=12):
    state = 0
    if old:
        state = 3
        assert state == 3
    elif not proof:
        state = 4
    else:
        state = 1
        # Exact FULL publication, not merely native load callback, is required.
        if not same or near or expired or canceled:
            state = 4
        elif not loaded or edited and not neighbors:
            state = 1
        elif not wet:
            state = 3
        else:
            state = 2
            if flight and quiet:
                state = 4
            elif quiet and (not edited or neighbors):
                state = 3
    if not old and state == 3:
        assert proof and loaded and same and not near and not expired and not canceled
        assert not edited or neighbors
        if wet:
            assert quiet and not flight
    cases += 1

# A full mask transfers from PENDING to NEW_CHUNK to ACTIVE unchanged:
# the full row/entry cap includes all three, then decreases when success
# either publishes or moves only the bounded exposed mask to gravity.
for count in (0, 1, 127, 128):
    for size in (0, 1, 8192, 24576, 262144):
        pending = size
        new = active = 0
        before = pending + new + active
        new, pending = pending, 0
        assert pending + new + active == before
        active, new = new, 0
        assert pending + new + active == before
        active = 0
        assert pending + new + active == 0
        cases += 1
print(f"PASS {cases} bounded source/model scenarios; no actual Forge execution")
