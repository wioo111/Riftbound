"""Read-only conservative geometry estimate from saved FULL anvil terrain; no game API claim."""
from pathlib import Path
import sys, json, re
from functools import lru_cache
ROOT=Path(__file__).resolve().parents[1]
world=Path(sys.argv[1]).resolve()
out=Path(sys.argv[2])
base=(ROOT/'native-cave-route-readback.py').read_text().split('# Geometry proof')[0].replace('@lru_cache(maxsize=400)','@lru_cache(maxsize=72)')
sys.argv=['read',str(world),'2029']
ns={};exec(base,ns)
chunk=ns['chunk'];state0=ns['state']
AIR={'minecraft:air','minecraft:cave_air','minecraft:void_air'}
SOLID={'minecraft:'+x for x in ['stone','granite','diorite','andesite','deepslate','tuff','dirt','grass_block','coarse_dirt','rooted_dirt','podzol','sand','red_sand','gravel','clay','sandstone','red_sandstone','terracotta','packed_mud','moss_block']}
BIOMES={'minecraft:swamp','minecraft:mangrove_swamp','minecraft:river','minecraft:frozen_river','minecraft:beach'}
DIRS=((1,0),(-1,0),(0,1),(0,-1))
@lru_cache(maxsize=180000)
def state(x,y,z):
    c=chunk('region',x>>4,z>>4)
    if c is None or c.get('Status') not in ('full','minecraft:full'):return 'UNPROVEN'
    return state0(x,y,z)
@lru_cache(maxsize=20000)
def quart(qx,qy,qz):
    x,y,z=qx*4,qy*4,qz*4
    c=chunk('region',x>>4,z>>4)
    if c is None or c.get('Status') not in ('full','minecraft:full'):return 'UNPROVEN'
    sec=next((s for s in c.get('sections',[]) if s['Y']==y>>4),None)
    bs={} if sec is None else sec.get('biomes',{})
    pal=bs.get('palette',[])
    if len(pal)==1:return pal[0]
    if not pal:return 'UNPROVEN'
    bits=(len(pal)-1).bit_length();per=64//bits
    i=((qy&3)<<4)|((qz&3)<<2)|(qx&3)
    return pal[(bs['data'][i//per]>>((i%per)*bits))&((1<<bits)-1)]
def allowed_biome(x,y,z):
    qx,qy,qz=(x-2)//4,(y-2)//4,(z-2)//4
    # Conservative: all eight possible fiddled-biome corners must be in the whitelist.
    return all(quart(qx+dx,qy+dy,qz+dz) in BIOMES for dx in (0,1) for dy in (0,1) for dz in (0,1))
def height(c,k,x,z):
    a=c.get('Heightmaps',{}).get(k);i=(z&15)*16+(x&15)
    if not a:return None
    return ((a[i//7]>>((i%7)*9))&511)-64
def dry(x,y,z):
    return state(x,y,z) in AIR and state(x,y+1,z) in AIR and state(x,y-1,z) in SOLID
def water(x,y,z):
    return state(x,y,z)=='minecraft:water' and state(x,y+1,z) in AIR and state(x,y-1,z) in SOLID
def wet_near(x,y,z):
    return water(x,y,z) or any(water(x+dx,y+dy,z+dz) for dx,dz in DIRS for dy in (0,-1))
def extra(x,y,z):
    for dx,dz in DIRS:
        if not dry(x+dx,y,z+dz):continue
        for ex,ez in DIRS:
            if (ex,ez)==(-dx,-dz):continue
            for dy in (0,-1):
                if water(x+dx+ex,y+dy,z+dz+ez):return [x+dx,y,z+dz,x+dx+ex,y+dy,z+dz+ez]
    return None
anchors=[('rain_northeast_swamp',(2108,75,-2948)),('clear_southwest_river',(-3216,64,1836)),('clear_northwest_swamp',(-2690,70,-3894)),('clear_far_east_beach',(3376,63,-504))]
results={}
for name,(cx,cy,cz) in anchors:
    eligible=[]; old=[]; added=[]; targets=[]
    # Sample the same 26..68 block ring (three-dimensional) used by the live probe, not whole world.
    for gx in range((cx-80)>>4,((cx+80)>>4)+1):
      for gz in range((cz-80)>>4,((cz+80)>>4)+1):
        c=chunk('region',gx,gz)
        if c is None or c.get('Status') not in ('full','minecraft:full'):continue
        for x in range(max(cx-80,gx*16),min(cx+81,gx*16+16)):
          for z in range(max(cz-80,gz*16),min(cz+81,gz*16+16)):
            y0=height(c,'MOTION_BLOCKING_NO_LEAVES',x,z);sky=height(c,'WORLD_SURFACE',x,z)
            if y0 is None or sky is None:continue
            for y in range(y0-1,y0+2):
              if y<sky:continue
              d=(x-cx)**2+(y-cy)**2+(z-cz)**2
              if not 26**2<=d<=68**2:continue
              if not dry(x,y,z) or not allowed_biome(x,y,z):continue
              p=[x,y,z];eligible.append(p)
              if wet_near(x,y,z):old.append(p)
              else:
                route=extra(x,y,z)
                if route:added.append(p);targets.append({'spawn':p,'middle':route[:3],'shallow_water':route[3:]})
    results[name]={'anchor':[cx,cy,cz],'dry_sky_possible_vanilla_biome_conservative_sites':len(eligible),'existing_one_step':len(old),'additional_two_step':len(added),'two_step_total':len(old)+len(added),'old_sample':old[:10],'new_routes_sample':targets[:20]}
    print(name,results[name]['existing_one_step'],results[name]['additional_two_step'],flush=True)
    state.cache_clear();quart.cache_clear();chunk.cache_clear()
report={'world':str(world),'scope':'Saved FULL chunks, conservative natural support whitelist + feet/head air + heightmap unobstructed + all eight biome corners in allowed list; real block geometry; no light RNG or live engine collision, no actual spawn rate. One-step vs two-step path uses exact same candidate universe. Additional route must have a dry, supported, unobstructed same-height intermediate and supported one-block water at same or y-1; no wall/overhang/deep-water/void path. Counts are conservative estimated lower-bound subset, not exact runtime registration outcomes.','results':results}
out.write_text(json.dumps(report,indent=2)+'\n')
