from pathlib import Path
import copy
import zipfile as z, hashlib as h, sys
root=Path('/workspace/scratch/8b668d397669')
d=Path(__file__).resolve().parent
original=Path(sys.argv[1]) if len(sys.argv)>1 else root/'qa-repo/artifacts/riftstrata-0.19.1-complete.jar'
target='dev/riftstrata/world/echoes/RailwayRepairEcho.class'
def sha(p):return h.sha256(p.read_bytes()).hexdigest()
with z.ZipFile(original) as stock,z.ZipFile(d/'classes-runtime.jar') as delta,z.ZipFile(d/'observer-runtime.jar') as test:
 assert [x for x in delta.namelist() if x.endswith('.class')]==[target]
 additions={x:test.read(x) for x in test.namelist() if x.endswith('.class')}
 assert len(additions)==2 and all(x.startswith('dev/riftstrata/world/echoes/RailwayNativeQA') for x in additions)
 a={i.filename:stock.read(i) for i in stock.infolist() if not i.is_dir()}
 assert target in a and not additions.keys()&a.keys()
 assert a[target] != delta.read(target)
 for n,change,observer in [('candidate-private.jar',True,False),('A-observer-NEVER-SHIP.jar',False,True),('B-observer-NEVER-SHIP.jar',True,True)]:
  out=d/n
  with z.ZipFile(out,'w',z.ZIP_DEFLATED,compresslevel=5) as dest:
   for i in stock.infolist():
    dest.writestr(copy.copy(i),delta.read(target) if change and i.filename==target else stock.read(i))
   if observer:
    for k,v in sorted(additions.items()):dest.writestr(k,v)
  with z.ZipFile(out) as p:
   assert p.testzip() is None
   got={i.filename:p.read(i) for i in p.infolist() if not i.is_dir()}
   assert got.keys()-a.keys()==(additions.keys() if observer else set())
   assert {k for k in a if a[k]!=got[k]}==({target} if change else set())
  print(sha(out),n)
print(sha(original),original)
