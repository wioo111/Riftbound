from pathlib import Path
import io,struct,gzip,zlib,sys,hashlib,math,json
from functools import lru_cache
ws=Path('${QA_WORKSPACE}')
src=(ws/'qa-wildlife-20261223/native-cave-route-readback.py').read_text()
exec(src[src.index('def nbt('):src.index('AIR=')])
original=ws/'qa-route271-gui/lost-village-specific-candidate/native-fixture/run-12042-lost-B/LostChart271Synthetic'
uid='f2710002-1c5d-4ea9-916e-811882631127'
def inspect(world,prior):
 global LEVEL
 LEVEL=world;chunk.cache_clear()
 root=chunk('region',48,16);entrance=chunk('region',735>>4,255>>4)
 assert root['Status']=='minecraft:full' and entrance['Status']=='minecraft:full'
 st=root['structures']['starts']['riftstrata:long_night/lost_village']
 assert st['id']=='riftstrata:long_night/lost_village'
 assert [735,138,233,768,155,256] in [q['BB'] for q in st['Children']]
 assert nbt(gzip.decompress((world/'level.dat').read_bytes()))['Data']['WorldGenSettings']['seed']==2029
 for f in world.rglob('forcedchunks.dat'):
  assert not nbt(gzip.decompress(f.read_bytes())).get('data',{}).get('Forced',[])
 actor=world/'playerdata'/f'{uid}.dat'
 a=nbt(gzip.decompress(actor.read_bytes()))
 assert a['playerGameType']==0 and a['Health']>0
 items=a['Inventory']
 assert len(items)==1 and items[0]['Slot']==3 and items[0]['id']=='minecraft:filled_map' and items[0]['Count']==1
 chart=items[0]['tag'];key=chart['RiftstrataWayfinding']
 assert key=={'dimension':'minecraft:overworld','anchor':202035262648459,'target':'riftstrata:lost_village'} and chart['map']==1
 assert chart['Decorations']==[{'x':735.0,'z':255.0,'id':'+','type':4,'rot':180.0}]
 target=[767.5,144,253.5] if prior else [735.5,139,255.5]
 assert math.dist(a['Pos'],target)<.15
 f=world/'data/map_1.dat';mapdata=nbt(gzip.decompress(f.read_bytes()))['data']
 assert mapdata['dimension']=='minecraft:overworld'
 meta={k:mapdata[k] for k in ('xCenter','zCenter','scale','dimension','locked','trackingPosition','unlimitedTracking')}
 out={'actor':uid,'pos':a['Pos'],'health':a['Health'],'actualMap':chart,'mapMetadata':meta,'mapFileSha':hashlib.sha256(f.read_bytes()).hexdigest(),'structureRoot':[48,16],'pieceBB':st['Children'][0]['BB']}
 if prior:assert out['mapFileSha']=='dd2fbf2f91b45910d71984b84364dae6081c597a120e711ccb8e9cf2c9741306'
 else:
  raw=(world.parent/'native.log').read_text();assert 'HELD_CHART273 END reason=PASS' in raw and 'All dimensions are saved' in raw and 'OUTSIDE_VILLAGE' in raw
  out['nativeRawSha']=hashlib.sha256((world.parent/'native.log').read_bytes()).hexdigest()
 return out
before=inspect(original,True);world=Path(sys.argv[1]).resolve()
if world==original:print(json.dumps({'preflight':'PASS',**before},indent=2));sys.exit(0)
after=inspect(world,False)
assert before['actualMap']==after['actualMap'] and before['mapMetadata']==after['mapMetadata']
print(json.dumps({'cold':'PASS','before':before,'after':after,'note':'Map pixels may legitimately update while retaining original map identity and decoration; no replacement map.'},indent=2))
