"""Verify three sealed local Minecraft QA inputs/outputs only. No server launch."""
from pathlib import Path
import gzip,json,hashlib,sys,uuid
W=Path('/workspace/scratch/8b668d397669');D=Path(__file__).resolve().parent
O=W/'qa-boss-worker-sealed-runtime-archive/moon15-stock/native-moon15-cold1/Route271';A=Path('/tmp/rift15-blast-native/run-warm');B=D/'run-resume'
H=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
def manifest(p):return {f.relative_to(p).as_posix():H(f) for f in sorted(p.rglob('*')) if f.is_file() and f.name!='session.lock'}
def verify(run,expected):
 q=json.loads((run/'receipt.json').read_text());assert (q['exit'],q['eof'],q['four_dimensions'],q['no_forceload'],q['original_unchanged'],q['passed'])==(0,True,True,True,True,expected)
 assert H(run/'terminal.raw.log')==q['raw'];assert manifest(run/'Moon15BlastSynthetic')==json.loads((run/'saved-manifest.json').read_text())
 return q
assert manifest(O)==json.loads((D/'donor-manifest.json').read_text())
qa=verify(A,False);qb=verify(B,True)
assert qa['package']==qb['package']=='92311d0e4df2789490bb6a5f923a47fcd4be5b76a74ff9208737fc4c444bc15a'
assert qb['observer']==json.loads((D/'build/receipt.json').read_text())['observer']==H(D/'build/observer-srg.jar')
assert H(D/'BlastProbe.java')==json.loads((D/'build/receipt.json').read_text())['source']
r={};sys.argv=[sys.argv[0],str(O)]
exec((W/'qa-wildlife-20261223/read_all_wildlife_nbt.py').read_text().split('ids={')[0],r)
def extract(root):
 actor=r['nbt'](gzip.decompress((root/'playerdata/15151500-0000-4000-8000-000000000015.dat').read_bytes()))
 out=dict(actor_pos=actor['Pos'],actor_hp=actor['Health'],dimension=actor['Dimension'],inventory=actor['Inventory'],bosses=[],reward_drops=[],primed=[],entity_chunks=0)
 for dr in sorted(x for x in root.rglob('entities') if x.is_dir()):
  r['LEVEL']=dr.parent;r['chunk'].cache_clear()
  for f in sorted(dr.glob('r.*.mca')):
   _,rx,rz,_=f.name.split('.');rx,rz=int(rx),int(rz)
   with f.open('rb') as fd: table=fd.read(4096)
   for i in range(1024):
    if not int.from_bytes(table[4*i:4*i+3],'big'):continue
    out['entity_chunks']+=1
    c=r['chunk']('entities',32*rx+(i&31),32*rz+(i>>5))
    for e in c['Entities'] if c else []:
     if e['id']=='riftstrata:moon_lord':
      ident=str(uuid.UUID(bytes=b''.join(int(v).to_bytes(4,'big',signed=True) for v in e['UUID'])))
      out['bosses'].append(dict(dimension=dr.parent.relative_to(root).as_posix(),uuid=ident,pos=e['Pos'],hp=e['Health'],organs=[e['OrganHp'+str(i)] for i in range(3)],death=e['DeathTime'],summoner=e['Summoner'],core_grace=e['CoreGrace']))
     if e['id']=='minecraft:tnt':out['primed'].append(e['Pos'])
     if e['id']=='minecraft:item' and e.get('Item',{}).get('id','').startswith('riftstrata:'):out['reward_drops'].append(dict(pos=e['Pos'],item=e['Item']))
 return out
o,a,b=map(extract,(O,A/'Moon15BlastSynthetic',B/'Moon15BlastSynthetic'))
assert not o['bosses'] and len(a['bosses'])==len(b['bosses'])==1
aa,bb=a['bosses'][0],b['bosses'][0]
assert aa['uuid']==bb['uuid']=='7ff36edc-2e9d-451b-8cba-da905bb89b5f' and aa['dimension']==bb['dimension']=='DIM1'
assert aa['pos']==bb['pos'] and aa['hp']==bb['hp']==170 and aa['organs']==[84,64,64] and bb['organs']==[84,30,64] and aa['summoner']==bb['summoner'] and aa['death']==bb['death']==0 and aa['core_grace']==bb['core_grace']==0
assert o['actor_hp']==a['actor_hp']==b['actor_hp']==20 and b['dimension']=='minecraft:the_end' and b['actor_pos']==[18.5,106,10.5]
def stack(x,item):return [i for i in x['inventory'] if i['id']==item]
for x in (o,a,b):
 assert stack(x,'riftstrata:luminite_shard')[0]['Count']==1 and len(stack(x,'riftstrata:luminite_shard'))==1
 assert stack(x,'riftstrata:lunar_ward')[0]['Count']==1 and stack(x,'riftstrata:lunar_ward')[0]['tag']=={'Damage':1} and len(stack(x,'riftstrata:lunar_ward'))==1
 assert not x['reward_drops']
assert stack(a,'minecraft:tnt')[0]['Count']==1 and not stack(b,'minecraft:tnt') and not b['primed']
assert stack(a,'minecraft:flint_and_steel')[0]['tag']=={'Damage':0} and stack(b,'minecraft:flint_and_steel')[0]['tag']=={'Damage':1}
assert {i['Slot']:i for i in a['inventory'] if i['Slot'] not in [0,8,100,101,102,103]}=={i['Slot']:i for i in b['inventory'] if i['Slot'] not in [0,8,100,101,102,103]}
assert all(next(i for i in b['inventory'] if i['Slot']==j)['tag']['Damage']==next(i for i in a['inventory'] if i['Slot']==j)['tag']['Damage']+1 for j in range(100,104))
print(json.dumps(dict(scope='sealed actual gameplay cold readback, no new run; controlled original arena and TNT negative; not all launch or visual original Issue cases',original_manifest=H(D/'donor-manifest.json'),r1_manifest=H(A/'saved-manifest.json'),r2_manifest=H(B/'saved-manifest.json'),r1_raw=qa['raw'],r2_raw=qb['raw'],observer=qb['observer'],package=qb['package'],original=o,r1=a,r2=b),indent=2))
