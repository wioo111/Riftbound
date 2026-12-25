"""Build byte-reproducible 1.20.1 structure templates with the vanilla NBT layout."""
from __future__ import annotations

import gzip
import json
import struct
from pathlib import Path
from exploration_reward_loot import with_bonus

ROOT = Path(__file__).resolve().parents[1] / "src/main/resources"
DATA = ROOT / "data/riftstrata"
ASSETS = ROOT / "assets/riftstrata"
WORLD = "riftstrata:world/corruption/"
M = "minecraft:"
CULT = ("forest", "birch_forest", "old_growth_birch_forest", "dark_forest", "taiga",
        "old_growth_pine_taiga", "old_growth_spruce_taiga", "snowy_taiga")
CRIMSON = ("jungle", "sparse_jungle", "bamboo_jungle", "savanna",
           "savanna_plateau", "badlands", "wooded_badlands", "eroded_badlands")


def tag(t, name, data):
    b = name.encode("utf-8")
    return bytes([t]) + struct.pack(">H", len(b)) + b + data


def field(name, val):
    if isinstance(val, str):
        data = val.encode("utf-8")
        return tag(8, name, struct.pack(">H", len(data)) + data)
    if isinstance(val, bool):
        return tag(1, name, bytes([val]))
    if isinstance(val, int):
        return tag(3, name, struct.pack(">i", val))
    if isinstance(val, dict):
        return tag(10, name, compound(val))
    if isinstance(val, tuple):
        return tag(2, name, struct.pack(">h", val[0]))
    if isinstance(val, list):
        if not val or isinstance(val[0], dict):
            return tag(9, name, b"\x0a" + struct.pack(">i", len(val)) + b"".join(map(compound, val)))
        return tag(9, name, b"\x03" + struct.pack(">i", len(val)) +
                   b"".join(struct.pack(">i", i) for i in val))
    raise ValueError((name, val))


def compound(data):
    return b"".join(field(k, v) for k, v in data.items()) + b"\0"


class Layout:
    def __init__(self, size):
        self.size = size
        self.blocks = {}

    def set(self, x, y, z, name, props=None, data=None):
        pos = (x, y, z)
        assert all(0 <= n < b for n, b in zip(pos, self.size)), (pos, self.size)
        self.blocks[pos] = (name if ":" in name else M + name, tuple(sorted((props or {}).items())), data)

    def rect(self, x0, x1, y0, y1, z0, z1, material):
        for y in range(y0, y1 + 1):
            for z in range(z0, z1 + 1):
                for x in range(x0, x1 + 1):
                    self.set(x, y, z, material)

    def chamber(self, x0, x1, y, z0, z1, h, floor, wall, roof=True):
        self.rect(x0, x1, y, y, z0, z1, floor)
        self.rect(x0, x1, y + 1, y + h, z0, z1, wall)
        self.rect(x0 + 1, x1 - 1, y + 1, y + h - bool(roof), z0 + 1, z1 - 1, "air")

    def chest(self, x, y, z, facing, loot):
        self.set(x, y, z, "chest", {"facing": facing, "type": "single", "waterlogged": "false"},
                 {"id": M + "chest", "LootTable": "riftstrata:chests/" + loot})

    def ladder(self, x, y0, y1, z, facing, support, material):
        dx, dz = support
        for y in range(y0, y1 + 1):
            self.set(x + dx, y, z + dz, material)
            self.set(x, y, z, "ladder", {"facing": facing, "waterlogged": "false"})
            self.set(x + (1 if dx < 0 else -1 if dx > 0 else 0), y, z + (1 if dz < 0 else -1 if dz > 0 else 0), "air")

    def encode(self):
        states = sorted({(name, attrs) for name, attrs, _ in self.blocks.values()})
        by_state = {s: i for i, s in enumerate(states)}
        palette = [
            {"Name": name, **({"Properties": dict(attrs)} if attrs else {})}
            for name, attrs in states
        ]
        blocks = [
            {"pos": list(pos), "state": by_state[(name, attrs)], **({"nbt": data} if data else {})}
            for pos, (name, attrs, data) in sorted(self.blocks.items(), key=lambda row:
                    (row[0][1], row[0][0], row[0][2]))
        ]
        nbt = tag(10, "", compound({"DataVersion": 3465, "size": list(self.size),
                                  "palette": palette, "blocks": blocks, "entities": []}))
        return gzip.compress(nbt, compresslevel=9, mtime=0)


