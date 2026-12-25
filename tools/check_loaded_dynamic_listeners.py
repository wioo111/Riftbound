#!/usr/bin/env python3
"""Source and lifecycle model: no native compile or runtime claim."""
from pathlib import Path
ROOT=Path(__file__).resolve().parents[1]/"src/main/java/dev/riftstrata/world"
s=(ROOT/"stealth/LoadedDynamicListener.java").read_text()
assert "extends DynamicGameEventListener<T>" in s
assert "getChunkNow(next.x(),next.z())" in s
assert "actual==registeredChunk&&next.equals(section)&&registry!=null" in s
assert "current.register(listener)" in s and "previous.unregister(listener)" in s
assert "getChunk(" not in s and s.count("getChunkNow(")==1
assert "tracking=false;\n        detach();" in s
expected={"SilentMiner":1,"LamplessWatchman":2,"CorpseDog":1,"LongNightBeast":1}
for f,count in expected.items():
    source=(ROOT/"wildlife"/(f+".java")).read_text()
    assert source.count("private final LoadedDynamicListener<SoundMemory>")==count
    assert source.count(".refresh(server);")==count
    assert "new DynamicGameEventListener<>(" not in source
    assert "new net.minecraft.world.level.gameevent.DynamicGameEventListener<>(" not in source
assert sum(expected.values())==5
# Abstract sequence for one actual native owner. No timing or native receipt claimed.
class Model:
    def __init__(self):self.active=False;self.bound=None;self.registry={};self.events=[]
    def detach(self):
        if self.bound:
            self.registry[self.bound]-=1;self.events.append(("remove",self.bound));self.bound=None
    def refresh(self,section,chunk):
        if not self.active:return
        if chunk is None or section is None:self.detach();return
        wanted=(section,chunk)
        if self.bound==wanted:return
        self.detach();self.bound=wanted
        self.registry[wanted]=self.registry.get(wanted,0)+1;self.events.append(("add",wanted))
    def add(self,section,chunk):self.active=True;self.refresh(section,chunk)
    def remove(self):self.active=False;self.detach()
m=Model()
m.add((1,0,1),None);assert not m.events
m.refresh((1,0,1),"FULL-A");assert m.registry[((1,0,1),"FULL-A")]==1
m.refresh((1,0,1),"FULL-A");assert len(m.events)==1
m.refresh((1,0,1),"FULL-B");assert m.registry[((1,0,1),"FULL-A")]==0 and m.registry[((1,0,1),"FULL-B")]==1
m.refresh((1,1,1),"FULL-B");assert m.registry[((1,0,1),"FULL-B")]==0
m.refresh((1,1,1),None);assert not any(m.registry.values())
m.refresh((2,0,1),"FULL-C");m.remove();m.remove();m.refresh((2,0,1),"FULL-C")
assert not any(m.registry.values()) and len(m.events)==8
print("Loaded native listener SOURCE/abstract lifecycle PASS: five real fields; deferred FULL, move, chunk replacement, unload and remove; real Forge native regression pending")
