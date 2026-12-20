"""One reversible template cell authoring operation; no world files."""
import gzip,hashlib,io,struct,sys
from pathlib import Path
old='b8004e37e298fac7bf355d1a17b597d97a06fc49e4eec0bfb5974646fa854ed2'
new='86abeade4a4187d0e5a1f6fab682273b217898078ab92ee19a1887a8f7a2749d'
p=lambda n:struct.pack('>i',n)
marker=b'\x09\x00\x03pos\x03'+p(3)+p(11)+p(3)+p(6)+b'\x03\x00\x05state'
pre,post=(marker+p(i)+b'\0' for i in (9,16))
h=lambda b:hashlib.sha256(b).hexdigest()
def transform(raw):
 d=h(raw)
 if d==new:
  if raw.count(post)!=1:raise ValueError("ambiguous postimage")
  return raw
 if d!=old or raw.count(pre)!=1:raise ValueError("unknown source; no writes")
 result=raw.replace(pre,post,1)
 if h(result)!=new:raise AssertionError("differing semantic cell or state")
 return result
if __name__=='__main__':
 if len(sys.argv)!=2 or sys.argv[1] not in ('--check','--write'):raise SystemExit('choose --check or --write')
 path=Path(__file__).resolve().parent.parent/'src/main/resources/data/riftbound/structures/ancient/waystation_living_railway.nbt'
 raw=gzip.decompress(path.read_bytes())
 result=transform(raw)
 if sys.argv[1]=='--check':
  if raw!=result:raise SystemExit('repair-power lamp missing')
 elif raw!=result:
  out=io.BytesIO()
  with gzip.GzipFile(fileobj=out,mode='wb',mtime=0,filename='') as f:f.write(result)
  path.write_bytes(out.getvalue())
