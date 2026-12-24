from pathlib import Path
import sys,json,gzip,hashlib,fcntl,re
sys.path.insert(0,'qa-repo/tools/fixtures/far_rift_life')
from collect_saved_population import nbt_lite,read_chunk,palette
D=Path(__file__).parent; R=D/'cold'; w=R/'Rift62Synthetic'; warm=D/'warm'; parent=warm/'Rift62Synthetic'
donor=Path('qa-farrift62/run-cold-warm-v1/Rift62Synthetic')
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def tree(w):return {str(f.relative_to(w)):sha(f) for f in w.rglob('*') if f.is_file() and f.name!='session.lock'}
def nb(p):return nbt_lite(gzip.decompress(p.read_bytes()))
def block(w,p):
 x,y,z=p;c=read_chunk(w/'region',x>>4,z>>4);assert c['Status']=='minecraft:full'
 sec=next((s for s in c['sections'] if s['Y']==y//16),None);bs=sec.get('block_states') if sec else None
 return palette(bs,(y%16)*256+(z%16)*16+x%16,4) if bs else {'Name':'minecraft:air'}
with (w/'session.lock').open('rb') as lock:
 fcntl.lockf(lock,fcntl.LOCK_SH|fcntl.LOCK_NB)
 t=json.loads((R/'terminal.json').read_bytes());a=json.loads((warm/'terminal.json').read_bytes())
 for x in (t,a):assert x['passed'] and x['exit']==0 and x['eof'] and x['dimensions']==4 and x['source_untouched'] and not x['forced']
 assert tree(w)==t['world_after'] and tree(parent)==a['world_after']
 assert sha(R/'native.log')==t['raw_sha'] and sha(warm/'native.log')==a['raw_sha']
 assert hashlib.sha256(json.dumps(tree(donor),sort_keys=True,separators=(',',':')).encode()).hexdigest()=='0130a4cdd4c2a70ebafac8fbeb83ec4569bb5055f4ef86533d3aa5439758d3bf'
 raw=(R/'native.log').read_text();m=re.search(r'CANCEL59_COLD_PASS .* next=(\d+) ticks=(\d+)',raw);assert m
 nxt,ticks=map(int,m.groups());assert ticks>=120
 for v in (w,parent):
  b=nb(v/'data/riftstrata_world_events.dat')['data'];assert b['Next']==nxt and b['Due']==b['Expires']==0 and not any(k in b for k in ('Owner','Site','TideChest'))
  p=nb(v/'playerdata/788f03bf-0f1f-48de-a543-dadc6248434f.dat');assert p['Dimension']=='riftstrata:far_rift' and p['Pos']==[.5,124.,.5] and p['Health']>=9 and p['Inventory']==[{'Slot':0,'id':'minecraft:amethyst_shard','Count':2}] and p['ForgeData']['riftstrata_far_rift']['pair']==1 and not p['ForgeData']['riftstrata_far_rift'].get('pending',0)
  for dim in ('','DIM-1','DIM1','dimensions/riftstrata/far_rift'):
   q=v/dim/'data/chunks.dat';assert not q.exists() or not nb(q)['data'].get('Forced',[])
 pts=[(x,y,z) for x in range(-20,-11) for y in range(79,85) for z in range(-100,-91)]
 a0={str(q):block(donor,q) for q in pts};a1={str(q):block(parent,q) for q in pts};a2={str(q):block(w,q) for q in pts};assert a0==a1==a2
 proof={'warmRawSha':a['raw_sha'],'coldRawSha':t['raw_sha'],'next':nxt,'ticks':ticks,'warmAndOriginalUntouched':True,'state':b,'player':{k:p[k] for k in ('UUID','Dimension','Pos','Health','Inventory')},'unchangedFrameStates':len(pts),'forced':[]}
 (R/'independent-cold.json').write_text(json.dumps(proof,indent=2)+'\n');print(json.dumps(proof,indent=2))
