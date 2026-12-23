"""Run from scratch using PYTHONDONTWRITEBYTECODE=1 python /tmp/rift-scout61-modern/check.py."""
import gzip
import importlib.util
import sys
from pathlib import Path

root = Path.cwd()
repo = root / 'qa-repo'
sys.path.extend((str(repo/'tools/fixtures/far_rift_life'), str(repo/'tools/world')))
from collect_saved_population import read_chunk, Terrain, nbt_lite
from test_scout_crystal import fixture
new_spec=importlib.util.spec_from_file_location("new_scout61",Path(__file__).parent/"scout_landforms.py")
new=importlib.util.module_from_spec(new_spec)
new_spec.loader.exec_module(new)
spec=importlib.util.spec_from_file_location('old_scout61',Path(__file__).parent/'scout-before.py')
old=importlib.util.module_from_spec(spec)
spec.loader.exec_module(old)
donor=root/'qa-lake-61-20261223/runtime-20261222-194857/Wild275Synthetic'
assert nbt_lite(gzip.decompress((donor/'level.dat').read_bytes()))['Data']['WorldGenSettings']['seed']==2029
p=read_chunk(donor/'region',-11,6)
assert Terrain(p).full and not list(old.sample(p))
expected=dict(x=-176,y=10,z=96,facing=3,kind='underground_lake',variant='sealed_pool')
assert list(new.sample(p))==[expected]
print('REAL seed2029 FULL: old misses; new matches',expected)
for x,z in [(-12,6),(-11,5),(-10,6),(-11,7)]:
    d=read_chunk(donor/'region',x,z)
    assert Terrain(d).full
    assert not any(q['variant']=='sealed_pool' for q in new.sample(d))
print('REAL 4 neighboring FULL controls: no sealed pool')
src=set()
blocks=new.decode(p,{new.AMETHYST,new.CLUSTER,new.LAMP,new.WATER,new.CALCITE,new.TUFF},src)
def rotated(x,y,z):return z,y,15-x
def get(x,y,z):return blocks.get(rotated(x,y,z))
def classify(remove_source=None,remove_block=None):
    present=lambda x,y,z:rotated(x,y,z) in src and (x,y,z)!=remove_source
    block=lambda x,y,z:get(x,y,z) if (x,y,z)!=remove_block else None
    return new.classify(block,10,present)
assert classify()==('underground_lake','sealed_pool')
assert classify(remove_source=(6,10,5)) is None
assert classify(remove_block=(4,13,4)) is None
assert classify(remove_block=(7,10,11)) is None
assert classify(remove_block=(8,12,13)) is None
print('MODERN controls: water with one non-source, missing lamp, sill, dry exterior all reject')
b=fixture('historic_lake')
assert new.classify(lambda *p:b.get(p),-30)==old.classify(lambda *p:b.get(p),-30)==('underground_lake','legacy')
print('HISTORIC synthetic fixture: retains legacy result; no historic natural positive claimed')
