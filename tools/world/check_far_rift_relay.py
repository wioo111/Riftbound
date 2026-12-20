"""Verify authored relay content and regeneration without touching tracked assets."""
import gzip
import json
from pathlib import Path
from tempfile import TemporaryDirectory

import far_rift_gate
import far_rift_relay
from far_rift_relay import DATA, NAME, TEMPLATE, blocks, make


def unique_members(pairs):
    result = {}
    for key, value in pairs:
        if key in result:
            raise ValueError(f"duplicate JSON member: {key}")
        result[key] = value
    return result


def canonical_json(raw):
    return json.dumps(json.loads(raw, object_pairs_hook=unique_members),
                      sort_keys=True, separators=(",", ":"), allow_nan=False)


def check():
    if not __debug__:
        raise SystemExit("Relay verification must run without Python optimization")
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
    authored = [p.read_bytes() for p in specs]
    assert b"minecraft:lodestone" in gzip.decompress(specs[0].read_bytes())
    tag, structure, group, pool=(json.loads(p.read_text()) for p in specs[1:])
    assert len(tag["values"])==3 and all(x.startswith("riftstrata:far_rift_") for x in tag["values"])
    assert structure["type"]=="riftstrata:"+NAME and structure["start_pool"]=="riftstrata:"+TEMPLATE
    assert group["structures"]==[{"structure":"riftstrata:"+NAME,"weight":1}]
    assert len(pool["elements"])==1 and pool["elements"][0]["element"]["location"]==structure["start_pool"]
    assert not set(pool["elements"][0]["element"]) - {"element_type","location","processors","projection"}
    with TemporaryDirectory(prefix="riftstrata-relay-check-") as path:
        output = Path(path)
        relpaths = [p.relative_to(DATA) for p in specs]
        try:
            far_rift_relay.DATA = output
            far_rift_gate.DATA = output
            make()
            generated = [(output / p).read_bytes() for p in relpaths]
            make()
            assert generated == [(output / p).read_bytes() for p in relpaths]
        finally:
            far_rift_relay.DATA = DATA
            far_rift_gate.DATA = DATA
    # Compression headers and JSON formatting may differ across Python/OS. The
    # entire uncompressed NBT and every JSON value must match the shipped inputs.
    assert gzip.decompress(authored[0]) == gzip.decompress(generated[0])
    assert list(map(canonical_json, authored[1:])) == list(map(canonical_json, generated[1:]))
    assert authored == [p.read_bytes() for p in specs]
    print("Relay authored structure, symmetry, clear lanes, missing repair part, registration and deterministic generation: PASS")


if __name__=="__main__":
    check()
