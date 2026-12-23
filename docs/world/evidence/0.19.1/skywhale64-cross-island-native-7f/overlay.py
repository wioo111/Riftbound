import sys
from zipfile import ZipFile
from pathlib import Path
from hashlib import sha256
base, patch, out = map(Path, sys.argv[1:])
name = 'dev/riftstrata/boss/skywhale/SkyWhale.class'
with ZipFile(base) as a, ZipFile(patch) as b, ZipFile(out, 'x') as o:
    assert a.testzip() is None and b.testzip() is None
    assert [x for x in b.namelist() if x.endswith('.class')] == [name]
    data = b.read(name)
    assert data != a.read(name)
    for entry in a.infolist():
        o.writestr(entry, data if entry.filename == name else a.read(entry))
with ZipFile(base) as a, ZipFile(out) as o:
    assert o.testzip() is None and a.namelist() == o.namelist()
    diff = [n for n in a.namelist() if a.read(n) != o.read(n)]
    assert diff == [name], diff
    print('Sole modified runtime payload:', name, sha256(a.read(name)).hexdigest(), sha256(o.read(name)).hexdigest())
