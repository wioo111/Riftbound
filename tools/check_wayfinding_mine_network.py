"""Cross-check the two actual production ore-mine doors against both original arms and new modular NBT sources."""
import argparse,hashlib,json,re
from pathlib import Path
from check_wayfinding_marine_rail_sources import actual

def paths(java):
    out={}
    for k,v in re.findall(r'(SORT|RAIL|BASE_W|BASE_E|SORT_WORK|RAIL_WORK)=\{(\{[^;]*?\})\}(?=;|,BASE_)',java):
        corners=[tuple(map(int,row)) for row in re.findall(r'\{(-?\d+),(-?\d+)\}',v)];assert corners
        q=[corners[0]]
        for (x,z),(xx,zz) in zip(corners,corners[1:]):
            assert (x==xx)!=(z==zz);dx=(xx>x)-(xx<x);dz=(zz>z)-(zz<z)
            q.extend((x+k*dx,z+k*dz) for k in range(1,abs(xx-x)+abs(zz-z)+1))
        out[k]=q
    assert set(out)=={'SORT','RAIL','BASE_W','BASE_E','SORT_WORK','RAIL_WORK'},out.keys();return out

def main():
    here=Path(__file__).resolve().parents[1];arg=argparse.ArgumentParser();arg.add_argument('source',nargs='?',type=Path,default=here);a=arg.parse_args()
    path=paths((here/'src/main/java/dev/riftstrata/world/wayfinding/MineNetworkRoute.java').read_text())
    assets=a.source/'src/main/resources/data/riftstrata/structures'
    manifest=json.loads((a.source/'docs/world/reshape/mine-network-contract.json').read_text());assert manifest['outerPorts']==[[-35,8,-57],[50,16,-57]]
    java=(here/'src/main/java/dev/riftstrata/world/wayfinding/MineNetworkRoute.java').read_text()
    floors={x.lower() for x in re.findall(r'floor.is\(Blocks.([A-Z_]+)\)',java)}
    assert floors=={'deepslate_tiles','deepslate_bricks','cracked_deepslate_bricks','cobbled_deepslate','chiseled_deepslate','polished_deepslate'}
    counts=[];work_counts=[];neg=0
    for arm,base in ((0,'BASE_W'),(1,'BASE_E')):
        m=actual(assets/f'ancient/expansion_mine_{arm}.nbt')
        read={'north_lift_head','western_sorting_hall','northeast_rail_platform','lift_rail','lift_sorting',f'front_{arm}'}
        mods=[v for v in manifest['variants'][str(arm)]['modules']if v['asset'].split('/')[-1]in read];assert len(mods)==6
        for mod in mods:
            offset=mod['offset'];p=assets/(mod['asset'].split(':')[1]+'.nbt');assert hashlib.sha256(p.read_bytes()).hexdigest()==mod['sha256']
            for ijk,state in actual(p).items():
                pt=tuple(i+j for i,j in zip(ijk,offset));assert pt not in m,pt;m[pt]=state
        def get(q):return m.get(q,(None,{}))[0]
        for key,floor,through in [('SORT',8,10),('RAIL',16,16)]:
            allwalk=[(x,floor+1,z)for x,z in path[key]]+[(x,1,z)for x,z in path[base]]
            def verify():
                return (all(get((x,y-1,z)) in floors and get((x,y,z))=='air'and get((x,y+1,z))=='air' for x,y,z in allwalk)
                        and all(m.get((10,y,-32))==('ladder',{'facing':'south','waterlogged':'false'})and get((10,y,-33))=='deepslate_bricks' for y in range(1,through+1))
                        and (through<16 or (get((10,17,-32))=='air' and get((10,18,-32))=='air')))
            assert verify(),[(q,get(q),get((q[0],q[1]-1,q[2])),get((q[0],q[1]+1,q[2])))for q in allwalk if get(q)!='air' or get((q[0],q[1]-1,q[2]))not in floors or get((q[0],q[1]+1,q[2]))!='air']
            # A real ore sorter now occupies the old straight aisle. Moving the obstruction
            # onto the usable bypass must suppress OPEN even when the rest of the route is intact.
            if key=='SORT':
                assert get((-35,9,-44))=='deepslate_bricks' and get((-35,10,-44))=='stripped_dark_oak_log'
                assert (-34,9,-44) in allwalk and (-35,9,-44) not in allwalk
                q=(-34,9,-44);saved=m[q];m[q]=m[(-35,9,-44)];assert not verify();m[q]=saved;neg+=1
            for pt,bad in [(allwalk[7],('stone',{})),((10,5,-32),('air',{})),((10,7,-33),('air',{})),(allwalk[-1],('gravel',{}))]:
                saved=m[pt];m[pt]=bad;assert not verify();m[pt]=saved;neg+=1
            counts.append(len(allwalk))
            stations=path[key+'_WORK'];assert stations[0]==path[key][0]
            wx,y,wz=(-38,9,-40) if key=='SORT' else (37,17,-40)
            desired='blast_furnace' if key=='SORT' else 'anvil'
            assert abs(wx-stations[-1][0])+abs(wz-stations[-1][1])==1
            def usable_work():
                return (m.get((wx,y,wz),(None,{}))[0]==desired and m[(wx,y,wz)][1].get('facing')=='south'
                        and all(get((x,y,z))=='air'and get((x,y+1,z))=='air'and get((x,y-1,z))in floors for x,z in stations))
            assert usable_work()
            for q,bad in [((wx,y,wz),('air',{})),((wx,y,wz),(desired,{'facing':'west'})),
                        ((stations[5][0],y+1,stations[5][1]),('stone',{}))]:
                saved=m[q];m[q]=bad;assert not usable_work();m[q]=saved;neg+=1
            work_counts.append(len(stations))
    print(json.dumps(dict(scope='serialized original and modular production NBT; no Forge/world/player pass',routes=4,sourceStepsByVariantAndGate=counts,supportedLadderVisits=52,firstWorkshopRoutes=work_counts,obstructionLadderOrMissingWorkshopNegatives=neg),indent=2))
if __name__=='__main__':main()
