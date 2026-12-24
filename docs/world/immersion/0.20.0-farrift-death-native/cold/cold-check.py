"""Independent closed private world #62 original entry and real death item identity."""
from pathlib import Path
import sys,json,hashlib,gzip,re,uuid,struct,fcntl
sys.path.insert(0,'qa-repo/tools/fixtures/far_rift_life')
from collect_saved_population import nbt_lite,read_chunk,palette
D=Path(__file__).parent;R=D/'cold';w=R/'Rift62DeathSynthetic';donor=Path('qa-farrift62/run-cold-warm-v1/Rift62Synthetic')
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def tree(p):return {str(f.relative_to(p)):sha(f) for f in p.rglob('*') if f.is_file() and f.name!='session.lock'}
def nb(p):return nbt_lite(gzip.decompress(p.read_bytes()))
def block(w,q):
 x,y,z=q;c=read_chunk(w/'region',x>>4,z>>4);assert c['Status']=='minecraft:full'
 sec=next((s for s in c['sections'] if s['Y']==y//16),None);bs=sec.get('block_states') if sec else None
 return palette(bs,(y%16)*256+(z%16)*16+x%16,4) if bs else {'Name':'minecraft:air'}
with (w/'session.lock').open('rb') as lock:
 fcntl.lockf(lock,fcntl.LOCK_SH|fcntl.LOCK_NB)
 t=json.loads((R/'terminal.json').read_bytes());assert t['passed'] and t['exit']==0 and t['eof'] and t['dimensions']==4 and tree(w)==t['world_after'] and sha(R/'native.log')==t['raw_sha']
 donorTree=hashlib.sha256(json.dumps(tree(donor),sort_keys=True,separators=(',',':')).encode()).hexdigest()
 assert donorTree=='0130a4cdd4c2a70ebafac8fbeb83ec4569bb5055f4ef86533d3aa5439758d3bf'
 assert sha(Path('/tmp/rift62-death-92311/warm/native.log'))=='57dae2cbaec5c7c3aeff9fc376896b247d9f41c8e40170addbc47604bd0a5c9b'
 deadDonor=Path('/tmp/rift62-death-92311/warm/Rift62DeathSynthetic')
 assert hashlib.sha256(json.dumps(tree(deadDonor),sort_keys=True,separators=(',',':')).encode()).hexdigest()=='21176ef7df322a3885c74bc2682711bf62b402095d12bf57e4196f8bc9f2cf1b'
 raw=Path('/tmp/rift62-death-92311/warm/native.log').read_text();ids=set(re.findall(r'DEATH62_DROP uuid=([\da-f-]+)',raw));assert len(ids)==3
 a=nb(w/'playerdata/788f03bf-0f1f-48de-a543-dadc6248434f.dat')
 assert a['Dimension']=='minecraft:overworld' and a['Health']==20 and a['Inventory']==[] and not a.get('ForgeData',{}).get('riftstrata_far_rift',{}).get('pending',0)
 assert a['playerGameType']==0
 found={}
 for x in (-1,0,1):
  for z in (-1,0,1):
   c=read_chunk(w/'dimensions/riftstrata/far_rift/entities',x,z)
   if not c:continue
   for ent in c.get('Entities',[]):
    if not ent.get('UUID'):continue
    i=str(uuid.UUID(bytes=struct.pack('>iiii',*ent['UUID'])))
    if i in ids:
     assert i not in found and ent['id']=='minecraft:item'
     found[i]=ent['Item']
 assert set(found)==ids
 items={s['id']:(s['Count'],s.get('tag',{}).get('Damage',0)) for s in found.values()}
 assert items=={'minecraft:amethyst_shard':(2,0),'minecraft:shield':(1,3),'minecraft:iron_helmet':(1,7)}
 pts=[(x,y,z) for x in range(-20,-11) for y in range(79,85) for z in range(-100,-91)]
 before={str(q):block(donor,q) for q in pts};after={str(q):block(w,q) for q in pts};assert before==after
 for dim in ('','DIM-1','DIM1','dimensions/riftstrata/far_rift'):
  q=w/dim/'data/chunks.dat';assert not q.exists() or not nb(q)['data'].get('Forced',[])
 proof={'originalTree':donorTree,'rawSha':t['raw_sha'],'player':{k:a[k] for k in ('UUID','Dimension','Pos','Health','Inventory','playerGameType')},'portalTagAfter':a.get('ForgeData',{}).get('riftstrata_far_rift',{}),'nativeDropStacks':found,'unchangedFrameStates':len(pts),'frameStateDigest':hashlib.sha256(json.dumps(after,sort_keys=True,separators=(',',':')).encode()).hexdigest(),'forced':[]}
 (R/'independent-cold.json').write_text(json.dumps(proof,indent=2)+'\n');print(json.dumps(proof,indent=2))
