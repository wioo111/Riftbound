"""Build scoped #260 loot routes around exact naturally referenced templates.

Only freshly generated containers point to the new tables. This does not modify
vanilla loot tables, write to saves, listen on a tick event, or change any
structure placement. Integration supplies the verified item registry and runs
this tool after the individual world/authorship generators.
"""
from argparse import ArgumentParser
from dataclasses import dataclass
from hashlib import sha256
from pathlib import Path
from struct import pack
import gzip
import io
import json
import re

PREFIX = "riftstrata:chests/wilderness/"
WORLD = Path("src/main/resources/data/riftstrata")

@dataclass(frozen=True)
class Cache:
    key: str
    structure: str
    templates: tuple[str, ...]
    previous: str
    relic: str
    extras: tuple[str, ...] = ()

def ancient(key):
    return tuple(f"ancient/{key}_{i}" for i in (0,1))

def d(key):
    return f"riftstrata:chests/wild_badlands/{key}"

CACHES = (
    Cache("iron_cells","expansion_prison",ancient("expansion_prison"),"minecraft:chests/stronghold_corridor","iron_coffin_nail",("nightwatch_crossbow","armor_piercing_arrow")),
    Cache("mine","expansion_mine",ancient("expansion_mine"),"minecraft:chests/abandoned_mineshaft","miners_lamp",("deep_well_staff","corrosion_bottle")),
    Cache("palace","expansion_sunken_palace",ancient("expansion_sunken_palace"),"minecraft:chests/shipwreck_treasure","drowned_heart",("nameless_dagger",)),
    Cache("library","shallow_library",ancient("library_courtyard"),"minecraft:chests/stronghold_library","blind_eye",("silverlight_arrow",)),
    Cache("altar","expansion_corrupt_altar",ancient("expansion_corrupt_altar"),"minecraft:chests/ruined_portal","blood_rosary"),
    Cache("whale","far_rift/sites/whale_skeleton",("far_rift/sites/whale_skeleton","far_rift/sites/whale_skeleton_compact"),"minecraft:chests/shipwreck_supply","rift_featherbone"),
    Cache("court","far_rift/sites/collapsed_palace",("far_rift/sites/collapsed_palace",),"minecraft:chests/stronghold_corridor","old_king_seal",("ash_oath_sword",)),
    Cache("star","far_rift/sites/starlit_observatory",("far_rift/sites/starlit_observatory",),"minecraft:chests/shipwreck_map","star_fragment"),
    Cache("grave","wild_badlands_settlement",("wild_badlands/settlement_compact",),d("grave"),"ash_pocket_watch",("gravedigger_shovel",)),
    Cache("hunter","wild_badlands_settlement",("wild_badlands/settlement_compact",),d("hunter"),"hunter_finger",("pale_hunter_bow",)),
    Cache("tower","wild_badlands_settlement",("wild_badlands/settlement_compact",),d("tower"),"silent_copper_bell",("funeral_bell_axe","ringing_arrow")),
    Cache("chapel","wild_badlands_settlement",("wild_badlands/settlement_compact",),d("chapel"),"hollow_mask",("holy_salt_bottle",)),
)
# Same reward in either naturally selected observatory variant. Keep both items
# that were fixed in the compact barrel; no vanilla table had been assigned.
COMPACT = "far_rift/sites/starlit_observatory_compact"
COMPACT_ITEMS = ("minecraft:compass","minecraft:spyglass")
ITEMS = {f"riftstrata:{item}" for c in CACHES for item in (c.relic,*c.extras)}

def btext(value):
    raw=value.encode()
    return pack(">H",len(raw))+raw

def string_tag(name,value):
    return b"\x08"+btext(name)+btext(value)

def parse_spans(src):
    """Read NBT with exact byte ranges for each value; do not mutate unknown data."""
    pos=0
    def read(k):
        nonlocal pos
        start=pos
        pos+=k
        if pos>len(src) or k<0: raise ValueError("truncated NBT")
        return src[start:pos]
    def unsigned(size):
        return int.from_bytes(read(size),"big",signed=False)
    def string():
        return read(unsigned(2)).decode("utf-8")
    def item(t):
        if 1<=t<=6:return read((1,2,4,8,4,8)[t-1])
        if t==8:return string()
        if t in (7,11,12):return read(unsigned(4)*{7:1,11:4,12:8}[t])
        if t==9:
            typ,n=unsigned(1),unsigned(4)
            if n>len(src):raise ValueError("invalid NBT list size")
            return [item(typ) for _ in range(n)]
        if t==10:
            data={}
            while True:
                begin=pos
                kind=unsigned(1)
                if not kind:return data
                key=string()
                val=item(kind)
                if key in data:raise ValueError(f"duplicate NBT key: {key}")
                data[key]=(kind,val,begin,pos)
        raise ValueError(f"unknown NBT type: {t}")
    assert unsigned(1)==10
    string()
    root=item(10)
    if pos!=len(src):raise ValueError("unexpected trailing NBT bytes")
    return root

def barrels(raw):
    for block in parse_spans(raw)["blocks"][1]:
        node=block.get("nbt", (None,{},None,None))[1]
        if node.get("id",(None,None))[1] in {"minecraft:barrel","minecraft:chest"}:
            yield node

