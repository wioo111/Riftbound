"""Checks generation inputs and traversal, not a substitute for inspecting real world samples."""
from collections import deque
import argparse
import zipfile
import gzip
import json
from generate_corruption import ASSETS, DATA, CULT, CRIMSON, corruption, crimson

AIR = {"minecraft:air", "minecraft:ladder", "minecraft:redstone_torch",
       "minecraft:soul_lantern", "minecraft:stone_pressure_plate", "minecraft:cobweb"}
LADDER = "minecraft:ladder"
STEPS = ((1, 0), (-1, 0), (0, 1), (0, -1))


def read(path):
    return json.loads(path.read_bytes())


def block(layout, pos):
    return layout.blocks.get(tuple(pos), ("unset", None, None))[0]


def walkable(layout, pos):
    x, y, z = pos
    feet, head, support = (block(layout, p) for p in ((x, y, z), (x, y + 1, z), (x, y - 1, z)))
    return feet in AIR and head in AIR and (feet == LADDER or support == LADDER or
            support not in AIR | {"unset"})


def flood(layout, start):
    reached = set()
    queue = deque([start])
    while queue:
        x, y, z = p = queue.popleft()
        if p in reached or not walkable(layout, p):
            continue
        reached.add(p)
        for dx, dz in STEPS:
            for dy in (0, -1, 1):
                n = (x + dx, y + dy, z + dz)
                if n not in reached and walkable(layout, n):
                    queue.append(n)
        for dy in (-1, 1):
            n = (x, y + dy, z)
            if (block(layout, p) == LADDER or block(layout, n) == LADDER) and n not in reached:
                queue.append(n)
    return reached


def near(reached, p):
    x, y, z = p
    return any(abs(x-a) + abs(z-c) <= 2 and abs(y-b) <= 1 for a,b,c in reached)


def check_seal_models(vanilla_jar=None):
    states = read(ASSETS / "blockstates/corruption_seal.json")["variants"]
    assert set(states) == {"spent=false", "spent=true"}
    targets = {}
    for state, value in states.items():
        model_id = value["model"]
        assert model_id.startswith("riftbound:block/"), model_id
        model = read(ASSETS / "models" / (model_id.split(":", 1)[1] + ".json"))
        assert model["parent"] == "minecraft:block/cube_bottom_top"
        textures = model["textures"]
        assert set(textures) == {"side", "top", "bottom"}
        assert all(v.startswith("minecraft:block/") for v in textures.values())
        targets[state] = textures
    if vanilla_jar:
        with zipfile.ZipFile(vanilla_jar) as jar:
            names = set(jar.namelist())
        missing = sorted(v for textures in targets.values() for v in textures.values()
                         if "assets/minecraft/textures/" + v.split(":", 1)[1] + ".png" not in names)
        assert not missing, f"Missing Vanilla client textures: {missing}"
    assert targets["spent=true"]["top"] == "minecraft:block/smooth_basalt"


def checks():
    assert not set(CULT) & set(CRIMSON)
    spec = [("corruption_rift", "rift", corruption, (23841041,34,12),
             ((10,23,7), (20,23,16)), ((15,2,13),(6,9,7),(25,9,15))),
            ("crimson_nest", "nest", crimson, (23841043,35,13),
             ((14,21,4),(20,21,25)), ((15,6,16),(6,6,13),(24,6,17),(15,6,25)))]
    for name,pool,factory,placement,starts,destinations in spec:
        s = read(DATA / "worldgen/structure" / (name+".json"))
        ss = read(DATA / "worldgen/structure_set" / (name+".json"))
        assert s["biomes"] == "#riftbound:has_structure/"+name and s["type"] == "minecraft:jigsaw"
        assert ss["structures"] == [{"structure":"riftbound:"+name,"weight":1}]
        p=ss["placement"]
        assert tuple(p[k] for k in ("salt","spacing","separation")) == placement
        assert p["type"] == "minecraft:random_spread" and s["project_start_to_heightmap"] == "WORLD_SURFACE_WG"
        assert read(DATA / "tags/worldgen/biome/has_structure" / (name+".json"))["values"]
        rules=read(DATA / "worldgen/processor_list/world/corruption/preserve.json")["processors"]
        assert rules==[{"processor_type":"minecraft:protected_blocks","value":"#riftbound:corruption_preserve"}]
        assert {"minecraft:bedrock","minecraft:rail","minecraft:end_portal_frame"} <= set(
            read(DATA/"tags/blocks/corruption_preserve.json")["values"])
        assert all(e["element"]["processors"]=="riftbound:world/corruption/preserve" for e in
                   read(DATA/"worldgen/template_pool/world/corruption"/(pool+".json"))["elements"])
        assert {x["element"]["location"] for x in read(DATA/"worldgen/template_pool/world/corruption"/(pool+".json"))["elements"]} == {
           "riftbound:world/corruption/"+pool+"_"+str(i) for i in range(2)}
        for variant in range(2):
            g = factory(variant)
            b=DATA/"structures/world/corruption"/f"{pool}_{variant}.nbt"
            assert b.read_bytes() == g.encode()
            assert gzip.decompress(b.read_bytes())[:3] == b"\x0a\0\0"
            assert all(0<=n<lim for pos in g.blocks for n,lim in zip(pos,g.size))
            ids=[b[0] for b in g.blocks.values()]
            assert ids.count("riftbound:corruption_seal") == (1 if pool=="rift" else 0)
            if pool=="rift":
                assert block(g,(15,2,13)) == "riftbound:corruption_seal"
            assert ids.count("minecraft:spawner") == (3 if pool=="nest" else 0)
            assert ids.count("minecraft:chest") == 3
            for start in starts:
                reach=flood(g,start)
                assert all(near(reach, p) for p in (*destinations,*starts)), (
                    pool, variant, start, len(reach), [p for p in (*destinations,*starts) if not near(reach,p)])
            print(pool, variant, len(g.blocks), "template blocks, both exits reach the main route")
    print("PASS local templates, bounds, natural placement input and ladder/room connectivity; no live generation run")


if __name__=="__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--vanilla-jar", help="Check every seal texture path against an installed Minecraft 1.20.1 client JAR")
    args = parser.parse_args()
    check_seal_models(args.vanilla_jar)
    checks()
