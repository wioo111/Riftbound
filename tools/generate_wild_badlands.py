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
SIZE = (43, 18, 35)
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
    return b

TABLES = {
    "tower": ("torch","bread","copper_ingot"),"camp": ("torch","bread","stick"),
    "mine": ("rail","coal","iron_ingot"),"chapel": ("candle","bone","gold_nugget"),
    "grave": ("bone","candle","iron_nugget"),"inn": ("bread","baked_potato","torch"),
    "hunter": ("arrow","string","leather"),"wagon": ("wheat","leather","iron_nugget"),
    "field": ("arrow","iron_nugget","coal"),
}

def generated(b):
    name = "wild_badlands_settlement"
    template = "wild_badlands/settlement"
    full = "riftstrata:"+name
    out = {
        f"worldgen/structure/{name}.json": {
            "type":"minecraft:jigsaw","biomes":"#riftstrata:has_structure/"+name,
            "step":"surface_structures","spawn_overrides":{},"terrain_adaptation":"beard_thin",
            "start_pool":"riftstrata:"+template,"size":1,"start_height":{"absolute":-6},
            "project_start_to_heightmap":"WORLD_SURFACE_WG","max_distance_from_center":32,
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
        out[f"loot_tables/chests/wild_badlands/{table}.json"] = {"type":"minecraft:chest","pools":[
            {"rolls":{"min":2,"max":4},"entries":[{"type":"minecraft:item","name":"minecraft:"+item,
                 "functions":[{"function":"minecraft:set_count","count":{"min":1,"max":4}}]} for item in entries]}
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
    print(f"PASS static: {len(files)} reproducible assets, bell support, mine treads, dry-well exit, nine unique reward tables")
    print("template wire SHA256 "+sha256((ROOT/"structures/wild_badlands/settlement.nbt").read_bytes()).hexdigest())