def rewrite(data, old, new, *, fixed=False):
    raw=gzip.decompress(data)
    tagged=list(barrels(raw))
    already=[b for b in tagged if b.get("LootTable",(None,None))[1]==new]
    tagged=[b for b in tagged if b.get("LootTable",(None,None))[1]==old]
    if fixed:
        tagged=[b for b in tagged if tuple(i["id"][1] for i in b.get("Items",(None,[]))[1])==COMPACT_ITEMS]
    if len(already)==1 and not tagged:
        return data
    if len(tagged)!=1 or already:
        raise ValueError(f"expected exactly one owned container replacing {old!r} with {new}: matches={len(tagged)}, already={len(already)}")
    entry=tagged[0]["Items" if fixed else "LootTable"]
    out=raw[:entry[2]]+string_tag("LootTable",new)+raw[entry[3]:]
    assert sum(b.get("LootTable",(None,None))[1]==new for b in barrels(out))==1
    fp=io.BytesIO()
    with gzip.GzipFile(fileobj=fp,mode="wb",mtime=0,filename="") as gz:
        gz.write(out)
    return fp.getvalue()

def guaranteed(entry):
    return {"rolls":1,"entries":[entry]}

def chance(item, *, weight, count=1):
    found={"type":"minecraft:item","name":item,"weight":weight}
    if count>1:
        found["functions"]=[{"function":"minecraft:set_count","count":{"min":1,"max":count}}]
    return {"rolls":1,"entries":[found,{"type":"minecraft:empty","weight":5-weight}]}

def pools(cache, fixed=False):
    vanilla = [guaranteed({"type":"minecraft:item","name":item}) for item in COMPACT_ITEMS] if fixed else [
        guaranteed({"type":"minecraft:loot_table","name":cache.previous})]
    badlands = cache.structure == "wild_badlands_settlement"
    relic = chance("riftstrata:"+cache.relic,weight=3) if badlands else guaranteed({
        "type":"minecraft:item","name":"riftstrata:"+cache.relic,
        "functions":[{"function":"minecraft:set_count","count":1}]})
    return vanilla+[relic]+[
        chance("riftstrata:"+e,weight=2 if badlands else 3,count=4 if e.endswith("_arrow") else 1) for e in cache.extras]

def save_table(outs,path,cache,fixed=False):
    # #289 owns the named record roll in both observatory tables. Rebuilding
    # #260 alone must not erase it; the full resource pipeline adds it again
    # later but individual generator runs also have to preserve released loot.
    # All #260 pools are unnamed. Reject an unknown named overlay instead of
    # silently losing or adopting another module's unreviewed reward.
    extra=[]
    if path.is_file():
        existing=json.loads(path.read_text(encoding="utf-8"))
        named=[pool for pool in existing["pools"] if "name" in pool]
        if named:
            approved={"rolls":1,"name":"riftstrata_crafts_record_stars_fall",
                      "conditions":[{"condition":"minecraft:random_chance","chance":0.15}],
                      "entries":[{"type":"minecraft:item","name":"riftstrata:record_stars_fall"}]}
            if cache.key!="star" or named!=[approved]:
                raise ValueError(f"Unexpected named loot overlay, refusing to overwrite: {path}")
            extra=named
    outs[path]=(json.dumps({"type":"minecraft:chest","pools":pools(cache,fixed)+extra},indent=2)+"\n").encode()

def build(root, allow_future):
    outs={}
    result=[]
    for cache in CACHES:
        structure=root/"worldgen/structure"/(cache.structure+".json")
        if not structure.is_file():
            if allow_future and cache.structure=="wild_badlands_settlement":continue
            raise ValueError(f"Missing live structure: {structure}")
        for template in cache.templates:
            path=root/"structures"/(template+".nbt")
            data=outs[path] if path in outs else path.read_bytes()
            outs[path]=rewrite(data,cache.previous,PREFIX+cache.key)
        save_table(outs,root/"loot_tables/chests/wilderness"/(cache.key+".json"),cache)
        result.append(cache.key)
    star=next(c for c in CACHES if c.key=="star")
    comp=root/"structures"/(COMPACT+".nbt")
    outs[comp]=rewrite(comp.read_bytes(),None,PREFIX+"star_compact",fixed=True)
    save_table(outs,root/"loot_tables/chests/wilderness/star_compact.json",star,True)
    assert len(ITEMS)==24 and len(result) in {8,12}
    return outs,result

if __name__=="__main__":
    cli=ArgumentParser(description=__doc__)
    cli.add_argument("--root",type=Path,default=WORLD)
    cli.add_argument("--apply",action="store_true")
    cli.add_argument("--verified-ids",type=Path,help="JSON list containing exact namespaced IDs from the integrated Java registry")
    cli.add_argument("--preflight-before-badlands",action="store_true")
    a=cli.parse_args()
    if a.apply:
        if not a.verified_ids:cli.error("--apply requires verified integrated registry evidence")
        actual=set(json.loads(a.verified_ids.read_text(encoding="utf-8")))
        if ITEMS-actual:cli.error("Unregistered items: "+", ".join(sorted(ITEMS-actual)))
        if a.preflight_before_badlands:cli.error("Cannot apply incomplete routes")
    out,caches=build(a.root, a.preflight_before_badlands)
    assert out==build(a.root,a.preflight_before_badlands)[0]
    for path,data in sorted(out.items()):
        if a.apply:
            path.parent.mkdir(parents=True,exist_ok=True)
            path.write_bytes(data)
        print(f"{sha256(data).hexdigest()} {path.as_posix()}")
    print(f"PASS static: {len(caches)} available dungeons/caches, {len(ITEMS)} unique registry entries in complete mapping; emitted={a.apply}")
