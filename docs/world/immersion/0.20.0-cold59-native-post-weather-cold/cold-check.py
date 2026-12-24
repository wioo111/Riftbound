"""Read-only full-state samples on existing closed QA clone; no production writes."""
from pathlib import Path
import sys,json,hashlib,gzip
sys.path.insert(0,str(Path.cwd()/'qa-repo/tools/fixtures/far_rift_life'))
from collect_saved_population import nbt_lite,read_chunk,palette
import fcntl
D=Path(__file__).resolve().parent
baseline=Path.cwd()/'qa-events-20261223/cold/run/ColdNativeSynthetic'
arm=sys.argv[1];assert arm=='cold'
R=D/arm; w=R/'ColdNativeSynthetic'
sha=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
def tree(root):
 return {str(f.relative_to(root)):sha(f) for f in root.rglob('*') if f.is_file() and f.name!='session.lock'}
def nb(p):return nbt_lite(gzip.decompress(p.read_bytes()))
def block(w,p):
 x,y,z=p;c=read_chunk(w/'region',x>>4,z>>4);assert c['Status']=='minecraft:full'
 sec=next(s for s in c['sections'] if s['Y']==y//16)
 bs=sec.get('block_states')
 return palette(bs,(y%16)*256+(z%16)*16+x%16,4) if bs else {'Name':'minecraft:air'}
points={(5430,103,3655),(5439,103,3655),(5439,104,3655),(5439,105,3655)}
with (w/'session.lock').open('rb') as f:
 fcntl.lockf(f,fcntl.LOCK_SH|fcntl.LOCK_NB)
 t=json.loads((R/'terminal.json').read_bytes())
 assert t['passed'] and t['exit']==0 and t['eof'] and t['dimensions']==4 and tree(w)==t['world_after'] and sha(R/'native.log')==t['raw_sha']
 warm=Path('/tmp/rift59-cold-92311/warm/ColdNativeSynthetic')
 assert sha(warm.parent/'native.log')=='116cedfa063f77b397853ac7ff265bef5d366c2ac73dde3388dea01dffc44123'
 assert hashlib.sha256(json.dumps(tree(warm),sort_keys=True,separators=(',',':')).encode()).hexdigest()=='fbaa37e7bdc6792036633149763c6adec60affc250dec316f6db9e2d996df856'
 assert nb(w/'level.dat')['Data']['raining']==0
 h=hashlib.sha256(json.dumps(tree(baseline),sort_keys=True,separators=(',',':')).encode()).hexdigest()
 assert h=='dd31de348c6bf5e87cba70b339d9cfafac9116daf491d3f3ea8655fac88d22cb'
 before={str(p):block(baseline,p) for p in sorted(points)};after={str(p):block(w,p) for p in sorted(points)};assert before==after
 event=nb(w/'data/riftstrata_world_events.dat')['data']; assert event['Next']==t['next'] and not any(k in event for k in ('Owner','Site')) and event['Due']==event['Expires']==0
 a=nb(w/'playerdata/f9b9d491-4e60-423c-9611-000000000159.dat');assert a['Inventory']==[] and a['Pos']==[5430.5,104.,3655.5] and a['Health']>=9
 forced=w/'data/chunks.dat';assert not forced.exists() or not nb(forced)['data'].get('Forced',[])
 result={'arm':arm,'originalTree':h,'rawSha':t['raw_sha'],'terminalSha':sha(R/'terminal.json'),'blocks':len(points),'typedStates':after,'event':event,'actor':{k:a[k] for k in ('UUID','Pos','Health','Inventory')}}
 print(json.dumps(result,indent=2));(R/'independent-cold.json').write_text(json.dumps(result,indent=2)+'\n')
