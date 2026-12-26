#!/usr/bin/env python3
from pathlib import Path
import hashlib,json,gzip,struct,sys,array
from badlands_kitchen_door_overlay import apply,BASE_SOLIDS,DOORS
R=Path(__file__).resolve().parents[1]; A=R/'art/world/badlands'; O=R/'src/main/resources/data/riftstrata/badlands_production'
sha=lambda b:hashlib.sha256(b).hexdigest()
manifest={n:h for h,n in (line.split('  ',1) for line in (A/'SNAPSHOT.sha256').read_text().splitlines())}
for name in ('grid.bin','palette.txt'):
 assert sha((A/name).read_bytes())==manifest[name],name
index=json.loads((A/'integration.json').read_text()); raw,production_palette,overlay=apply((A/'grid.bin').read_bytes(),(A/'palette.txt').read_bytes())
palette=production_palette.decode().splitlines();assert palette[0]=='air' and len(palette)<65536
assert len(raw)==224*224*112*2 and index['size']==[224,112,224]
assert len(index['parts'])==127 and sum(len(v)-1 for v in index['route_support_blocks'].values())==102 and len(index['containers'])==26
assert len(index['route_support_blocks'])==24 and len(index['areas'])==14
out={}; coverage=bytearray(len(raw)); occupied=0
for i,p in enumerate(index['parts']):
 assert p['order']==i
 x,y,z=p['origin']; dx,dy,dz=p['size']; assert dx==dz==32 and dy in (16,32)
 name=f'parts/{i:03}.bin.gz'; data=bytearray()
 # exact source on-disk order: X,Z,Y, two-byte little endian palette IDs
 for xx in range(x,x+dx):
  for zz in range(z,z+dz):
   off=((xx*224+zz)*112+y)*2; end=off+dy*2
   assert not any(coverage[off:end]); coverage[off:end]=b'\1'*(dy*2)
   data+=raw[off:end]
 count=sum(v!=0 for (v,) in struct.iter_unpack('<H',data)); assert count>0; occupied+=count
 out[name]=gzip.compress(bytes(data),compresslevel=9,mtime=0)
 assert gzip.decompress(out[name])==data
assert occupied==BASE_SOLIDS+len(DOORS)
assert all(flag or raw[i]==0 for i,flag in enumerate(coverage)), 'omitted nonzero source byte'
rows=['# order\tx\ty\tz\tdx\tdy\tdz']
rows += ['\t'.join(map(str,[p['order'],*p['origin'],*p['size']])) for p in index['parts']]
out['parts.tsv']=('\n'.join(rows)+'\n').encode(); out['palette.txt']=production_palette; out['integration.json']=(A/'integration.json').read_bytes()
# Only trim basal geologic mass hidden on every side in the exact authored grid.
# The first exposed side/cavity, all non-geology and four original top courses remain.
grid=array.array('H'); grid.frombytes(raw)
if sys.byteorder!='little':grid.byteswap()
# Native 1.20.1 DeadBushBlock checks DEAD_BUSH_MAY_PLACE_ON. The
# authored settlement uses exactly red sand for all 678 plants after the
# two real first-load failures were corrected; block count is unchanged.
brush=palette.index('dead_bush');sand=palette.index('red_sand')
assert grid.count(brush)==678
for i,v in enumerate(grid):
 if v==brush:assert i%112>0 and grid[i-1]==sand,('unsupported authored dead bush',i)
natural_names={'stone','deepslate','andesite','diorite','granite','tuff','calcite','red_sandstone','smooth_red_sandstone','sandstone','smooth_sandstone','dirt','coarse_dirt','rooted_dirt','grass_block','clay','mud','packed_mud','sand','red_sand','gravel'}
geology={i for i,p in enumerate(palette) if p.split(':',1)[0] in natural_names or p.split(':',1)[0].endswith('terracotta') or p.split(':',1)[0].endswith('_ore')}
def at(x,z):return (x*224+z)*112
mask=bytearray();trimmed=0;columns=0
for x in range(224):
 for z in range(224):
  k=at(x,z);col=grid[k:k+112];high=next((y for y in range(111,-1,-1)if col[y]),-1)
  if high<0:mask+=bytes((255,255));continue
  basal=0
  while basal<=high and col[basal] and col[basal] in geology:basal+=1
  low=max(0,basal-4)
  if x==0 or x==223 or z==0 or z==223:low=0
  else:
   for nx,nz in ((x-1,z),(x+1,z),(x,z-1),(x,z+1)):
    nk=at(nx,nz);exposed=next((y for y in range(low)if not grid[nk+y]),low);low=min(low,exposed)
  assert all(col[y] in geology and col[y] for y in range(low))
  if low:
   assert x not in (0,223)and z not in (0,223)
   assert all(grid[at(nx,nz)+y] for nx,nz in ((x-1,z),(x+1,z),(x,z-1),(x,z+1))for y in range(low))
  mask+=bytes((low,high));trimmed+=low;columns+=1
assert len(mask)==224*224*2 and columns>0
out['column-mask.bin.gz']=gzip.compress(mask,9,mtime=0)
out['source-manifest.json']=(json.dumps({**overlay,'gridSHA':sha(raw),'paletteSHA':sha(out['palette.txt']),'integrationSHA':sha(out['integration.json']),'sourceSolids':occupied,'visibleOrTypedSolids':occupied-trimmed,'hiddenBasalSolidRows':trimmed,'columns':columns,'columnMaskSHA':sha(mask),'parts':127,'partsSHA':{n:sha(v) for n,v in out.items() if n.startswith('parts/')}},sort_keys=True,indent=2)+'\n').encode()
check='--check' in sys.argv
for name,data in out.items():
 p=O/name
 if check: assert p.read_bytes()==data,name
 else:p.parent.mkdir(parents=True,exist_ok=True); p.write_bytes(data)
assert set(str(p.relative_to(O)).replace('\\','/')for p in O.rglob('*') if p.is_file())==set(out)
# Restore only this scene's eight exact source sounds, never re-encode or modify shared index.
audio=R/'src/main/resources/assets/riftstrata/sounds/badlands'; a_src=A/'devresources/assets/badlands_test/sounds'
for n in ('wind','bell','chain','creak','drip','step','latch','stone'):
 rel=f'devresources/assets/badlands_test/sounds/{n}.ogg'; data=(A/rel).read_bytes()
 assert sha(data)==manifest[rel] and data.startswith(b'OggS'),rel
 target=audio/f'{n}.ogg'
 if check:assert target.read_bytes()==data,rel
 else:audio.mkdir(parents=True,exist_ok=True);target.write_bytes(data)
assert {p.stem for p in audio.glob('*.ogg')}=={'wind','bell','chain','creak','drip','step','latch','stone'}
print('BADLANDS_PRODUCTION_SOURCE', 'CHECK' if check else 'EXPORT',len(index['parts']),occupied,len(out),'bytes',sum(map(len,out.values())))
