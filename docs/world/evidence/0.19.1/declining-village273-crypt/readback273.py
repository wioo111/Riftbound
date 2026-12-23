"""Independent cold Anvil readback after exit; no server or source mutations."""
from pathlib import Path
import sys, uuid, struct, json, hashlib
root=Path(__file__).resolve().parents[3]
ns={}
exec((root/'qa-wildlife-20261223/read_residents_nbt.py').read_text().split('\nids=')[0],ns)
chunk=ns['chunk']
expected={struct.unpack('>iiii',uuid.UUID(s).bytes) for s in ('645a364d-b5be-4b93-8562-e1589ee3ea92','22643575-06a2-4f07-8ccc-847ea0b39050')}
found=[]
for cx in range(9,13):
 for cz in range(60,64):
  for e in (chunk('entities',cx,cz) or {}).get('Entities',[]):
   x,y,z=e.get('Pos',[0,0,0]);uid=tuple(e.get('UUID',[]))
   if uid in expected or (e.get('id')=='minecraft:villager' and 156<=x<201 and 51<=y<85 and 970<=z<1008):
    found.append(dict(uuid=str(uuid.UUID(bytes=struct.pack('>iiii',*uid))),raw_uuid=uid,id=e.get('id'),position=e.get('Pos'),sleeping=e.get('SleepingX'),villagerData=e.get('VillagerData')))
assert len(found)==2 and {f['raw_uuid'] for f in found}==expected and all(f['id']=='minecraft:villager' and f['sleeping'] is None for f in found),found
b=[b for b in chunk('region',10,62)['block_entities'] if (b['x'],b['y'],b['z'])==(167,59,995)]
assert len(b)==1 and b[0]['LootTable']=='riftstrata:chests/long_night/crypt' and b[0]['LootTableSeed']==-7147484035237769695,b
print(json.dumps({'native_residents':found,'crypt':b,'source':'cold saved world; no restart claimed'},ensure_ascii=False,default=str,indent=2))
