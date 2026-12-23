from pathlib import Path
from hashlib import sha256
from copy import copy
from zipfile import ZipFile
import json,sys
D=Path(__file__).resolve().parent/'build'
A=Path(sys.argv[1]); sha=lambda p:sha256(p.read_bytes()).hexdigest()
assert sha(A)==sys.argv[2]
key='dev/riftstrata/client/BrainRenderer.class'
B=D/'NEVER-SHIP-BrainRenderer-253-complete.jar'
with ZipFile(A) as base, ZipFile(D/'prod-forward.jar') as q:
    assert key in q.namelist() and key in base.namelist() and q.read(key)!=base.read(key)
    with ZipFile(B,'x') as out:
        for i in base.infolist():out.writestr(copy(i),q.read(key) if i.filename==key else base.read(i))
    with ZipFile(B) as out:
        assert out.testzip() is None and out.namelist()==base.namelist()
        assert [p for p in base.namelist() if base.read(p)!=out.read(p)]==[key]
obs=D/'obs-forward.jar'
with ZipFile(obs) as o:
    assert 'privateqa/brain253/BrainWatch.class' in o.namelist() and b'BRAIN253_VIEW' in o.read('privateqa/brain253/BrainWatch.class')
print(json.dumps(dict(stock_sha=sha(A),overlay_sha=sha(B),observer_sha=sha(obs),only_changed=key,runtime=False),indent=2))
