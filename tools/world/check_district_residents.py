"""Read shipped NBT (not generator output in memory). No Forge runtime claims."""
from __future__ import annotations
import argparse, gzip, hashlib, itertools, json, math, re, sys
from collections import Counter
from pathlib import Path
ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools"))
from check_abyss import nbt_lite

WATER = "minecraft:water"
FLOORS = {"minecraft:prismarine_bricks", "minecraft:dark_prismarine", "minecraft:sea_lantern"}
SHAPES = {"HERMIT": (.82,.64), "JELLY": (.82,.91), "STALKER": (1.52,.95)}
SPEC = {
    "archive": [("STALKER",12,9,12),("HERMIT",12,2,5),("HERMIT",12,2,19)],
    "relay": [("STALKER",12,10,12),("HERMIT",7,2,5),("HERMIT",17,2,19)],
    "market": [("HERMIT",12,2,19),("JELLY",8,9,8),("JELLY",16,9,16)],
    "foundry": [("HERMIT",7,2,5),("HERMIT",12,2,16),("HERMIT",19,2,17)],
    "ossuary": [("HERMIT",12,2,5),("HERMIT",7,2,19),("HERMIT",17,2,19)],
}
OFFSETS = [(0,0),(-1,0),(0,-1),(0,1),(1,0),(-1,-1),(-1,1),(1,-1),(1,1)]
def need(value, message):
    if not value: raise ValueError(str(message))
def rotate(x,z,rot):
    return ((x,z),(-z,x),(-x,-z),(z,-x))[rot]
def cells(path,full=False):
    data = nbt_lite(gzip.decompress(path.read_bytes()))
    need(data["size"] == ([31,27,31] if full else [25,27,25]) and data["entities"] == [], (path,"size/entities"))
    palette = data["palette"]
    result = {}
    for row in data["blocks"]:
        p = tuple(row["pos"])
        need(p not in result, (path,"duplicate",p))
        state = palette[row["state"]]
        result[p] = state["Name"], state.get("Properties", {}), "nbt" in row
    return result
def is_wet(grid,x,y,z):
    state = grid.get((x,y,z))
    return state is not None and state[0]==WATER and str(state[1].get("level","0"))=="0" and not state[2]
def open_water(grid,x,y,z):
    x,y,z=map(math.floor,(x,y,z))
    return all(is_wet(grid,x+dx,y+dy,z+dz) for dx,dy,dz in itertools.product((-3,0,3),(-1,0,5),(-3,0,3)))
def samples(x,z,width,height,y):
    return itertools.product(range(math.floor(x+.5-width/2+1e-6),math.floor(x+.5+width/2-1e-6)+1),
        range(y,math.floor(y+height-1e-6)+1),range(math.floor(z+.5-width/2+1e-6),math.floor(z+.5+width/2-1e-6)+1))
def check_site(grid,name,k,x,y,z):
    need(all(is_wet(grid,*q) for q in samples(x,z,*SHAPES[k],y)),(name,k,x,y,z,"wet AABB"))
    need(is_wet(grid,x,y+1,z),(name,k,"head",x,y,z))
    if k=="HERMIT":
        floor=grid.get((x,y-1,z))
        need(floor and floor[0] in FLOORS and not floor[2],(name,k,"floor",floor,x,y,z))
    if k=="JELLY":need(is_wet(grid,x,y-1,z),(name,k,"below",x,y,z))
    if k!="STALKER":return ()
    need(open_water(grid,x,y,z),(name,k,"27 actual water rows",x,y,z))
    directions=[]
    for dx,dz in ((1,0),(-1,0),(0,1),(0,-1)):
        px,pz=x+.5+dx*3,z+.5+dz*3
        if open_water(grid,px,y,pz):
            viable=[]
            for sign in (-1,1):
                ox,oz=x+.5-sign*dz*3.5,z+.5+sign*dx*3.5
                # Look for both a real source-open side endpoint and the straight short side corridor.
                if not open_water(grid,ox,y,oz):continue
                if all(is_wet(grid,math.floor(x+.5-(dz*sign*3.5)*i/8),y,
                                  math.floor(z+.5+(dx*sign*3.5)*i/8)) for i in range(9)):viable.append(sign)
            if viable:directions.append((dx,dz,viable))
    need(directions,(name,k,"no eligible prey and orbit in source",x,y,z))
    return directions
