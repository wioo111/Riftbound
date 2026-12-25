"""Generate/verify the #257 Badlands settlement, using only vanilla block states."""
from argparse import ArgumentParser
import gzip
import io
import json
import zlib
from pathlib import Path
from hashlib import sha256

import generate_ancient as n

ROOT = Path(__file__).resolve().parents[1] / "src/main/resources/data/riftstrata"
SIZE = (59, 21, 51)
GROUND = 6
ROOF = 12
BLOCK = "cut_red_sandstone"
RUBBLE = "red_sandstone"
TIMBER = "dark_oak_planks"

def room(b, x, z, w, d, wall=BLOCK, door=None):
    b.box((x, GROUND, z), (x+w-1, GROUND+5, z+d-1), wall)
    b.box((x+1, GROUND+1, z+1), (x+w-2, GROUND+4, z+d-2), "air")
    b.box((x+1, GROUND, z+1), (x+w-2, GROUND, z+d-2), TIMBER)
    if door:
        dx, dz = door
        b.box((dx, GROUND+1, dz), (dx, GROUND+2, dz), "air")

def loot(b, x, y, z, table):
    b.put(x,y,z,"barrel",{"facing":"up","open":"false"},
          {"id":n.T("minecraft:barrel"),"LootTable":n.T("riftstrata:chests/wild_badlands/"+table)})

def light(b, x, y, z):
    b.put(x,y,z,"lantern",{"hanging":"false","waterlogged":"false"})

def stairs(b, x, y, z, facing="north"):
    b.put(x,y,z,"red_sandstone_stairs",{"facing":facing,"half":"bottom","shape":"straight","waterlogged":"false"})

def main_road_approaches(b):
    """Keep the footprint and heightmap anchor; terrace both side approaches."""
    for x_range, height, facing in ((range(0,7),lambda x:x,"east"),
                                     (range(36,43),lambda x:42-x,"west")):
        for x in x_range:
            y=height(x)
            for z in range(17,20):
                if y:
                    b.box((x,0,z),(x,y-1,z),RUBBLE)
                if y in (0,GROUND):
                    b.put(x,y,z,RUBBLE)
                else:
                    stairs(b,x,y,z,facing)
                # Remove the original y6 roadway where the grade slopes down.
                b.box((x,y+1,z),(x,GROUND+3,z),"air")
    light(b,7,7,16)
    light(b,35,7,20)