def corruption(variant):
    b = Layout((31, 28, 25))
    rock = "tuff" if variant == 0 else "cobbled_deepslate"
    # Lower chamber, branching galleries and paired return routes (east ladder, north stairs).
    b.chamber(2, 28, 1, 3, 22, 8, rock, "deepslate")
    for x in range(4, 28, 4):
        for z in (5, 20):
            b.set(x, 2, z, "crying_obsidian" if (x + z) % 3 == 0 else "polished_deepslate")
            b.set(x, 3, z, "amethyst_block" if (x + z) % 2 == 0 else rock)
    b.chamber(1, 12, 8, 5, 11, 4, rock, "tuff")
    b.chamber(18, 29, 8, 12, 18, 4, rock, "deepslate")
    b.rect(3, 5, 2, 13, 7, 9, "air")
    b.rect(25, 27, 2, 13, 14, 16, "air")
    b.ladder(4, 2, 12, 7, "south", (0, -1), rock)
    b.ladder(26, 2, 12, 16, "north", (0, 1), rock)
    # Long exposed slot. Wall columns are broken up with struts and water-free ledges.
    for y in range(11, 25):
        width = 3 + ((y + variant) % 4 == 0)
        for z in range(4, 22):
            center = 15 + ((z // 4 + variant) % 3 - 1)
            for x in range(center - width, center + width + 1):
                edge = abs(x - center) == width
                b.set(x, y, z, ("blackstone" if (x + y + z) % 5 == 0 else rock) if edge else "air")
    # Explicit ladders are continuous vertical exits even if the surrounding natural caves intersect.
    b.rect(9, 12, 8, 25, 6, 9, "air")
    b.ladder(10, 9, 25, 7, "east", (-1, 0), rock)
    b.rect(18, 21, 8, 25, 14, 17, "air")
    b.ladder(20, 9, 25, 16, "west", (1, 0), rock)
    # Restore walkable landings where the ladder shafts cut through the gallery floors.
    for x0, x1, z0, z1 in ((7, 11, 8, 9), (19, 24, 14, 16),
                            (4, 6, 8, 8), (25, 26, 14, 15)):
        b.rect(x0, x1, 8, 8, z0, z1, rock)
        b.rect(x0, x1, 9, 10, z0, z1, "air")
    for x,z,face,support in ((4,7,"south",(0,-1)),(26,16,"north",(0,1))):
        b.ladder(x,2,12,z,face,support,rock)
    b.ladder(20,9,25,16,"west",(1,0),rock)
    b.set(4,8,8,rock)
    b.set(26,8,15,rock)
    for y, x, z in ((12, 11, 8), (16, 12, 8), (20, 11, 8), (16, 18, 16), (20, 18, 16), (23, 18, 15)):
        b.set(x, y, z, "deepslate_tiles")
        b.set(x, y + 1, z, "soul_lantern", {"hanging": "false", "waterlogged": "false"})
    for x, z in ((8, 7), (13, 5), (22, 17), (18, 20)):
        b.rect(x, x, 22, 25 + (x % 2), z, z, "stripped_dark_oak_log")
        b.set(x, 27, z, "dark_oak_fence")
        b.set(x + 1, 24, z, "crying_obsidian")
    # Small supported landing at each lip, with an approach cue readable in daylight.
    for x0, x1, z in ((9, 12, 6), (18, 21, 18)):
        b.rect(x0, x1, 23, 24, z, z, "deepslate_bricks")
        b.set(x0, 25, z, "soul_lantern", {"hanging":"false","waterlogged":"false"})
    b.rect(12, 18, 1, 1, 10, 16, "polished_deepslate")
    b.set(15, 2, 13, "riftstrata:corruption_seal", {"spent": "false"})
    for x, z in ((13, 11), (17, 11), (13, 15), (17, 15)):
        b.set(x, 2, z, "crying_obsidian")
    b.chest(6, 9, 7, "east", "corruption_cache")
    b.chest(25, 9, 15, "west", "corruption_cache")
    b.chest(15, 2, 20, "north", "corruption_core")
    return b


def spawner(b, x, y, z, mob):
    b.set(x, y, z, "spawner", data={
        "id": M + "mob_spawner", "Delay": (38,), "MinSpawnDelay": (130,),
        "MaxSpawnDelay": (260,), "SpawnCount": (2,), "MaxNearbyEntities": (3,),
        "RequiredPlayerRange": (9,), "SpawnRange": (3,), "SpawnData": {"entity": {"id": M + mob}},
    })


def crimson(variant):
    b = Layout((31, 25, 31))
    shell = "mud_bricks" if variant == 0 else "red_terracotta"
    floor = "red_sandstone" if variant == 0 else "packed_mud"
    # A low radial plan rather than a vertical cleft. Three independent feeder nests intersect the hub.
    b.chamber(9, 21, 5, 8, 22, 6, floor, shell)
    nests = ((3, 9, 10, 16, "spider"), (21, 27, 14, 20, "husk"),
             (11, 19, 22, 28, "cave_spider"))
    for x0, x1, z0, z1, mob in nests:
        b.chamber(x0, x1, 5, z0, z1, 5, floor, shell)
        x, z = (x0 + x1) // 2, (z0 + z1) // 2
        spawner(b, x, 6, z, mob if variant == 0 or mob != "husk" else "zombie")
        b.set(x + 1, 6, z, "cobweb")
        b.set(x - 1, 6, z, "cobweb")
        b.set(x, 6, z + 1, "red_mushroom")
    for x0,x1,z0,z1 in ((8,10,12,14),(20,22,16,18),(14,16,21,23)):
        b.rect(x0,x1,6,8,z0,z1,"air")
    # Two surface routes and a crouch-height side bypass; all junctions remain escapable.
    b.chamber(13, 17, 5, 3, 9, 5, floor, shell)
    b.rect(14, 16, 6, 8, 8, 9, "air")
    b.rect(13, 16, 6, 22, 3, 6, "air")
    b.rect(13, 16, 5, 5, 3, 6, floor)
    b.ladder(14, 6, 22, 4, "south", (0,-1), shell)
    b.set(14,5,5,floor)
    b.rect(19, 23, 6, 22, 24, 27, "air")
    b.rect(19, 23, 5, 5, 24, 27, floor)
    b.rect(18, 21, 6, 8, 24, 25, "air")
    b.ladder(20, 6, 22, 25, "north", (0,1), shell)
    for x,z in ((12,3),(16,3),(18,24),(23,25)):
        b.rect(x,x,20,23,z,z,shell)
        b.set(x,24,z,"red_mushroom_block")
        b.set(x,23,z+1,"redstone_lamp",{"lit":"true"})
        b.set(x,22,z+1,"redstone_block")
    for x,z in ((10,11),(20,15),(18,20),(13,21)):
        b.set(x,6,z,"redstone_torch",{"lit":"true"})
        b.set(x,7,z+1,"red_mushroom_block")
    # Pulsing lamps over the pressure lanes, actuated by normal mobs/players.
    for x,z in ((11,13),(19,17),(15,20)):
        b.set(x,6,z,"stone_pressure_plate",{"powered":"false"})
        b.set(x,5,z,"redstone_lamp",{"lit":"false"})
    b.set(15,6,14,"red_mushroom_block")
    b.set(15,7,14,"shroomlight")
    b.set(15,8,14,"red_mushroom_block")
    b.chest(15,6,16,"north","crimson_core")
    b.chest(7,6,13,"east","crimson_cache")
    b.chest(23,6,17,"west","crimson_cache")
    return b


# Preserve nest_0/1 bytes and IDs for StructureStarts in worlds made before 0.13.
NEST_DEPTH = 88

def crimson_deep(variant):
    old = crimson(variant)
    b = Layout((31, 25 + NEST_DEPTH, 31))
    for (x, y, z), val in old.blocks.items():
        b.blocks[(x, y + NEST_DEPTH, z)] = val
    shell = "red_terracotta" if variant == 0 else "mud_bricks"
    floor = "red_sandstone" if variant == 0 else "packed_mud"
    # A deliberately open, covered inner hall lets the existing spine test its
    # clear 4.5-block spawn rays and inflated guard-ring bounds. Entrances turn
    # around the side to avoid sightlines and keep the arena roof intact.
    b.chamber(5, 25, 5, 5, 25, 10, floor, shell)
    for x0,x1,z0,z1 in ((3,7,9,12),(23,27,18,21)):
        b.chamber(x0,x1,5,z0,z1,5,floor,shell)
    b.rect(6,7,6,8,10,11,"air")
    b.rect(23,24,6,8,19,20,"air")
    for sx, sz in ((8,10),(22,20)):
        # Simple sheltered wells with regular resting ledges and two exits.
        # Shift the portable climb inward above the chamber so both shafts
        # remain within the same 31×31 structure footprint.
        for y in range(7, NEST_DEPTH+7):
            b.rect(sx-1, sx+1, y, y, sz-1, sz+1, shell)
            b.rect(sx, sx, y, y, sz, sz+1, "air")
        for y in (21,37,53,69,85):
            b.set(sx+1,y-1,sz+1,floor)
            b.set(sx+1,y,sz+1,"air")
            b.set(sx+1,y+1,sz+1,"air")
        b.ladder(sx,6,NEST_DEPTH+7,sz,"south",(0,-1),shell)
        b.rect(sx,sx,6,13,sz+1,sz+1,"air")
        b.rect(sx,sx,NEST_DEPTH+6,NEST_DEPTH+8,sz+1,sz+1,"air")
        b.set(sx,NEST_DEPTH+5,sz+1,floor)
        toward = sx+1 if sx<15 else sx-1
        for y in (6,7,8):
            b.set(toward,y,sz+1,"air")
            b.set(toward,NEST_DEPTH+y,sz+1,"air")
        b.set(toward,5,sz+1,floor)
        b.set(toward,NEST_DEPTH+5,sz+1,floor)
    for x,z in ((8,8),(21,8),(8,21),(22,22)):
        b.set(x,13,z,"shroomlight" if variant else "redstone_block")
        if not variant: b.set(x,12,z,"redstone_lamp",{"lit":"true"})
    for x,z in ((7,7),(23,7),(7,23),(23,23)):
        b.rect(x,x,6,8,z,z,shell)
        b.set(x,9,z,"red_mushroom_block")
    b.chest(6,6,13,"east","crimson_spine_supplies")
    b.rect(14,16,5,5,14,16,"chiseled_red_sandstone")
    return b

def json_file(path, obj):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes((json.dumps(obj, ensure_ascii=False, indent=2) + "\n").encode())


def biome_tag(name, biomes):
    json_file(DATA / "tags/worldgen/biome/has_structure" / f"{name}.json",
              {"replace": False, "values": [M + b for b in biomes] +
               ["riftstrata:" + {"corruption_rift":"corruption", "crimson_nest":"crimson"}[name]]})


def structure(name, salt, spacing, separation, height, pool):
    json_file(DATA / "worldgen/structure" / f"{name}.json", {
        "type": M+"jigsaw", "biomes": "#riftstrata:has_structure/"+name,
        "step": "surface_structures", "terrain_adaptation": "none", "spawn_overrides": {},
        "start_pool": WORLD+pool, "size": 1, "start_height": {"absolute": height},
        "project_start_to_heightmap": "WORLD_SURFACE_WG", "max_distance_from_center": 48,
        "use_expansion_hack": False,
    })
    json_file(DATA / "worldgen/structure_set" / f"{name}.json", {
        "structures": [{"structure": "riftstrata:"+name, "weight": 1}],
        "placement": {"type": M+"random_spread", "salt": salt, "spacing": spacing, "separation": separation,
                      "exclusion_zone": {"other_set": M+"strongholds", "chunk_count": 3}}
    })


def emit_templates(pool, fn):
    variants = range(2)
    json_file(DATA / "worldgen/template_pool/world/corruption" / f"{pool}.json",
              {"name": WORLD+pool, "fallback": M+"empty",
               "elements": [{"weight": 1, "element": {"element_type": M+"single_pool_element",
                   "location": WORLD+f"{pool}_{i}", "processors": WORLD+"preserve", "projection": "rigid"}} for i in variants]})
    for i in variants:
        p = DATA / "structures/world/corruption" / f"{pool}_{i}.nbt"
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_bytes(fn(i).encode())


def crimson_mouth(n):
    assert 1 <= n <= 8
    b=Layout((3,n+3,3))
    for y in range(n+2):
        for x in range(3):
            for z in range(3):
                if (x,z)==(1,0):
                    b.set(x,y,z,'red_terracotta')
                elif (x,z)==(1,1):
                    b.set(x,y,z,'ladder',{'facing':'south','waterlogged':'false'})
                elif (x,z)==(1,2):
                    b.set(x,y,z,'red_sandstone' if y==n-1 else 'air')
                elif x in (0,2):
                    b.set(x,y,z,'red_mushroom_block' if y==n+1 and z==0 else 'red_terracotta')
    for x in range(3):
        for z in (0,1):
            b.set(x,n+2,z,'red_mushroom_block')
    for x,y,z in ((1,n,2),(1,n+1,2)):
        assert b.blocks[x,y,z][0]=='minecraft:air'
    assert b.blocks[1,n-1,2][0]=='minecraft:red_sandstone'
    assert b.blocks[1,n+2,1][0]=='minecraft:red_mushroom_block'
    assert (1,n+2,2) not in b.blocks
    assert len(b.blocks)==(n+2)*9+6
    return b


def emit_crimson_deep():
    p = DATA / "worldgen/structure/crimson_nest.json"
    obj = json.loads(p.read_bytes())
    obj["type"] = "riftstrata:crimson_nest"
    obj["start_y_offset"] = obj.pop("start_height")["absolute"]
    for key in ("size", "project_start_to_heightmap", "max_distance_from_center", "use_expansion_hack"):
        del obj[key]
    json_file(p, obj)
    for rise in range(1, 9):
        mouth = DATA / "structures/world/corruption" / f"mouth_{rise}.nbt"
        mouth.write_bytes(crimson_mouth(rise).encode())
    pool = DATA / "worldgen/template_pool/world/corruption/nest.json"
    obj = json.loads(pool.read_bytes())
    for entry in obj["elements"]:
        value = entry["element"]
        value["location"] = value["location"].replace("nest_", "nest_deep_")
    json_file(pool, obj)
    for i in range(2):
        p = DATA / "structures/world/corruption" / f"nest_deep_{i}.nbt"
        p.write_bytes(crimson_deep(i).encode())
    json_file(DATA / "loot_tables/chests/crimson_spine_supplies.json", {
        "type": M+"chest", "pools":[
            {"rolls":1,"entries":[{"type":M+"item","name":M+item,
               "functions":[{"function":M+"set_count","count":count}]}]}
            for item,count in (("bone",2),("redstone",2),("rotten_flesh",1))]})
def loot(name, items):
    def entry(x):
        id, weight, minimum, maximum = x
        spec = {"type": M+"item", "name": M+id, "weight": weight}
        if minimum != 1 or maximum != 1:
            spec["functions"] = [{"function": M+"set_count","count": {"type": M+"uniform",
                                    "min": minimum, "max": maximum}}]
        return spec
    json_file(DATA / "loot_tables/chests" / f"{name}.json", with_bonus(name, {
        "type": M+"chest", "pools":[{"rolls":{"type":M+"uniform","min":2,"max":3},
                                   "entries":[entry(x) for x in items]}]}))


def main():
    biome_tag("corruption_rift", CULT)
    biome_tag("crimson_nest", CRIMSON)
    structure("corruption_rift", 23841041, 34, 12, -24, "rift")
    purple=DATA / "worldgen/structure/corruption_rift.json"
    obj=json.loads(purple.read_text());obj["type"]="riftstrata:adaptive_corruption_rift"
    for key in ("size","start_height","project_start_to_heightmap","max_distance_from_center","use_expansion_hack"):obj.pop(key)
    json_file(purple,obj)
    structure("crimson_nest", 23841043, 35, 13, -22 - NEST_DEPTH, "nest")
    json_file(DATA / "worldgen/processor_list/world/corruption/preserve.json",
              {"processors": [{"processor_type": M+"protected_blocks", "value": "#riftstrata:corruption_preserve"}]})
    protected = ("bedrock", "reinforced_deepslate", "end_portal_frame", "end_portal", "spawner",
                 "chest", "trapped_chest", "barrel", "rail", "powered_rail", "detector_rail", "activator_rail",
                 "oak_fence", "dark_oak_fence", "oak_planks", "dark_oak_planks", "stone_bricks",
                 "cracked_stone_bricks", "mossy_stone_bricks", "chiseled_stone_bricks", "iron_bars", "cobweb")
    json_file(DATA / "tags/blocks/corruption_preserve.json",
              {"replace":False, "values":[M + block for block in protected]})
    emit_templates("rift", corruption)
    emit_templates("nest", crimson)
    emit_crimson_deep()
    loot("corruption_cache", (("ladder",6,3,8),("arrow",6,4,10),("bread",4,1,3),("torch",6,3,7)))
    loot("corruption_core", (("iron_ingot",5,2,5),("amethyst_shard",6,2,5),("string",4,3,6),("obsidian",3,1,3)))
    loot("crimson_cache", (("torch",8,3,8),("string",5,2,5),("baked_potato",4,2,4),("milk_bucket",2,1,1)))
    loot("crimson_core", (("redstone",8,3,8),("copper_ingot",5,3,6),("gold_ingot",3,1,3),("glow_berries",4,2,6)))
    json_file(ASSETS / "blockstates/corruption_seal.json", {"variants":{
        "spent=false": {"model":"riftstrata:block/corruption_seal"},
        "spent=true": {"model":"riftstrata:block/corruption_seal_spent"}}})
    for name,side,top in (("corruption_seal","crying_obsidian","amethyst_block"),
                           ("corruption_seal_spent","obsidian","smooth_basalt")):
        json_file(ASSETS / "models/block" / f"{name}.json",
                   {"parent":M+"block/cube_bottom_top", "textures": {
                    "bottom":M+"block/obsidian","side":M+"block/"+side,"top":M+"block/"+top}})
    print("Generated Corruption Rift and Crimson Nest: four structures, two natural placement sets")


if __name__ == "__main__":
    main()
