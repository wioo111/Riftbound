from pathlib import Path
import hashlib,json,sys
D=Path.cwd();r=D/'src/main/resources/data/riftstrata'
m={str(p.relative_to(r)):hashlib.sha256(p.read_bytes()).hexdigest() for p in r.rglob('*') if p.is_file()}
old=json.loads((D/'baseline.json').read_text())
assert m==old,([(k,old.get(k),v) for k,v in m.items() if old.get(k)!=v],sorted(old.keys()-m.keys()))
print('EXACT',sys.argv[1],len(m),'assets; manifest',hashlib.sha256(json.dumps(m,sort_keys=True,separators=(',',':')).encode()).hexdigest())
