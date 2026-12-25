"""Independent raw marine core parity, actual inhabited district functions and wet return proof."""
from pathlib import Path
from collections import deque
import argparse,gzip,hashlib,json
from check_district_residents import nbt_lite,verify,need
# Explicit independently reviewed role stations; source shapes are read from actual bytes below.
PLAN={
'archive':[(8,'E',3,7,'prismarine_bricks',('bookshelf','cartography_table'),'wreck'),(12,'E',9,16,'dark_prismarine',('bookshelf','bookshelf'),None),(18,'E',21,27,'prismarine_bricks',('bookshelf','cartography_table'),'city_v013'),(23,'S',7,17,'prismarine_bricks',('bookshelf','crafting_table'),None)],
'market':[(8,'S',16,24,'dark_oak_planks',('dark_oak_planks','crafting_table'),'supply'),(13,'S',9,17,'dark_oak_planks',('cartography_table','loom'),None),(18,'E',8,15,'dark_oak_planks',('dark_oak_planks','crafting_table'),'city_v013'),(23,'S',20,28,'dark_oak_planks',('cartography_table','fletching_table'),None)],
'foundry':[(8,'E',3,7,'polished_blackstone_bricks',('smithing_table','polished_basalt'),'thermal'),(13,'E',15,22,'blackstone',('smithing_table','stonecutter'),None),(18,'S',7,16,'polished_blackstone_bricks',('smithing_table','polished_basalt'),'thermal'),(23,'E',7,14,'polished_blackstone_bricks',('smithing_table','crafting_table'),None)],
'ossuary':[(8,'E',13,19,'calcite',('bone_block','chiseled_stone_bricks'),'wreck'),(13,'S',6,13,'prismarine_bricks',('bone_block','chiseled_stone_bricks'),None),(18,'S',18,26,'calcite',('bone_block','chiseled_stone_bricks'),'city_v013'),(23,'E',20,27,'prismarine_bricks',('bone_block','chiseled_stone_bricks'),None)],
'relay':[(8,'S',3,9,'prismarine',('cartography_table','copper_block'),'city_v013'),(13,'E',4,11,'prismarine_bricks',('cut_copper','cartography_table'),None),(18,'E',20,26,'dark_prismarine',('copper_block','redstone_block'),'supply'),(23,'S',15,23,'prismarine_bricks',('cartography_table','cut_copper'),None)]}
SWIM={'minecraft:'+s for s in ('water','bubble_column','air')}
SOLID={'minecraft:'+s for s in ('prismarine','prismarine_bricks','dark_prismarine','sea_lantern','dark_oak_planks','polished_blackstone_bricks','blackstone','calcite','bone_block','polished_basalt','stripped_dark_oak_log','cut_copper','copper_block','redstone_block','bookshelf','cartography_table','crafting_table','smithing_table','chiseled_stone_bricks','glass','stone_bricks')}
DIR=((1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1))
def around(p):
    x,y,z=p
    for dx,dy,dz in DIR:yield (x+dx,y+dy,z+dz)
def traverse(nodes,start):
    need(set(start)<=nodes,('start missing',start))
    queue=deque(start);dist={p:0 for p in start}
    while queue:
        p=queue.popleft()
        for q in around(p):
            if q in nodes and q not in dist:dist[q]=dist[p]+1;queue.append(q)
    return dist
def read(p):
    raw=p.read_bytes();t=nbt_lite(gzip.decompress(raw));g={}
    for n in t['blocks']:
        q=tuple(n['pos']);need(q not in g,('duplicate source',q));entry=t['palette'][n['state']]
        g[q]=(entry['Name'],entry.get('Properties',{}),n.get('nbt'))
    return hashlib.sha256(raw).hexdigest(),t['size'],g