def author():
    b = n.Build(SIZE)
    # Connectors follow real thresholds. Clearing is explicit only on the authored
    # paths and inside buildings, preserving surrounding stone, shrubs and terrain.
    for x in range(2,41):
        for z in (16,17,18,19,20):
            b.put(x,GROUND,z,"coarse_dirt" if (x+z)%3 else "red_sandstone")
            b.box((x,7,z),(x,9,z),"air")
    for x0 in (7,14,24,34):
        for z in range(4,31):
            for x in range(x0-1,x0+2):
                b.put(x,GROUND,z,"red_sandstone" if (z-x0)%4==0 else "coarse_dirt")
                b.box((x,7,z),(x,9,z),"air")
    # Belltower: open side bays, rafter-supported ceiling bell, climbable rear wall.
    x,z=7,7
    # Explicitly hollow only the authored room. In a high badlands slope,
    # implicit omissions above the decking left real terracotta around the
    # ladder head and barrel (seed 12001).
    b.box((6,7,6),(8,14,8),"air")
    for xx,zz in ((x-2,z-2),(x+2,z-2),(x-2,z+2),(x+2,z+2)):
        b.box((xx,GROUND,zz),(xx,15,zz),BLOCK)
    b.box((x-2,12,z-2),(x+2,12,z+2),TIMBER)
    b.box((x-3,15,z-3),(x+3,15,z+3),RUBBLE)
    b.box((x-2,16,z-2),(x+2,16,z+2),TIMBER)
    b.box((x-1,17,z-1),(x+1,17,z+1),RUBBLE)
    b.put(x,7,z,"bell",{"attachment":"floor","facing":"north","powered":"false"},
          {"id":n.T("minecraft:bell")})
    b.box((x-2,7,z-1),(x-2,12,z-1),BLOCK)
    for y in range(7,13):
        b.put(x-1,y,z-1,"ladder",{"facing":"east","waterlogged":"false"})
    light(b,8,7,9)
    loot(b,8,12+1,8,"tower")
    # Miners camp: no custom workbench. Rails/lanterns run into a stepped mine.
    for cx in (20,27):
        for xx in range(cx-2,cx+3):
            b.box((xx,6,12),(xx,6,15),TIMBER)
        for xx in (cx-2,cx+2):
            for zz in (12,15):
                b.box((xx,7,zz),(xx,9,zz),"dark_oak_fence")
        b.box((cx-2,10,12),(cx+2,10,15),"red_wool")
        b.put(cx-1,7,12,"crafting_table")
        light(b,cx+1,7,12)
    loot(b,26,7,14,"camp")
    # Approach from south. Treads and two blocks of clearance are authored in XYZ.
    for z,y in [(12,6),(11,6),(10,5),(9,4),(8,3),(7,2),(6,1)]:
        b.box((22,y-1,z),(26,y-1,z),"terracotta")
        for x in range(23,26):
            stairs(b,x,y,z,"south")
        b.box((23,y+1,z),(25,y+3,z),"air")
        for x in (22,26):
            b.box((x,y,z),(x,y+3,z),BLOCK)
        if z in (12,9,6):
            b.box((22,y+4,z),(26,y+4,z),TIMBER)
    b.box((19,0,2),(29,5,5),"terracotta")
    b.box((20,1,3),(28,4,5),"air")
    loot(b,21,1,3,"mine")
    light(b,22,1,4)
    light(b,27,1,4)
    # Dry well: an independent entry/exit with a supported ladder, no fall trap.
    for x,z in ((27,1),(28,1),(29,1),(27,2),(29,2),(27,3),(29,3)):
        b.box((x,1,z),(x,7,z),BLOCK)
    for y in range(1,8):
        b.put(28,y,2,"ladder",{"facing":"south","waterlogged":"false"})
    b.box((28,1,3),(28,3,3),"air")
    b.box((27,8,2),(29,8,2),TIMBER)
    b.put(28,8,2,"air")
    # Chapel with crypt ladder at the back, the graveyard has a separate side tomb.
    room(b,4,23,9,8,door=(8,23))
    b.box((3,12,22),(13,12,31),RUBBLE)
    b.box((7,13,23),(9,13,30),TIMBER)
    b.box((8,8,30),(8,9,30),"orange_stained_glass")
    b.box((6,0,27),(11,6,31),"terracotta")
    b.box((7,1,28),(10,4,30),"air")
    b.box((9,1,28),(9,7,28),"air")
    b.box((8,1,28),(8,6,28),BLOCK)
    for y in range(1,7):
        b.put(9,y,28,"ladder",{"facing":"east","waterlogged":"false"})
    loot(b,7,1,30,"chapel")
    light(b,8,7,29)
    for x,z in ((15,26),(18,26),(15,29),(18,29)):
        b.put(x,7,z,"polished_andesite")
        b.put(x,8,z,"andesite_wall")
        b.put(x,7,z-1,"gravel")
    b.box((14,1,27),(18,5,31),"terracotta")
    b.box((15,2,28),(17,4,30),"air")
    b.box((17,2,28),(17,6,28),"air")
    b.box((18,2,28),(18,6,28),BLOCK)
    for y in range(2,7):
        b.put(17,y,28,"ladder",{"facing":"west","waterlogged":"false"})
    loot(b,15,2,30,"grave")
    # The marker trench meets the existing lateral lane at x14.
    b.box((14,6,28),(16,6,28),"coarse_dirt")
    b.box((14,7,28),(17,9,28),"air")
    # Inn, small settlement units with broken rear ingress, and hunter blind.
    room(b,29,22,10,9,door=(34,22))
    b.box((28,12,21),(39,12,31),TIMBER)
    b.box((36,7,30),(37,8,30),"air")
    # A rear service walk reaches the back door without forcing a sandy drop.
    for xx,zz in [(28,z) for z in range(20,32)]+[(x,31) for x in range(29,38)]:
        b.put(xx,6,zz,TIMBER)
        b.box((xx,7,zz),(xx,9,zz),"air")
        if (xx+zz)%2==0:
            b.box((xx,3,zz),(xx,5,zz),RUBBLE)
    b.put(31,7,27,"smoker")
    loot(b,30,7,28,"inn")
    light(b,33,7,24)
    for x in (10,35):
        room(b,x,10,6,5,wall=RUBBLE,door=(x+2,14))
        b.box((x+3,7,10),(x+4,8,10),"air")
    room(b,4,10,5,5,wall=TIMBER,door=(6,14))
    # Keep the western arrow slit, but the bell route marked by bootprints
    # needs a full-height opening through the eastern timber wall.
    b.put(5,8,10,"air")
    b.box((7,7,10),(7,8,10),"air")
    loot(b,5,7,11,"hunter")
    # Wrecked wagon and defensible old battlefield sit at the edge of patrol lanes.
    # Local Badlands cap rock beneath all four wheels and the wagon bed.
    # Broader lower terraces tie the fixed-height settlement deck into its
    # existing terrain-adapted bottom without overwriting neighboring rooms,
    # tunnels, the mine or any above-ground route/loot state.
    b.box((29,0,6),(34,2,12),"terracotta")
    b.box((30,3,6),(33,4,12),"terracotta")
    for x in range(30,34):
        for y in (5,6):
            for z in range(7,12):
                # Preserve the authored road's existing full-height footing.
                if b.blocks.get((x,y,z),("air",))[0] == "air":
                    b.put(x,y,z,RUBBLE)
    b.box((30,7,8),(33,7,10),TIMBER)
    for x in (30,33):
        for z in (7,11):
            b.put(x,7,z,"stripped_dark_oak_log",{"axis":"z"})
    b.put(31,8,8,"red_wool")
    loot(b,32,8,9,"wagon")
    for x,z in ((20,26),(23,25),(26,27),(24,30)):
        b.put(x,7,z,"mossy_cobblestone")
        b.put(x,8,z,"cobblestone_wall")
    loot(b,25,7,28,"field")
    # Keep the natural dry well reachable from the main street above the
    # mine ceiling. Move the existing route lantern clear of the footpath.
    b.box((28,6,3),(28,6,11),TIMBER)
    b.box((28,7,3),(28,8,18),"air")
    light(b,29,7,13)
    main_road_approaches(b)
    outer_quarters(b)
    return b

