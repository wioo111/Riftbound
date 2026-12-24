"""Read-only validation of the actual natural ice v1 origin and sealed R3/R4/R5 sessions."""
from pathlib import Path
import json,hashlib,gzip,sys
W=Path('/workspace/scratch/8b668d397669');D=Path(__file__).resolve().parent
O=W/'close-crafts/brush/run-ice-archaeology-records--50119/CloseBrushSynthetic'
A=D.with_name('rift60-ice-v1-92311-r3')/'run-warm'
B=D.with_name('rift60-ice-v1-92311-r4')/'run-resume'
C=D/'run-resume'
H=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
def manifest(p):return {f.relative_to(p).as_posix():H(f) for f in sorted(p.rglob('*')) if f.is_file() and f.name!='session.lock'}
assert manifest(O)==json.loads((D/'donor-manifest.json').read_text())
raw_expected=['1e5d3d785b8f6a27df0047292f79da1d18449fe3c934a0afa6922e262489be88','ba63a59067f3d3bcafb27e2da790d486fcefcf113c6594b633a86add2f53fecd','b7c862b96638d3b7d664c07890c03e27869510227be6c128eb287025b822e170']
receipts=[]
for run,expected,passed in zip((A,B,C),raw_expected,(False,False,True)):
 receipt=json.loads((run/'receipt.json').read_text())
 assert receipt['activated'] and receipt['package']=='92311d0e4df2789490bb6a5f923a47fcd4be5b76a74ff9208737fc4c444bc15a'
 assert (receipt['passed'],receipt['exit'],receipt['eof'],receipt['four_dimensions'],receipt['no_forceload'],receipt['source_unchanged'],receipt['original_unchanged'])==(passed,0,True,True,True,True,True)
 assert receipt['raw']==H(run/'terminal.raw.log')==expected
 assert manifest(run/'Ice60Synthetic')==json.loads((run/'saved-manifest.json').read_text())
 assert '9a5a1515ecb8bdec7685089e3e6b4f7a410ef5e4152349df31d8b9619c57d426'==receipt['old_items_sha']
 receipts.append(receipt)
assert any('LOOT ice' in l and 'originalOpenOnce=true' in l for l in receipts[0]['proof'])
assert any(' REOPEN_EMPTY ' in l for l in receipts[0]['proof'])
assert any(' COLD_ESCAPE_PASS ' in l for l in receipts[1]['proof'])
assert any('physical switch changes native lamp' in l for l in receipts[1]['proof'])
assert any('COLD_LAMP_OFF' in l and '8 native ticks' in l for l in receipts[2]['proof'])
assert any(' COLD_REOPEN_EMPTY ' in l for l in receipts[2]['proof'])
assert any(' RESUME_PASS ' in l and 'actualMoveTicks=81 ladderTicks=34' in l for l in receipts[2]['proof'])
q=W/'qa-route271-gui/read_cartographer_donors.py';sys.argv=[sys.argv[0],str(O)];reader={'__file__':str(q)}
exec(q.read_text().split('worlds=[]')[0],reader);r=reader['d'];block=reader['block']
def snapshot(path,actor):
 r['LEVEL']=path;r['chunk'].cache_clear()
 root=r['chunk']('region',340,227)
 st=root['structures']['starts']['riftstrata:shallow_ice_temple']
 assert root['Status'] in ('full','minecraft:full') and len(st['Children'])==1
 piece=st['Children'][0]
 assert piece['PosX']==5439 and piece['PosY']==93 and piece['PosZ']==3640 and piece['rotation']=='CLOCKWISE_90' and piece['pool_element']['location']=='riftstrata:ancient/micro_ice_temple_1'
 chunk=r['chunk']('region',5437//16,3648//16)
 br=next(e for e in chunk['block_entities'] if (e['x'],e['y'],e['z'])==(5437,94,3648))
 lampchunk=r['chunk']('region',5436//16,3646//16)
 ticks=[e for e in lampchunk.get('block_ticks',[]) if (e.get('x'),e.get('y'),e.get('z'))==(5436,95,3646)]
 out=dict(piece=piece,barrel=br,lever=block(5436,95,3647),lamp=block(5436,95,3646),lamp_ticks=ticks,water=[block(5437,94,z)for z in (3642,3643,3644)],ladder=[block(5436,y,3649)for y in range(94,99)],blue_ice=[block(5435,93,z)for z in (3647,3648,3649)],force={})
 for di in ('','DIM-1','DIM1','dimensions/riftstrata/far_rift'):
  f=path/di/'data/chunks.dat'
  v=r['nbt'](gzip.decompress(f.read_bytes())).get('data',{}).get('Forced',[]) if f.exists() else []
  assert not v;out['force'][di or 'overworld']=v
 for st in out['water']:assert st['Name']=='minecraft:water' and st['Properties']['level']=='0'
 for st in out['ladder']:assert st['Name']=='minecraft:ladder' and st['Properties']['waterlogged']=='false'
 for st in out['blue_ice']:assert st['Name']=='minecraft:blue_ice'
 f=path/'playerdata/26000000-0000-4000-8000-000060050119.dat'
 if actor:
  p=r['nbt'](gzip.decompress(f.read_bytes()))
  out['actor']={k:p.get(k) for k in ['Pos','Health','Dimension','Inventory','OnGround','playerGameType']}
  assert p['Health']==20 and p['Dimension']=='minecraft:overworld' and p['playerGameType']==0
 else:assert not f.exists()
 return out
o,a,b,c=[snapshot(x,i>0)for i,x in enumerate((O,A/'Ice60Synthetic',B/'Ice60Synthetic',C/'Ice60Synthetic'))]
assert o['barrel']['LootTable']=='riftstrata:chests/crafts/ice_temple_record' and o['barrel']['LootTableSeed']==2351166111727656350
for x in (a,b,c):assert x['barrel']['Items']==[] and 'LootTable' not in x['barrel']
assert [(x['lever']['Properties']['powered'],x['lamp']['Properties']['lit'])for x in (o,a,b,c)]==[('false','false'),('true','true'),('false','true'),('false','false')]
assert b['lamp_ticks']==[{'p':0,'t':3,'x':5436,'i':'minecraft:redstone_lamp','y':95,'z':3646}] and not c['lamp_ticks']
assert a['actor']['Inventory']==b['actor']['Inventory']==c['actor']['Inventory']
assert a['actor']['Pos']==[5436.479804058781,98.70736030952838,3649.4995960811757]
assert b['actor']['Pos']==[5435.5,94.0,3647.540000000002]
assert c['actor']['Pos']==[5435.5,99.0,3649.5] and c['actor']['OnGround']==1
print(json.dumps(dict(scope='natural existing ice_v1 -50119 actual route/loot/lever/cold escape and revisit; not new generation or complete #60',original_manifest=H(D/'donor-manifest.json'),raw=raw_expected,sealed_manifests=[H(x/'saved-manifest.json')for x in (A,B,C)],original=o,r3=a,r4=b,r5=c),indent=2))
