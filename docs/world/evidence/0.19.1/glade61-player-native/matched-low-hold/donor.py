"""Authenticate the same natural copied mother and empty player corridor for every trial."""
from hashlib import sha256
from pathlib import Path
import json,sys
D=Path(__file__).resolve().parent;sys.path.insert(0,str(D.parent))
import cold
b=cold.b
M=cold.R/'qa-wildlife-20261223/runtime-20261222-184606/Wild275Synthetic'
EMPTY=[(x,z) for x in range(23,36) for z in range(-131,-121)]
def check():
    assert b.seed(M)==12001 and not b.force(M)
    assert b.sha(M/'level.dat')=='d27f802f504293bbcefbf0a15c071296b949e8e48d3c4f1ea3b8f7b505b19677'
    terminal=(M.parent/'native.log').read_text()
    assert 'Stopping server' in terminal and 'All dimensions are saved' in terminal
    assert not (M/'playerdata/61000000-0000-4000-8000-000000000061.dat').exists()
    assert all(b.read_chunk(M/f,x,z) is None for f in ('region','entities','poi') for x,z in EMPTY)
    return tree(M)
def tree(w):
    files={str(p.relative_to(w)):b.sha(p) for p in w.rglob('*') if p.is_file() and p.name!='session.lock'}
    return sha256(json.dumps(files,sort_keys=True,separators=(',',':')).encode()).hexdigest()
if __name__=='__main__':print(check())
