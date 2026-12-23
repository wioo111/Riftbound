import sys,json,hashlib,gzip
from pathlib import Path
from collections import Counter
sys.path.insert(0,'/workspace/scratch/8b668d397669/qa-repo/tools/fixtures/far_rift_life')
from collect_saved_population import read_chunk,Terrain,palette,nbt_lite
p=Path('/tmp/rift-seep-native-61223')
seed=-50119
cases=[(-999,38,-2182,2),(-983,39,-2169,3)]
shape=[(-3,0,1,'tuff'),(-2,0,0,'smooth_basalt'),(-2,1,0,'smooth_basalt'),(-2,2,0,'calcite'),(-2,0,1,'calcite'),(-2,1,1,3),(-1,0,0,'calcite'),(-1,1,0,2),(2,0,-1,'smooth_basalt'),(2,1,-1,'calcite'),(2,0,0,'tuff'),(2,1,0,2),(3,0,-1,'calcite'),(3,1,-1,1)]
o={}
for arm in ('A','B'):
 home=p/f'{arm}--50119--64--138-pred-index-v6'
 if not (home/'receipt.json').exists():continue
 j=json.loads((home/'receipt.json').read_text());assert j['exit']==0 and j['confirmed']==16 and j['stop_eof'] and j['removed_tickets'] and j['save_dimension_count']==4,j
 raw=(home/'server.raw.log').read_bytes();assert hashlib.sha256(raw).hexdigest()==j['sha'] and b'QA_SEEP_NATIVE_RAW_INDEX 0 riftstrata:hydrothermal_vents' in raw and b'QA_SEEP_NATIVE_RAW_DONE 1' in raw
 w=home/'FreshSeepQA'; assert nbt_lite(gzip.decompress((w/'level.dat').read_bytes()))['Data']['WorldGenSettings']['seed']==seed
 f=w/'data/chunks.dat'
 if f.is_file():assert not nbt_lite(gzip.decompress(f.read_bytes()))['data'].get('Forced',[])
 rr=[]
 for x,y,z,k in cases:
  t=Terrain(read_chunk(w/'region',x>>4,z>>4));assert t.full and t.raw['DataVersion']==3465 and not any(t.raw['structures']['starts'].values()) and not any(t.raw['structures']['References'].values())
  def at(a,b,c):
   u,v=[(a,c),(-c,a),(-a,-c),(c,-a)][k];return x+u,y+b,z+v
  def get(p):
   a,b,c=p;assert a>>4==x>>4 and c>>4==z>>4
   d=t.section[b//16]['block_states'];return palette(d,b%16*256+c%16*16+a%16,4)
  actual=[]; others=[]
  for a,b,c,k0 in shape:
   q=at(a,b,c);s=get(q);actual.append([q,s])
   target={'Name':'minecraft:sea_pickle','Properties':{'pickles':str(k0),'waterlogged':'true'}} if isinstance(k0,int) else {'Name':'minecraft:'+k0}
   if s!=target:
    assert k0=='tuff' and s=={'Name':'minecraft:deepslate_copper_ore'},(q,target,s)
    others.append(q)
  body=[];floor=[]
  for u in (0,1):
   for v in range(-4,5):
    floor.append([at(u,-1,v),get(at(u,-1,v))])
    for h in range(4):
     q=at(u,h,v);s=get(q)
     assert t.biome(*q) in ('minecraft:deep_ocean','minecraft:deep_cold_ocean','minecraft:deep_lukewarm_ocean')
     assert (s=={'Name':'minecraft:water','Properties':{'level':'0'}} or s['Name'] in ('minecraft:seagrass','minecraft:tall_seagrass','minecraft:kelp','minecraft:kelp_plant')),(q,s)
     body.append([q,s])
  assert all(k['Name'] in {'minecraft:'+v for v in ('sand','gravel','stone','deepslate','andesite','clay','copper_ore','deepslate_copper_ore')} for _,k in floor),floor
  rr.append(dict(origin=[x,y,z],rot=k,materials=actual,replaced_tuff=others,wet_route=body,floors=floor))
 o[arm]=dict(native_raw_sha=j['sha'],real_fresh_chunks=j['confirmed'],sites=rr)
if 'B' in o:assert o['A']['sites']==o['B']['sites'],'paired shape/route differences'
print(json.dumps(o,indent=2))
