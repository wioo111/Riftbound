import sys,json,gzip,hashlib
from pathlib import Path
sys.path.insert(0,'/workspace/scratch/8b668d397669/qa-repo/tools/fixtures/far_rift_life')
from collect_saved_population import read_chunk,palette,nbt_lite,normal_uuid
root=Path(sys.argv[1]);a=Path('/tmp/rift67-fish/r5-0a8/native-A/TidalFish67Synthetic');b=root/'TidalFish67Synthetic'
H=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
r=json.loads((root/'fish-boundary.receipt.json').read_text());assert r['clean'] and r['exit']==0 and r['no_force'] and 'TIDE108_NATIVE RESULT PASS' in r['result'];assert H(root/'fish-boundary.raw.log')==r['raw_sha']
warm=json.loads((a.parent/'terminal.json').read_text());assert {f.relative_to(a).as_posix():H(f) for f in a.rglob('*') if f.is_file() and f.name!='session.lock'}==warm['final_world']
cache={}
def state(p,x,y,z):
 c=(p,x//16,z//16)
 if c not in cache:cache[c]=read_chunk(p/'region',*c[1:])
 t=cache[c];assert t['Status'].endswith('full');s=next(q for q in t['sections'] if q['Y']==y//16);return palette(s['block_states'],(y%16)*256+(z%16)*16+x%16,4)
rows=[]
for x in range(366,375):
 for y in range(60,65):
  for z in range(-548,-539):
   u=state(a,x,y,z);v=state(b,x,y,z);assert u==v;rows.append([x,y,z,v])
for x,y,z in [(370,28,-546),(370,28,-542),(370,28,-544)]:assert state(a,x,y,z)==state(b,x,y,z)
def read(p):return nbt_lite(gzip.decompress(p.read_bytes()))
for p in (a,b):
 q=p/'data/chunks.dat'
 if q.exists():assert not read(q)['data'].get('Forced',[])
ids={'10800000-0000-4000-8000-000000000001','10800000-0000-4000-8000-000000000002'}
for p in (a,b):
 for x in (22,23):
  for z in (-35,-34):
   c=read_chunk(p/'entities',x,z)
   if c:
    assert not any(normal_uuid(v) in ids for v in c.get('Entities',[]) if 'UUID' in v)
actor=read(b/'playerdata/67000000-0000-4000-8000-000000000067.dat');assert actor['Health']==20 and actor['playerGameType']==0
print(json.dumps({'raw':r['raw_sha'],'untouchedDonor':True,'surfaceTypedEqual':len(rows),'surfaceHash':hashlib.sha256(json.dumps(rows,separators=(',',':'),sort_keys=True).encode()).hexdigest(),'originalFrameGapCoreUnchanged':True,'noForce':True,'controlledCodAbsentInRelevantColdEntityChunks':True,'actorPos':actor['Pos'],'health':actor['Health']},indent=2))