def outer_quarters(b):
    """Connect a raised eastern watch station, southern market and sunken quarry.
    Keep the historic core cells intact; only extend through previously unbuilt
    ground on the south service walk and beyond the eastern approach.
    """
    def terrace(x,z,y=GROUND,material="coarse_dirt"):
        b.box((x,max(0,y-4),z),(x,y-1,z),"terracotta")
        b.put(x,y,z,material)
        b.box((x,y+1,z),(x,y+3,z),"air")

    # East approach drops to the original ramp's foot at x42 before climbing
    # the opposite rock lip. Explicitly author support, actual stairs and air.
    for x in range(43,49):
        y=x-43
        for z in range(17,20):
            if y:
                b.box((x,0,z),(x,y-1,z),RUBBLE)
            if y==0:
                b.put(x,y,z,RUBBLE)
            else:
                stairs(b,x,y,z,"east")
            b.box((x,y+1,z),(x,GROUND+3,z),"air")
    for z in range(4,44):
        for x in range(49,52):
            # x49 is the return landing above the old x42 ramp.
            terrace(x,z,material=RUBBLE if z%4==0 else "coarse_dirt")
    for z in range(32,45):
        for x in range(33,36):
            # z32..34 previously unbuilt. Connect the inn's rear service lane.
            terrace(x,z,material=TIMBER if z<=35 else "coarse_dirt")
    for x in range(5,56):
        for z in range(38,41):
            terrace(x,z,material=RUBBLE if (x+z)%3==0 else "coarse_dirt")
    for z in range(44,51):
        y=50-z
        for x in range(33,36):
            if y:
                b.box((x,0,z),(x,y-1,z),RUBBLE)
            if y in (0,GROUND):
                b.put(x,y,z,RUBBLE)
            else:
                stairs(b,x,y,z,"north")
            b.box((x,y+1,z),(x,GROUND+3,z),"air")
    for x,z in ((32,36),(36,42),(48,22),(52,20),(28,37)):
        light(b,x,7,z)
        b.box((x,4,z),(x,6,z),RUBBLE)

    # Open watch station: the lower ramp connects the street to a crenellated
    # elevated overlook. Four real stair treads and a returnable deck, no
    # isolated hollow cubes. The visible parapets shelter the supply barrel.
    b.box((53,3,5),(58,6,15),"terracotta")
    b.box((53,7,5),(58,13,15),"air")
    for x in (53,58):
        b.box((x,7,5),(x,10,15),BLOCK)
    b.box((54,7,5),(57,10,5),BLOCK)
    for z,y in ((15,7),(14,8),(13,9),(12,10)):
        for x in (54,55):
            b.box((x,6,z),(x,y-1,z),RUBBLE)
            stairs(b,x,y,z,"north")
            b.box((x,y+1,z),(x,y+3,z),"air")
    b.box((54,10,6),(57,10,11),TIMBER)
    b.box((54,11,6),(57,13,11),"air")
    for x in (53,58):
        b.box((x,11,5),(x,12,11),RUBBLE)
    b.box((54,11,5),(57,12,5),RUBBLE)
    for x,z in ((53,6),(58,6),(53,10),(58,10),(53,14),(58,14)):
        b.put(x,13,z,"red_sandstone_wall")
    b.box((52,6,15),(55,6,17),TIMBER)
    b.box((52,7,15),(55,9,17),"air")
    # Restore the lowest step and stair air after the entrance apron.
    for x in (54,55):stairs(b,x,7,15,"north")
    loot(b,57,11,7,"overlook")
    light(b,56,11,6)

    # A smithing terrace and partially fallen wagon shed share an open yard.
    for x in range(53,58):
        for z in range(23,34):
            terrace(x,z,material=TIMBER if z<29 else RUBBLE)
    for x,z in ((53,23),(57,23),(53,28),(57,28)):
        b.box((x,7,z),(x,10,z),"dark_oak_log")
    b.box((53,11,23),(57,11,28),"orange_wool")
    b.box((57,7,29),(57,9,33),BLOCK)
    b.put(54,7,24,"blast_furnace",{"facing":"west","lit":"false"})
    b.put(56,7,24,"anvil",{"facing":"west"})
    b.put(56,7,26,"grindstone",{"face":"floor","facing":"west"})
    loot(b,54,7,31,"forge")
    light(b,56,7,27)
    for z in (24,30):
        b.box((52,6,z),(53,6,z),TIMBER)
        b.box((52,7,z),(53,9,z),"air")

    # Southern market and pens: open stalls instead of repeated four-wall
    # boxes. Main alley stays wide; old rails, salt-grizzled posts and a
    # roofless pen give several natural movement/combat routes.
    for x in range(17,30):
        for z in range(35,49):
            if z not in range(38,41):
                terrace(x,z,material=RUBBLE if z in (35,48) else "coarse_dirt")
    for x0,z0 in ((18,35),(24,43)):
        for x,z in ((x0,z0),(x0+4,z0),(x0,z0+3),(x0+4,z0+3)):
            b.box((x,7,z),(x,9,z),"dark_oak_log")
        b.box((x0,10,z0),(x0+4,10,z0+3),"yellow_wool")
        b.put(x0+1,7,z0+1,"crafting_table")
        b.put(x0+3,7,z0+2,"hay_block",{"axis":"y"})
    for x in range(18,22):
        b.put(x,7,47,"dark_oak_fence")
    for z in range(44,47):
        b.put(18,7,z,"dark_oak_fence")
    for p in ((20,7,45),(21,7,46),(28,7,48)):
        b.put(*p,"bone_block",{"axis":"y"})
    loot(b,27,7,44,"market")
    light(b,23,7,42)
    for x in (15,16):
        for z in range(37,43):
            terrace(x,z)

    # Sunken quarry: rough cut in the landscape with two paths out. The
    # exposed rails and tiered terraces lead to the lower work face.
    b.box((5,0,43),(15,6,48),RUBBLE)
    b.box((6,1,44),(14,6,47),"air")
    b.box((6,0,44),(14,0,47),"terracotta")
    for x in (5,15):
        b.box((x,7,43),(x,8,48),"air")
    for z,y in ((42,6),(43,5),(44,4),(45,3),(46,2),(47,1)):
        for x in (8,9):
            b.box((x,0,z),(x,y-1,z),RUBBLE)
            stairs(b,x,y,z,"north")
            b.box((x,y+1,z),(x,y+3,z),"air")
    # East exit uses stairs in the opposite axis; it joins the market
    # through the alley, retaining a 2-block lower working area.
    for x,y in ((12,1),(13,2),(14,3),(15,4),(16,5),(17,6)):
        for z in (45,46):
            b.box((x,0,z),(x,y-1,z),RUBBLE)
            stairs(b,x,y,z,"east")
            b.box((x,y+1,z),(x,y+3,z),"air")
    for x in (8,9):
        terrace(x,41)
    for x in (16,17):
        for z in (43,44):
            terrace(x,z)
    b.put(10,1,44,"rail",{"shape":"north_south","waterlogged":"false"})
    b.put(10,1,45,"rail",{"shape":"north_south","waterlogged":"false"})
    b.put(11,1,44,"raw_copper_block")
    loot(b,7,1,46,"quarry")
    light(b,11,1,46)
    # Distinct natural marker silhouette on the southern ridge; no new item.
    for x in (15,27,40):
        b.box((x,4,41),(x,6,41),RUBBLE)
        b.put(x,7,41,"red_sandstone_wall")


