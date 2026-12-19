"""Read the historical unsealed no-Boss control saves. No write to existing saves."""
from pathlib import Path
from hashlib import sha256
from collections import Counter
import json
R=Path(__file__).resolve().parent
p=R/"check_m50119_cave_save.py"; txt=p.read_text("utf8")
ns=dict(__file__=str(p));exec(txt[:txt.index("\np=r.parent/")],ns); load=ns["load"]
orig={12001:"v8-next-fixture-gates",948123:"v8-geometry-next-948123-fixture-gates",-50119:"v8-geometry-next-neg50119-fixture-gates"}
def stat(root):
    a={(cx,cz):load(root,cx,cz) for cx in range(3,5) for cz in range(-1,1)}
    def at(x,y,z):
        c=a[x//16,z//16]; assert c is not None
        s=c.get(y//16)
        if not s:return "minecraft:air"
        seq=s.get("data",[]);pal=s["palette"];i=((y&15)*16+(z&15))*16+(x&15);bits=max(4,(len(pal)-1).bit_length());w=64//bits
        b=pal[((seq[i//w]&((1<<64)-1))>>((i%w)*bits))&((1<<bits)-1)] if seq else pal[0]
        return b["Name"]+(str(b["Properties"]) if b.get("Properties") else "")
    regions={f.name:sha256(f.read_bytes()).hexdigest() for f in (root/"region").glob("*.mca") if f.name in ["r.0.0.mca","r.0.-1.mca"]}
    return dict(interior=Counter(at(x,y,z) for x in range(50,79) for y in range(32,41) for z in range(-14,15)),
      perimTop=Counter(at(x,y,z) for x in range(49,80) for y in range(35,41) for z in range(-15,16)
                           if x in (49,79) or z in (-15,15)),regionSha256=regions)
out={}
for seed,k in orig.items():
    v=R.parent/k/"geometry"; ground=v/f"combat-{seed}/saves/CombatLab"
    proof=json.loads((v/"runtime-a/geometry-observations.json").read_bytes())
    assert any(x["style"]=="cave" and x["live_seed"]==seed and x["status"]=="fixture_observed" for x in proof["tests"])
    x=stat(ground);out[seed]=x
    print(seed,"interior,",sum(x["interior"].values()), "fluids",sum(n for k,n in x["interior"].items() if k.startswith(("minecraft:water","minecraft:lava","minecraft:bubble_column")) or "waterlogged': 'true" in k),"material",x["perimTop"])
with (R/"w12-unsealed-controls-readonly.json").open("x",encoding="utf8") as f:json.dump(out,f,indent=2,sort_keys=True);f.write("\n")