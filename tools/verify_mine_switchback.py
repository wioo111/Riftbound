"""Verify live #162 switchbacks in both admitted natural mine variants.

This audit reads shipped templates or an exact candidate JAR. Geometry, gate
adjacency and built-in OR wiring are static; keep native interaction evidence
separate. Controlled non-player fixtures must never be shipped with the mod.
"""
from argparse import ArgumentParser
from collections import Counter, deque
from hashlib import sha256
from pathlib import Path
import gzip
import json
import zipfile

from wild_dungeon_loot import parse_spans

ASSETS="data/riftstrata"
AIR={"minecraft:air","minecraft:cave_air"}
PASSABLE=AIR | {"minecraft:lever","minecraft:rail","minecraft:ladder","minecraft:spruce_sign"}
VECS=((1,0),(-1,0),(0,1),(0,-1))
GATE=(16,1,10)
ENTRY=(16,1,8)
EXIT=(16,1,12)
LEVER=((16,1,9),(16,1,11))
WHITE={(13,9),(14,9),(15,9),(13,10),(13,11),(14,11),(15,11)}

def unpack(tag):
    kind,value,*_=tag
    if kind in (1,2,3,4):return int.from_bytes(value,"big",signed=True)
    if kind==10:return {k:unpack(t) for k,t in value.items()}
    if kind==9:
        return [unpack((3,x)) if isinstance(x,bytes) and len(x)==4 else
                unpack((10,x)) if isinstance(x,dict) else x for x in value]
    return value

def rotate(p, quarter):
    x,y,z=p
    return ((x,y,z),(-z,y,x),(-x,y,-z),(z,y,-x))[quarter]

def distance(st, goal, blocks, gate, opened, white_only=False):
    y=st[1]
    def okay(p):
        x,_,z=p
        if blocks.get((x,y-1,z),("minecraft:air",{}))[0] in AIR:return False
        if white_only and blocks[(x,y-1,z)][0] != "minecraft:white_wool":
            # The two doors' approaches must remain unmodified yellow/ordinary floor.
            permitted=(p in (st,goal) or any(abs(p[0]-q[0])+abs(p[2]-q[2])==1 for q in (st,goal)))
            if not permitted:return False
        for q in (p,(x,y+1,z)):
            name=blocks.get(q,("",{}))[0]
            if name not in PASSABLE and not (opened and name=="minecraft:iron_door"
                    and x==gate[0] and z==gate[2] and y<=q[1]<=y+1):
                return False
        return True
    q=deque([(st,0)])
    seen={st}
    while q:
        p,n=q.popleft()
        if p==goal:return n
        for dx,dz in VECS:
            k=(p[0]+dx,y,p[2]+dz)
            if k not in seen and okay(k):seen.add(k);q.append((k,n+1))
    return None

def inspect(data, variant):
    doc={k:unpack(t) for k,t in parse_spans(gzip.decompress(data)).items()}
    states=[(s["Name"],s.get("Properties",{})) for s in doc["palette"]]
    blocks={tuple(b["pos"]):states[b["state"]] for b in doc["blocks"]}
    assert doc["size"]==[19,12,23] and len(blocks)==len(doc["blocks"])
    assert Counter(s[0] for s in blocks.values())["minecraft:rail"]==30
    assert Counter(s[0] for s in blocks.values())["minecraft:ladder"]==12
    assert blocks[GATE]==("minecraft:iron_door",{"facing":"north","half":"lower","hinge":"left","open":"false","powered":"false"})
    assert blocks[(16,2,10)][1]=={**blocks[GATE][1],"half":"upper"}
    for z,d in ((9,"north"),(11,"south")):
        assert blocks[(16,1,z)]==("minecraft:lever",{"face":"floor","facing":d,"powered":"false"})
        assert blocks[(16,0,z)][0]=="minecraft:yellow_wool"
    assert blocks[(16,0,10)][0]=="minecraft:yellow_wool"
    for x,z in WHITE:assert blocks[(x,0,z)][0]=="minecraft:white_wool"
    barrel=[b for b in doc["blocks"] if tuple(b["pos"])==(3,1,17)][0]
    assert barrel["nbt"]["LootTable"] in {"minecraft:chests/abandoned_mineshaft","riftstrata:chests/wilderness/mine"}
    for front,z in ((7 if variant==0 else 11,0),(7,22)):
        assert all(blocks[(x,y,z)][0] in AIR for x in range(front,front+3) for y in (1,2))
    for quarter in range(4):
        b={rotate(p,quarter):state for p,state in blocks.items()}
        st,goal,g=map(lambda p:rotate(p,quarter),(ENTRY,EXIT,GATE))
        assert all(sum(abs(a-v) for a,v in zip(rotate(p,quarter),g))==1 for p in LEVER)
        for n,s in ((False,False),(False,True),(True,False),(True,True)):
            open_gate=n or s
            expected=4 if open_gate else 10
            assert distance(st,goal,b,g,open_gate)==distance(goal,st,b,g,open_gate)==expected
        # Closed path can use only the authored white track plus the yellow endpoints.
        assert distance(st,goal,b,g,False,white_only=True)==distance(goal,st,b,g,False,white_only=True)==10
    return sha256(data).hexdigest()

if __name__=="__main__":
    p=ArgumentParser(description=__doc__)
    p.add_argument("--jar",type=Path)
    p.add_argument("--resources",type=Path,default=Path("src/main/resources"))
    a=p.parse_args()
    z=zipfile.ZipFile(a.jar) if a.jar else None
    def read(relative):
        return z.read(ASSETS+"/"+relative) if z else (a.resources/ASSETS/relative).read_bytes()
    placement=json.loads(read("worldgen/structure/expansion_mine.json"))
    candidate_set=json.loads(read("worldgen/structure_set/expansion_mine.json"))
    pool=json.loads(read("worldgen/template_pool/ancient/expansion_mine.json"))
    assert placement["type"]=="riftstrata:cave_mine" and placement["start_pool"]==pool["name"]=="riftstrata:ancient/expansion_mine"
    assert candidate_set["placement"]["spacing"]==42 and candidate_set["placement"]["separation"]==22
    assert candidate_set["placement"]["exclusion_zone"]=={"other_set":"riftstrata:ancient_waystations","chunk_count":8}
    variants=[e["element"]["location"] for e in pool["elements"]]
    assert variants==["riftstrata:ancient/expansion_mine_0","riftstrata:ancient/expansion_mine_1"]
    for i in range(2):
        result=inspect(read(f"structures/ancient/expansion_mine_{i}.nbt"),i)
        print(f"mine variant {i} SHA256={result}")
    print("PASS static: 2 real-pool variants × 4 rotations × 4 gate states × 2 directions; closed white 10 moves, open yellow 4; 30 rails, 12 ladders, original entrances and loot location.")