def name(grid,p):return grid.get(p,('',{},None))[0]
def audit(root):
    residents=verify(root,Path(__file__).resolve().parents[2],True);out={}
    for district,plan in PLAN.items():
        full=root/f'body_{district}_full.nbt';old=root/f'body_{district}.nbt';sha,size,g=read(full);_,os,previous=read(old)
        need(size==[31,27,31]and os==[25,27,25],('actual independent native box',district,size,os))
        need(all(g.get(p)==v for p,v in previous.items()),('original typed state or actual block entity altered',district))
        nodes={p for p,v in g.items()if v[0]in SWIM};air={p for p,v in g.items()if v[0]=='minecraft:air'}
        reachable=traverse(nodes,[(12,2,12)]);breathing=traverse(nodes,air)
        fullBearing={p for p,v in g.items()if v[0]in SOLID and v[2]is None};bearing=traverse(fullBearing,[p for p in fullBearing if p[1]==0])
        upper={p for p in air if p[1]>=20};need(len(upper)==34 and upper<=reachable.keys(),('actual reachable upper air bell',district,len(upper)))
        for x,y,z in upper:
            for dx,dy,dz in DIR:
                if dy>=0:need(name(g,(x+dx,y+dy,z+dz))not in ('','minecraft:water','minecraft:bubble_column'),('upper pocket side/roof leak',district,(x,y,z)))
        extraBE={p:v[2]for p,v in g.items()if v[2] is not None and p not in previous}
        need(len(extraBE)==3,('actual 2 loot+1 reading marker',district,len(extraBE)))
        markers=[p for p,nbt in extraBE.items()if nbt.get('id')=='minecraft:sign'];need(len(markers)==1,('role marker missing',district))
        receipts=[]
        for y,side,lo,hi,material,stations,reward in plan:
            def pos(across,along,h):return (across,h,along)if side=='E'else(along,h,across)
            floor={pos(a,n,y)for a in range(26,30)for n in range(lo,hi+1)
                if name(g,pos(a,n,y))in ('minecraft:'+material,'minecraft:sea_lantern')}
            need(len(floor)>=18 and floor<=bearing.keys(),('actual full mechanically bearing elevated floor',district,y,len(floor)))
            feet={(x,h+1,z)for x,h,z in floor if name(g,(x,h+1,z))=='minecraft:water'and name(g,(x,h+2,z))=='minecraft:water'}
            need(len(feet)>=15 and feet<=reachable.keys(),('actual 2-height wet access',district,y,len(feet)))
            max_air=max(breathing.get(p,10000)for p in feet);need(max_air<=35,('actual breath return distance',district,y,max_air))
            for z,station in zip((lo,hi),stations):
                at=pos(29,z,y+1);neighbor=pos(28,z,y+1)
                need(name(g,at)=='minecraft:'+station and neighbor in feet,('working object not adjacent to actual route',district,y,at,station))
            rewardRows=[(p,nbt)for p,nbt in extraBE.items()if p[1]==y+1 and nbt.get('id')=='minecraft:barrel']
            if reward:
                need(len(rewardRows)==1 and rewardRows[0][1].get('LootTable')=='riftstrata:chests/abyss/'+reward
                    and any(q in feet for q in around(rewardRows[0][0])),('actual reward access',district,y))
            else:need(not rewardRows,('unexpected new cache',district,y))
            # Actual continuous width-two access up the shaft, not an inferred platform label.
            risers=[n for n in range(lo,hi) if all(name(g,pos(a,v,h))=='minecraft:water'for a in (25,26)for v in (n,n+1)for h in range(2,y+4))]
            need(risers,('no physical swim riser',district,y))
            receipts.append(dict(y=y,supportedFloor=len(floor),twoHighWet=len(feet),nearestEntryMoves=min(reachable[p]for p in feet),farthestActualBreathMoves=max_air,physicalRiser=len(risers),stations=stations,actualReward=reward))
        out[district]=dict(rawSHA=sha,typed=len(g),originalExactTypedAndBE=len(previous),newUpperAirCells=len(upper),newRealCacheBEs=2,decks=receipts)
    return dict(scope='Actual source-only all five district NBTs, finite resident bodies and actual reachable supported functional levels; no native survival or FULL chunk proof',districts=out,residentProof=residents)
if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('root',type=Path);a=p.parse_args();print(json.dumps(audit(a.root),indent=2))
