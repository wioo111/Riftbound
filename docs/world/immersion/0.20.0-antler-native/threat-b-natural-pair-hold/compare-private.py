from pathlib import Path
from zipfile import ZipFile
import hashlib,json
old=Path('/tmp/rift-cold-king-build/PRIVATE-IMMERSION-23e8a836-complete.jar')
new=Path('/tmp/rift-antler-threat-build/PRIVATE-IMMERSION-65c51f16-complete.jar')
sha=lambda b: hashlib.sha256(b).hexdigest()
assert sha(old.read_bytes())=='92311d0e4df2789490bb6a5f923a47fcd4be5b76a74ff9208737fc4c444bc15a'
with ZipFile(old) as a,ZipFile(new) as b:
 assert a.testzip() is None and b.testzip() is None
 assert set(a.namelist())==set(b.namelist())
 changed={p:[sha(a.read(p)),sha(b.read(p))] for p in sorted(a.namelist()) if a.read(p)!=b.read(p)}
 assert set(changed)=={'dev/riftstrata/world/riftlife/StarDeer.class','dev/riftstrata/world/riftlife/StarDeer$DrinkAtBank.class','dev/riftstrata/world/riftlife/StarDeer$GrazeOnMoss.class'}, changed.keys()
 for nested in ('StarDeer$DrinkAtBank','StarDeer$GrazeOnMoss'):
  assert (Path('/tmp/rift-antler-threat-build')/(nested+'-old.javap')).read_bytes()==(Path('/tmp/rift-antler-threat-build')/(nested+'-new.javap')).read_bytes(), nested
r={'old':sha(old.read_bytes()),'new':sha(new.read_bytes()),'same_member_count':len(ZipFile(old).namelist()),'changed':changed,'nested_mapped_javap_code_identical':True,'source':'68c9e77fa0fbb6a10527ce25ad0d2f986def8d9f2cdd2517c0981fafc66fc5f6'}
Path('/tmp/rift-antler-threat-build/member-parity.json').write_text(json.dumps(r,indent=2)+'\n');print(json.dumps(r,indent=2))
