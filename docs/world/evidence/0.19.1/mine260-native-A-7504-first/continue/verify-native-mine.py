#!/usr/bin/env python3
"""Read-only audit of actual original mine treasure routes and saved player/empty box."""
from pathlib import Path
import argparse,json,io,struct,functools,gzip,zlib,hashlib,re,collections,uuid
a=argparse.ArgumentParser();a.add_argument("runtime",type=Path);a.add_argument("terminal",type=Path);a.add_argument("parser",type=Path);a.add_argument("--mode",choices=["mineA:fresh","mineA:cold","mineA:continue","mineA:continue:cold","mineB","mineB:cold"],required=True);args=a.parse_args()
run=args.runtime.resolve();raw=(run/"native.log").read_text();terminal=args.terminal.read_text();sha=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
site=args.mode.split(":")[0];cold=args.mode.endswith(":cold")
if site=="mineB":root=(-68,-251);barrel=(-1085,-12,-3999);start=(-1080.5,-12,-3990.5);steps=28
elif ":continue" in args.mode:root=(816,1472);barrel=(13073,-12,23549);start=(13082.5,-12,23543.5);steps=34
else:root=(816,1472);barrel=(13073,-12,23549);start=(13081.5,-12,23544.5);steps=30
ns={"io":io,"struct":struct,"gzip":gzip,"zlib":zlib,"lru_cache":functools.lru_cache,"LEVEL":run/"Wild275Synthetic"};t=args.parser.read_text()
exec(t[t.index("def nbt"):t.index("# Geometry proof")],ns)
ch=ns["chunk"]("region",barrel[0]>>4,barrel[2]>>4);box=next(b for b in ch["block_entities"] if (b["x"],b["y"],b["z"])==barrel)
cp=ns["chunk"]("region",*root)
who=str(uuid.UUID(bytes=hashlib.md5(("Loot260-"+site).encode()).digest(),version=3));p=ns["LEVEL"]/"playerdata"/(who+".dat");pl=ns["nbt"](gzip.decompress(p.read_bytes()))
mods={q.name:sha(q) for q in (run/"mods").glob("*.jar")}
fixture="c78788fc1a1f07460c5a71bad05dbd0f459c080e9cb1c10f7d4a657db4815a6a" if ":continue" in args.mode else "219d0044cdf4df6d0b5ff589b0a1f1be70fea4914be7097c226b84f1bebe211d"
assert set(mods.values())=={"7504f7fe19d8858cc70d8f6c0cad4f69af429774e8e202f1670cb16864a319fb",fixture}
dims=sorted({x.split("ThreadedAnvilChunkStorage (",1)[1].split("): All chunks are saved",1)[0] for x in raw.splitlines() if "ThreadedAnvilChunkStorage (" in x and "): All chunks are saved" in x})
assert len(dims)==4 and "All dimensions are saved" in raw and "EXIT 0" in terminal and "LOG_SHA "+sha(run/"native.log") in terminal and "ORIGINAL_DONOR_POST_TREE_UNCHANGED" in terminal
assert "ACTUAL_SITE_LOOT260 END reason=nativeReturn success mode="+args.mode+" " in raw
walk=[x for x in raw.splitlines() if "ACTUAL_ROUTE_STEP" in x]
assert len(walk)==steps and all("onGround=true" in x for x in walk)
assert len([x for x in walk if "reverse=true" in x])==steps//2
assert all(abs(x-y)<.12 for x,y in zip(pl["Pos"],start)) and pl["Health"]>0
assert ch["Status"]=="minecraft:full" and cp["Status"]=="minecraft:full" and cp["structures"]["starts"]["riftstrata:expansion_mine"]["id"]=="riftstrata:expansion_mine"
assert box["Items"]==[] and "LootTable" not in box
assert "NATIVE_MINE_START chunk=["+str(root[0])+", "+str(root[1])+"]" in raw
inv=[i for i in pl["Inventory"] if 0<=int(i["Slot"])<36]; actual=collections.Counter({i["id"].split(":",1)[1]:0 for i in inv})
for i in inv:actual[i["id"].split(":",1)[1]]+=int(i["Count"])
def items(s):
 c=collections.Counter()
 for v in s[1:-1].split(", "):
  if v:n,name=v.split(" ",1);c[name]+=int(n)
 return c
opens=[x for x in raw.splitlines() if "ACTUAL_SITE_LOOT260 OPEN " in x]
if cold:
 assert len(opens)==1 and "first=false table= seed=0 moved=[]" in opens[0] and "COLD_PLAYER_READBACK sameUUID="+who in raw
else:
 assert len(opens)==2 and "first=true table=riftstrata:chests/wilderness/mine" in opens[0] and "first=false table= seed=0 moved=[]" in opens[1]
 seed=int(re.search(r" seed=(-?\d+)",opens[0]).group(1))
 assert seed and (site!="mineB" or seed==1155313135473610121)
 before=items(re.search(r"inventoryBefore=(\[.*?\]) after=",opens[0]).group(1))
 after=items(re.search(r"after=(\[.*?\]) hp=",opens[0]).group(1))
 moved=items(re.search(r"moved=(\[.*?\]) desiredRelic=",opens[0]).group(1))
 assert before+moved==after
 assert all(actual[k]>=n for k,n in moved.items() if k!="bread")
 if site=="mineA":assert "ACTUAL_FRESH_MINE_HANGER" in raw and (":continue" not in args.mode or seed==-4176889077169816803)
result={"scope":"natural old/new mine full chunks and controlled actual native survival movement/loot; no human/GUI claim","mode":args.mode,"mods":mods,"rawSHA":sha(run/"native.log"),"terminalSHA":sha(args.terminal),"dims":dims,"actualSavedMineStart":root,"actualBox":box,"actualPlayerUUID":who,"actualPlayerNBT_SHA":sha(p),"actualPosition":pl["Pos"],"actualHP":pl["Health"],"actualInventory":pl["Inventory"],"actualLamp":actual["miners_lamp"],"actualCorrosionBottle":actual["corrosion_bottle"],"actualGroundedSteps":steps,"normalExit":True}
if not cold:result.update(nativeOriginalLootSeed=seed,actualMoved=dict(moved))
print(json.dumps(result,indent=2))