def verify(root, src,full=False):
    java=(src/"src/main/java/dev/riftstrata/world/abyss/AbyssDistrictResidents.java").read_text()
    ecology=(src/"src/main/java/dev/riftstrata/world/abyss/AbyssEcology.java").read_text()
    for name,id in {"STALKER":"abyss_stalker","HERMIT":"wreck_hermit","JELLY":"lantern_jelly"}.items():
        dims=re.search(r'REGISTER\.register\("'+id+r'".{1,260}?\.sized\(([.0-9]+)F,\s*([.0-9]+)F\)',ecology,re.S)
        if dims is None: # registry variable name can differ; bind nearest specific registry name
            dims=re.search(r'\.register\("'+id+r'".{1,260}?\.sized\(([.0-9]+)F,\s*([.0-9]+)F\)',ecology,re.S)
        need(dims and tuple(map(float,dims.groups()))==SHAPES[name],(name,"registered dimensions"))
    opts=re.search(r'CENTER_OPTIONS=\{(.+?)\};',java).group(1)
    need([tuple(map(int,p)) for p in re.findall(r'\{(-?\d+),(-?\d+)\}',opts)]==OFFSETS,"native offset order changed")
    total=Counter();reports={}
    for name,sites in SPEC.items():
        line=re.search(r'List<Site> '+name.upper()+r'=List.of\((.+?)\);',java).group(1)
        parsed=[(int(i),k,int(x),int(y),int(z)) for i,k,x,y,z in re.findall(r'site\((\d+),Kind\.(\w+),(\d+),(\d+),(\d+)\)',line)]
        need(parsed==[(i,*a) for i,a in enumerate(sites)],(name,"source site mismatch",parsed))
        path=root/f"body_{name}{'_full' if full else ''}.nbt"; grid=cells(path,full); centers={}
        if full:
            original=cells(root/f"body_{name}.nbt")
            need(all(grid.get(q)==v for q,v in original.items()),(name,"full city overwrote any original cell"))
            need(len(grid)>len(original),(name,"full body copied without new wing"))
        for k,x,y,z in sites:
            total[k]+=1
            if k!="STALKER":check_site(grid,name,k,x,y,z);continue
            # Every deterministic center that any possible native chunk layout can select.
            options={}
            for dx,dz in OFFSETS:
                options[dx,dz]=check_site(grid,name,k,x+dx,y,z+dz)
            phase=Counter()
            for rot,ox,oz in itertools.product(range(4),range(16),range(16)):
                for dx,dz in OFFSETS:
                    rx,rz=rotate(x+dx,z+dz,rot); wx,wz=ox+rx,oz+rz
                    if 1<=wx%16<=14 and 1<=wz%16<=14:break
                else:raise ValueError((name,rot,ox,oz,"no owned body"))
                need(all((ax//16,az//16)==(wx//16,wz//16) for ax,_,az in samples(wx,wz,*SHAPES[k],y)),
                     (name,rot,ox,oz,"cross-chunk AABB"))
                phase[dx,dz]+=1
            need(sum(phase.values())==1024,(name,phase))
            centers={"chunk_phases":sum(phase.values()),"centers":len(options),
                     "min_viable_prey_directions":min(map(len,options.values())),
                     "max_viable_prey_directions":max(map(len,options.values()))}
        reports[name]={"sha256":hashlib.sha256(path.read_bytes()).hexdigest(),"rows":len(grid),**centers}
    need(total=={"STALKER":2,"HERMIT":11,"JELLY":2},total)
    return dict(type="static_shipped_nbt_geometry_only",districts=reports,residents=dict(total))
if __name__=="__main__":
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("--assets",type=Path,default=ROOT/"src/main/resources/data/riftstrata/structures/abyss/district")
    p.add_argument("--full",action="store_true")
    args=p.parse_args()
    print(json.dumps(verify(args.assets,ROOT,args.full),sort_keys=True,indent=2))
