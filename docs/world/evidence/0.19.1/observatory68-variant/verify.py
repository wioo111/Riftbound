"""Exact layout comparison using the existing rotated observatory route checker."""
from pathlib import Path
import gzip,hashlib,sys
from generate_starlit_observatory import emit,SCREENS
D=Path(__file__).resolve().parent;R=D.parent/'qa-repo'
sys.path.insert(0,str(R/'tools'))
sys.path.insert(0,str(R/'tools/world'))
from check_starlit_observatory import check_route
from check_abyss import nbt_lite
def decode(blob):
    d=nbt_lite(gzip.decompress(blob))
    assert d['size']==[17,14,19] and d['DataVersion']==3465 and d['entities']==[]
    out={tuple(e['pos']):(d['palette'][e['state']],e.get('nbt')) for e in d['blocks']}
    assert len(out)==len(d['blocks'])
    return out
old=emit(); new=emit(True)
assert old==(R/'src/main/resources/data/riftstrata/structures/far_rift/sites/starlit_observatory_compact.nbt').read_bytes()
a,b=map(decode,(old,new))
assert len(a)==58 and len(b)==65 and all(b[p]==v for p,v in a.items())
delta=set(b)-set(a)
assert delta==set(SCREENS) and all(z==6 and y<=3 and x!=8 for x,y,z in delta)
assert all(b[p]==({'Name':'minecraft:'+SCREENS[p]},None) for p in delta)
assert ((8,1,6),(8,2,6),(8,3,6),(8,4,6))==tuple(p for p in sorted(a) if p[0]==8 and p[2]==6 and p[1]>0)
simple=lambda d:{p:(v[0]['Name'],v[1]) for p,v in d.items()}
for r in range(4):
    assert check_route(simple(a),r)==check_route(simple(b),r)==43
q=D/'starlit_observatory_screened.nbt'
if '--write-private' in sys.argv:q.write_bytes(new)
else:assert q.read_bytes()==new
print('OBS68_DIFF_PASS old_bytes_unchanged=true old_typed_cells_preserved=58 new_authored_cells=7 rotations=4 reachable_pad=43 lens_vertical_unchanged=true sha='+hashlib.sha256(new).hexdigest())
