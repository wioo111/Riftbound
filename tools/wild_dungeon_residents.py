"""One-shot structure residents for #255/#257/#260; never added to biome spawns."""
from argparse import ArgumentParser
from pathlib import Path
from struct import pack
import gzip
import io
import json

import wild_dungeon_loot as loot
import immersion_bone_den as bone_den
import wild_hunter_props as hunter

D = "wild_badlands/settlement_compact"
VILLAGES = (
    (("bell_keeper",(7,7,9)),("ash_feather_hunter",(6,7,12)),("corpse_dog",(24,7,29)),("bone_stitcher",(24,7,25)),
     ("silent_miner",(11,1,47)),("acid_beetle",(7,1,44)),("lampless_watchman",(23,7,39)),
     ("corpse_dog",(25,7,47)),("ash_feather_hunter",(55,11,9)),("bell_keeper",(50,7,17)),("bone_stitcher",(55,7,31))),
    (("bell_keeper",(7,7,9)),("bone_stitcher",(10,1,29)),("red_clad_ghost",(34,7,27)),("stele_bearer",(14,7,22)),
     ("silent_miner",(11,1,47)),("acid_beetle",(7,1,44)),("lampless_watchman",(23,7,39)),
     ("corpse_dog",(25,7,47)),("ash_feather_hunter",(55,11,9)),("iron_mask_prisoner",(55,7,31)),("bone_stitcher",(50,7,19))),
)
DUNGEONS = {
    "ancient/expansion_mine_0": (("silent_miner",(7,1,9)),),
    "ancient/expansion_mine_1": (("acid_beetle",(13,1,10)),),
    "ancient/expansion_prison_0": (("iron_mask_prisoner",(14,1,13)),("lampless_watchman",(6,1,8)),("iron_mask_prisoner",(9,1,18))),
    "ancient/expansion_prison_1": (("iron_mask_prisoner",(14,1,13)),("lampless_watchman",(6,1,8)),("iron_mask_prisoner",(9,1,18))),
    "ancient/library_courtyard_0": (("lampless_watchman",(14,1,6)),),
    "ancient/library_courtyard_1": (("stele_bearer",(16,1,8)),),
}
REGISTRY = {"riftstrata:"+id for slots in (*VILLAGES,*DUNGEONS.values()) for id,_ in slots}
AIR={"minecraft:air","minecraft:cave_air","minecraft:void_air"}
UNSAFE_FLOOR = AIR | {"minecraft:water","minecraft:lava","minecraft:structure_void"}

def insert(data, slots):
    raw=gzip.decompress(data)
    root=loot.parse_spans(raw)
    t,existing,start,end=root["entities"]
    wanted=["riftstrata:"+id for id,_ in slots]
    if existing:
        ids=[e["nbt"][1]["id"][1] for e in existing]
        if ids==wanted and [tuple(int.from_bytes(v,"big") for v in e["blockPos"][1]) for e in existing]==[p for _,p in slots]:
            return data
        raise ValueError(f"Refusing to overwrite existing structure entities: {ids}")
    if t!=9 or not (1<=len(slots)<=12): raise ValueError("Invalid residents")
    size=tuple(int.from_bytes(v,"big") for v in root["size"][1])
    palette=[p["Name"][1] for p in root["palette"][1]]
    blocks={tuple(int.from_bytes(v,"big") for v in b["pos"][1]):palette[int.from_bytes(b["state"][1],"big")] for b in root["blocks"][1]}
    payload=b""
    for (short_id,p),entity_id in zip(slots,wanted):
        x,y,z=p
        if not (0<x<size[0]-1 and 0<y<size[1]-2 and 0<z<size[2]-1):
            raise ValueError(f"{short_id} outside interior: {p}")
        if blocks.get(p,"minecraft:air") not in AIR or blocks.get((x,y+1,z),"minecraft:air") not in AIR:
            raise ValueError(f"{short_id} blocked: {p} -> {blocks.get(p)} / {blocks.get((x,y+1,z))}")
        if blocks.get((x,y-1,z),"minecraft:air") in UNSAFE_FLOOR:
            raise ValueError(f"{short_id} lacks a dry, solid floor: {p}")
        # New outer-quarter residents need explicitly authored dry floor and
        # three clear body cells; omitted natural terrain cannot count as air.
        if len(slots)>4 and (x>=43 or z>=35):
            if any(blocks.get((x,y+h,z)) not in AIR for h in (0,1,2)):
                raise ValueError(f"{short_id} lacks authored three-block clearance: {p}")
        payload+=(b"\x09"+loot.btext("pos")+pack(">Biddd",6,3,x+.5,y,z+.5)
                 +b"\x09"+loot.btext("blockPos")+pack(">Biiii",3,3,x,y,z)
                 +b"\x0a"+loot.btext("nbt")+loot.string_tag("id",entity_id)
                 +b"\x01"+loot.btext("PersistenceRequired")+b"\x01\x00\x00")
    new=(raw[:start]+b"\x09"+loot.btext("entities")+pack(">Bi",10,len(slots))+payload+raw[end:])
    assert [e["nbt"][1]["id"][1] for e in loot.parse_spans(new)["entities"][1]]==wanted
    dst=io.BytesIO()
    with gzip.GzipFile(fileobj=dst,mode="wb",mtime=0,filename="") as gz: gz.write(new)
    return dst.getvalue()

