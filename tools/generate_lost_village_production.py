#!/usr/bin/env python3
"""Lossless source voxel export and native role-specific vanilla loot tables."""
from pathlib import Path
import hashlib,json,gzip,sys
import numpy as np
R=Path(__file__).resolve().parents[1];A=R/'art/world/lost_village'
sys.path.insert(0,str(A))
import scene as s
from check_scene import check
O=R/'src/main/resources/data/riftstrata/lost_village_production'
L=R/'src/main/resources/data/riftstrata/loot_tables/chests/reshape/lost_village'
def sha(b):return hashlib.sha256(b).hexdigest()
def js(o):return (json.dumps(o,ensure_ascii=False,indent=2,sort_keys=True)+'\n').encode()
proof=check();out={};parts=[];raw=s.V.astype('<u2').tobytes();rebuilt=np.zeros_like(s.V)
for x in range(0,144,16):
 for z in range(0,144,16):
    order=len(parts);name=f'parts/{order:03}.bin.gz'
    tile=s.V[x:x+16,z:z+16,:];data=tile.astype('<u2').tobytes()
    out[name]=gzip.compress(data,compresslevel=9,mtime=0)
    rebuilt[x:x+16,z:z+16,:]=np.frombuffer(gzip.decompress(out[name]),dtype='<u2').reshape(16,16,64)
    parts.append(dict(order=order,origin=[x,0,z],size=[16,64,16],solids=int(np.count_nonzero(tile))))
assert np.array_equal(rebuilt,s.V) and len(parts)==81
geologic={i for i,m in enumerate(s.palette) if m.split(':')[0]in {'stone','andesite','dirt','grass_block','coarse_dirt','packed_mud'}}
mask=bytearray();trim=0
for x in range(144):
 for z in range(144):
    col=s.V[x,z,:];high=int(np.flatnonzero(col)[-1])
    basal=0
    while basal<=high and col[basal] in geologic:basal+=1
    low=max(0,basal-4)
    if x in (0,143)or z in (0,143):low=0
    else:
        for xx,zz in ((x-1,z),(x+1,z),(x,z-1),(x,z+1)):
            vacancies=np.flatnonzero(s.V[xx,zz,:low]==0)
            if len(vacancies):low=min(low,int(vacancies[0]))
        assert all(s.V[xx,zz,y] for xx,zz in ((x-1,z),(x+1,z),(x,z-1),(x,z+1))for y in range(low))
    assert all(v in geologic for v in col[:low]);trim+=low;mask.extend((low,high))
out['column-mask.bin.gz']=gzip.compress(mask,9,mtime=0)
out['palette.txt']=('\n'.join(s.palette)+'\n').encode()
out['parts.tsv']=('# order\tx\ty\tz\tdx\tdy\tdz\n'+'\n'.join('\t'.join(map(str,[p['order'],*p['origin'],*p['size']]))for p in parts)+'\n').encode()
index=dict(size=[144,64,144],version=1,parts=parts,areas=s.roles,route_support_blocks=s.routes,containers=s.caches,archaeology=s.archaeology,encounters=s.encounters,actors=s.actors,markers=s.markers)
out['integration.json']=js(index)
out['source-manifest.json']=js(dict(gridSHA=sha(raw),paletteSHA=sha(out['palette.txt']),integrationSHA=sha(out['integration.json']),sourceSolids=proof['sourceSolids'],hiddenBasalSolidRows=trim,visibleOrTypedSolids=proof['sourceSolids']-trim,columnMaskSHA=sha(mask),parts=len(parts),partsSHA={n:sha(v)for n,v in out.items()if n.startswith('parts/')}))
# Existing registered items and existing native loot tables; one key opens the
# optional crypt and is issued once from the reachable refuge keepsake.
def item(name,a=1,b=1):
    if ':'not in name:name='minecraft:'+name
    o=dict(type='minecraft:item',name=name)
    if (a,b)!=(1,1):o['functions']=[dict(function='minecraft:set_count',count=dict(type='minecraft:uniform',min=a,max=b))]
    return o
def nested(name):return dict(type='minecraft:loot_table',name=name)
def pool(*entries):return dict(rolls=1,entries=list(entries))
r='riftstrata:'
old='riftstrata:chests/long_night/'
rewards={
'road_supply':[pool(item('bread',2,4),item('cooked_beef',2,3)),pool(item('torch',4,8))],
'home_luggage':[pool(item('bread',2,3)),pool(item('leather',2,4),item('string',3,6))],
'loft_belongings':[pool(item(r+'ash_pocket_watch')),pool(item('gold_nugget',4,8),item('paper',3,6))],
'barn_tools':[pool(item('iron_ingot',1,3),item(r+'rusted_iron_parts',2,4)),pool(item('lead'))],
'hayloft':[pool(item('leather',3,5)),pool(item('wheat',4,8),item('bread',2,4))],
'orchard_tools':[pool(item('apple',3,5)),pool(item('bone_meal',3,6),item('iron_ingot',1,2))],
'well_cache':[pool(item(r+'holy_salt_bottle')),pool(item('torch',3,6))],
'cartographer_cache':[pool(nested(old+'cartographer')),pool(item('paper',4,8))],
'forge_cache':[pool(nested(old+'blacksmith')),pool(item('coal',4,8))],
'grain_supplies':[pool(item('bread',4,7)),pool(item('wheat',5,9))],
'shelter_supplies':[pool(item(r+'ward_candle',1,2)),pool(item('cooked_porkchop',3,5))],
'refuge_rations':[pool(item('golden_apple'),item('cooked_beef',4,6)),pool(item(r+'holy_salt_bottle'))],
'refuge_keepsake':[pool(item(r+'grave_key')),pool(item(r+'iron_coffin_nail'))],
'crypt_relic':[pool(nested(r+'chests/crafts/lost_village_crypt')),pool(item(r+'blood_rosary'))],
'cemetery_ward':[pool(item(r+'ward_candle')),pool(item('bone',3,6))],
'evacuation_luggage':[pool(item(r+'hollow_mask')),pool(item('bread',2,4),item('emerald',1,2))]}
assert set(rewards)=={c['key']for c in s.caches}
verify='--check'in sys.argv
def finish(root,files):
    for n,data in files.items():
        p=root/n
        if verify:assert p.read_bytes()==data,n
        else:p.parent.mkdir(parents=True,exist_ok=True);p.write_bytes(data)
    assert {str(p.relative_to(root))for p in root.rglob('*')if p.is_file()}==set(files)
finish(O,out);finish(L,{name+'.json':js(dict(type='minecraft:chest',pools=rows))for name,rows in rewards.items()})
print('LOST_VILLAGE_SOURCE', 'CHECK'if verify else 'EXPORT',len(parts),proof['sourceSolids'],'hidden',trim,'source bytes',sum(map(len,out.values())),'loot',len(rewards))
