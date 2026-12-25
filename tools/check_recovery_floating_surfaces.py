"""Exact recovered original Far Rift assets and finite geometry. No native execution."""
from pathlib import Path
import sys,gzip,json,itertools,hashlib
R=Path(__file__).resolve().parents[1];D=R/'src/main/resources/data/riftstrata';J=R/'src/main/java/dev/riftstrata/world'
sys.path.insert(0,str(R/'tools/world'))
from check_abyss import nbt_lite
surface=(J/'reshape/AdaptiveSurfacePiece.java').read_text();floating=(J/'reshape/AdaptiveFloatingSites.java').read_text()
assert 'family.floating()'in surface and 'keel(row.pos(),2' in surface and 'keel(p,3' in surface
assert 'floorless()' in surface and 'family.floating()?Math.min(max,hi+2)' in surface
assert 'SurfaceRoute.adaptFloating' in floating and 'checkDirected' in floating and 'NativeStructureProtection::knownDirected' in floating
assert 'b.maxX()>=-24' in floating and 'original<low?Math.max(low,64):original' in floating
names={'CollapsedPalaceStructure':'collapsed_palace','LostShipyardStructure':'lost_shipyard','StarlitObservatoryStructure':'starlit_observatory','WhaleSkeletonStructure':'whale_skeleton','SuspendedVillageStructure':'suspended_village','FarRiftRelay':'relay'}
cfgs={'collapsed_palace':'far_rift/sites/collapsed_palace','lost_shipyard':'far_rift/sites/lost_shipyard','starlit_observatory':'far_rift/sites/starlit_observatory','whale_skeleton':'far_rift/sites/whale_skeleton','suspended_village':'far_rift/sites/suspended_village','relay':'far_rift_relay'}
def rot(x,z,r):return ((x,z),(-z,x),(-x,-z),(z,-x))[r]
rows={};cases=0
for klass,name in names.items():
 src=(J/'farrift'/f'{klass}.java').read_text();body=src.split('public dev.riftstrata.world.reshape.AdaptiveStockSurfaceStructure.Plan nativePlan',1)[1].split('@Override protected Optional<GenerationStub>',1)[0]
 assert 'JigsawPlacement.addPieces' in body and 'AdaptiveFloatingSites.plan' in body and 'getBaseColumn'not in body and 'terrain('not in body and 'reserved('not in body and 'neighborsClear('not in body
 config=json.loads((D/'worldgen/structure'/f'{cfgs[name]}.json').read_text());poolName=config['start_pool'].split(':',1)[1]
 pool=json.loads((D/'worldgen/template_pool'/f'{poolName}.json').read_text())
 for e in pool['elements']:
  asset=e['element']['location'].split(':',1)[1];p=D/'structures'/f'{asset}.nbt';n=nbt_lite(gzip.decompress(p.read_bytes()))
  assert e['element']['processors']=='minecraft:empty'and e['element']['projection']=='rigid'and not n['entities'] and ('"'+asset+'"') in surface
  cells={tuple(r['pos']):n['palette'][r['state']]for r in n['blocks']};assert len(cells)==len(n['blocks'])
  floor={(x,z)for (x,y,z),s in cells.items()if y==0 and s['Name']!='minecraft:air'}
  if name in ('lost_shipyard','whale_skeleton')and ('_compact' in asset or '_ruptured'in asset or '_fractured'in asset):
   assert not floor;floor={(x,z)for x in range(4,12)for z in range(6,13)};ports=[(8,5,0,-1),(8,13,0,1)]
  elif name=='relay':ports=[(3,-1,0,-1),(3,7,0,1)]
  elif name=='suspended_village' or asset.endswith(('/lost_shipyard','/starlit_observatory','/whale_skeleton')):ports=[(8,-1,0,-1),(8,19,0,1)]
  else:ports=[(8,13,0,1)]
  for x,z,dx,dz in ports:assert (x-dx,z-dz)in floor
  native={(x,z)for x,y,z in cells}|floor
  for r,root in itertools.product(range(4),((-177,-469),(17,-81),(0,0))):
   transformed={rot(x,z,r)for x,z in native};owned=set()
   for x,z,dx,dz in ports:
    q={rot(x+dx*d-dz*a,z+dz*d+dx*a,r)for d in range(26)for a in (-1,0,1)}
    assert not q&transformed and not q&owned;owned|=q
   assert max(max(abs((root[0]*16+8+x)//16-root[0]),abs((root[1]*16+8+z)//16-root[1]))for x,z in transformed|owned)<=4
   cases+=1
  rows[asset]={'rows':len(cells),'nativeOrOwnedFloor':len(floor),'sha':hashlib.sha256(p.read_bytes()).hexdigest()}
expanded={}
for n,source in [('deck_district','deck'),('deck_courtyard_district','deck_courtyard')]:
 asset='far_rift/sites/village_split/'+n;p=D/'structures'/f'{asset}.nbt';a=nbt_lite(gzip.decompress(p.read_bytes()))
 assert a['size']==[65,27,65] and len(a['entities'])==4 and ('"'+asset+'"') in surface
 old=nbt_lite(gzip.decompress((D/'structures/far_rift/sites/village_split'/f'{source}.nbt').read_bytes()))
 cells={tuple(q['pos']):(a['palette'][q['state']],q.get('nbt'))for q in a['blocks']}
 assert all(cells[(q['pos'][0]+23,q['pos'][1]+12,q['pos'][2]+23)]==(old['palette'][q['state']],q.get('nbt'))for q in old['blocks'])
 for r,root in itertools.product(range(4),((-177,-469),(17,-81),(0,0))):
  shifted=rot(-23,-23,r);oldOrigin=(root[0]*16+8,root[1]*16+8);newOrigin=(oldOrigin[0]+shifted[0],oldOrigin[1]+shifted[1])
  def world(x,z):
   a,b=rot(x,z,r);return newOrigin[0]+a,newOrigin[1]+b
  assert world(23,23)==oldOrigin
  sourceXZ={world(x,z)for x,y,z in cells};routeXZ={world(x,z)for x in range(30,33)for z in list(range(-26,0))+list(range(65,91))}
  assert not sourceXZ&routeXZ
  assert max(max(abs(x//16-root[0]),abs(z//16-root[1]))for x,z in sourceXZ|routeXZ)<=8
  cases+=1
 expanded[asset]={'rows':len(cells),'sourceRowsPreserved':len(old['blocks']),'residents':4}
village=(J/'farrift/SuspendedVillageStructure.java').read_text()
assert 'asset+"_district"' in village and 'new BlockPos(23,12,23)' in village and 'new GenerationStub(stub.position()' in village
assert 'order.get(i).equals("riftstrata:far_rift_suspended_village")?8:4' in floating
print(json.dumps({'scope':'actual original weighted source plus two district outputs; static finite owned route only','families':len(names),'originalVariants':len(rows),'expandedVariants':len(expanded),'cases':cases,'assets':rows,'expanded':expanded},indent=2))
