"""Bounded natural exposure inside eight already-selected structure templates (#283).

The typed NBT transform is an authoring step. It does not read player saves and
changes neither structure placement nor even the position list of a template.
Run after rebuilding upstream temple/corruption/abyss templates.
"""
import gzip
import io
from pathlib import Path
import struct

STONES = {
    ("ancient/micro_ice_temple_{}", (0,1)): (
        "frost_rock", ("packed_ice",), ((3,1,0),(4,1,0),(5,1,0),(3,2,0),(4,2,0))),
    ("world/corruption/rift_{}", (0,1)): (
        "corruption_rock", ("deepslate",), ((12,2,22),(13,2,22),(14,2,22),(13,3,22),(14,3,22),(15,3,22))),
    ("world/corruption/nest_deep_{}", (0,1)): (
        "crimson_rock", ("red_terracotta","mud_bricks"), ((13,6,5),(14,6,5),(15,6,5),(13,7,5),(14,7,5),(15,8,5))),
    ("abyss/{}_living", ("trench","thermal")): (
        "abyss_rock", ("cobbled_deepslate","tuff"), ((18,15,8),(19,15,8),(20,15,8),(18,14,8),(19,14,8),(20,14,8))),
}
NUMS={1:"b",2:"h",3:"i",4:"q",5:"f",6:"d"}
STR=8; LIST=9; GROUP=10

def read_nbt(raw):
    inp=io.BytesIO(raw)
    def num(fmt):
        fmt=">"+fmt
        return struct.unpack(fmt,inp.read(struct.calcsize(fmt)))[0]
    def label(): return inp.read(num("H"))
    def value(t):
        if t in NUMS: return inp.read(struct.calcsize(">"+NUMS[t]))
        if t==STR: return label()
        if t in (7,11,12):
            unit={7:1,11:4,12:8}[t]
            count=num("i")
            return struct.pack(">i",count)+inp.read(count*unit)
        if t==LIST:
            member,count=num("B"),num("i")
            return member,[value(member) for _ in range(count)]
        if t==GROUP:
            group={}
            while (typ:=num("B"))!=0:
                name=label()
                if name in group: raise ValueError(name)
                group[name]=(typ,value(typ))
            return group
        raise ValueError(t)
    assert num("B")==GROUP
    name=label()
    root=value(GROUP)
    assert inp.read()==b""
    return name,root

def write_nbt(root_name,root):
    def label(v):return struct.pack(">H",len(v))+v
    def value(t,v):
        if t in NUMS or t in (7,11,12): return v
        if t==STR: return label(v)
        if t==LIST:
            member,rows=v
            return struct.pack(">Bi",member,len(rows))+b"".join(value(member,x) for x in rows)
        if t==GROUP:
            return b"".join(bytes([typ])+label(k)+value(typ,data) for k,(typ,data) in v.items())+b"\0"
        raise ValueError(t)
    return bytes([GROUP])+label(root_name)+value(GROUP,root)

def int_value(raw):return struct.unpack(">i",raw)[0]

def overlay(path, stone, accepted, positions, check):
    blob=path.read_bytes()
    raw=gzip.decompress(blob)
    name,root=read_nbt(raw)
    assert write_nbt(name,root)==raw, path
    palette=root[b"palette"][1][1]
    blocks=root[b"blocks"][1][1]
    by_pos={tuple(map(int_value,block[b"pos"][1][1])):block for block in blocks}
    assert len(by_pos)==len(blocks)
    def index(block):return int_value(block[b"state"][1])
    def kind(block):return palette[index(block)][b"Name"][1]
    wanted=("riftstrata:"+stone).encode()
    hosts={("minecraft:"+s).encode() for s in accepted}
    states=[i for i,p in enumerate(palette) if p[b"Name"][1]==wanted]
    assert len(states)<=1
    stone_index=states[0] if states else len(palette)
    if not states:
        palette.append({b"Name":(STR,wanted)})
    for pos in positions:
        target=by_pos[pos]
        assert b"nbt" not in target and set(palette[index(target)])=={b"Name"}, (path,pos)
        assert kind(target) in hosts | {wanted}, (path,pos,kind(target))
        target[b"state"]=(3,struct.pack(">i",stone_index))
    gained={pos for pos,block in by_pos.items() if kind(block)==wanted}
    assert gained==set(positions), (path,gained)
    updated=write_nbt(name,root)
    if check:
        assert updated==raw, path
    elif updated!=raw:
        path.write_bytes(gzip.compress(updated,compresslevel=9,mtime=0))
    return len(gained)

def apply(structures:Path, check:bool):
    count=0
    for (pattern, variants),(stone, accepted, positions) in STONES.items():
        for variant in variants:
            path=structures/(pattern.format(variant)+".nbt")
            count+=overlay(path,stone,accepted,positions,check)
    return count
