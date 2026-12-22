"""Place authentic #259 floor-level navigation cues in five existing dungeons.

Use after upstream authored templates, before the #260 overlays. Changes are
limited to existing solid supports: no collision, fluid, or loot changes.
"""
from argparse import ArgumentParser
from pathlib import Path
from struct import pack
import gzip
import io

from wild_dungeon_loot import WORLD, btext, parse_spans, string_tag

CUES = {
 "expansion_mine": ("minecraft:deepslate_bricks","minecraft:polished_andesite",((2,0,16),(2,0,17))),
 "expansion_prison": ("minecraft:deepslate_tiles","minecraft:chiseled_deepslate",((4,0,17),(4,0,18))),
 "library_courtyard": ("minecraft:deepslate_tiles","minecraft:polished_andesite",((5,0,16),(5,0,17),(4,0,18))),
 "expansion_sunken_palace": ("minecraft:dark_prismarine","minecraft:sea_lantern",((8,5,17),(9,5,17))),
 "expansion_corrupt_altar": ("minecraft:deepslate_tiles","minecraft:cracked_deepslate_tiles",((5,0,16),(5,0,17))),
}

def read_int(raw):
    return int.from_bytes(raw,"big",signed=True)

def mark(data, expected, replacement, coords):
    root=gzip.decompress(data)
    parsed=parse_spans(root)
    _,palette,p0,p1=parsed["palette"]
    name_ids=[p["Name"][1] if len(p)==1 else None for p in palette]
    if replacement in name_ids:
        index=name_ids.index(replacement)
    else:
        index=len(name_ids)
    layout={tuple(map(read_int,v["pos"][1])):v for v in parsed["blocks"][1]}
    edits=[]
    for p in coords:
        b=layout[p]
        if "nbt" in b:raise ValueError(f"Cue would touch a block entity at {p}")
        _,old,s,e=b["state"]
        name=name_ids[read_int(old)]
        if name==replacement:continue
        if name!=expected:raise ValueError(f"Unsafe support change at {p}: {name}")
        edits.append((s,e,b"\x03"+btext("state")+pack(">i",index)))
    if not edits:return data
    if index==len(palette):
        a=p0+1+len(btext("palette"))+1
        edits.extend([(a,a+4,pack(">i",index+1)),(p1,p1,string_tag("Name",replacement)+b"\x00")])
    for s,e,v in sorted(edits,reverse=True): root=root[:s]+v+root[e:]
    readback=parse_spans(root)
    assert len(readback["blocks"][1])==len(layout)
    fp=io.BytesIO()
    with gzip.GzipFile(fileobj=fp,mode="wb",filename="",mtime=0) as gz:gz.write(root)
    return fp.getvalue()

def build(root):
    out={}
    for template,params in CUES.items():
        for i in (0,1):
            file=root/"structures"/"ancient"/f"{template}_{i}.nbt"
            data=mark(file.read_bytes(),*params)
            assert mark(data,*params)==data
            out[file]=data
    return out

if __name__=="__main__":
    parser=ArgumentParser(description=__doc__)
    parser.add_argument("--root",type=Path,default=WORLD)
    parser.add_argument("--apply",action="store_true")
    a=parser.parse_args()
    out=build(a.root)
    for path,data in out.items():
        if a.apply:path.write_bytes(data)
    print(f"PASS static: {len(out)} older dungeon variants, exact solid clues only; emitted={a.apply}")
