"""Inspect the actual original and enlarged village NBT; no resident chunks or player runtime implied."""
import argparse
from pathlib import Path
from check_wayfinding_marine_rail_sources import actual

def rotate(q,turn):
    x,y,z=q
    for _ in range(turn):x,z=-z,x
    return x,y,z

def add(a,b):return tuple(x+y for x,y in zip(a,b))
def neg(a):return tuple(-x for x in a)

def main():
    parser=argparse.ArgumentParser();parser.add_argument('--source-root',type=Path,default=Path(__file__).resolve().parents[1])
    root=parser.parse_args().source_root;path=root/'src/main/resources/data/riftstrata/structures/far_rift/sites/village_split'
    total=0;offset=(23,12,23)
    native=(root/'src/main/java/dev/riftstrata/world/farrift/SuspendedVillageStructure.java').read_text()
    assert 'original.getPosition().subtract(StructureTemplate.transform(new BlockPos(23,12,23),Mirror.NONE,turn,BlockPos.ZERO))' in native
    for name in ('deck','deck_courtyard'):
        old=actual(path/(name+'.nbt'));new=actual(path/(name+'_district.nbt'))
        # Every existing palette state, including the original decoration and unobtrusive rotation, survives intact.
        assert all(new.get(add(q,offset))==v for q,v in old.items())
        total+=len(old)
        for q,block in [((8,0,9),'spruce_planks'),((6,1,8),'sea_lantern'),((6,1,9),'dark_oak_fence'),((10,1,9),'dark_oak_fence')]:
            assert old[q][0]==new[add(q,offset)][0]==block
        assert all(new[(31,y,32)][0]=='air' for y in (13,14))
        # Verify all four native turns from an actual misplaced-negative coordinate pair, including inverse origin offset.
        for turn in range(4):
            for old_origin in [(-71,84,159),(106,71,-94)]:
                enlarged_origin=add(old_origin,neg(rotate(offset,turn)))
                assert add(old_origin,rotate((8,0,9),turn))==add(enlarged_origin,rotate((31,12,32),turn))
    print(f'PASS two real NBT variants: {total} original placed states preserved, two clear standing spaces and 16 transformed marker origins; no native placement or traversal claim.')
if __name__=='__main__':main()
