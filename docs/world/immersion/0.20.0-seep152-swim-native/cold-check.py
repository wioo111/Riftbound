import sys,json,gzip,hashlib
from pathlib import Path
sys.path.insert(0,'/workspace/scratch/8b668d397669/qa-repo/tools/fixtures/far_rift_life')
from collect_saved_population import read_chunk,palette,nbt_lite
root=Path('/tmp/rift152-swim-current/run-20261223-191238');a=Path('/tmp/rift-seep-native-61223/B--50119--64--138-pred-index-v6/FreshSeepQA');b=root/'FreshSeepQA';r=json.loads((root/'swim.receipt.json').read_text());H=lambda p:hashlib.sha256(p.read_bytes()).hexdigest();assert r['clean'] and r['no_force'] and r['exit']==0 and 'SEEP152_NATIVE RESULT PASS' in r['result'];assert H(root/'swim.raw.log')==r['raw_sha'];t=b/'data/chunks.dat'
if t.is_file():assert not nbt_lite(gzip.decompress(t.read_bytes()))['data'].get('Forced',[])
def tree(d):
 files=[f for f in sorted(d.rglob('*')) if f.is_file() and f.name!='session.lock'];return len(files),hashlib.sha256(''.join(H(f)+'  '+f.relative_to(d).as_posix()+'\n' for f in files).encode()).hexdigest()
assert tree(a)==(26,'bf27dafb4578304d0b26699a3dd31af3f11b1863d38e3de442f326d123edccc7')
A=read_chunk(a/'region',-62,-136);B=read_chunk(b/'region',-62,-136);assert A and B and A['Status'].endswith('full') and B['Status'].endswith('full')
for key in ('structures','block_entities','blending_data'):assert A.get(key)==B.get(key),key
def get(ch,x,y,z):
 t=next(s for s in ch['sections'] if s['Y']==y//16);return palette(t['block_states'],(y%16)*256+(z%16)*16+x%16,4)
rows={};
for x,y,z,n in [(-984,40,-2172,1),(-983,40,-2171,2),(-983,40,-2168,2),(-982,40,-2167,3)]:
 u=get(A,x,y,z);v=get(B,x,y,z);assert u==v and v['Name']=='minecraft:sea_pickle' and v['Properties']['waterlogged']=='true' and int(v['Properties']['pickles'])==n;rows[str((x,y,z))]=v
lane={};
for x in range(-987,-978):
 for z in (-2169,-2170):
  for y in (39,40):
   u,v=get(A,x,y,z),get(B,x,y,z);assert v['Name'] in ('minecraft:water','minecraft:kelp','minecraft:kelp_plant','minecraft:seagrass','minecraft:tall_seagrass'),(x,y,z,v);lane[str((x,y,z))]={'before':u,'after':v}
uid='40afa716-507d-49ef-843c-267f7f97d275';p=nbt_lite(gzip.decompress((b/'playerdata'/f'{uid}.dat').read_bytes()));pos=p['Pos'];assert p['Health']==20 and p['playerGameType']==0 and not p.get('ActiveEffects',[]) and not p['Inventory'] and p['Air']>0 and sum((x-y)**2 for x,y in zip(pos,[-986.5,39.75,-2168.5]))<.01
print(json.dumps({'raw':r['raw_sha'],'sourceTree':tree(a),'pickles':rows,'lanes':lane,'actor':{'Pos':pos,'Health':p['Health'],'Air':p['Air'],'Inventory':p['Inventory'],'gameType':p['playerGameType']},'no_force':True},indent=2))