# Per-cache guaranteed practical roll and a second themed discovery roll.
# The first nine table IDs and the separate 260 wrapper pools remain intact.
TABLES = {
    "tower": (("torch",8,16),("spyglass",1,1),("compass",1,1),("iron_ingot",2,5)),
    "camp": (("torch",8,16),("bread",3,7),("iron_pickaxe",1,1),("coal",3,8)),
    "mine": (("iron_ingot",3,8),("rail",8,20),("raw_gold",3,7),("diamond",1,2)),
    "chapel": (("gold_ingot",1,3),("candle",3,7),("golden_apple",1,1),("experience_bottle",2,5)),
    "grave": (("bone",4,8),("gold_ingot",1,3),("ender_pearl",1,2),("golden_apple",1,1)),
    "inn": (("bread",4,8),("baked_potato",6,12),("cooked_beef",2,4),("leather",2,5)),
    "hunter": (("arrow",12,24),("string",3,8),("bow",1,1),("iron_ingot",1,3)),
    "wagon": (("wheat",5,12),("leather",2,5),("lead",1,2),("emerald",2,5)),
    "field": (("arrow",10,20),("iron_ingot",2,5),("shield",1,1),("golden_apple",1,1)),
    "overlook": (("torch",8,16),("spyglass",1,1),("arrow",10,18),("emerald",2,4)),
    "forge": (("iron_ingot",3,8),("coal",4,9),("raw_gold",2,5),("diamond",1,1)),
    "market": (("bread",4,8),("cooked_beef",3,6),("emerald",2,5),("golden_apple",1,1)),
    "quarry": (("rail",8,16),("raw_copper",4,12),("iron_ingot",3,7),("diamond",1,1)),
}

