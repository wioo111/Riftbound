"""Private source/data sanity tests; this is not live world-generation/travel evidence."""
import gzip
import json
from hashlib import sha256
from far_rift_relay import DATA, NAME, TEMPLATE, blocks, make


def check():
    b = blocks()
    assert len([xyz for xyz in b if xyz[1] == 0]) == 49
    assert max(p[1] for p in b) == 3
    for (x, y, z), state in b.items():
        for key in ((z,y,6-x),(6-x,y,6-z),(6-z,y,x)):
            assert b.get(key) == state, (key, state)
    assert b[3,0,3] == "minecraft:chiseled_deepslate"
    assert b[3,1,3] == "minecraft:lodestone"
    assert b[3,2,3] == "minecraft:redstone_lamp"
    assert (3,3,3) not in b and not any("lever" in n or n == "minecraft:air" for n in b.values())
    for x,z in ((0,3),(1,3),(2,3),(4,3),(5,3),(6,3),(3,0),(3,1),(3,2),(3,4),(3,5),(3,6)):
        assert (x,0,z) in b and (x,1,z) not in b and (x,2,z) not in b
    cfg = DATA / "worldgen"
    specs=[DATA / f"structures/{TEMPLATE}.nbt", DATA / f"tags/worldgen/biome/has_structure/{NAME}.json",
           cfg / f"structure/{NAME}.json", cfg / f"structure_set/{NAME}.json", cfg / f"template_pool/{TEMPLATE}.json"]
    digests=[sha256(p.read_bytes()).hexdigest() for p in specs]
    assert b"minecraft:lodestone" in gzip.decompress(specs[0].read_bytes())
    tag, structure, group, pool=(json.loads(p.read_text()) for p in specs[1:])
    assert len(tag["values"])==3 and all(x.startswith("riftstrata:far_rift_") for x in tag["values"])
    assert structure["type"]=="riftstrata:"+NAME and structure["start_pool"]=="riftstrata:"+TEMPLATE
    assert group["structures"]==[{"structure":"riftstrata:"+NAME,"weight":1}]
    assert len(pool["elements"])==1 and pool["elements"][0]["element"]["location"]==structure["start_pool"]
    assert not set(pool["elements"][0]["element"]) - {"element_type","location","processors","projection"}
    make()
    assert [sha256(p.read_bytes()).hexdigest() for p in specs] == digests
    print("Relay authored structure, symmetry, clear lanes, missing repair part, registration and deterministic generation: PASS")


if __name__=="__main__":
    check()
