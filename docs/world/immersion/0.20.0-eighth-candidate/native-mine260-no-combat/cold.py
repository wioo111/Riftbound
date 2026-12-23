from pathlib import Path
import io,struct,gzip,zlib,sys,hashlib,math,json,re
from functools import lru_cache
ws=Path('${QA_WORKSPACE}')
src=ws/'qa-wildlife-20261223/native-cave-route-readback.py'
text=src.read_text()
exec(text[text.index('def nbt('):text.index('AIR=')])
world=Path(sys.argv[1]).resolve(strict=True)
original=ws/'qa-wildlife-20261223/runtime-20261222-161532/Wild275Synthetic'
uid='b9193801-2a54-3f1d-9001-d6db8e808cad'
def inspect(world,prior):
 global LEVEL
 LEVEL=world
 chunk.cache_clear()
 root=chunk('region',-68,-251)
 c=chunk('region',-1085>>4,-3999>>4)
 assert root['Status']=='minecraft:full' and c['Status']=='minecraft:full'
 assert root['structures']['starts']['riftstrata:expansion_mine']['id']=='riftstrata:expansion_mine'
 box=next(b for b in c['block_entities'] if (b.get('x'),b.get('y'),b.get('z'))==(-1085,-12,-3999))
 assert box['id']=='minecraft:barrel'
 level=nbt(gzip.decompress((world/'level.dat').read_bytes()))['Data']
 assert level['WorldGenSettings']['seed']==948123
 for f in world.rglob('forcedchunks.dat'):
  assert not nbt(gzip.decompress(f.read_bytes())).get('data',{}).get('Forced',[])
 actor=world/'playerdata'/f'{uid}.dat'
 if prior:
  assert box['LootTable']=='riftstrata:chests/wilderness/mine' and box['LootTableSeed']==1155313135473610121 and not actor.exists()
  return {'root':[-68,-251],'barrel':box,'originalActorAbsent':True}
 assert 'LootTable' not in box and not box.get('Items')
 a=nbt(gzip.decompress(actor.read_bytes()))
 assert a['playerGameType']==0 and a['Health']>0 and math.dist(a['Pos'],[-1080.5,-12,-3990.5])<.15
 items=a['Inventory']
 assert sum(i['Count'] for i in items if i['id']=='riftstrata:miners_lamp')==1
 assert sum(i['Count'] for i in items if i['id']=='riftstrata:corrosion_bottle')==1
 assert all(not i.get('tag',{}).get('Damage',0) for i in items if i['id']=='minecraft:iron_sword')
 raw=(world.parent/'native.log').read_text()
 assert 'All dimensions are saved' in raw
 ends=[l for l in raw.splitlines() if 'ACTUAL_SITE_LOOT260 END ' in l]
 assert len(ends)==1 and 'nativeReturn success' in ends[0] and 'desiredRelic=true' in ends[0]
 assert 'defenseHits=0 incomingHurt=0 shieldBlocks=0' in ends[0]
 return {'root':[-68,-251],'barrel':box,'UUID':uid,'health':a['Health'],'pos':a['Pos'],'inventory':items,'nativeLogSha':hashlib.sha256((world.parent/'native.log').read_bytes()).hexdigest(),'scope':'controlled native survival actual no attack/incoming hurt/shield block, not unassisted independent discovery'}
before=inspect(original,True)
if world==original:
 print(json.dumps({'preflight':'PASS',**before},default=str,indent=2));sys.exit(0)
print(json.dumps({'preflight':before,'cold':'PASS',**inspect(world,False)},default=str,indent=2))
