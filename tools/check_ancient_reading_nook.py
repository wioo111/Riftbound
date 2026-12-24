"""Offline checks for the optional original-waystation library wing."""
from pathlib import Path
from tempfile import TemporaryDirectory
import json
import generate_ancient as generator
from ancient_reading_nook import DESK, PAGES, RID, SHELVES, WEIGHTS
from check_ancient import unpack

root=generator.ROOT
def read(name):
    file=root/f"structures/ancient/{name}.nbt"
    data=unpack(file.read_bytes())
    assert data["size"]==[9,7,11] and not data["entities"]
    result={tuple(p["pos"]):(data["palette"][p["state"]],p.get("nbt")) for p in data["blocks"]}
    assert len(result)==9*7*11
    return result
stock=read("library")
nook=read(RID)
assert nook.keys()==stock.keys()
delta={p for p in stock if nook[p]!=stock[p]}
assert delta==SHELVES|{DESK}
assert all(stock[p]==({"Name":"minecraft:air"},None) for p in delta)
assert all(nook[p]==({"Name":"minecraft:bookshelf"},None) for p in SHELVES)
# The sealed floor, roof, four walls and original only-facing connector are untouched.
boundary={p for p in stock if any(q in (0,m-1) for q,m in zip(p,(9,7,11)))}
assert not boundary&delta
entry=(4,1,0)
assert stock[entry]==nook[entry] and nook[entry][1]["final_state"]=="minecraft:air"
assert nook[3,1,5]==stock[3,1,5] and stock[3,1,5][1]["LootTable"]=="riftstrata:chests/ancient/archive"
assert nook[5,1,5]==stock[5,1,5] and nook[5,1,5][0]["Name"]=="minecraft:lectern"
assert {p for p,v in nook.items() if v[1] and "LootTable" in v[1]}=={(3,1,5)}
state,nbt=nook[DESK]
assert state=={"Name":"minecraft:lectern","Properties":{"facing":"west","has_book":"true","powered":"false"}}
assert nbt["id"]=="minecraft:lectern" and nbt["Page"]==0
assert nbt["Book"]["id"]=="minecraft:written_book" and nbt["Book"]["Count"]==1
assert [json.loads(s)["text"] for s in nbt["Book"]["tag"]["pages"]]==list(PAGES)
assert len(nbt["Book"]["tag"]["title"])<=32 and nbt["Book"]["tag"]["resolved"]==1

def rotate(p,r):
    x,y,z=p;a,b=((x,z),(-z,x),(-x,-z),(z,-x))[r];return a,y,b
def paths(r):
    cells={rotate(p,r):v for p,v in nook.items()}
    def is_air(v):
        return bool(v and (v[0]["Name"]=="minecraft:air" or v[1] and v[1].get("final_state")=="minecraft:air"))
    def stand(p):
        x,y,z=p
        f=cells.get((x,y-1,z))
        return bool(f and f[0]["Name"] in {"minecraft:deepslate_bricks","minecraft:cut_copper"}
                    and is_air(cells.get(p)) and is_air(cells.get((x,y+1,z))))
    def real(seq):
        pp=[rotate(p,r) for p in seq]
        assert all(stand(p) for p in pp)
        assert all(sum(abs(x-y) for x,y in zip(a,b))==1 for a,b in zip(pp,pp[1:]))
        return pp
    old_center=[(4,1,z) for z in range(10)]
    c1=real(old_center[:5]+[(3,1,4)])
    c2=real(old_center[:6]) # old lectern can still be read from x4 facing east.
    c3=real(old_center[:7]+[(5,1,6),(5,1,7),(5,1,8),(5,1,9)])
    c4=real(old_center+[(5,1,9)])
    assert len(c1)==len(c2)==6 and len(c3)==len(c4)==11
    assert sum(abs(a-b) for a,b in zip(c3[-1],rotate(DESK,r)))==1
    assert set(c3[7:-1]).isdisjoint(c4[7:-1])
    assert real(list(reversed(old_center[:7]+[(5,1,6),(5,1,7),(5,1,8),(5,1,9)])))==list(reversed(c3))
    assert real(list(reversed(old_center+[(5,1,9)])))==list(reversed(c4))
for i in range(4):paths(i)

city=root/"worldgen/template_pool/ancient/city.json"
p=json.loads(city.read_text())
assert [(e["element"]["location"].split("/")[-1],e["weight"]) for e in p["elements"]]==list(WEIGHTS)
assert all(e["element"]["processors"]=="minecraft:empty" and e["element"]["projection"]=="rigid" for e in p["elements"])
with TemporaryDirectory() as tmp:
    try:
        generator.ROOT=Path(tmp)
        generator._pending={}
        try:
            generator.generate()
            selected={k:v for k,v in generator._pending.items() if k in (str(city.relative_to(root)), f"structures/ancient/{RID}.nbt")}
        finally:
            generator._pending=None
        for k,v in selected.items():generator.write(k,v)
        files={p.relative_to(generator.ROOT) for p in generator.ROOT.rglob("*") if p.is_file()}
        assert files=={city.relative_to(root),Path(f"structures/ancient/{RID}.nbt")}
        assert all((generator.ROOT/f).read_bytes()==(root/f).read_bytes() for f in files)
    finally:
        generator.ROOT=root
print("PASS: five formerly-air cells changed; original connector, closed shell, archive loot and desk intact; two 10-move reading routes plus old aisle under all four rotations; deterministic NBT and local pool.")
