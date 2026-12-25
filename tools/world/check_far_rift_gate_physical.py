"""Strict authored gate geometry, ordinary chest and rotation checks; never start a game."""
import argparse
import gzip
import json
from pathlib import Path
from tempfile import TemporaryDirectory
import far_rift_gate as gate
from check_abyss import nbt_lite

def read(path):
    raw=nbt_lite(gzip.decompress(path.read_bytes()))
    palette=raw["palette"]
    assert len({tuple(b["pos"]) for b in raw["blocks"]})==len(raw["blocks"])
    return raw,{tuple(b["pos"]):(palette[b["state"]],b.get("nbt")) for b in raw["blocks"]}

def rotate(pos,turn):
    x,y,z=pos
    return ((x,y,z),(-z,y,x),(-x,y,-z),(z,y,-x))[turn]

def main():
    p=argparse.ArgumentParser()
    p.add_argument("--baseline",type=Path)
    a=p.parse_args()
    root=gate.DATA
    nbt=Path("structures/far_rift/ruined_ring.nbt")
    specs=[nbt,Path("worldgen/template_pool/far_rift/ruined_ring.json"),Path("tags/worldgen/biome/has_structure/far_rift_gate.json"),Path("worldgen/structure/far_rift_gate.json"),Path("worldgen/structure_set/far_rift_gate.json")]
    originals={n:(root/n).read_bytes() for n in specs}
    raw,blocks=read(root/nbt)
    assert raw["size"]==[9,6,7] and raw["DataVersion"]==3465 and raw["entities"]==[]
    assert {k:v[0]["Name"] for k,v in blocks.items()}==gate.blocks()
    chest=(6,1,5);slot=(6,3,3);example=(2,3,3);center=(4,1,3)
    assert [k for k,v in blocks.items() if v[1] is not None]==[chest]
    state,tag=blocks[chest]
    assert state=={"Name":"minecraft:chest","Properties":{"facing":"north","type":"single","waterlogged":"false"}}
    assert tag=={"id":"minecraft:chest","Items":[{"Slot":0,"id":"minecraft:crying_obsidian","Count":1},{"Slot":1,"id":"minecraft:amethyst_shard","Count":1}]}
    assert {k for k,v in blocks.items() if v[0]["Name"]=="minecraft:air"}=={slot,(6,2,5)}
    for turn in range(4):
        b={rotate(k,turn):v[0]["Name"] for k,v in blocks.items()}
        def at(k):return b.get(rotate(k,turn),"minecraft:air")
        assert at(example)=="minecraft:crying_obsidian" and at(slot)=="minecraft:air"
        assert at((2,2,3))==at((6,2,3))=="minecraft:cut_copper"
        assert at((4,4,3))=="minecraft:amethyst_block" and at(center)=="minecraft:lodestone"
        assert at(chest)=="minecraft:chest" and at((6,2,5))=="minecraft:air"
        # A supported clear ordinary exterior-to-supply path, then center
        # approach. This verifies template geometry only, not natural terrain.
        for x,z in ((5,5),(5,4),(4,4),(4,5),(6,4)):
            assert at((x,0,z)) in {"minecraft:stone_bricks","minecraft:mossy_stone_bricks"}
            assert at((x,1,z))==at((x,2,z))=="minecraft:air"
        assert at((6,0,5)) in {"minecraft:stone_bricks","minecraft:mossy_stone_bricks"}
    if a.baseline:
        _,before=read(a.baseline/nbt)
        assert set(blocks)-set(before)=={example,slot,chest,(6,2,5)}
        assert all(blocks[k]==v for k,v in before.items())
        assert all(originals[n]==(a.baseline/n).read_bytes() for n in specs[1:])
    with TemporaryDirectory(prefix="riftstrata-gate-check-") as folder:
        dest=Path(folder)
        try:
            gate.DATA=dest;gate.make()
            first={n:(dest/n).read_bytes() for n in specs}
            gate.make();assert first=={n:(dest/n).read_bytes() for n in specs}
            # gzip metadata is platform independent here (mtime=0); compare
            # NBT payload and JSON semantics also for OS compatibility.
            assert gzip.decompress(first[nbt])==gzip.decompress(originals[nbt])
            assert all(json.loads(first[n])==json.loads(originals[n]) for n in specs[1:])
        finally:gate.DATA=root
    assert originals=={n:(root/n).read_bytes() for n in specs}
    print("Physical gate: four rotations, actual exemplar/gap, exactly two fixed ordinary chest items, two clear new cells, existing IDs, deterministic output PASS")
if __name__=="__main__":main()
