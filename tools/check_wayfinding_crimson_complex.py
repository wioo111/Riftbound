"""Check actual crimson source → typed surface pad → original ladder → first deep chamber. Not a native/client proof."""
import argparse,re
from pathlib import Path
from check_wayfinding_marine_rail_sources import actual

def main():
    here=Path(__file__).resolve().parents[1]
    arg=argparse.ArgumentParser();arg.add_argument('producer',nargs='?',type=Path,default=here);a=arg.parse_args()
    writer=(a.producer/'src/main/java/dev/riftstrata/world/reshape/AdaptiveSurfacePiece.java').read_text()
    for term in ('family.complexCrimson()?31:', 'family.complexCrimson()?43:0','y<=family.deck+2','new BlockPos(h[0]+offset,y,h[1]+offset)),Blocks.AIR','new BlockPos(57,110,74),Direction.SOUTH','new BlockPos(63,110,42),Direction.NORTH'):
        assert term in writer,term
    java=(here/'src/main/java/dev/riftstrata/world/wayfinding/CrimsonComplexRoute.java').read_text()
    route={name:[tuple(map(int,q))for q in re.findall(r'\{(\d+),(\d+)\}',v)] for name,v in re.findall(r'int\[\]\[\] (NORTH|SOUTH)=\{(.*?)\};',java)}
    assert len(route)==2
    name=lambda m,q:m.get(q,(None,{}))[0]
    root=a.producer/'src/main/resources/data/riftstrata/structures/world/corruption'
    routes=neg=0;rungs=steps=0
    floors={'red_sandstone','packed_mud','mud_bricks','red_terracotta','redstone_lamp'}
    for arm in range(2):
        m=actual(root/f'nest_complex_{arm}.nbt')
        for d,hx,hz,sign,length,sx,sz in [('SOUTH',57,47,1,27,51,53),('NORTH',63,68,-1,26,65,63)]:
            assert all((hx,y,hz)not in m for y in (111,112)) # actual author left these to protected local writer
            for y in (111,112):m[hx,y,hz]=('air',{})
            deck=[(hx,110,hz+sign*n) for n in range(1,length)]
            for x,y,z in deck:
                for tx in range(x-1,x+2):
                    m[tx,y,z]=('mud_bricks',{});m.update({(tx,q,z):('air',{})for q in (111,112,113)})
            stands=[];x,z=hx,hz
            for xx,zz in route[d]:
                assert (xx==x)!=(zz==z)
                dx=(xx>x)-(xx<x);dz=(zz>z)-(zz<z)
                while(x,z)!=(xx,zz):
                    x+=dx;z+=dz;stands.append((x,94,z))
            stands.extend((sx,85,sz+k)for k in range(1,4))
            shafts=[((hx,y,hz), 'south' if sign==1 else 'north')for y in range(94,111)]+[((sx,y,sz),'south')for y in range(85,95)]
            def check():
                if not all(name(m,(hx,y,hz))=='air'for y in (111,112)):return False
                if not all(name(m,(x,y,z))=='mud_bricks'and name(m,(x,y+1,z))==name(m,(x,y+2,z))=='air'for x,y,z in deck):return False
                if not all(name(m,(x,y-1,z))in floors and name(m,(x,y,z))==name(m,(x,y+1,z))=='air'for x,y,z in stands):return False
                return all(m.get((x,y,z))==('ladder',{'facing':face,'waterlogged':'false'})and name(m,(x,y,z+(-1 if face=='south'else 1)))in {'mud_bricks','red_terracotta','packed_mud','red_sandstone'}for (x,y,z),face in shafts)
            assert check(),(arm,d,[(p,name(m,(p[0],p[1],p[2]+(-1 if f=='south' else 1))))for p,f in shafts])
            for point,item in [((hx,111,hz),'stone'),(deck[-1],'air'),(stands[4],'stone'),((hx,99,hz),'air'),((sx,89,sz-1),'air'),(stands[-1],'magma_block')]:
                prior=m[point];m[point]=(item,{});assert not check(),(arm,d,point,item);m[point]=prior;neg+=1
            routes+=1;steps+=len(stands)+len(deck);rungs+=len(shafts)
    print(f'PASS actual source plus protected pad contract: {routes} doors in 2 aliases, {steps} supported walkway checks, {rungs} backed ladder checks, {neg} independent obstruction controls. Native/client withheld.')
if __name__=='__main__':main()