# Native structure-local encounter mix, subject to the stock MONSTER mob cap,
# darkness/ground/collision checks, peaceful and doMobSpawning rules. The
# ordinary biome monster list and all other categories are left unchanged.
RESIDENT_SPAWNS = (
    ("riftstrata:bell_keeper", 10, 1, 1),
    ("riftstrata:ash_feather_hunter", 16, 1, 2),
    ("riftstrata:bone_stitcher", 16, 1, 2),
    ("riftstrata:acid_beetle", 12, 1, 2),
    ("riftstrata:silent_miner", 8, 1, 1),
    ("riftstrata:lampless_watchman", 12, 1, 1),
    ("minecraft:husk", 16, 1, 2),
    ("minecraft:spider", 6, 1, 1),
)

def generated(b):
    name = "wild_badlands_settlement"
    template = "wild_badlands/settlement"
    full = "riftstrata:"+name
    out = {
        f"worldgen/structure/{name}.json": {
            "type":"minecraft:jigsaw","biomes":"#riftstrata:has_structure/"+name,
            "step":"surface_structures","spawn_overrides":{"monster":{"bounding_box":"piece","spawns":[
                {"type":id,"weight":weight,"minCount":lo,"maxCount":hi} for id,weight,lo,hi in RESIDENT_SPAWNS]}},"terrain_adaptation":"beard_thin",
            "start_pool":"riftstrata:"+template,"size":1,"start_height":{"absolute":-6},
            "project_start_to_heightmap":"WORLD_SURFACE_WG","max_distance_from_center":48,
            "use_expansion_hack":False},
        f"worldgen/structure_set/{name}.json": {
            "structures":[{"structure":full,"weight":1}],
            "placement":{"type":"minecraft:random_spread","spacing":48,"separation":20,"salt":25701337,
                "exclusion_zone":{"other_set":"minecraft:villages","chunk_count":7}}},
        f"tags/worldgen/biome/has_structure/{name}.json": {
            "replace":False,"values":["minecraft:badlands","minecraft:wooded_badlands"]},
        f"worldgen/template_pool/{template}.json": {
            "name":"riftstrata:"+template,"fallback":"minecraft:empty","elements":[{"weight":1,
                "element":{"element_type":"minecraft:single_pool_element","location":"riftstrata:"+template,
                "processors":"minecraft:empty","projection":"rigid"}}]},
    }
    for table, entries in TABLES.items():
        def entry(item,low,high,weight=1):
            value={"type":"minecraft:item","name":"minecraft:"+item,"weight":weight}
            if (low,high)!=(1,1):
                value["functions"]=[{"function":"minecraft:set_count","count":{"min":low,"max":high}}]
            return value
        primary=entry(*entries[0])
        supplies=[entry(*entries[1],weight=3),entry(*entries[2],weight=2)]
        special=entry(*entries[3],weight=1)
        out[f"loot_tables/chests/wild_badlands/{table}.json"] = {"type":"minecraft:chest","pools":[
            {"rolls":1,"entries":[primary]},
            {"rolls":1,"entries":[*supplies,special,{"type":"minecraft:empty","weight":2}]}
        ]}
    out={k:(json.dumps(v,indent=2)+"\n").encode() for k,v in out.items()}
    fp=io.BytesIO()
    with gzip.GzipFile(fileobj=fp,mode="wb",mtime=0,filename="") as gz:
        gz.write(b"\x0a\x00\x00"+n.value(10,b.to_data()))
    out[f"structures/{template}.nbt"]=fp.getvalue()
    return out

