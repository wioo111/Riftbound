"""Compare actual production Java route waypoints with both published native structure NBT assets.
Not a Minecraft client, successful structure placement or a player path test."""
import argparse,re
from pathlib import Path
from check_wayfinding_marine_rail_sources import actual

def route(src):
    pattern=r'^\s*(NORTH|WEST|EAST)\(Direction\.(\w+),(\d+|-\d+),(\d+|-\d+),(\d+),(\d+),Direction\.(\w+),new int\[\]\[\]\{(.*?)\}\)'
    out={}
    for m in re.finditer(pattern,src,re.M):
        name,face,x,z,hx,hz,lane,parts=m.groups()
        pts=[tuple(map(int,p))for p in re.findall(r'\{(\d+),(\d+)\}',parts)]
        assert len(pts)>=2
        nodes=[pts[0]]
        for (a,b),(c,d)in zip(pts,pts[1:]):
            assert (a==c)!=(b==d)
            dx=(c>a)-(c<a);dz=(d>b)-(d<b)
            nodes.extend((a+dx*i,b+dz*i)for i in range(1,abs(c-a)+abs(d-b)+1))
        out[name]=(face,(int(x),int(z)),int(hx),int(hz),lane.lower(),nodes)
    assert set(out)=={'NORTH','WEST','EAST'}
    return out

def verified(m,r):
    face,external,x,z,facing,nodes=r
    d={'NORTH':(0,1),'WEST':(1,0),'EAST':(-1,0)}[face]
    assert (nodes[0][0]-d[0],nodes[0][1]-d[1])==external
    def is_(q,block):return m.get(q,(None,None))[0]==block
    if not all(is_((a,33,b),'cobbled_deepslate')and all(is_((a,y,b),'air')for y in (34,35))for a,b in nodes):return False
    if abs(x-nodes[-1][0])+abs(z-nodes[-1][1])!=1:return False
    back=-1 if facing=='east'else 1
    for y in range(17,34):
        if m.get((x,y,z))!=('ladder',{'facing':facing,'waterlogged':'false'}):return False
        if m.get((x+back,y,z),(None,))[0]not in ('tuff','cobbled_deepslate','crying_obsidian'):return False
    if not all(is_((x,y,z),'air') for y in (34,35)):return False
    ex,ez=(55,56)if x==55 else(64,64)
    return m.get((ex,16,ez),(None,))[0]in ('tuff','cobbled_deepslate')and all(is_((ex,y,ez),'air')for y in (17,18))

def main():
    here=Path(__file__).resolve().parents[1]
    a=argparse.ArgumentParser();a.add_argument('--source-root',type=Path,default=here);a=a.parse_args()
    root=a.source_root/'src/main/resources/data/riftstrata/structures/world/corruption'
    turns=route((here/'src/main/java/dev/riftstrata/world/wayfinding/PurpleComplexRoute.java').read_text())
    assert [len(turns[n][-1])for n in ('NORTH','WEST','EAST')]==[117,87,78]
    n=0
    for v in (0,1):
        m=actual(root/f'rift_complex_{v}.nbt')
        for name,r in turns.items():
            assert verified(m,r),(v,name)
            tx,tz=r[-1][9]
            for q,bad in [((tx,34,tz),('stone',{})),((r[2],22,r[3]),('air',{}))]:
                old=m[q];m[q]=bad;assert not verified(m,r);m[q]=old;n+=1
    print(f'PASS 2 actual NBT profiles, 6 full port-to-shaft routes, 564 source floor visits with double headroom, 68 distinct supported ladder states, {n} obstruction/missing-rung negative controls. No native/world/player pass.')
if __name__=='__main__':main()
