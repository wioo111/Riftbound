import hashlib,json,sys
from pathlib import Path
from zipfile import ZipFile
old,new,actual,out=map(Path,sys.argv[1:])
def index(p):
 with ZipFile(p) as z:
  assert z.testzip() is None
  names=[i.filename for i in z.infolist() if not i.is_dir()]
  assert len(names)==len(set(names))
  return {n:hashlib.sha256(z.read(n)).hexdigest() for n in names}
a,b,c=map(index,[old,new,actual])
changed={n for n in a.keys()&b.keys() if a[n]!=b[n]}
expected={'dev/riftstrata/world/echoes/RespiteWindow.class','dev/riftstrata/world/echoes/RespiteWindow$Zone.class'}
assert a.keys()==b.keys()==c.keys(), [sorted(a.keys()^x.keys()) for x in (b,c)]
assert changed==expected,sorted(changed)
assert b==c,sorted(n for n in b if b[n]!=c[n])
with ZipFile(new) as z: assert all(i.date_time==(1980,1,1,0,0,0) for i in z.infolist()), 'noncanonical ZIP timestamps'
j={'members':len(b),'changed':{n:b[n] for n in sorted(changed)},'added':[],'removed':[],'exact_all_member_match_native_B':True,'zip_timestamps':'1980-01-01','jar_sha256':hashlib.sha256(new.read_bytes()).hexdigest(),'jar_bytes':new.stat().st_size}
out.write_text(json.dumps(j,indent=2)+'\n');print(json.dumps(j))
