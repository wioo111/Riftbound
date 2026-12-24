from pathlib import Path
import re,hashlib,json,ast
D=Path(__file__).resolve().parent; O=D.with_name('rift60-ice-v1-92311')
source=(D/'IceProbe.java').read_text()
key=re.findall(r'Boolean.getBoolean\("([^"]+)"\)',source)
assert key==['ice60qa']
def flags(p):
 node=ast.parse(p.read_text());return [n.value for n in ast.walk(node) if isinstance(n,ast.Constant) and isinstance(n.value,str) and n.value.startswith('-Dice')]
old,new=flags(O/'START.py'),flags(D/'START.py')
assert '-D'+key[0]+'=true' not in old and '-D'+key[0]+'=true' in new
assert old.count('-Dice60.native=true')==1 and new.count('-Dice60qa=true')==1
assert (D/'IceProbe.java').read_bytes()==(O/'IceProbe.java').read_bytes()
h=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
r=json.loads((D/'build/receipt.json').read_text())
assert r['source']==h(D/'IceProbe.java') and r['observer']==h(D/'build/observer-srg.jar')
assert (D/'donor-manifest.json').read_bytes()==(O/'donor-manifest.json').read_bytes()
R=D/'START.py';assert 'ready_at is not None and not activated' in R.read_text() and 'passed=activated and' in R.read_text()
print(json.dumps(dict(scope='static launch activation only; old fixture mismatch proven, actual native R2 still unrun',constructor_property=key[0],old_flags=old,new_flags=new,source=r['source'],observer=r['observer'],old_runner=h(O/'START.py'),new_runner=h(R),same_original_manifest=h(D/'donor-manifest.json')),indent=2))
