from pathlib import Path
from hashlib import sha256
from copy import copy
from zipfile import ZipFile
import json, sys
D=Path(__file__).resolve().parent/'build'
A=Path(sys.argv[1]); sha=lambda p:sha256(p.read_bytes()).hexdigest()
assert sha(A)==sys.argv[2]
wanted={'dev/riftstrata/world/wildweapons/WildWeaponItems$Bottle.class','dev/riftstrata/world/crafts/rites/SoulFireRites.class'}
B=D/'NEVER-SHIP-Salt287-B-complete.jar'
with ZipFile(A) as base,ZipFile(D/'prod-forward.jar') as q:
    assert wanted<=set(q.namelist()) and wanted<=set(base.namelist())
    changed={k for k in q.namelist() if k.endswith('.class') and k in base.namelist() and q.read(k)!=base.read(k)}
    assert wanted<=changed,changed
    # Recompiling nested siblings moves source line/debug metadata. Replace only the two intentional classes.
    with ZipFile(B,'x') as out:
        for i in base.infolist():out.writestr(copy(i),q.read(i.filename) if i.filename in wanted else base.read(i))
    with ZipFile(B) as out:
        assert out.testzip() is None and out.namelist()==base.namelist()
        assert {p for p in base.namelist() if base.read(p)!=out.read(p)}==wanted
obs=D/'obs-forward.jar'
with ZipFile(obs) as o:
    assert 'privateqa/salt287/SaltWatch.class' in o.namelist() and b'SALT287' in o.read('privateqa/salt287/SaltWatch.class')
print(json.dumps(dict(stock_sha=sha(A),overlay_sha=sha(B),observer_sha=sha(obs),only_changed=sorted(wanted),ignored_recompiled_siblings=sorted(changed-wanted),runtime=False),indent=2))
