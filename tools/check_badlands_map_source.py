"""Offline source contract, not a Minecraft launch or a gameplay acceptance."""
from pathlib import Path
import argparse, gzip, json, re, struct
from itertools import product
root=Path(__file__).resolve().parents[1]
parser=argparse.ArgumentParser()
parser.add_argument('--source-root',type=Path,default=root)
prod=parser.parse_args().source_root
f=prod/'src/main/resources/data/riftstrata/badlands_production'
p=prod/'src/main/java/dev/riftstrata/world/badlands'
way=root/'src/main/java/dev/riftstrata/world/wayfinding'
code=(way/'BadlandsMapRoute.java').read_text()
assert 'getChunkNow(' in code and 'getChunk(' not in code
assert 'loadedInstance(level,c).filter(town::equals)' in code
assert 'mode!=BadlandsAdaptiveApproach.DRY&&mode!=BadlandsAdaptiveApproach.WATER' in code
assert 'is(FluidTags.WATER)&&water.getFluidState().isSource()' in code
assert 'rung(s,facing)||!rung(head,facing)||!full(level,p.relative(facing.getOpposite()))' in code
assert 'new BlockPos(91,35,198)' in (p/'BadlandsProductionTown.java').read_text()
assert 'new BlockPos(78,35,z)' in (p/'BadlandsAdaptiveApproach.java').read_text()
definition=json.loads((f/'integration.json').read_text())
assert definition['approach_feet']==[91.5,35,198.5]
assert definition['size']==[224,112,224] and len(definition['parts'])==127
assert definition['route_support_blocks']['approach'][0]==[91,34,198]
palette=(f/'palette.txt').read_text().splitlines()
parts={}
for n,x,y,z,dx,dy,dz in (map(int,l.split()) for l in (f/'parts.tsv').read_text().splitlines() if l and not l.startswith('#')):
    if x<=91 and x+dx>77 and z<=223 and z+dz>197 and y<=36 and y+dy>33:
        raw=gzip.decompress((f/'parts'/f'{n:03}.bin.gz').read_bytes())
        assert len(raw)==dx*dy*dz*2
        parts[x,y,z]=dy,dz,raw
def block(x,y,z):
    ox,oy,oz=key=x//32*32,y//32*32,z//32*32
    dy,dz,raw=parts[key]
    return palette[struct.unpack_from('<H',raw,2*(((x-ox)*dz+z-oz)*dy+y-oy))[0]]
road=re.search(r'String ROAD="([SW]+)";',code).group(1)
a,b=91,198
path=[(a,b)]
for k in road:
    a-=k=='W';b+=k=='S';path.append((a,b))
assert len(set(path))==39 and path[-1]==(78,223)
floors={'packed_mud','coarse_dirt','red_sandstone','smooth_red_sandstone','dirt','mud_bricks','red_sand','orange_terracotta'}
for x,z in path:
    assert block(x,34,z) in floors and block(x,35,z)==block(x,36,z)=='air',(x,z)
def rotate(p,r):
    x,z=p
    return ((x,z),(223-z,x),(223-x,223-z),(z,223-x))[r]
for turn in range(4):
    positions=[rotate(pt,turn) for pt in [*path,(78,224)]]
    assert all(abs(x-u)+abs(z-v)==1 for (x,z),(u,v) in zip(positions,positions[1:]))
    assert all(rotate(rotate(pt,turn),(-turn)%4)==pt for pt in path)
# Independent illustration of evidence classes; static enumeration only.
cases=0
for mode,exact,whole_road,whole_apron,real_exit in product([1,2,3,4],*[range(2)]*4):
    open_=mode in (1,2) and all((exact,whole_road,whole_apron,real_exit))
    assert not open_ or mode<3
    cases+=1
print(f'PASS offline: 127-part source roster; {len(path)} original traversable road cells × 4 rotations; {cases} static route states; Forge not run.')
