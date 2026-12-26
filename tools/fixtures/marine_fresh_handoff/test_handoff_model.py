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
assert "getChunkNow(c.x+x,c.z+z)" in settle and "if(actual==null){if(r.stage==Stage.GRAVITY)r.observeGravity(now,false);return new Step(r,false);}" in settle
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
# Gravity expiry is in distinct actual native ticking game ticks, plus
# a true absolute load deadline; duplicate queue visits cannot synthesize
# a quiet interval. Nonresident/unticked or missed observations reset quiet.
assert "QUIET=80,MAX_AGE=1200,MAX_GRAVITY_LIFETIME=6000" in settle
for marker in ("observedTick==now","now!=observedTick+1","if(ticking){activeTicks++;quiet++;}","r.stage==Stage.NEW_CHUNK&&age>MAX_AGE","r.stage==Stage.GRAVITY&&age>MAX_GRAVITY_LIFETIME","r.activeTicks>MAX_AGE","r.quiet<QUIET","RIFTSTRATA_MARINE_GRAVITY_READBACK"):
    assert marker in settle
class Gravity:
    def __init__(self,born=0):self.last=None;self.active=0;self.quiet=0;self.born=born
    def step(self,t,ticking,loaded=True,near=False,exact=True,cancel=False,final_allowed=True,flight=False,adjacent=True,edits=False):
        if t<self.born or t-self.born>6000 or not exact or near or cancel:return "hold"
        ticking=ticking and loaded
        if self.last==t:
            if not ticking:self.quiet=0
        else:
            if self.last is None or t!=self.last+1 or not ticking:self.quiet=0
            self.last=t
            if ticking:self.active+=1;self.quiet+=1
        if self.active>1200:return "hold"
        if not loaded or self.quiet<80 or not final_allowed:return "wait"
        if flight:return "hold"
        if edits and not adjacent:return "wait"
        return "publish"
# Exact old actual City chronology: load/NEW at actor log intervals around
# 2085..2232, expiry ~3281..3419, first near ~3542..3761. Test the actual
# observed elapsed gap bounds without claiming the old ticking predicate.
for dormant in (0,1,1199,1200,1300,1676,2000,5920):
    g=Gravity()
    for t in range(dormant):assert g.step(t,False)=="wait"
    for t in range(dormant,dormant+79):
        assert g.step(t,True)=="wait";assert g.step(t,True)=="wait"
    assert g.step(dormant+79,True)=="publish" and g.active==g.quiet==80;cases+=1
for active in (1,2,79):
    for missing in (False,True):
        for gap in (1,2,8):
            g=Gravity();
            for t in range(active):assert g.step(t,True)=="wait"
            t=active+gap-1;assert g.step(t,False,loaded=not missing)=="wait" and g.quiet==0
            for k in range(t+1,t+80):assert g.step(k,True)=="wait"
            assert g.step(t+80,True)=="publish";cases+=1
for never in (True,False):
    g=Gravity()
    end=1200 if never else 6000
    for t in range(end+1 if not never else end):assert g.step(t,never,final_allowed=False)=="wait"
    assert g.step(end+1 if not never else end,never,final_allowed=False)=="hold";cases+=1
for near,exact,cancel,flight,adjacent,edits in product((False,True),repeat=6):
    g=Gravity()
    for t in range(79):assert g.step(t,True)=="wait"
    result=g.step(79,True,near=near,exact=exact,cancel=cancel,flight=flight,adjacent=adjacent,edits=edits)
    expected="hold" if near or not exact or cancel or flight else "wait" if edits and not adjacent else "publish"
    assert result==expected;cases+=1
# Duplicate visits with status changing within one observed END are
# conservative: the absent/non-ticking observation breaks quiet immediately.
g=Gravity()
assert g.step(0,True)=="wait" and (g.active,g.quiet)==(1,1)
assert g.step(0,True,loaded=False)=="wait" and (g.active,g.quiet)==(1,0)
assert g.step(0,True)=="wait" and (g.active,g.quiet)==(1,0)
for t in range(1,80):assert g.step(t,True)=="wait"
assert g.step(80,True)=="publish" and (g.active,g.quiet)==(81,80);cases+=1
print(f"PASS {cases} bounded source/model scenarios; no actual Forge execution")
