#!/usr/bin/env python3
"""Read the eight actual authored NBT sources (not a model of Forge world placement)."""
import argparse,gzip
from pathlib import Path
from crafts_stonework_veins import read_nbt,int_value
def volume(path):
    _,nbt=read_nbt(gzip.decompress(path.read_bytes()));p=nbt[b'palette'][1][1];out={}
    for row in nbt[b'blocks'][1][1]:
        at=tuple(map(int_value,row[b'pos'][1][1]));state=p[int_value(row[b'state'][1])]
        out[at]=(state[b'Name'][1].decode(),state.get(b'Properties',(None,{}))[1].get(b'facing',(None,b''))[1].decode())
    return out
def main():
    ap=argparse.ArgumentParser();ap.add_argument('--source-root',type=Path,default=Path(__file__).resolve().parents[1]);a=ap.parse_args()
    root=a.source_root/'src/main/resources/data/riftstrata/structures'
    backs={'east':(-1,0),'west':(1,0),'south':(0,-1),'north':(0,1)}
    shafts=rungs=ports=0
    for variant in (0,1):
        for family,pattern,heads,lo,hi in (
          ('purple',f'world/corruption/rift_{variant}.nbt',[(10,7,'east'),(20,16,'west')],9,25),
          ('crimson',f'**/nest_deep_{variant}.nbt',[(14,4,'south'),(20,25,'north')],94,110),
          ('micro',f'ancient/micro_ice_temple_{variant}.nbt',[(2 if variant==0 else 9,3,'east' if variant==0 else 'south')],1,5)):
            file,=root.glob(pattern);states=volume(file)
            for x,z,facing in heads:
                shafts+=1;missing=[]
                for y in range(lo,hi+1):
                    assert states.get((x,y,z))==('minecraft:ladder',facing),(file,x,y,z)
                    dx,dz=backs[facing]
                    if states.get((x+dx,y,z+dz),('minecraft:air',''))[0]=='minecraft:air':missing.append(y)
                    rungs+=1
                if family=='micro':
                    # Original deficits explicitly catalogued; native producer must
                    # supply these supports. Authored originals intentionally unchanged.
                    assert missing==([4,5] if variant==0 else [1,2,4,5]),(file,missing)
                else:assert not missing,(file,missing)
        mine,=root.glob(f'ancient/expansion_mine_{variant}.nbt');s=volume(mine)
        for x,z,dx,dz in (((8 if variant==0 else 12),0,0,1),(8,22,0,-1)):
            assert s[x,0,z][0]=='minecraft:deepslate_bricks'
            for n in range(3):
                for y in (1,2):assert s[(x+n*dx,y,z+n*dz)][0]=='minecraft:air',(mine,x,z,n,y)
            ports+=1
        if variant==0:
            for z in (14,15):
                for y in (1,2):assert s[18,y,z][0]=='minecraft:deepslate_bricks'
            ports+=1
    print(f'PASS 8 source NBTs: {shafts} original ladder shafts, {rungs} rungs/facings, {ports} mine ports. East micro-ice lower backing needs production erasure/placement proof. No Forge placement implied.')
if __name__=='__main__':main()
