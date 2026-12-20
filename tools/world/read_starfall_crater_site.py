"""Read bounded existing Anvil snapshots for #71 crater QA. Never generates or edits chunks."""
from argparse import ArgumentParser
from collections import Counter
from hashlib import sha256
import json
from math import ceil, log2
from pathlib import Path
import sys

import nbtlib

sys.path.insert(0,str(Path(__file__).resolve().parents[1]/"fixtures"/"ancient"))
from verify_natural import Regions

NATURAL={"minecraft:dirt","minecraft:grass_block","minecraft:stone","minecraft:andesite"}
AIR={"minecraft:air","minecraft:cave_air","minecraft:void_air"}
MASK64=(1<<64)-1
GUARD=[(dx,dz) for dx in range(-3,4) for dz in range(-3,4)]
SCAR={(dx,dz) for dx,dz in GUARD if dx*dx+dz*dz<=4}
HOLLOW={(0,0),(-1,0),(1,0),(0,-1),(0,1)}
BIOMES_PATH=Path(__file__).resolve().parents[2]/"src/main/resources/data/riftstrata/tags/worldgen/biome/has_starfall_crater.json"
BIOMES=set(json.loads(BIOMES_PATH.read_text(encoding="utf8"))["values"])


class Hold(ValueError):
    pass


def need(ok,msg):
    if not ok:
        raise Hold(msg)


def digest(path):
    return sha256(path.read_bytes()).hexdigest()


def data_copy(path):
    d=nbtlib.load(path/"level.dat")["Data"]
    return int(d["WorldGenSettings"]["seed"]),int(d["Time"]),Regions(path/"region")


def saved_full(regions,cx,cz):
    c=regions.chunk(cx,cz)
    if c is None or str(c.get("Status","")).split(":")[-1]!="full":
        return None
    need((int(c["xPos"]),int(c["zPos"]))==(cx,cz),"Region returned wrong coordinates")
    return c


def boxed_width(height_bits):
    return 64//height_bits


