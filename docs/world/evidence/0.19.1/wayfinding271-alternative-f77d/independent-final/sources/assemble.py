from pathlib import Path
from hashlib import sha256
from sys import argv
import zipfile as z, json
A,O=map(Path,argv[1:]); B=O/'PRIVATE-alternate-271-B.jar'; observer=O/'observer-srg.jar'
prefix='dev/riftstrata/world/wayfinding/'
with z.ZipFile(O/'patch-srg.jar') as f:
 delta={n:f.read(n) for n in f.namelist() if n.endswith('.class')}
 assert len(delta)>1 and all(n.startswith(prefix+'Wayfinding') and '/' not in n.removeprefix(prefix) for n in delta)
 assert 'firstUsableAlternative' in delta[prefix+'Wayfinding.class'].decode('latin1')
with z.ZipFile(A) as a,z.ZipFile(B,'x') as b:
 assert set(delta)<=set(a.namelist())
 for item in a.infolist():
    n=item.filename
    b.writestr(item, delta[n] if n in delta else a.read(n))
with z.ZipFile(A) as a,z.ZipFile(B) as b,z.ZipFile(observer) as o:
 assert a.namelist()==b.namelist() and b.testzip() is None and o.testzip() is None
 diff=[n for n in a.namelist() if a.read(n)!=b.read(n)]
 assert set(diff)<=set(delta) and prefix+'Wayfinding.class' in diff
 assert set(n for n in o.namelist() if n.endswith('.class'))=={'privateqa/n4alternate/NativeAlternate.class'}
 assert 'META-INF/mods.toml' in o.namelist()
H=lambda p: sha256(p.read_bytes()).hexdigest()
receipt=dict(baseline=H(A),repair=H(B),observer=H(observer),changed_classes=diff,class_members=len(delta))
(O/'receipt.json').write_text(json.dumps(receipt,indent=2)+'\n')
print(receipt)
