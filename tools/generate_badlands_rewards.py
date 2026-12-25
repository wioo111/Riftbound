#!/usr/bin/env python3
"""Production loot for the 17 authored sample-inventory containers.
Keep all 9 existing loot-table links and all 26 canonical coordinates.
Each new table retains the authored survival provisions and gives a
region-appropriate registered Riftstrata reward; one roll, no re-fill.
"""
import json,sys
from pathlib import Path
R=Path(__file__).resolve().parents[1]
index=json.loads((R/'art/world/badlands/integration.json').read_text())
out=R/'src/main/resources/data/riftstrata/loot_tables/chests/production/badlands'
# index -> registered reward and count. A costly armament is reserved to
# the defended stores, while roadside caches carry modest usable supplies.
rewards={
0:('ringing_arrow',4),1:('hunter_stew',2),2:('hunter_finger',1),
3:('dried_mutton',3),4:('scrap_copper_parts',2),5:('rusted_iron_parts',3),
6:('life_crystal',1),7:('armor_piercing_arrow',8),8:('nightwatch_crossbow',1),
9:('rusted_iron_parts',4),10:('scrap_copper_parts',5),11:('miner_beacon_lamp',1),
12:('holy_salt_bottle',2),13:('iron_coffin_nail',1),14:('miners_lamp',1),
15:('ash_oath_sword',1),25:('ringing_arrow',6)}
def pool(item,count):
    x={'type':'minecraft:item','name':item}
    if count!=1:x['functions']=[{'function':'minecraft:set_count','count':count}]
    return {'rolls':1,'entries':[x]}
files={}
for i,c in enumerate(index['containers']):
    if c['table'] is not None:continue
    assert i in rewards
    reward,n=rewards[i]
    assert (R/'src/main/resources/assets/riftstrata/models/item'/f'{reward}.json').is_file(),reward
    name='deep_hall' if c['block']==[110,10,8] else f'cache_{i}'
    pools=[pool('minecraft:'+item,count) for item,count in c['sample_items']]
    pools.append(pool('riftstrata:'+reward,n))
    if name=='deep_hall':pools.append(pool('riftstrata:old_king_seal',1))
    files[name+'.json']=json.dumps({'type':'minecraft:chest','pools':pools},indent=2)+'\n'
assert len(files)==17 and len(index['containers'])==26
if '--check' in sys.argv:
    for name,val in files.items():assert (out/name).read_text()==val,name
else:
    out.mkdir(parents=True,exist_ok=True)
    for name,val in files.items():(out/name).write_text(val)
assert {p.name for p in out.glob('*.json')}==set(files)
assert (R/'src/main/resources/assets/riftstrata/models/item/old_king_seal.json').is_file()
print(f'BADLANDS_LOOT {len(files)} source-linked tables, 9 original references, 26 unique containers')
