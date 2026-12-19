"""Find safe-looking observer starts from stopped Far Rift Anvil saves (not spawn proof)."""
from argparse import ArgumentParser
from collections import Counter, deque
import json
from pathlib import Path
from collect_saved_population import AIR, DIMENSION, Terrain, digest, inflate, nbt_lite, packed, read_chunk

LOCATE = {"sky_isles":(-192,-192),"starlit_woods":(64,-64),"void_wastes":(192,160),"shattered_court":(0,0)}
TOP={"sky_isles":"minecraft:end_stone", "starlit_woods":"minecraft:moss_block",
     "void_wastes":"minecraft:cobbled_deepslate", "shattered_court":"minecraft:smooth_basalt"}
CARDINAL=((1,0),(-1,0),(0,1),(0,-1))


def find(world, refs, radius):
    region=world/DIMENSION/"region"
    if not region.is_dir():
        raise ValueError("Far Rift has not been saved")
    doc=nbt_lite(inflate((world/"level.dat").read_bytes(),1))["Data"]
    tiles={}; pal=Counter(); surface=Counter(); material_in_sections=Counter(); stands={}; count=Counter()
    chunks={(ax//16+dx,az//16+dz) for ax,az in refs.values()
            for dx in range(-radius,radius+1) for dz in range(-radius,radius+1)}
    if len(chunks)>490:
        raise ValueError("The read scope is limited to 490 candidate chunks")
    for cx,cz in sorted(chunks):
        nbt=read_chunk(region,cx,cz)
        d=Terrain(nbt)
        tiles[cx,cz]=d
        if not d.full:
            count["not_full_or_unsaved"]+=1
            continue
        count["full"]+=1
        if (d.raw.get("xPos"),d.raw.get("zPos"))!=(cx,cz):
            raise ValueError(f"Misplaced terrain @{cx,cz}")
        for sec in d.section.values():
            pal.update(sec.get("biomes",{}).get("palette",[]))
            material_in_sections.update({p["Name"] for p in sec.get("block_states",{}).get("palette",[]) if p["Name"] in TOP.values()})
        heightmap=nbt.get("Heightmaps",{}).get("MOTION_BLOCKING_NO_LEAVES")
        if not heightmap:
            continue
        for lx in range(16):
            for lz in range(16):
                y=packed(heightmap,lz*16+lx,8)
                if not 0<y<126:
                    continue
                x,z=cx*16+lx, cz*16+lz
                biome=d.biome(x,y,z)
                if biome is None or not biome.startswith("riftbound:far_rift_"):
                    continue
                b=biome.removeprefix("riftbound:far_rift_")
                surface[b]+=1
                if TOP.get(b)!=d.block(x,y-1,z) or d.block(x,y,z) not in AIR or d.block(x,y+1,z) not in AIR:
                    continue
                stands[x,z]=(y,b)
    out={}
    for b,(ax,az) in refs.items():
        d=tiles[ax//16,az//16]; hh=d.raw.get("Heightmaps",{}).get("MOTION_BLOCKING_NO_LEAVES") if d.full else None
        at=packed(hh,(az%16)*16+ax%16,8) if hh else None
        near=[(x,z) for (x,z),(y,n) in stands.items() if n==b]
        pool=[]
        for x,z in near:
            y=stands[x,z][0]
            if not all(stands.get((x+dx,z+dz))==(y,b) for dx in (-1,0,1) for dz in (-1,0,1)):
                continue
            flatness=sum(stands.get((x+dx,z+dz))==(y,b) for dx in range(-2,3) for dz in range(-2,3))
            pool.append((-flatness,(x-ax)**2+(z-az)**2,x,z,y))
        result={"locate_block":[ax,72,az],"locate_status":d.raw.get("Status") if d.raw else None,
                "locate_saved_biome":d.biome(ax,72,az),"locate_top_height":at,
                "matched_surface_columns_all_bounded_windows":len(near),"at_least_3x3_level_candidates":len(pool)}
        out[b]=result
        if not pool:
            continue
        flat,dist,x,z,y=min(pool)
        seen={(x,z)}; todo=deque(seen); truncated=False
        while todo:
            cx,cz=todo.popleft()
            if len(seen)>=8192:
                truncated=True;break
            for dx,dz in CARDINAL:
                q=(cx+dx,cz+dz)
                if q in seen or q not in stands or stands[q][1]!=b or abs(stands[q][0]-stands[cx,cz][0])>1:
                    continue
                seen.add(q);todo.append(q)
        ring=[(a,c) for a,c in seen if 625<=(a-x)**2+(c-z)**2<=7225]
        result.update(feet_block=[x,y,z],centered_feet=[x+.5,y,z+.5],substrate=TOP[b],flat_same_5x5=-flat,
                      distance_to_biome_locate_squared=dist,connected_1step_dry_columns=len(seen),
                      connected_count_capped=truncated,connected_25_to_85_blocks=len(ring),
                      examples_in_ring=[[a,stands[a,c][0],c] for a,c in sorted(ring,key=lambda t:((t[0]-x)**2+(t[1]-z)**2,t))[:3]])
    return {"seed":doc["WorldGenSettings"]["seed"],"saved_tick":doc["Time"],"radius_chunks":radius,
            "counts":dict(count),"sections_containing_biome_palette_key":dict(pal),
            "sections_containing_key_substrate":dict(material_in_sections),"heightmap_surface_by_saved_quart":dict(surface),
            "sites":out,"limit":"Static, saved full-chunk durable stand model (flat 3x3, matching surface rule, two air blocks). Not a live player, biome jitter, spawn simulation, safe arrival by walking, light test or candidate-generated creature."}


def main():
    p=ArgumentParser()
    p.add_argument("world",type=Path)
    p.add_argument("--jar",type=Path)
    p.add_argument("--radius",type=int,default=5,choices=range(1,6))
    p.add_argument("--anchor",nargs=3,action="append",metavar=("BIOME","BLOCK_X","BLOCK_Z"))
    args=p.parse_args()
    refs=dict(LOCATE)
    if args.anchor:
        refs={}
        for label,x,z in args.anchor:
            if label not in TOP or label in refs:
                p.error("Use unique Far Rift biome suffixes")
            refs[label]=(int(x),int(z))
    value=find(args.world.resolve(strict=True),refs,args.radius)
    if args.jar:
        value["provided_data_only_control_jar_sha256"]=digest(args.jar)
    print(json.dumps(value,indent=2,sort_keys=True))

if __name__=="__main__":
    main()