def verify(b):
    def block(pos):
        return b.blocks.get(pos,("air",(),None))[0]
    def clear(p):
        return block(p) in {"air","ladder"}
    # Corridor tops, step risers, ladder supports, and one-block roof escape.
    assert block((7,7,7))=="bell" and block((7,6,7))!="air"
    assert all(block((24,y,z))=="red_sandstone_stairs" and clear((24,y+1,z)) and clear((24,y+2,z))
               for z,y in [(12,6),(11,6),(10,5),(9,4),(8,3),(7,2),(6,1)])
    assert all(block((28,y,2))=="ladder" and block((28,y,1))==BLOCK for y in range(1,8))
    assert clear((28,8,2)) and clear((28,2,3)) and clear((28,3,3))
    assert all(clear((x,y,18)) for x in range(6,37) for y in (7,8))
    for x in tuple(range(0,6))+tuple(range(37,43)):
        y=min(x,42-x)
        for z in range(17,20):
            assert block((x,y,z))==(RUBBLE if y==0 else "red_sandstone_stairs")
            assert all(clear((x,y+dy,z)) for dy in (1,2,3))
            assert all(block((x,yy,z))==RUBBLE for yy in range(y))
    assert clear((36,7,30)) and clear((36,8,30))
    assert all(clear((6,y,6)) for y in (13,14))
    assert all(clear((7,y,8)) for y in (13,14))
    assert block((7,12,8))==TIMBER and block((8,13,8))=="barrel"
    assert all(clear((x,y,28)) for x in range(14,18) for y in (7,8,9))
    assert all(block((28,6,z))==TIMBER and clear((28,7,z)) and clear((28,8,z)) for z in range(20,32))
    assert all(block((x,6,31))==TIMBER and clear((x,7,31)) and clear((x,8,31)) for x in range(28,38))
    # Outer quarter checks use explicit air (not absent void cells). These
    # are geometric prerequisites; only a live generated site can establish
    # real terrain/rotation passage and spawn/loot behavior.
    assert b.size==SIZE
    assert len(b.blocks)>10000
    for x in range(43,49):
        y=x-43
        for z in range(17,20):
            assert block((x,y,z))==(RUBBLE if y==0 else "red_sandstone_stairs")
            assert all(b.blocks[(x,y+dy,z)][0]=="air" for dy in (1,2,3))
    for z in range(32,51):
        y=GROUND if z<44 else 50-z
        assert block((34,y,z)) in {RUBBLE,TIMBER,"coarse_dirt","red_sandstone_stairs"}
        assert all(b.blocks[(34,y+dy,z)][0]=="air" for dy in (1,2,3))
    for z,y in ((15,7),(14,8),(13,9),(12,10)):
        assert block((55,y,z))=="red_sandstone_stairs" and dict(b.blocks[(55,y,z)][1])["facing"]=="north"
        assert all(b.blocks[(55,y+dy,z)][0]=="air" for dy in (1,2,3))
    for z,y in ((42,6),(43,5),(44,4),(45,3),(46,2),(47,1)):
        assert block((9,y,z))=="red_sandstone_stairs" and dict(b.blocks[(9,y,z)][1])["facing"]=="north"
        assert all(b.blocks[(9,y+dy,z)][0]=="air" for dy in (1,2,3))
    for x,y in ((12,1),(13,2),(14,3),(15,4),(16,5),(17,6)):
        assert block((x,y,45))=="red_sandstone_stairs"
        assert all(b.blocks[(x,y+dy,45)][0]=="air" for dy in (1,2,3))
    assert all(block(p)=="barrel" for p in ((57,11,7),(54,7,31),(27,7,44),(7,1,46)))
    barrels = [v[2]["LootTable"][1].split("/")[-1] for v in b.blocks.values() if v[0]=="barrel"]
    assert set(barrels)==TABLES.keys() and len(barrels)==len(TABLES)
    assert b.entities==[] and not any(v[0] in {"jigsaw","command_block","spawner"} for v in b.blocks.values())

