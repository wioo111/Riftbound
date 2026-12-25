"""Reconstruct four actual court entrance paths from independently generated native NBT. No generated world is asserted."""
import argparse,ast,gzip,hashlib,json,re
from pathlib import Path
from check_wayfinding_marine_rail_sources import actual
ROOT=Path(__file__).resolve().parents[1]
SOURCES=Path('src/main/resources/data/riftstrata/structures')
STAIR=('stone_brick_stairs',{'facing':'north','half':'bottom','shape':'straight','waterlogged':'false'})
FLOORS={'stone_bricks','cobbled_deepslate','calcite','cut_sandstone','smooth_sandstone','cut_copper','polished_andesite','polished_deepslate','yellow_wool'}
def check(root):
    m=json.loads((root/'docs/world/reshape/royal-court-contract.json').read_text());assets=root/SOURCES
    source=actual(assets/'ancient/waystation_living_railway.nbt');roles=set()
    for mod in m['modules']:
        roles.add(mod['asset']);f=assets/(mod['asset'].split(':')[1]+'.nbt')
        assert hashlib.sha256(gzip.decompress(f.read_bytes())).hexdigest()==mod['rawSha256']
        for p,s in actual(f).items():
            world=tuple(a+b for a,b in zip(p,mod['offset']));assert world not in source,(mod['asset'],world);source[world]=s
    assert len(roles)==len(m['modules'])==18
    java=(ROOT/'src/main/java/dev/riftstrata/world/wayfinding/RoyalCourtRoute.java').read_text()
    mats=set(re.findall(r'floor\.is\(Blocks\.([A-Z_]+)\)',java))
    assert mats=={x.upper() for x in FLOORS|{'stone_brick_stairs'}}
    def air(p):return source.get(p,('?',))[0]=='air'
    def valid(path):
        for i,(x,y,z) in enumerate(path):
            f=source.get((x,y-1,z),('?',))
            if f[0] not in FLOORS and f!=STAIR:return False
            if not air((x,y,z)) or not air((x,y+1,z)):return False
            if i and y!=path[i-1][1]:
                a,b,c=min((x,y,z),path[i-1],key=lambda p:p[1])
                if not air((a,b+2,c)):return False
        return True
    def steps(turns):
        p=tuple(turns[0]);path=[p]
        for end in map(tuple,turns[1:]):
            dx,dy,dz=[b-a for a,b in zip(p,end)];span=abs(dx)+abs(dz)
            assert (dx==0)^(dz==0) and abs(dy) in (0,span)
            for _ in range(span):
                p=tuple(a+(b>0)-(b<0) for a,b in zip(p,(dx,dy,dz)));path.append(p)
            assert p==end
        return path
    def turns(name):
        raw=re.search(r'int\[\]\[\] '+name+r'=(\{[\d,{}\s-]+\});',java)[1]
        return ast.literal_eval(raw.replace('{','[').replace('}',']'))
    checks=0;stats=[];visits=[]
    for name,(x,y,z) in zip(('NORTH','WEST','EAST','SOUTH'),m['outerPorts']):
        path=steps(turns(name));end=(12,32,0) if z<0 else (12,27,14)
        assert path[0]==(x,y+1,z+(1 if z<0 else -1)) and path[-1]==end
        assert valid(path),(name,[(p,source.get((p[0],p[1]-1,p[2]),('?',)),source.get(p,('?',)),source.get((p[0],p[1]+1,p[2]),('?',))) for p in path if not valid([p])][:6])
        stats.append(len(path))
        for q in (path[0],path[len(path)//2],path[-1]):
            x,y,z=q
            for k,s in [((x,y-1,z),('air',{})),((x,y,z),('stone_bricks',{})),((x,y+1,z),('water',{}))]:
                before=source[k];source[k]=s;assert not valid(path),(name,k);source[k]=before;checks+=1
        if name=='SOUTH':
            stair=next((x,y-1,z) for x,y,z in path if source[x,y-1,z]==STAIR)
            before=source[stair];source[stair]=(before[0],dict(before[1],facing='south'));assert not valid(path);source[stair]=before;checks+=1
    for name,access,asset,cache in [('NORTH','ROTUNDA_CACHE','processional_rotunda','processional offering reserve'),
                                   ('WEST','BARRACK_CACHE','western_guard_quarters','barrack stores'),
                                   ('EAST','ARCHIVE_CACHE','eastern_archivum','chart store'),
                                   ('SOUTH','SANCTUM_CACHE','southern_crowned_sanctum','sanctum side offering')]:
        path=steps(turns(access));module=next(row for row in m['modules'] if row['asset'].endswith('/'+asset))
        barrel=tuple(module['caches'][cache]);end=path[-1]
        assert all(abs(a-b)<=1 for a,b in zip(end,barrel)) and sum(abs(a-b) for a,b in zip(end,barrel))==1 and barrel[1]==end[1]
        assert path[0]==tuple(turns(name)[0]) and valid(path) and source[barrel][0]=='barrel' and source[barrel][1]['facing']=='up'
        offset=','.join(map(str,barrel));assert f'new Store({name},{access},new BlockPos({offset})' in java
        for q in (path[1],path[len(path)//2],path[-1]):
            old=source[q];source[q]=('stone_bricks',{});assert not valid(path);source[q]=old;checks+=1
        visits.append(len(path))
    for y in range(11,31):
        assert source[11,y,6][0]=='ladder' and source[11,y,6][1]['facing']=='south' and source[11,y,5][0] not in ('air','ladder')
    print('PASS source NBT: all 18 court modules, four external walks to preserved railway',stats,'and 20 backed ladder rungs; four barrel approaches',visits,';',checks,'physical counterexamples rejected. No native generation or survival claim.')
if __name__=='__main__':
    a=argparse.ArgumentParser();a.add_argument('--source-root',type=Path,default=ROOT);check(a.parse_args().source_root)
