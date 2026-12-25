"""Independent authored 3D habitat, prey routes and all 1024 native chunk phases. No runtime claims."""
from pathlib import Path
import argparse,gzip,hashlib,itertools,json,re
from check_district_residents import nbt_lite,need,check_site,is_wet,samples,SHAPES,rotate
ROOT=Path(__file__).resolve().parents[2]
CANDIDATES=((59,9,16),(61,9,13),(56,9,15),(59,9,14));HERMITS=((22,8,15),(47,8,17),(74,8,15),(17,13,16),(48,13,15),(58,4,16))
def verify(p):
    raw=p.read_bytes();t=nbt_lite(gzip.decompress(raw));need(t['size']==[88,34,33],'wrong wreck size');grid={}
    for r in t['blocks']:
        q=tuple(r['pos']);need(q not in grid,('duplicate',q));v=t['palette'][r['state']];grid[q]=(v['Name'],v.get('Properties',{}),'nbt'in r)
    need(tuple(tuple(e['blockPos'])for e in t['entities'])==HERMITS and all(e['nbt']['id']=='riftstrata:wreck_hermit'and e['nbt'].get('PersistenceRequired')for e in t['entities']),'exact native source Hermit roster; no duplicate direct-template shark')
    for x,y,z in HERMITS:
        need(all(is_wet(grid,*q)for q in samples(x,z,*SHAPES['HERMIT'],y))and is_wet(grid,x,y+1,z),('hermit water',x,y,z));need(grid[x,y-1,z]in (('minecraft:dark_oak_planks',{},False),('minecraft:spruce_planks',{},False)),('exact wooden full block',x,y,z))
    for q in CANDIDATES:need(len(check_site(grid,'large_wreck','STALKER',*q))>=3,('no sufficient source orbit',q))
    counts=[0]*len(CANDIDATES)
    for r,ox,oz in itertools.product(range(4),range(16),range(16)):
        for i,(x,y,z)in enumerate(CANDIDATES):
            u,v=rotate(x,z,r);u+=ox;v+=oz
            if 1<=u%16<=14 and 1<=v%16<=14:break
        else:raise ValueError(('phase',r,ox,oz))
        need(all((ax//16,az//16)==(u//16,v//16)for ax,_,az in samples(u,v,*SHAPES['STALKER'],y)),('collision body crosses tile',r,u,v));counts[i]+=1
    java=(ROOT/'src/main/java/dev/riftstrata/world/abyss/AbyssDistrictResidents.java').read_text();a=re.search(r'WRECK_CENTERS=\{(.+?)\};',java).group(1);need(tuple(tuple(map(int,t))for t in re.findall(r'\{(\d+),(\d+),(\d+)\}',a))==CANDIDATES,'actual native candidate order drift')
    return dict(sourceSHA=hashlib.sha256(raw).hexdigest(),rows=len(grid),directNativeHermitTemplates=6,finiteShark=1,candidates=CANDIDATES,phases=sum(counts),selectionCounts=counts,scope='authored geometry and deterministic native candidate arithmetic only; no Forge or gameplay claim')
if __name__=='__main__':
    a=argparse.ArgumentParser(description=__doc__);a.add_argument('asset',type=Path);p=a.parse_args();print(json.dumps(verify(p.asset),indent=2))
