import sys,json,gzip,re,hashlib
from pathlib import Path
sys.path.insert(0,'/workspace/scratch/8b668d397669/qa-repo/tools/fixtures/far_rift_life')
from collect_saved_population import read_chunk,palette,nbt_lite
p=Path('/tmp/rift-seep-native-61223')
a=p/'B--50119--64--138-pred-index-v6/FreshSeepQA'
b=p/'B--50119--62--136-swim2/FreshSeepQA'
r=json.loads((b.parent/'receipt.json').read_text())
assert r['exit']==0 and r['stop_eof'] and r['save_dimension_count']==4 and any('QA_SEEP_SWIM_PASS' in x for x in r['swim']),r
raw=(b.parent/'server.raw.log').read_bytes()
assert hashlib.sha256(raw).hexdigest()==r['sha']
assert any(line.endswith(b"Unmarked chunk [-62, -136] in minecraft:overworld for force loading") for line in raw.splitlines())
t=b/'data/chunks.dat'
if t.is_file():assert not nbt_lite(gzip.decompress(t.read_bytes()))['data'].get('Forced',[])
diff=[]
for x in range(-63,-60):
 for z in range(-137,-134):
  A=read_chunk(a/'region',x,z);B=read_chunk(b/'region',x,z)
  assert A and B and A['Status'].endswith('full') and B['Status'].endswith('full')
  for key in ('structures','block_entities','blending_data'):assert A.get(key)==B.get(key),(x,z,key)
  ss={s['Y']:s for s in A['sections']};tt={s['Y']:s for s in B['sections']};assert ss.keys()==tt.keys()
  for y,s in ss.items():
   t=tt[y];assert s.get('biomes')==t.get('biomes')
   u,v=s.get('block_states'),t.get('block_states')
   if u==v:continue
   assert u is not None and v is not None
   for i in range(4096):
    before,after=palette(u,i,4),palette(v,i,4)
    if before!=after:diff.append([(x*16+i%16,y*16+i//256,z*16+(i//16)%16),before,after])
print(json.dumps(dict(native=r['sha'],target_chunk_block_diff=[d for d in diff if (d[0][0]>>4,d[0][2]>>4)==(-62,-136)],nine_chunk_diff=diff,receipt=r),indent=2))
