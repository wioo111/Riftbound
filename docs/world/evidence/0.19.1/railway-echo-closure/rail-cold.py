from pathlib import Path
import sys,json,gzip
r='/workspace/scratch/8b668d397669/qa-repo/tools/fixtures/far_rift_life'
sys.path.insert(0,r)
from collect_saved_population import read_chunk,Terrain,palette,nbt_lite
p=Path(sys.argv[1])
saved=nbt_lite(gzip.decompress((p/'level.dat').read_bytes()))
assert saved['Data']['WorldGenSettings']['seed']==12001
f=p/'data/chunks.dat'
assert not f.exists() or not nbt_lite(gzip.decompress(f.read_bytes()))['data'].get('Forced',[])
c={x:Terrain(read_chunk(p/'region',x,191)) for x in (0,1)}
assert all(t.full and t.raw['DataVersion']==3465 for t in c.values())
start=c[0].raw['structures']['starts']['riftstrata:ancient_waystation']
piece=start['Children'][0]
assert piece['pool_element']['location']=='riftstrata:ancient/waystation_living_railway' and [piece[k] for k in ('PosX','PosY','PosZ')]==[0,88,3056] and piece['rotation']=='NONE',piece
def state(x,y,z):
 return palette(c[x//16].section[y//16]['block_states'],(y%16)*256+(z%16)*16+x%16,4)
def check(q,name,**props):
 s=state(*q); assert s['Name']=='minecraft:'+name and all(s['Properties'][k]==v for k,v in props.items()),(q,s)
 return s
states={}
for x in range(2,23):
 b=x in (2,6,11,17,22)
 props={'powered':'true' if x in (6,11,17) else 'false'} if b else {}
 states[str(x)]=check((x,90,3063),'powered_rail' if b else 'rail',shape='east_west',waterlogged='false',**props)
states['torch']=check((11,90,3062),'redstone_torch',lit='true')
states['lamp']=check((11,91,3062),'redstone_lamp',lit='true')
print(json.dumps(dict(seed=12001,natural=True,chunk_count=2,forced=False,states=states),indent=2))
