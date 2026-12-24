"""Only read already sealed prior warm/cold outputs; no writes except caller redirection."""
from pathlib import Path
import sys,gzip,json,hashlib
sys.path.insert(0,'/workspace/scratch/8b668d397669/qa-repo/tools/fixtures/far_rift_life')
from collect_saved_population import read_chunk,palette,nbt_lite
r2=Path('/tmp/rift66-farm-resume/run-resume')
r3=Path('/tmp/rift66-farm-r3/run-resume')
rc=Path('/tmp/rift66-farm-r3-cold/run-cold')
H=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
manifest=lambda w:{p.relative_to(w).as_posix():H(p) for p in sorted(w.rglob('*')) if p.is_file() and p.name!='session.lock'}
def sealed(r):
 d=json.loads((r/'receipt.json').read_text())
 assert d['exit']==0 and d['eof'] and d['four_dimensions'] and d['no_forceload'] and H(r/'terminal.raw.log')==d['raw']
 w=r/'Farm66Synthetic'
 assert manifest(w)==json.loads((r/'saved-manifest.json').read_text())
 return w,d
def data(r):
 w,receipt=sealed(r);chunks={}
 def block(x,y,z):
  k=x//16,z//16
  if k not in chunks:
   chunks[k]=read_chunk(w/'region',*k);assert chunks[k]['Status'].endswith('full')
  sec=next(v for v in chunks[k]['sections'] if v['Y']==y//16)
  return palette(sec['block_states'],(y%16)*256+(z%16)*16+x%16,4)
 points={'original':[(122,68,1361),(123,68,1360),(125,68,1358),(126,68,1357),(130,68,1360),(133,68,1357),(134,68,1356),(134,68,1363)],'planted':[(130,68,1358),(126,68,1358)]}
 crops={k:[dict(pos=pos,crop=block(*pos),soil=block(pos[0],67,pos[2])) for pos in vals] for k,vals in points.items()}
 water=[dict(pos=p,state=block(*p)) for p in [(123,67,1365),(124,67,1365),(125,67,1365),(132,67,1359),(124,67,1359)]]
 player=nbt_lite(gzip.decompress((w/'playerdata/66006600-0000-4000-8000-000000000198.dat').read_bytes()))
 return dict(raw=receipt['raw'],passed=receipt['passed'],worldFingerprint=H(r/'saved-manifest.json'),crops=crops,water=water,actor={k:player[k] for k in ('Pos','Health','Air','Inventory','UUID')})
a,b=data(r2),data(r3)
out={'R2':a,'R3':b}
if len(sys.argv)>1 and sys.argv[1]=='--with-cold':
 out['cold']=data(rc)
print(json.dumps(out,indent=2))
