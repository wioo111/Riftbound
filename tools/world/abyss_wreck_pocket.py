"""Optional flooded storeroom behind the old wreck's upper-hull opening."""

RID = "trench_living_wreck_pocket"
POCKET_MIN = (9, 24, 0)
POCKET_MAX = (17, 29, 3)
HATCH_X = (12, 15)
CACHE = (10, 26, 1)
CACHE_APPROACH = (10, 26, 2)

def append_wreck_pocket(build, tagmap, strtag):
    """Append only: every original structure cell is an immutable constraint."""
    def add(x, y, z, block, entity=None, **state):
        if (x,y,z) in build.blocks:
            raise ValueError(f"Wreck pocket would replace an original block at {(x,y,z)}")
        build.put(x,y,z,block,entity,**state)

    for x in range(9,18):
        for y in range(24,30):
            for z in range(0,4):
                if z==3 and x in HATCH_X and y in (27,28):
                    block="water"
                elif (x,y,z)==CACHE:
                    add(x,y,z,"barrel",tagmap({
                        "id":strtag("minecraft:barrel"),
                        "LootTable":strtag("riftstrata:chests/abyss/supply"),
                    }), facing="up", open="false")
                    continue
                elif (x,y,z)==(11,28,3):
                    block="sea_lantern"  # stable old palette, passive cue beside the nearer hatch
                elif x in (9,17) or z in (0,3) or y in (24,29):
                    block="dark_oak_planks"
                elif z==1 and x in (11,13) and y in (25,26,27):
                    add(x,y,z,"stripped_dark_oak_log",axis="y")  # short sight baffles, never a gate
                    continue
                else:
                    block="water"
                add(x,y,z,block)

    # Lower approach cells in the hull itself were already water in both reference routes.
    # Add their upper water clearance only where the original template did not own a block.
    for x in HATCH_X:
        for z in (4,5):
            low=build.blocks.get((x,27,z))
            if not low or low[0][0]!="minecraft:water":
                raise ValueError(f"Original wreck water seam missing at {(x,27,z)}")
            add(x,28,z,"water")

def write_variant():
    # Derive the reviewed 220 new cells from editable original geometry, then
    # append them to the *final* living template, after archaeology/loot overlays.
    # No original palette entry, entity, block, sign, chest or root metadata is rewritten.
    import gzip, struct
    from pathlib import Path
    import abyss
    from wild_dungeon_loot import parse_spans
    from generate_crafts_archaeology import replace, put_state, number
    original=abyss.ROOT/"structures/abyss/trench_living.nbt"
    target=original.with_name(RID+".nbt")
    raw=gzip.decompress(original.read_bytes()); prior=parse_spans(raw)
    old=abyss.generate(living=True)
    existing=set(old.blocks)
    append_wreck_pocket(old,abyss.tagmap,abyss.strtag)
    new={pos:value for pos,value in old.blocks.items() if pos not in existing}
    assert len(new)==220
    def pos(b):return tuple(map(number,b["pos"][1]))
    original_blocks={pos(b):b for b in prior["blocks"][1]}
    palette=prior["palette"][1]
    def state_key(p):
        props=p.get("Properties",(None,{}))[1]
        return p["Name"][1],tuple(sorted((k,v[1]) for k,v in props.items()))
    keys=[state_key(p) for p in palette]
    assert len(set(keys))==len(keys)
    assert not set(new)&set(original_blocks),"final living route now occupies proposed storage"
    for x in HATCH_X:
        for z in (4,5):
            assert keys[number(original_blocks[(x,27,z)]["state"][1])][0]=="minecraft:water"
    additions=[];extra_states=[]
    for (x,y,z),(key,be) in sorted(new.items(),key=lambda v:(v[1][1] is not None,v[0])):
        if key not in keys:
            keys.append(key)
            n,settings=key
            payload={"Name":abyss.strtag(n)}
            if settings:payload["Properties"]=abyss.tagmap({k:abyss.strtag(v) for k,v in settings})
            extra_states.append(abyss.payload(10,payload))
        entry={"pos":abyss.seq(3,x,y,z),"state":abyss.integer(keys.index(key))}
        if be is not None:entry["nbt"]=be
        additions.append(abyss.payload(10,entry))
    changes=[]
    for name,old_count,extra in (("palette",len(palette),extra_states),("blocks",len(original_blocks),additions)):
        start,value=put_state(raw,name,old_count+len(extra))
        changes.extend(((start,start+4,value),(prior[name][3],prior[name][3],b"".join(extra))))
    out=replace(raw,changes)
    after=parse_spans(out)
    # Check exact unchanged serialized elements, not just counts.
    def compound_bytes(data,n):
        return data[min(v[2] for v in n.values()):max(v[3] for v in n.values())+1]
    for name in ("palette","blocks","entities"):
        for a,b in zip(prior[name][1],after[name][1]):
            assert compound_bytes(raw,a)==compound_bytes(out,b),name
    assert len(after["entities"][1])==len(prior["entities"][1])==1
    assert len(after["blocks"][1])==len(original_blocks)+220 and after["size"][1]==prior["size"][1]
    target.write_bytes(gzip.compress(out,compresslevel=9,mtime=0))
    print("Wreck pocket: final living template unchanged + 220 bounded cells, original entity retained")
if __name__=="__main__":
    write_variant()
