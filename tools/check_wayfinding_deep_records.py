"""Read actual ore/court pieces and all four barrel NBTs, independent of the generation scripts.
No Forge world, player discovery, map or loot-unpack success is inferred."""
import argparse,gzip,json,re
from pathlib import Path
from crafts_stonework_veins import read_nbt,int_value

def verify(source,reader):
    structures=source/'src/main/resources/data/riftstrata/structures/reshape'
    java=source/'src/main/java/dev/riftstrata/world/reshape'
    r=(reader/'src/main/java/dev/riftstrata/world/wayfinding/WayfindingTargets.java').read_text()
    cases=(('mine','MineNetworkWing','MINE_RECORDS','reshape_mine_deep',1),
           ('royal_court','RoyalCourtWing','COURT_RECORDS','reshape_court_relic',3))
    for family,wing,token,loot,count in cases:
        coords=set()
        pattern=r'new '+wing+r'\("riftstrata:reshape/'+family+r'/([a-z0-9_]+)",new BlockPos\((-?\d+),(-?\d+),(-?\d+)\)'
        offsets={n:tuple(map(int,xyz)) for n,*xyz in re.findall(pattern,(java/(wing+'.java')).read_text())}
        table='riftstrata:chests/wilderness/'+loot
        lt=json.loads((source/('src/main/resources/data/riftstrata/loot_tables/chests/wilderness/'+loot+'.json')).read_text())
        assert lt['type']=='minecraft:chest' and lt['pools']
        for f in sorted((structures/family).glob('*.nbt')):
            _,doc=read_nbt(gzip.decompress(f.read_bytes()));pal=doc[b'palette'][1][1]
            for row in doc[b'blocks'][1][1]:
                b=row.get(b'nbt',(None,{}))[1]
                if b.get(b'LootTable',(None,b''))[1].decode()!=table:continue
                state=pal[int_value(row[b'state'][1])]
                assert b[b'id'][1]==state[b'Name'][1]==b'minecraft:barrel'
                assert state[b'Properties'][1][b'facing'][1]==b'up'
                xyz=tuple(a+int_value(v) for a,v in zip(offsets[f.stem],row[b'pos'][1][1]))
                assert xyz not in coords;coords.add(xyz)
        line=re.search(r'\b'+token+r'=List\.of\((.*?)\);',r).group(1)
        code={tuple(map(int,a)) for a in re.findall(r'new BlockPos\((-?\d+),(-?\d+),(-?\d+)\)',line)}
        assert code==coords and len(coords)==count,(token,code,coords)
        for x,y,z in coords:
            turns=((x,z),(-z,x),(-x,-z),(z,-x))
            assert len(set(turns))==4
            assert all((x+dx,y+dy,z+dz) not in coords for dx,dy,dz in ((1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1)))
        print(f'{family}: {count} actual upward barrels {sorted(coords)} -> {loot}; {count*4} rotations and {count*6} adjacent wrong locations')
if __name__=='__main__':
    pa=argparse.ArgumentParser();pa.add_argument('source',type=Path);a=pa.parse_args()
    verify(a.source,Path(__file__).resolve().parents[1])