def build(root):
    def structure(rel):
        return root/"structures"/(rel+".nbt")
    files={structure(rel):insert(structure(rel).read_bytes(),slots) for rel,slots in DUNGEONS.items()}
    pool=root/"worldgen/template_pool"/(D+".json")
    cfg=json.loads(pool.read_text(encoding="utf-8"))
    assert cfg["name"]=="riftstrata:"+D and cfg["fallback"]=="minecraft:empty"
    rows=cfg["elements"]
    locations=[r["element"]["location"] for r in rows]
    assert locations in [["riftstrata:"+D],["riftstrata:"+D+"_a","riftstrata:"+D+"_b"]]
    row=rows[0]
    # One pristine base or the exact derived pair. Never inherit A's frame
    # processor onto B. A stale or unknown active pool fails before any write;
    # the full regeneration entry point can reconstruct the canonical base.
    def common(r):
        return {**r,"element":{k:v for k,v in r["element"].items() if k not in ("location","processors")}}
    assert all(common(r)==common(row) and r["element"]["element_type"]=="minecraft:single_pool_element" for r in rows)
    if len(rows)==1:
        assert row["element"]["processors"]=="minecraft:empty"
    elif row["element"]["processors"] not in ("minecraft:empty",hunter.PROC) or rows[1]["element"]["processors"]!="minecraft:empty":
        raise ValueError("Unknown active settlement processors; run tools/regenerate_wilderness_world.py")
    cfg["elements"]=[]
    base=structure(D).read_bytes()
    for i,slots in enumerate(VILLAGES):
        path=D+("_a" if i==0 else "_b")
        target=structure(path)
        # Rebuild all reviewed variant overlays together. Standalone resident
        # generation must not erase bone markers or hunter display entities.
        resident_body=insert(base,slots)
        bone_body=bone_den.install(resident_body,bone_den.MARKS[target.name])
        assert bone_den.install(bone_body,bone_den.MARKS[target.name])==bone_body
        body=bone_body
        if i==0:
            body=hunter.install(body,slots)
            assert hunter.install(body,slots)==body
        if len(rows)==2 and target.is_file():
            # Standalone regeneration must not silently discard an unknown
            # later variant overlay. These are the only reviewed stages.
            previous=gzip.decompress(target.read_bytes())
            if not any(previous==gzip.decompress(known) for known in (resident_body,bone_body,body)):
                raise ValueError(f"Unrecognized active settlement variant {target}; run tools/regenerate_wilderness_world.py after review")
        files[target]=body
        cfg["elements"].append({**row,"element":{**row["element"],"location":"riftstrata:"+path,
            "processors":hunter.PROC if i==0 else "minecraft:empty"}})
    files[pool]=(json.dumps(cfg,indent=2)+"\n").encode()
    assert len(REGISTRY)==10
    return files

if __name__=="__main__":
    cli=ArgumentParser(description=__doc__)
    cli.add_argument("--root",type=Path,default=loot.WORLD)
    cli.add_argument("--apply",action="store_true")
    cli.add_argument("--verified-ids",type=Path,help="JSON list of confirmed integrated namespaced entity registry IDs")
    a=cli.parse_args()
    if a.apply:
        if not a.verified_ids:cli.error("--apply requires verified integrated entity registry evidence")
        actual=set(json.loads(a.verified_ids.read_text(encoding="utf-8")))
        if REGISTRY-actual:cli.error("Unregistered residents: "+", ".join(sorted(REGISTRY-actual)))
    files=build(a.root)
    assert files==build(a.root)
    for path,data in sorted(files.items()):
        if a.apply:
            path.parent.mkdir(parents=True,exist_ok=True)
            path.write_bytes(data)
        print(loot.sha256(data).hexdigest(),path)
    print(f"PASS static: 10 resident types, 2 exact settlement variants with 22 residents, bone markers and two hunter props; 6 old templates (1 each); emitted={a.apply}")
