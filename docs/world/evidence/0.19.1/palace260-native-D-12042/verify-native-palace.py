#!/usr/bin/env python3
"""Read-only audit of actual native warm/cold palace routes. Does not launch game."""
from pathlib import Path
import argparse,json,io,struct,functools,gzip,zlib,hashlib,re,collections
a=argparse.ArgumentParser()
a.add_argument("runtime",type=Path)
a.add_argument("terminal",type=Path)
a.add_argument("parser",type=Path,help="original read-only Anvil parser source")
a.add_argument("--mode",choices=["palace-fresh-A","palace-fresh-B","palace-fresh-A:cold","palace-fresh-B:cold","palace-fresh-C","palace-fresh-D","palace-fresh-C:cold","palace-fresh-D:cold","palace-old-opened"],required=True)
args=a.parse_args()
run=args.runtime.resolve();raw=(run/"native.log").read_text();terminal=args.terminal.read_text()
sha=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
mode=args.mode;fresh=mode.startswith("palace-fresh");cold=mode.endswith(":cold")
base=mode.split(":")[0]
assert ("mode="+mode+" ") in raw
if base=="palace-fresh-A":root=(-202,138);barrel=(-3243,42,2226);surface=(-3222,63,2229);oldRegion="r.-7.4.mca"
elif base=="palace-fresh-B":root=(-31,-240);barrel=(-498,44,-3851);surface=(-501,63,-3830);oldRegion="r.-1.-8.mca"
elif base=="palace-fresh-C":root=(-201,214);barrel=(-3227,43,3442);surface=(-3206,63,3437);oldRegion="r.-7.6.mca"
elif base=="palace-fresh-D":root=(-65,-202);barrel=(-1013,42,-3234);surface=(-1034,63,-3229);oldRegion="r.-3.-7.mca"
else:root=(-168,-154);barrel=(-2699,49,-2446);surface=(-2678,63,-2443);oldRegion=None
ns={"io":io,"struct":struct,"gzip":gzip,"zlib":zlib,"lru_cache":functools.lru_cache,"LEVEL":run/"Wild275Synthetic"}
t=args.parser.read_text()
exec(t[t.index("def nbt"):t.index("# Geometry proof")],ns)
c=ns["chunk"]("region",barrel[0]>>4,barrel[2]>>4)
box=next(b for b in c["block_entities"] if (b["x"],b["y"],b["z"])==barrel)
cp=ns["chunk"]("region",*root)
p=ns["LEVEL"]/"playerdata/6b458fee-ded2-4a59-80be-c3617df4e275.dat"
pl=ns["nbt"](gzip.decompress(p.read_bytes()))
dims=sorted({x.split("ThreadedAnvilChunkStorage (",1)[1].split("): All chunks are saved",1)[0] for x in raw.splitlines() if "ThreadedAnvilChunkStorage (" in x and "): All chunks are saved" in x})
ends=[x for x in raw.splitlines() if "PALACE_NATIVE_ROUTE_END" in x]
assert len(ends)==1 and "completedLegs=5" in ends[0] and "hp=20.0" in ends[0]
minAir=int(re.search(r"minAir=(\d+)",ends[0]).group(1))
mods={q.name:sha(q) for q in (run/"mods").glob("*.jar")}
fixture="462080c5f2263aaeed1f05b78509ac559a63d931aa0f40561925c2116175095b" if base in ("palace-fresh-C","palace-fresh-D") else "be937159b5e173484a28bfdc5d5911190b8ab69ad6f5bc9d72cd0dde820c0b27"
assert set(mods.values())=={"12042c9763970c7010fe7d2fe923329f1ea45f0f7e8703c567d734a3ce7c749b",fixture}
assert len(dims)==4 and "All dimensions are saved" in raw and "Stopping server" in raw and "EXIT 0" in terminal and "LOG_SHA "+sha(run/"native.log") in terminal
assert len([l for l in raw.splitlines() if "PALACE_NATIVE_LEG_RESULT" in l])==5 and 5<=minAir<295 and pl["Health"]==20 and pl["Air"]==300 and tuple(int(v//1) for v in pl["Pos"])==surface
assert c["Status"]=="minecraft:full" and cp["Status"]=="minecraft:full" and cp["structures"]["starts"]["riftstrata:expansion_sunken_palace"]["id"]=="riftstrata:expansion_sunken_palace"
assert not box["Items"] and "LootTable" not in box and "PALACE_ACTUAL_REOPEN_EMPTY" in raw
inv=[i for i in pl["Inventory"] if 0<=int(i["Slot"])<36]
itemHeart=any(i["id"]=="riftstrata:drowned_heart" for i in inv)
if cold:
 assert "PALACE_COLD_ACTUAL_PLAYER_READBACK uuid="+p.stem in raw and "PALACE_COLD_ACTUAL_EMPTY_BEFORE_USE" in raw and "nativeColdReturnedEmptyCacheNoRefill" in ends[0] and "ACTUAL_WARM_END_COLD_SOURCE_INVENTORY" in terminal
else:
 x=next(l for l in raw.splitlines() if "PALACE_NATIVE_LOOT" in l)
 if fresh:assert "originalTable=riftstrata:chests/wilderness/palace" in x
 seed=int(re.search(r"originalSeed=(-?\d+)",x).group(1))
 if fresh:assert seed!=0
 transferred=collections.Counter()
 for i in re.search(r"transfer=(\[.*?\]) desiredHeart=",x).group(1)[1:-1].split(", "):
  n,name=i.split(" ",1);transferred[name]+=int(n)
 actual=collections.Counter()
 for i in inv:actual[i["id"].split(":",1)[1]]+=int(i["Count"])
 assert transferred==actual
 assert ("desiredHeart=true" in x)==itemHeart
result={"mode":mode,"scope":"natural generated/saved geometry and controlled actual survival swim, no human/client claim","mods":mods,"rawSHA":sha(run/"native.log"),"terminalSHA":sha(args.terminal),"savedDimensions":dims,"actualSavedStructureChunk":root,"actualSavedBarrel":box,"actualPlayerUUID":p.stem,"actualPlayerNBT_SHA":sha(p),"actualPlayerPosition":pl["Pos"],"actualPlayerHealth":pl["Health"],"actualAir":pl["Air"],"actualInventory":inv,"actualHeart":itemHeart,"minAir":minAir,"rawEnd":ends[0],"normalExit":True,"passNativeRouteAndPersistence":True}
if not cold:result["nativeOriginalLootSeed"]=seed
print(json.dumps(result,indent=2))
