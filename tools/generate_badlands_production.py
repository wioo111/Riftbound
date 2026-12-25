#!/usr/bin/env python3
from pathlib import Path
import hashlib,json,gzip,struct,sys
R=Path(__file__).resolve().parents[1]; A=R/'art/world/badlands'; O=R/'src/main/resources/data/riftstrata/badlands_production'
sha=lambda b:hashlib.sha256(b).hexdigest()
manifest={n:h for h,n in (line.split('  ',1) for line in (A/'SNAPSHOT.sha256').read_text().splitlines())}
for name in ('grid.bin','palette.txt'):
 assert sha((A/name).read_bytes())==manifest[name],name
index=json.loads((A/'integration.json').read_text()); palette=(A/'palette.txt').read_text().splitlines(); assert palette[0]=='air' and len(palette)<65536
raw=(A/'grid.bin').read_bytes(); assert len(raw)==224*224*112*2 and index['size']==[224,112,224]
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
assert occupied==2361400
assert all(flag or raw[i]==0 for i,flag in enumerate(coverage)), 'omitted nonzero source byte'
rows=['# order\tx\ty\tz\tdx\tdy\tdz']
rows += ['\t'.join(map(str,[p['order'],*p['origin'],*p['size']])) for p in index['parts']]
out['parts.tsv']=('\n'.join(rows)+'\n').encode(); out['palette.txt']=(A/'palette.txt').read_bytes(); out['integration.json']=(A/'integration.json').read_bytes()
out['source-manifest.json']=(json.dumps({'gridSHA':sha(raw),'paletteSHA':sha(out['palette.txt']),'integrationSHA':sha(out['integration.json']),'sourceSolids':occupied,'parts':127,'partsSHA':{n:sha(v) for n,v in out.items() if n.startswith('parts/')}},sort_keys=True,indent=2)+'\n').encode()
check='--check' in sys.argv
for name,data in out.items():
 p=O/name
 if check: assert p.read_bytes()==data,name
 else:p.parent.mkdir(parents=True,exist_ok=True); p.write_bytes(data)
assert set(str(p.relative_to(O)).replace('\\','/')for p in O.rglob('*') if p.is_file())==set(out)
print('BADLANDS_PRODUCTION_SOURCE', 'CHECK' if check else 'EXPORT',len(index['parts']),occupied,len(out),'bytes',sum(map(len,out.values())))
