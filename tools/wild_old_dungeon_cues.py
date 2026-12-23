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

def mark(data, expected, replacement, coords, properties=None):
    root=gzip.decompress(data)
    parsed=parse_spans(root)
    _,palette,p0,p1=parsed["palette"]
    name_ids=[p["Name"][1] if len(p)==1 else None for p in palette]
    if properties:
        matches=[i for i,p in enumerate(palette) if p["Name"][1]==replacement
                 and {k:v[1] for k,v in p.get("Properties",(None,{}))[1].items()}==properties]
        index=matches[0] if matches else len(name_ids)
    else:
        index=name_ids.index(replacement) if replacement in name_ids else len(name_ids)
    layout={tuple(map(read_int,v["pos"][1])):v for v in parsed["blocks"][1]}
    edits=[]
    for p in coords:
        b=layout[p]
        if "nbt" in b:raise ValueError(f"Cue would touch a block entity at {p}")
        _,old,s,e=b["state"]
        name=name_ids[read_int(old)]
        if read_int(old)==index:continue
        if name!=expected:raise ValueError(f"Unsafe support change at {p}: {name}")
        edits.append((s,e,b"\x03"+btext("state")+pack(">i",index)))
    if not edits:return data
    if index==len(palette):
        a=p0+1+len(btext("palette"))+1
        state=string_tag("Name",replacement)
        if properties:
            state+=b"\x0a"+btext("Properties")+b"".join(string_tag(k,v) for k,v in properties.items())+b"\x00"
        edits.extend([(a,a+4,pack(">i",index+1)),(p1,p1,state+b"\x00")])
    for s,e,v in sorted(edits,reverse=True): root=root[:s]+v+root[e:]
    readback=parse_spans(root)
    assert len(readback["blocks"][1])==len(layout)
    fp=io.BytesIO()
    with gzip.GzipFile(fileobj=fp,mode="wb",filename="",mtime=0) as gz:gz.write(root)
    return fp.getvalue()

def empty_miner_hook(data):
    # The authentic Miner's Lamp cache lacks any physical empty lamp fixture.
    # One short horizontal chain projects from the wall, above the adjacent
    # floor breadcrumb and above standing head height. It never crosses the
    # player's street (x2) or the barrel (x3), and has no light or mechanism.
    parsed=parse_spans(gzip.decompress(data))
    palette=[p["Name"][1] for p in parsed["palette"][1]]
    layout={tuple(map(read_int,v["pos"][1])):v for v in parsed["blocks"][1]}
    name=lambda p:palette[read_int(layout[p]["state"][1])]
    assert name((0,3,17))=="minecraft:deepslate_bricks"
    assert name((2,0,17))=="minecraft:polished_andesite" and name((3,1,17))=="minecraft:barrel"
    assert all(name((x,y,17))=="minecraft:air" for x in (1,2) for y in (1,2))
    return mark(data,"minecraft:air","minecraft:chain",((1,3,17),),{"axis":"x","waterlogged":"false"})

def build(root):
    out={}
    for template,params in CUES.items():
        for i in (0,1):
            file=root/"structures"/"ancient"/f"{template}_{i}.nbt"
            data=mark(file.read_bytes(),*params)
            assert mark(data,*params)==data
            if template=="expansion_mine":
                data=empty_miner_hook(data)
                assert empty_miner_hook(data)==data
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