if __name__=="__main__":
    p=ArgumentParser(description=__doc__)
    p.add_argument("--write",action="store_true")
    p.add_argument("--story",action="store_true",help="apply integrated Issue #259 physical cue layer")
    args=p.parse_args()
    write=args.write
    def candidate():
        b=author()
        if args.story:
            import wild_badlands_story as f
            f.decorate(b)
            f.verify(b)
        verify(b)
        return b
    files=generated(candidate())
    assert generated(candidate())==files
    for rel,data in files.items():
        target=ROOT/rel
        raw=target.read_bytes() if target.is_file() else None
        # Compression can differ across zlib versions; canonical NBT is stable.
        same=raw==data
        if not same and raw is not None and target.suffix==".nbt":
            try:
                same=gzip.decompress(raw)==gzip.decompress(data)
            except (OSError, EOFError, zlib.error):
                same=False
        if write and not same:
            target.parent.mkdir(parents=True,exist_ok=True)
            target.write_bytes(data)
        elif not write:
            assert same, rel
    print(f"PASS static: {len(files)} reproducible assets, bell support, mine treads, dry-well exit, thirteen unique themed reward caches")
    print("template wire SHA256 "+sha256((ROOT/"structures/wild_badlands/settlement.nbt").read_bytes()).hexdigest())

