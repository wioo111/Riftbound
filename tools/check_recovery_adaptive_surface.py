#!/usr/bin/env python3
"""Recovered exact original asset + structure-led source checks; no native execution."""
from pathlib import Path
import gzip,json,hashlib,sys,itertools
R=Path(__file__).resolve().parents[1];D=R/'src/main/resources/data/riftstrata';J=R/'src/main/java/dev/riftstrata/world/reshape'
sys.path.insert(0,str(R/'tools/world'))
from check_abyss import nbt_lite
piece=(J/'AdaptiveSurfacePiece.java').read_text();structure=(J/'AdaptiveStockSurfaceStructure.java').read_text();route=(J/'SurfaceRoute.java').read_text();proof=(J/'AdaptiveSurfaceWitness.java').read_text()
assert 'extends PoolElementStructurePiece' in piece and 'getElement()' in piece and 'source.getGroundLevelDelta()' in piece
assert all(t in piece for t in ('ChunkStatus.CARVERS,false','ImposterProtoChunk','isOldNoiseGeneration','no exact native reference','foreign metadata unavailable','nativeTerrain','source readback','residentCount','stockProcessor()','getAllReferences','StructurePlaceSettings','setKnownShape(true)','AdaptiveSurfaceWitness.verified'))
assert 'setIgnoreEntities(false)' in piece and 'setFinalizeEntities(true)' in piece and 'setKeepLiquids(false)' in piece
assert 'r.getMinBlockX()' in piece and 'r.getMinBlockZ()' in piece and 'neutralFrame(tag)' in piece
assert 'NativeStructureProtection.begin(c' in structure and 'survey.checkStock' in structure and 'survey.checkHigher' in structure and 'protection::relation' in structure
assert 'JigsawPlacement.addPieces' in structure and 'stub.position()' in structure and 'c.validBiome()'in structure and 'r.move(0,y-original,0)'in structure
assert 'var raw=JigsawPlacement.addPieces' in structure and 'gate()?0:-5' in structure and 'gate()?16:48' in structure
assert 'startPool.value().size()==1' in structure and 'canonicalPool()' in structure
assert 'Mode.OWNED_LANDING' in route and 'Mode.WET' in route and 'Blocks.LADDER' in route and 'Blocks.COBBLESTONE_STAIRS' in route
assert 'getReferencesForStructure' in proof and 'ChunkDataEvent.Save' in proof and 'ChunkDataEvent.Load' in proof
assets={'far_rift_gate':('far_rift/ruined_ring',[9,6,7],55,1,0),'declining_village':('long_night/declining_village',[34,18,24],3988,7,3),'cursed_village':('long_night/cursed_village',[34,18,24],3988,7,4),'lost_village':('long_night/lost_village',[34,18,24],3989,10,1)}
report={};cases=0
def rot(x,z,r):return ((x,z),(-z,x),(-x,-z),(z,-x))[r]
for family,(asset,size,rows,be,residents)in assets.items():
 path=D/'structures'/f'{asset}.nbt';raw=nbt_lite(gzip.decompress(path.read_bytes()))
 assert raw['size']==size and len(raw['blocks'])==rows and len(raw['entities'])==residents
 cells={tuple(r['pos']):raw['palette'][r['state']]for r in raw['blocks']};assert len(cells)==rows
 tags={tuple(r['pos']):r['nbt']for r in raw['blocks']if 'nbt'in r};assert len(tags)==be
 cfg=json.loads((D/'worldgen/structure'/f'{family if family=="far_rift_gate" else "long_night/"+family}.json').read_text())
 assert cfg['type']=='riftstrata:adaptive_stock_surface' and cfg['family']==family and cfg['terrain_adaptation']=='none'
 pool=json.loads((D/'worldgen/template_pool'/f'{asset}.json').read_text())['elements'];assert len(pool)==1 and pool[0]['weight']==1 and pool[0]['element']['location']=='riftstrata:'+asset
 if family=='far_rift_gate':
  assert tags[(6,1,5)]['Items']==[{'Slot':0,'id':'minecraft:crying_obsidian','Count':1},{'Slot':1,'id':'minecraft:amethyst_shard','Count':1}]
  for x in (3,5):
   assert (x,0,3)in cells and all((x,y,3)not in cells for y in (1,2,3)) and (x,4,3)in cells
  ports=[(4,0,0,-1)]
 else:
  frame=raw['entities'][0];assert frame['blockPos']==[18,7,15] and frame['pos']==[18.02,7.5,15.5] and frame['nbt']=={'id':'minecraft:item_frame','Facing':5,'TileX':18,'TileY':7,'TileZ':15}
  assert tags[(4,6,12)]['id']=='minecraft:bell' and sum('LootTable'in t for t in tags.values())==(7 if family=='lost_village' else 5)
  assert all((x,0,z)in cells and cells[(x,1,z)]['Name']=='minecraft:air'for x in (0,33)for z in (0,1,2))
  ports=[(-1,1,-1,0),(34,1,1,0)]
 src={(x,z)for x,y,z in cells}
 for root,turn in itertools.product(((-177,-469),(0,0),(17,-81)),range(4)):
  shape={rot(x,z,turn)for x,z in src};owned=set()
  for x,z,dx,dz in ports:
   q={rot(x+dx*d-dz*a,z+dz*d+dx*a,turn)for d in range(26)for a in range(-1,2)}
   assert not q&shape and not q&owned;owned|=q
  assert max(max(abs((root[0]*16+x)//16-root[0]),abs((root[1]*16+z)//16-root[1]))for x,z in shape|owned)<=4
  cases+=1
 report[family]={'nbtSHA':hashlib.sha256(path.read_bytes()).hexdigest(),'rows':rows,'be':be,'residents':residents}
print(json.dumps({'scope':'static actual source and bounded route geometry only','cases':cases,'assets':report},indent=2))
