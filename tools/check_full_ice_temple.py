"""Standalone source/template verification for #133. No runtime claims."""
from argparse import ArgumentParser
from pathlib import Path
import json,gzip,subprocess,hashlib
from crafts_stonework_veins import read_nbt,int_value
import generate_full_ice_temple as gen
def decode(raw):
    _,d=read_nbt(gzip.decompress(raw))
    assert tuple(map(int_value,d[b'size'][1][1]))==(19,12,23)
    pal=d[b'palette'][1][1]
    states={}
    for r in d[b'blocks'][1][1]:
        pos=tuple(map(int_value,r[b'pos'][1][1]));st=pal[int_value(r[b'state'][1])]
        name=st[b'Name'][1].decode();props={n.decode():v[1].decode()for n,v in st.get(b'Properties',(10,{}))[1].items()}
        if name=='minecraft:water':props.setdefault('level','0')
        payload=r.get(b'nbt')
        assert pos not in states
        states[pos]=(name,props,payload)
    assert len(states)==5244 and not d[b'entities'][1][1]
    return states
def expected(x,y,z,arm):
    # Independently replay the Java exactMask classification, not Build's overwrites.
    front=5 if arm==0 else 13
    if (x,y,z)==(3,1,18):return 'barrel'
    if 2<=x<=4 and 1<=y<=3 and z==14:return 'packed_ice'
    if z in (4,9,14,19):
        if (x,y)==(5,3):return 'redstone_lamp'
        if (x,y)==(6,3):return 'lever'
        if (x,y)==(5,2):return 'blue_ice'
    if y==1 and x==8 and z in (4,17):return 'packed_ice'
    if y==1 and 5<=z<=16 and x in (7,8,9):return 'water' if x==8 else 'packed_ice'
    if x==11 and y==0 and 1<=z<=21:return 'blue_ice'
    if 1<=y<=3 and ((z==0 and abs(x-front)<=1)or(z==22 and abs(x-9)<=1)):return 'air'
    return 'air' if 0<x<18 and 0<y<11 and 0<z<22 else 'packed_ice'
def turn(p,r):
    x,y,z=p
    return ((x,y,z),(-z,y,x),(-x,y,-z),(z,y,-x))[r]
p=ArgumentParser();p.add_argument('--historical-repo',type=Path);p.add_argument('--historical-ref',default='1e6a088778a9e2f8d05df8bf7693475abdf8339c1b353466640bb796dd79afc5');a=p.parse_args()
changes=0;geometry=0
for path,data in gen.files().items():assert (gen.ROOT/path).read_bytes()==data,path
for arm in range(2):
    raw=(gen.ROOT/f'structures/ancient/expansion_ice_temple_{arm}.nbt').read_bytes()
    cells=decode(raw)
    if a.historical_repo:
        old=subprocess.check_output(['git','-C',str(a.historical_repo),'show',f'{a.historical_ref}:src/main/resources/data/riftbound/structures/ancient/expansion_ice_temple_{arm}.nbt'])
        prev=decode(old);delta=[k for k in cells if cells[k]!=prev[k]]
        assert not delta,delta
        print('historical',arm,'semantic exact 5244 cells (vanilla default water level normalized)',hashlib.sha256(old).hexdigest())
    for cell,info in cells.items():
        assert info[0]=='minecraft:'+expected(*cell,arm),cell
        changes+=1
    for r in range(4):
        footprint={turn((x,0,z),r)for x in range(19)for z in range(23)}
        front=5 if arm==0 else 13
        outside={turn((u,0,z),r)for u in range(front-1,front+2)for z in range(-4,0)}|{turn((u,0,z),r)for u in range(8,11)for z in range(23,27)}
        assert len(footprint)==437 and len(outside)==24 and footprint.isdisjoint(outside)
        assert len({turn(pos,r) for pos in cells})==5244
        geometry+=1
print(f'{changes} exact dense authored cells across templates; {geometry} rotation/footprint/approach combinations.')
print('NOT compiled, detached worldgen, actual natural placement, survival movement, fluids or redstone.')
