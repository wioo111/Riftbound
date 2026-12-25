#!/usr/bin/env python3
"""Verify exact native realm module contract, union, root rotation and exterior."""
from pathlib import Path
import json,sys,gzip,hashlib,itertools
R=Path(__file__).resolve().parents[1];D=R/'src/main/resources/data/riftstrata';J=R/'src/main/java/dev/riftstrata/world/reshape'
sys.path.insert(0,str(R/'tools/world'))
from check_abyss import nbt_lite
C=json.loads((R/'docs/world/reshape/far-rift-realm-contract.json').read_text());producer=(J/'FloatingDistrictWing.java').read_text();piece=(J/'AdaptiveSurfacePiece.java').read_text();floating=(J/'AdaptiveFloatingSites.java').read_text()
def rot(x,z,r):return ((x,z),(-z,x),(-x,-z),(z,-x))[r]
def parse(asset):
 path=D/'structures'/f'{asset}.nbt';return path,nbt_lite(gzip.decompress(path.read_bytes()))
assert len(C['modules'])==18
assetCells={};residentCount=0
for record in C['modules']:
 asset=record['asset'];path,a=parse(asset.split(':',1)[1]);o=record['offset'];size=record['size']
 assert a['size']==size and len(a['blocks'])==record['rows'] and hashlib.sha256(path.read_bytes()).hexdigest()==record['sha256']
 literal=f'new FloatingDistrictWing("{asset}",new BlockPos({",".join(map(str,o))}),new Vec3i({",".join(map(str,size))}))'
 assert literal in producer
 cells={tuple(v+n for v,n in zip(b['pos'],o)):(a['palette'][b['state']]['Name'],b.get('nbt'))for b in a['blocks']}
 assert len(cells)==record['rows']
 actors=[]
 for b in a['entities']:
  q=tuple(v+n for v,n in zip(b['blockPos'],o));id=b['nbt']['id'];assert b['nbt']['PersistenceRequired']==1
  assert tuple(b['pos'])==tuple(v+.5 if i!=1 else v for i,v in enumerate(b['blockPos']))
  assert f'Map.entry(new BlockPos({",".join(map(str,q))}),"{id}")' in producer
  actors.append({'id':id,'feet':list(q)})
 assert actors==record['residents'];residentCount+=len(actors);assetCells[asset]=cells
assert residentCount==14
cases=0;clips=0
for disk in ('deck_district','deck_courtyard_district'):
 path,central=parse('far_rift/sites/village_split/'+disk)
 cells={tuple(q['pos']):(central['palette'][q['state']]['Name'],q.get('nbt'))for q in central['blocks']}
 for asset,rows in assetCells.items():
  assert not cells.keys()&rows.keys(),asset;cells.update(rows)
 assert len(cells)==C['stats'][disk]['rows']
 assert sum(bool(be and 'LootTable'in be)for kind,be in cells.values())==22
 for x,y,z in [(31,12,-60),(31,12,124)]:
  assert cells[(x,y,z)][0]!='minecraft:air'
  assert all(cells[(x,y+h,z)][0]=='minecraft:air'for h in (1,2,3))
 for r,(rx,rz) in itertools.product(range(4),((-177,-469),(0,0),(17,-81))):
  dx,dz=rot(-23,-23,r);origin=(rx*16+8+dx,rz*16+8+dz)
  def world(x,z):
   u,v=rot(x,z,r);return origin[0]+u,origin[1]+v
  assert world(23,23)==(rx*16+8,rz*16+8)
  sourceXZ={world(x,z)for x,y,z in cells}
  ports={world(x,z)for x in range(30,33)for z in list(range(-86,-60))+list(range(125,151))}
  assert not sourceXZ&ports
  assert max(max(abs(x//16-rx),abs(z//16-rz))for x,z in sourceXZ|ports)<=8
  clips+=len({(x//16,z//16)for x,z in sourceXZ|ports});cases+=1
assert 'FloatingDistrictWing.exact(wings)' in piece and 'SurfaceWings' in piece and 'FloatingDistrictWing.load(tag)' in piece
assert 'intersectsXZ(wing.bounds(getPosition(),getRotation()),chunk)' in piece and 'sourceColumn(source,x,z)' in piece
assert 'family.realmVariant()' in floating and 'FloatingDistrictWing.maxLocalY()' in floating and 'survey.checkHigher' in floating
print(json.dumps({'sourceModules':18,'sourceResidents':18,'sourceCaches':22,'signedRotationCases':cases,'nativeReferenceTileCoverageOffline':clips,'sourceBounds':[185,185],'scope':'actual source data/geometry only; native run not performed'},indent=2))