def packed_at(raw,bits,index):
    per=boxed_width(bits)
    return ((int(raw[index//per])&MASK64)>>((index%per)*bits))&((1<<bits)-1)


def heights(c,min_y=-64,height=384):
    raw=c.get("Heightmaps",{}).get("WORLD_SURFACE")
    bits=ceil(log2(height+1))
    if raw is None or len(raw)!=ceil(256/boxed_width(bits)):
        return None
    return [min_y+packed_at(raw,bits,i) for i in range(256)]


def biome(c,x,y,z):
    for section in c.get("sections",[]):
        if int(section["Y"]) != y//16 or "biomes" not in section:
            continue
        states=section["biomes"]
        palette=states["palette"]
        if len(palette)==1:
            return str(palette[0])
        index=((y&15)//4)*16+((z&15)//4)*4+(x&15)//4
        return str(palette[packed_at(states["data"], max(1,(len(palette)-1).bit_length()),index)])
    return None


def structure_free(c):
    s=c.get("structures",{})
    return not s.get("starts",{}) and not s.get("References",s.get("references",{}))


def inspect(regions,x,y,z):
    pairs={}
    for dx,dz in GUARD:
        pairs[dx,dz]=tuple(regions.block(x+dx,y+dy,z+dz) for dy in (-2,-1,0,1))
    return pairs


def eligible_snapshot(blocks):
    return all(bottom in NATURAL and top in NATURAL and air0 in AIR and air1 in AIR
               for bottom,top,air0,air1 in blocks.values())


def shortlist(world,cx,cz,radius,max_candidates):
    seed,tick,regions=data_copy(world)
    counts=Counter()
    rejects=[]
    out=[]
    for u in range(cx-radius,cx+radius+1):
        for v in range(cz-radius,cz+radius+1):
            c=saved_full(regions,u,v)
            if c is None:
                counts["unavailable_or_not_full"]+=1
                continue
            if not structure_free(c):
                counts["structure_start_or_reference"]+=1
                continue
            field=heights(c)
            if field is None:
                counts["missing_or_unsupported_surface_heightmap"]+=1
                continue
            counts["full_without_structure_metadata"]+=1
            for lx in range(3,13):
                for lz in range(3,13):
                    y=field[lz*16+lx]
                    if y<=64 or y+2>=320:
                        continue
                    if any(field[(lz+dz)*16+lx+dx]!=y for dx,dz in GUARD):
                        continue
                    counts["flat_centres"]+=1
                    x,z=u*16+lx,v*16+lz
                    key=biome(c,x,y,z)
                    if key not in BIOMES:
                        if len(rejects)<4:
                            rejects.append(dict(block=[x,y,z],chunk=[u,v],biome=key,reason="flat_but_outside_admitted_biomes"))
                        continue
                    counts["matching_saved_biome"]+=1
                    actual=inspect(regions,x,y,z)
                    if not eligible_snapshot(actual):
                        problem=next((point,cols) for point,cols in actual.items()
                                     if not eligible_snapshot({point:cols}))
                        if len(rejects)<4:
                            rejects.append(dict(block=[x,y,z],chunk=[u,v],biome=key,reason="non_natural_or_blocked_guard",observed=problem))
                        continue
                    counts["terrain_proxy_matches"]+=1
                    out.append(dict(block=[x,y,z],chunk=[u,v],biome=key))
    # One centre per chunk initially; a single random feature trial won't visit all flat cells.
    grouped={}
    for candidate in out:
        grouped.setdefault(tuple(candidate["chunk"]),[]).append(candidate)
    listed=[]
    for tile in sorted(grouped,key=lambda t:(abs(t[0]-cx)+abs(t[1]-cz),t)):
        if len(listed)>=max_candidates:
            break
        group=grouped[tile]
        listed.append(group[0]|dict(other_eligible_centres_in_chunk=len(group)-1,
            region_sha256=digest(world/"region"/f"r.{tile[0]//32}.{tile[1]//32}.mca")))
    return dict(seed=seed,saved_tick=tick,scanned_radius=radius,counts=dict(counts),
                candidate_chunk_count=len(grouped), shortlisted=listed, example_saved_rejections=rejects,
                scope="Post-decoration WORLD_SURFACE + block/biome proxy on previous saved terrain; no rarity RNG, generation-time WG map, feature ordering or native crater claim.")


def compare(before,after,x,y,z,case):
    seed0,tick0,r0=data_copy(before)
    seed1,tick1,r1=data_copy(after)
    need(seed0==seed1,"Seed mismatch")
    need(y>64 and y+2<320,"Outside current normal Overworld crater height bounds")
    lx,lz=x&15,z&15
    need(3<=lx<=12 and 3<=lz<=12,"Full guard crosses generating chunk")
    cx,cz=x//16,z//16
    c0,c1=saved_full(r0,cx,cz),saved_full(r1,cx,cz)
    need(c0 is not None and c1 is not None,"Both sites must be saved FULL")
    p0,p1=inspect(r0,x,y,z),inspect(r1,x,y,z)
    if case=="native-shape":
        need(structure_free(c0) and structure_free(c1),"Structure metadata conflicts")
        baseline_heights=heights(c0)
        need(baseline_heights is not None and all(baseline_heights[(lz+dz)*16+lx+dx]==y for dx,dz in GUARD),
             "Baseline 7x7 does not have one saved flat surface height")
        need(biome(c0,x,y,z) in BIOMES and biome(c1,x,y,z) in BIOMES,"Unexpected saved anchor biome")
        need(eligible_snapshot(p0),"Baseline terrain does not meet saved preflight proxy")
        need(matches_native_shape(p0,p1),"No exact 13/5 crater, or other edits within the sampled 7x7")
        changed=sum(sum(before!=after for before,after in zip(p0[k],p1[k])) for k in GUARD)
        need(changed==18,"Expected exactly 18 changed voxel states in the sample")
    else:
        need(tick1>=tick0,"Reload snapshot precedes the old baseline")
        old_states = {k:tuple(r0.block_state(x+k[0],y+dy,z+k[1]) for dy in (-2,-1,0,1)) for k in GUARD}
        new_states = {k:tuple(r1.block_state(x+k[0],y+dy,z+k[1]) for dy in (-2,-1,0,1)) for k in GUARD}
        need(same_old_footprint(old_states,new_states),"Old FULL site changed")
        changed=0
    relevant=f"r.{cx//32}.{cz//32}.mca"
    return dict(seed=seed0,block=[x,y,z],chunk=[cx,cz],case=case,changed_voxels=changed,
                baseline_tick=tick0,candidate_tick=tick1,baseline_region_sha256=digest(before/"region"/relevant),
                candidate_region_sha256=digest(after/"region"/relevant),
                scope="Shape/readback only. Verify exact JAR, fresh-vs-reload copy lineage, native logs and no world-edit/forced commands separately.")


def matches_native_shape(p0,p1):
    for k in GUARD:
        prior,actual=p0[k],p1[k]
        if k in HOLLOW:
            if actual[0:2]!=("minecraft:cobbled_deepslate","minecraft:air") or actual[2:]!=prior[2:]:
                return False
        elif k in SCAR:
            if actual!=(prior[0],"minecraft:coarse_dirt",*prior[2:]):
                return False
        elif prior!=actual:
            return False
    return True


def same_old_footprint(p0,p1):
    return all(None not in p0[k] and None not in p1[k] for k in GUARD) and p0==p1


def main():
    p=ArgumentParser()
    sub=p.add_subparsers(dest="mode",required=True)
    s=sub.add_parser("shortlist")
    s.add_argument("world",type=Path)
    s.add_argument("--center-chunk",nargs=2,type=int,required=True)
    s.add_argument("--radius",type=int,default=3)
    s.add_argument("--max",type=int,default=12)
    c=sub.add_parser("compare")
    c.add_argument("before",type=Path)
    c.add_argument("after",type=Path)
    c.add_argument("--origin",nargs=3,type=int,required=True)
    c.add_argument("--case",choices=("native-shape","old-unchanged"),required=True)
    args=p.parse_args()
    if args.mode=="shortlist":
        need(0<=args.radius<=6 and 1<=args.max<=24,"Hard cap: at most 169 saved chunks/24 selected sites")
        result=shortlist(args.world,*args.center_chunk,args.radius,args.max)
    else:
        result=compare(args.before,args.after,*args.origin,args.case)
    print(json.dumps(result,indent=2))


if __name__=="__main__":
    try:
        main()
    except (Hold, OSError, KeyError, IndexError, RuntimeError, TypeError) as error:
        raise SystemExit(f"HOLD: {error}") from None
