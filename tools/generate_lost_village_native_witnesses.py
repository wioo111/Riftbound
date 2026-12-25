#!/usr/bin/env python3
"""Exact source oracle for later native placement; no world data input."""
import argparse,json,hashlib,gzip
from pathlib import Path
import numpy as np
R=Path(__file__).resolve().parents[1];O=R/'src/main/resources/data/riftstrata/lost_village_production'
a=argparse.ArgumentParser();a.add_argument('--out',required=True,type=Path);a.add_argument('--manifest',required=True,type=Path);args=a.parse_args()
assert not args.out.exists()and not args.manifest.exists()
index=json.loads((O/'integration.json').read_text());source=json.loads((O/'source-manifest.json').read_text())
palette=(O/'palette.txt').read_text().splitlines();v=np.zeros((144,144,64),dtype='uint16')
for p in index['parts']:
 x,y,z=p['origin'];dx,dy,dz=p['size']; data=gzip.decompress((O/f'parts/{p["order"]:03}.bin.gz').read_bytes())
 v[x:x+dx,z:z+dz,y:y+dy]=np.frombuffer(data,dtype='<u2').reshape(dx,dz,dy)
assert hashlib.sha256(v.astype('<u2').tobytes()).hexdigest()==source['gridSHA']
mask=np.frombuffer(gzip.decompress((O/'column-mask.bin.gz').read_bytes()),dtype='uint8').reshape(144,144,2)
def name(x,y,z):return 'minecraft:'+palette[int(v[x,z,y])].split(':')[0]
physical={}
def add(p,reason):
 x,y,z=map(int,p);assert 0<=x<144 and 0<=y<64 and 0<=z<144
 n=name(x,y,z);row=physical.setdefault((x,y,z),dict(name=n,reasons=[]));assert row['name']==n
 if reason not in row['reasons']:row['reasons'].append(reason)
for x in range(144):
 for z in range(144):
  lo,hi=map(int,mask[x,z]);add((x,lo,z),'foundation.lowest');add((x,hi,z),'surface.top')
solid=v!=0;visible=np.zeros_like(solid)
visible[1:]|=~solid[:-1];visible[:-1]|=~solid[1:];visible[:,1:]|=~solid[:,:-1];visible[:,:-1]|=~solid[:,1:]
visible[:,:,1:]|=~solid[:,:,:-1];visible[:,:,:-1]|=~solid[:,:,1:]
boundary=np.zeros_like(solid);boundary[[0,-1],:,:]=True;boundary[:,[0,-1],:]=True;boundary[:,:,-1]=True
retained=solid&(np.arange(64)[None,None,:]>=mask[:,:,0,None])
geo={'stone','andesite','dirt','grass_block','coarse_dirt','packed_mud'}
nong=~np.isin(v,[i for i,n in enumerate(palette)if n.split(':')[0]in geo])
for x,z,y in np.argwhere(retained&(visible|boundary|nong)):
    p=(x,y,z);add(p,'source.exposed'if visible[x,z,y]else 'source.functional'if nong[x,z,y]else 'source.boundary')
for key,rows in index['route_support_blocks'].items():
 for n,(x,y,z)in enumerate(rows):
  for k in range(3):add((x,y+k,z),f'route.{key}.{n}.{k}')
for key,p in index['markers'].items():add(p,'marker.'+key)
for c in index['containers']:
 x,y,z=c['block'];add((x,y,z),'cache.'+c['key']);add((x,y-1,z),'cache.bearing.'+c['key'])
for c in index['encounters']:
 x,y,z=c['block']
 for k in (-1,0,1,2,3)if c['type'].endswith(':wendigo')else(-1,0,1):add((x,y+k,z),'resident.'+c['key'])
# Original one-shot cage, exact 36 mossy floor and 3 air cells except cage.
for x in range(105,111):
 for z in range(63,69):
  for y in range(29,33):add((x,y,z),'forge.room')
assert len(index['containers'])==16 and len(index['encounters'])==12 and len(index['route_support_blocks'])==27
rows=['# exact source local coords: id\tx\ty\tz\tkind\texpected']
for (x,y,z),r in sorted(physical.items()):
 kind='air'if r['name']=='minecraft:air'else'block'
 rows.append(f"{r['reasons'][0]}.{x}.{y}.{z}\t{x}\t{y}\t{z}\t{kind}\t{r['name']}")
for c in index['containers']:
 x,y,z=c['block'];rows.append(f"cache.{c['key']}.loot\t{x}\t{y}\t{z}\tloot\t{c['table']}")
data=('\n'.join(rows)+'\n').encode();args.out.parent.mkdir(parents=True,exist_ok=True);args.manifest.parent.mkdir(parents=True,exist_ok=True)
with args.out.open('xb')as f:f.write(data)
with args.manifest.open('x')as f:json.dump(dict(scope='actual authored source only; not native availability/collision/duration',source=source['gridSHA'],witnessSHA=hashlib.sha256(data).hexdigest(),physicalRows=len(physical),lootRows=16,entry=index['markers']['entry'],routes=index['route_support_blocks'],markers=index['markers'],actors=index['actors'],residents=index['encounters'],containers=index['containers'],allRoles={','.join(map(str,p)):r['reasons']for p,r in physical.items()}),f,ensure_ascii=False,separators=(',',':'))
print('LOST_VILLAGE_NATIVE_ORACLE',len(physical),16,hashlib.sha256(data).hexdigest())
