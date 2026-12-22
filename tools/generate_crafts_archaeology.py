#!/usr/bin/env python3
"""Add supported original archaeology to eight existing natural templates, after their own generators."""
import argparse
import gzip
import json
from pathlib import Path
import struct
from wild_dungeon_loot import parse_spans, string_tag

BASE = "src/main/resources/data/riftstrata"
SITES = {
    "long_night/lost_village": (
        ((18,5,15),"mossy_cobblestone","mossy_cobblestone","village"),
        ((14,5,6),"mossy_cobblestone","mossy_cobblestone","village"),
    ),
    "ancient/expansion_mine_0": (((12,1,8),"air","deepslate_bricks","mine"),),
    "ancient/expansion_mine_1": (((12,1,8),"air","deepslate_bricks","mine"),),
    "ancient/waystation_living_railway": (((15,2,5),"air","deepslate_tiles","ancient"),),
    "abyss/trench_living": (((15,23,7),"dark_oak_planks","cobbled_deepslate","wreck"),),
    "abyss/thermal_living": (((15,23,7),"dark_oak_planks","cobbled_deepslate","wreck"),),
    "ancient/micro_ice_temple_0": (((4,1,4),"air","blue_ice","ice"),),
    "ancient/micro_ice_temple_1": (((4,1,4),"air","blue_ice","ice"),),
}
WELL_RIM = ((13,6,6),(14,6,5),(15,6,6))
ICE_LOOT = "riftstrata:chests/crafts/ice_temple_record"

def number(raw):
    return int.from_bytes(raw,"big",signed=True)

def replace(raw, patch):
    tail=len(raw)
    for start,end,data in sorted(patch,reverse=True):
        if end>tail: raise ValueError("overlapping NBT changes")
        raw=raw[:start]+data+raw[end:]
        tail=start
    return raw

def put_state(raw, x, count):
    index=raw.index(b"\x09"+struct.pack(">H",len(x))+x.encode())
    return index+len(x)+4, struct.pack(">I",count)

def overlay(raw, key, sites):
    root=parse_spans(raw)
    palette=root["palette"][1]
    by_pos={tuple(map(number,x["pos"][1])):x for x in root["blocks"][1]}
    def name(record):
        return palette[number(record["state"][1])]["Name"][1]
    changes=[]; extra=[]
    names=[p["Name"][1] for p in palette]
    def material(val):
        val="minecraft:"+val
        if val not in names:
            names.append(val)
            extra.append(string_tag("Name",val)+b"\x00")
        return names.index(val)
    for position, old, bottom, site in sites:
        x,y,z=position
        block=by_pos[position]
        support=by_pos[(x,y-1,z)]
        label="riftstrata:archaeology/"+site
        new="suspicious_sand" if site=="wreck" else "suspicious_gravel"
        if name(support)!="minecraft:"+bottom: raise ValueError(f"{key} {position}: support changed")
        if name(block)=="minecraft:"+new:
            if block["nbt"][1]["LootTable"][1]!=label: raise ValueError("unexpected archaeology table")
            continue
        if name(block)!="minecraft:"+old or "nbt" in block: raise ValueError(f"{key} {position}: occupied")
        _,_,_,end=block["state"]
        changes.append((end-4,end,struct.pack(">I",material(new))))
        terminal=max(v[3] for v in block.values())
        data=string_tag("id","minecraft:brushable_block")+string_tag("LootTable",label)
        changes.append((terminal,terminal,b"\x0a\x00\x03nbt"+data+b"\x00"))
    if key.endswith("/lost_village"):
        for position in WELL_RIM:
            block=by_pos[position]
            if name(block)=="minecraft:mossy_cobblestone": continue
            if name(block)!="minecraft:air" or "nbt" in block: raise ValueError("village well edge occupied")
            end=block["state"][3]
            changes.append((end-4,end,struct.pack(">I",material("mossy_cobblestone"))))
    if key.startswith("ancient/micro_ice_temple_"):
        chest=[b["nbt"][1]["LootTable"] for b in by_pos.values()
               if "nbt" in b and "LootTable" in b["nbt"][1] and b["nbt"][1]["LootTable"][1] in
               {"minecraft:chests/igloo_chest",ICE_LOOT}]
        if len(chest)!=1: raise ValueError("unexpected ice temple chest layout")
        _,item,start,end=chest[0]
        if item!=ICE_LOOT: changes.append((start,end,string_tag("LootTable",ICE_LOOT)))
    if extra:
        start, value=put_state(raw,"palette",len(names))
        changes.extend(((start,start+4,value),(root["palette"][3],root["palette"][3],b"".join(extra))))
    out=replace(raw,changes)
    check=parse_spans(out)
    assert check["size"][1]==root["size"][1] and len(check["blocks"][1])==len(root["blocks"][1])
    return out

def build(root,write=False):
    for structure,sites in SITES.items():
        path=root/BASE/"structures"/(structure+".nbt")
        actual=gzip.decompress(path.read_bytes())
        result=overlay(actual,structure,sites)
        if overlay(result,structure,sites)!=result: raise ValueError("not idempotent")
        if result!=actual:
            if not write: raise ValueError(f"regenerate {path}")
            path.write_bytes(gzip.compress(result,mtime=0))
    for site in {"village","mine","ancient","wreck","ice"}:
        path=root/BASE/"loot_tables"/"archaeology"/(site+".json")
        result=json.dumps({"type":"minecraft:archaeology","pools":[{"rolls":1,"entries":[
            {"type":"minecraft:item","name":"minecraft:iron_nugget",
             "functions":[{"function":"riftstrata:archaeology_reward","site":site}]}]}]},indent=2)+"\n"
        if not path.exists() or path.read_text()!=result:
            if not write: raise ValueError(f"regenerate {path}")
            path.parent.mkdir(parents=True,exist_ok=True)
            path.write_text(result)

if __name__=="__main__":
    p=argparse.ArgumentParser()
    p.add_argument("--write",action="store_true")
    args=p.parse_args()
    build(Path(__file__).resolve().parent.parent,args.write)
    print("PASS: nine supported brush blocks in eight natural templates; five one-roll reward tables")
