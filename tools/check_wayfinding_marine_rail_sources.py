"""Authored NBT route preflight. No client, resident blocks, save, generation or survival pass is assumed."""
import argparse,gzip
from pathlib import Path
from crafts_stonework_veins import read_nbt,int_value

def actual(path):
    _,tag=read_nbt(gzip.decompress(path.read_bytes()))
    palette=[(x[b'Name'][1].decode().split(':',1)[1],{k.decode():v[1].decode() for k,v in x.get(b'Properties',(None,{}))[1].items()}) for x in tag[b'palette'][1][1]]
    return {tuple(map(int_value,row[b'pos'][1][1])):palette[int_value(row[b'state'][1])] for row in tag[b'blocks'][1][1]}

def main():
    a=argparse.ArgumentParser();a.add_argument('--source-root',type=Path,default=Path(__file__).resolve().parents[1]);a=a.parse_args()
    root=a.source_root/'src/main/resources/data/riftstrata/structures'
    water=(('water',{}),('water',{'level':'0'}));bubble=('bubble_column',{'drag':'false'})
    for f in ('trench_living','thermal_living','trench_living_wreck_pocket'):
        m=actual(root/'abyss'/(f+'_route.nbt'));original=actual(root/'abyss'/(f+'.nbt'))
        assert m[4,48,15][0]=='stripped_spruce_log' and (4,48,14) not in m
        assert m[6,49,14][0]=='red_wool' and m[2,52,14][0]=='sea_lantern'
        assert m[4,36,8][0]=='soul_sand'
        assert all(m[4,y,8]==bubble and m[4,y,9] in water for y in range(37,48))
        seam={(x,37,z) for x in range(3,6) for z in range(10,13)}|{(4,48,z) for z in range(9,12)}
        assert all(q not in original and m[q] in water for q in seam)
        assert all(m[4,37,z] in water for z in range(9,14)) and all(m[4,y,13] in water for y in (38,39))
        assert all(m[4,y,13][0]=='air' for y in (40,41))
    t=actual(root/'ancient/waystation_living_railway.nbt')
    north=[(12,32 if z<=3 else 31,z) for z in range(7)]
    south=[(12,y+1,14-i) for i,y in enumerate((26,26,27,28,29,29))]+[(13,30,9),(14,30,9),(14,30,8),(14,30,7),(14,30,6),(13,31,6),(12,31,6)]
    def walk(q):
        x,y,z=q
        return t[x,y-1,z][0] in {'yellow_wool','cobbled_deepslate','ochre_froglight','cut_copper'} and t[x,y,z][0]=='air' and t[x,y+1,z][0]=='air'
    for path in (north,south):
        assert all(walk(q) for q in path)
        for (x,y,z),(a,b,c) in zip(path,path[1:]): assert abs(x-a)+abs(z-c)==1 and abs(y-b)<=1
    for y in range(11,31):
        assert t[11,y,6][0]=='ladder' and t[11,y,6][1]['facing']=='south' and t[11,y,5][0] not in ('air','ladder')
    assert walk((11,11,7)) and walk((11,32,0)) and walk((11,27,14))
    print('PASS static physical source: 3 marine routes, all 36 corrected wet seam cells, 33 paired down/up lanes and three dry air bells; railway 20 connected approach nodes, 20 backed ladder rungs, 2 historical thresholds. Native residency, placement and player traversal not tested.')
if __name__=='__main__':main()
