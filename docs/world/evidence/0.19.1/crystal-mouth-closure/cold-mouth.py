from pathlib import Path
import sys,json,gzip
sys.path.insert(0,'/workspace/scratch/8b668d397669/qa-repo/tools/fixtures/far_rift_life')
from collect_saved_population import read_chunk,Terrain,palette,nbt_lite
p=Path(sys.argv[1]);x,y,z,r=map(int,sys.argv[2:])
t=Terrain(read_chunk(p/'region',x>>4,z>>4));assert t.full and t.raw['DataVersion']==3465
def st(a,h,b):
 a,b=((a,b),(15-b,a),(15-a,15-b),(b,15-a))[r]
 j=y+h
 return palette(t.section[j//16]['block_states'], j%16*256+b*16+a, 4)
def name(a,h,b):return st(a,h,b)['Name']
g=((x//16*17 ^ z//16 ^ y)&1)==0
assert all(name(a,h,11)=='minecraft:cave_air' for a in (7,8) for h in range(1,4))
for a in (7,8):
 for b in range(10,14):
  assert name(a,1,b) in ('minecraft:cave_air','minecraft:air') and name(a,2,b) in ('minecraft:cave_air','minecraft:air')
  assert name(a,0,b) in ({'minecraft:calcite'} if b==11 else {'minecraft:stone','minecraft:deepslate','minecraft:tuff','minecraft:diorite','minecraft:granite','minecraft:andesite'}),(a,b,st(a,0,b))
for b in (4,9):
 a=2 if g or b==4 else 13
 assert [name(a,h,b) for h in range(4)]==['minecraft:calcite','minecraft:calcite','minecraft:shroomlight','minecraft:tuff']
for a in (3,12):
 for b in (3,6,9):
  k=2 if not g and ((b==6)==(a==3)) else 1
  assert name(a,0,b)=='minecraft:calcite'
  assert all(name(a,h,b)=='minecraft:amethyst_block' for h in range(1,k+1))
  assert st(a,k+1,b)=={'Name':'minecraft:amethyst_cluster','Properties':{'facing':'up','waterlogged':'false'}}
seed=nbt_lite(gzip.decompress((p/'level.dat').read_bytes()))['Data']['WorldGenSettings']['seed']
u,v=((7,11),(4,7),(8,4),(11,8))[r]
print(json.dumps(dict(seed=seed,full=True,base=[x,y,z],rotation=r,anchor=[x+u,y+1,z+v],profile='vault' if g else 'fan',actual_nbt=dict(sill=2,original_cave_air=6,dry_columns=8,floors=8,anchored_lamps=2,crystal_columns=6),scope='natural archived chunk physical witness only; no player sight or new production runtime'),indent=2))
