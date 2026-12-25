"""Build three rare long-night villages using vanilla blocks and Jigsaw."""
from pathlib import Path
from hashlib import sha256
import gzip
import json
import sys
from exploration_reward_loot import with_bonus
import generate_ancient as n
from generate_crafts_archaeology import SITES as BRUSH_SITES, overlay as brush_overlay
from wild_dungeon_loot import parse_spans, string_tag

ROOT = Path(__file__).resolve().parents[1] / "src/main/resources/data/riftstrata"
VARIANTS = {
    "declining_village": ("oak", "cobblestone", "plains", "sunflower_plains", "meadow"),
    "lost_village": ("spruce", "mossy_cobblestone", "forest", "old_growth_pine_taiga", "taiga", "windswept_forest"),
    "cursed_village": ("dark_oak", "stone_bricks", "swamp", "dark_forest"),
}
VIEW = {"road":(0,1,1), "sign":(2,6,4), "lectern":(22,6,14), "frame":(18,7,15), "grave_door":(7,2,17), "west_pier":(1,6,3), "east_pier":(32,6,3)}
CAPS = {"cartographer":(19,6,12), "blacksmith":(10,6,12), "henhouse":(27,6,13), "crypt":(7,2,19)}
NS = "riftstrata:"
PREFIX = "long_night/"
SIZE = (34,18,24)
PLATFORM = 5
SHARED_CRYPT_LOOT = NS+"chests/long_night/crypt"
LOST_CRYPT_LOOT = NS+"chests/crafts/lost_village_crypt"

def retarget_lost_crypt(raw):
    """Set only the uninhabited village's authored crypt barrel loot reference."""
    def is_crypt(block):
        return tuple(int.from_bytes(i,"big",signed=True) for i in block["pos"][1])==CAPS["crypt"]
    crypt=[b for b in parse_spans(raw)["blocks"][1] if is_crypt(b)]
    if len(crypt)!=1 or crypt[0]["nbt"][1]["id"][1]!="minecraft:barrel":
        raise ValueError("unexpected lost village crypt barrel")
    _,loot,start,end=crypt[0]["nbt"][1]["LootTable"]
    if loot==LOST_CRYPT_LOOT: return raw
    if loot!=SHARED_CRYPT_LOOT: raise ValueError(f"unexpected lost village crypt loot: {loot}")
    result=raw[:start]+string_tag("LootTable",LOST_CRYPT_LOOT)+raw[end:]
    replaced=[b for b in parse_spans(result)["blocks"][1] if is_crypt(b)]
    assert len(replaced)==1 and replaced[0]["nbt"][1]["LootTable"][1]==LOST_CRYPT_LOOT
    return result

def block(b,p,name,props=None,nbt=None):
    b.put(*p,name,props,nbt)
def stairs(b,p,name,facing):
    block(b,p,name,{"facing":facing,"half":"bottom","shape":"straight","waterlogged":"false"})
def light(b,p):
    block(b,p,"lantern",{"hanging":"false","waterlogged":"false"})
def cache(b,p,key):
    block(b,p,"barrel",{"facing":"up","open":"false"},
          {"id":n.T("minecraft:barrel"),"LootTable":n.T(NS+"chests/long_night/"+key)})
def sign(b,p,wood):
    # This local-language fallback remains useful before regional N2 knows a real target.
    lines = [json.dumps({"translate":"block.riftstrata.long_night.entrance"}), *['{"text":""}']*3]
    blank = ['{"text":""}']*4
    front = {"messages":n.L(8,lines)}
    back = {"messages":n.L(8,blank)}
    block(b,p,wood+"_sign",{"rotation":"12","waterlogged":"false"},
          {"id":n.T("minecraft:sign"),"front_text":n.C(front),"back_text":n.C(back)})
def house(b,x,z,w,d,wall,wood,door,lit=True):
    b.box((x,4,z),(x+w-1,5,z+d-1),wall)
    b.box((x,6,z),(x+w-1,10,z+d-1),wood+"_planks")
    b.box((x+1,6,z+1),(x+w-2,9,z+d-2),"air")
    b.box((x,10,z),(x+w-1,10,z+d-1),wall)
    b.box((door,6,z),(door,8,z),"air")
    # Ruined gable uses no generated fluids.
    b.box((x+1,11,z+1),(x+w-2,11,z+d-2),wood+"_planks")
    for rx in (x+1,x+w-2):
        if rx!=door: block(b,(rx,7,z),"glass_pane")
    if lit: light(b,(x+1,6,z+1))
def resident(id,x,y,z,village_type,profession="none"):
    mob = {"id":n.T("minecraft:"+id),"PersistenceRequired":n.B(1)}
    if id=="villager":
        mob["VillagerData"]=n.C({"type":n.T("minecraft:"+village_type),"profession":n.T("minecraft:"+profession),"level":n.I(1)})
    return {"pos":n.L(6,[x+.5,float(y),z+.5]),"blockPos":n.L(3,[x,y,z]),"nbt":n.C(mob)}
def author(kind):
    wood,wall,*_=VARIANTS[kind]
    b=n.Build(SIZE)
    # Both ends descend to the Jigsaw ground anchor. Interior lanes carry continuous headspace.
    for x in range(34):
        h=min(PLATFORM,x,33-x)
        for z in range(4):
            b.box((x,0,z),(x,h,z),wall)
            if 0<h<PLATFORM:
                if z<3: stairs(b,(x,h,z),"stone_brick_stairs","east" if x<6 else "west")
            elif h==PLATFORM: block(b,(x,h,z),"coarse_dirt")
            b.box((x,h+1,z),(x,7,z),"air")
    # A narrow raised dock leaves both original dry ramps intact. If an inlet fills
    # the lower approaches, players can swim or walk onto each stile and climb.
    for edge,inner,stop,face in ((0,1,6,"west"),(33,32,27,"east")):
        for x in range(min(inner,stop),max(inner,stop)+1):
            b.box((x,0,3),(x,4,3),wall)
            block(b,(x,5,3),wood+"_planks")
            b.box((x,6,3),(x,8,3),"air")
        # Solid opposite-facing dock support, with an open ladder head.
        for y in range(1,6):
            block(b,(edge,y,3),"ladder",{"facing":face,"waterlogged":"false"})
        b.box((edge,6,3),(edge,8,3),"air")
    for x in range(4,30):
        b.box((x,4,5),(x,5,9),wall)
        b.box((x,6,4),(x,8,9),"air")
    # Three spurs to the main road.
    for x in (5,12,21,26):
        b.box((x,4,4),(x+1,5,10),wall)
        b.box((x,6,4),(x+1,8,10),"air")
    church=(3,10,6,8)
    house(b,*church,wall,wood,5,False)
    b.box((3,10,11),(8,10,14),wall)
    b.box((4,11,12),(7,14,13),"air")
    for x in (4,7):
        b.box((x,10,11),(x,15,11),wall)
        b.box((x,10,14),(x,15,14),wall)
    b.box((4,15,11),(7,15,14),wall)
    light(b,(5,6,12))
    block(b,(4,6,12),"bell",{"attachment":"floor","facing":"north","powered":"false"},
          {"id":n.T("minecraft:bell")})
    # Church crypt: reversible straight descent from landing, retaining a clear return path.
    # A local four-block floor opening and stairs double as the way out.
    # Existing neighboring fluid can refill template air; an authored casing
    # closes the crypt without touching any outside terrain or its stair approach.
    b.box((4,0,14),(10,0,21),wall)
    b.box((4,1,15),(4,4,20),wall)
    b.box((10,1,15),(10,4,20),wall)
    b.box((4,1,21),(10,4,21),wall)
    b.box((4,4,15),(10,4,20),wall)
    b.box((4,1,14),(5,4,14),wall)
    b.box((7,1,14),(10,4,14),wall)
    b.box((5,1,10),(5,5,14),wall)
    b.box((7,1,10),(7,5,14),wall)
    for z in range(10,15):
        y=max(2,5-(z-10))
        b.box((6,y+1,z),(6,8,z),"air")
        block(b,(6,y-1,z),wall)
        # A waterlogged stair can leak into a sealed crypt when pasted into a river.
        # Solid one-block steps preserve the vanilla up-and-down route without retaining fluid.
        if z>10: block(b,(6,y,z),wall)
    b.box((5,0,15),(9,1,20),wall)
    b.box((5,2,15),(9,3,20),"air")
    # Own headspace above the last step, even at a rising terrain seam.
    b.box((6,2,15),(6,3,16),"air")
    block(b,(6,4,15),"air")
    cache(b,(7,2,19),"crypt")
    # Full light block cannot hold the natural water a lantern would trap under sea level.
    block(b,(5,1,18),"sea_lantern")
    # This iron door leads only to a side vault; the main route and crypt barrel stay open.
    b.box((7,0,16),(9,0,18),wall)
    b.box((7,1,16),(9,3,16),wall)
    b.box((7,1,18),(9,3,18),wall)
    b.box((9,1,17),(9,3,17),wall)
    b.box((8,2,17),(8,3,17),"air")
    block(b,(7,1,17),"chiseled_stone_bricks")
    for y,half in ((2,"lower"),(3,"upper")):
        block(b,(7,y,17),"iron_door",{"facing":"west","half":half,"hinge":"left","open":"false","powered":"false"})
    block(b,(8,2,17),"barrel",{"facing":"west","open":"false"},
          {"id":n.T("minecraft:barrel"),"LootTable":n.T("minecraft:chests/simple_dungeon")})
    house(b,9,10,8,8,wall,wood,12,kind!="lost_village")
    block(b,(15,6,14),"anvil",{"facing":"north"})
    cache(b,CAPS["blacksmith"],"blacksmith")
    if kind=="lost_village":
        # The old main road and crypt remain optional-safe; a second forge doorway
        # prevents one coffin from occupying the only retreat.
        b.box((15,6,10),(15,8,10),"air")
        block(b,(13,6,15),"spawner",nbt={
            "id":n.T("minecraft:mob_spawner"),
            "Delay":n.I(60),"MinSpawnDelay":n.I(100),"MaxSpawnDelay":n.I(160),
            "SpawnCount":n.I(1),"MaxNearbyEntities":n.I(1),
            "RequiredPlayerRange":n.I(4),"SpawnRange":n.I(2),
            "SpawnData":n.C({"entity":n.C({"id":n.T(NS+"coffin_revenant")})}),
            "ForgeData":n.C({"RiftstrataLostForgeCage":n.B(1)}),
        })
    house(b,17,10,8,8,wall,wood,21,kind=="declining_village")
    block(b,(18,6,14),"cartography_table")
    block(b,(22,6,14),"lectern",{"facing":"north","has_book":"false","powered":"false"})
    block(b,(23,8,16),"bookshelf")
    block(b,(23,7,14),"bookshelf")
    # Frame is a real facing-EAST hanging entity on the interior west wall.
    frame={"id":n.T("minecraft:item_frame"),"Facing":n.B(5),"TileX":n.I(18),"TileY":n.I(7),"TileZ":n.I(15)}
    cache(b,CAPS["cartographer"],"cartographer")
    house(b,25,10,6,7,wall,wood,26,kind=="declining_village")
    cache(b,CAPS["henhouse"],"henhouse")
    # Fallow field at the eastern edge, visible through a walk-through gate.
    for x in range(25,32):
        for z in range(18,22):
            block(b,(x,5,z),"coarse_dirt" if (x+z)%3 else "rooted_dirt")
            b.box((x,6,z),(x,7,z),"air")
    for z in range(14,22):
        b.box((31,4,z),(32,5,z),wall)
        b.box((31,6,z),(32,8,z),"air")
    if kind=="lost_village":
        for p in ((5,15,12),(17,6,11),(24,10,14),(30,11,15)):
            block(b,p,"air")
    if kind=="cursed_village":
        block(b,(7,6,6),"redstone_torch",{"lit":"true"})
        block(b,(20,6,6),"soul_lantern",{"hanging":"false","waterlogged":"false"})
    # Entrance sign on a dry verge, not across the road. N1 can mark the lane at (0,1,1).
    b.box((2,0,4),(3,5,4),wall)
    sign(b,(2,6,4),wood)
    light(b,(3,6,4))
    entities=[{"pos":n.L(6,[18.02,7.5,15.5]),"blockPos":n.L(3,[18,7,15]),"nbt":n.C(frame)}]
    if kind!="lost_village":
        style="swamp" if kind=="cursed_village" else "plains"
        entities += [resident("villager",20,6,14,style,"cartographer"),resident("villager",14,6,14,style,"toolsmith")]
        if kind=="cursed_village": entities.append(resident("villager",23,6,8,style))
        # Claimable vanilla beds lie outside the doorway and usable route.
        for x in ((19,20,22) if kind=="cursed_village" else (19,20)):
            for z,part in ((15,"foot"),(16,"head")):
                block(b,(x,6,z),"white_bed",{"facing":"south","occupied":"false","part":part})
    return b,entities

def encode(b,entities):
    import gzip,io
    b.entities = entities
    out=io.BytesIO()
    with gzip.GzipFile(fileobj=out,mode="wb",mtime=0) as gz:
        gz.write(b"\x0a\x00\x00"+n.value(10,b.to_data()))
    return out.getvalue()

def products():
    products={}
    entries=[]
    def j(path,body): products[path]=(json.dumps(body,ensure_ascii=False,indent=2)+"\n").encode()
    j("worldgen/processor_list/long_night/frame_anchor.json",{"processors":[{"processor_type":NS+"long_night_frame_anchor"}]})
    def loot(table, vanilla):
        j("loot_tables/chests/long_night/"+table+".json",with_bonus("long_night/"+table, {"type":"minecraft:chest","pools":[
            {"rolls":1,"entries":[{"type":"minecraft:loot_table","name":vanilla}]}
        ]}))
    loot("cartographer","minecraft:chests/village/village_cartographer")
    loot("blacksmith","minecraft:chests/village/village_toolsmith")
    loot("henhouse","minecraft:chests/village/village_butcher")
    loot("crypt","minecraft:chests/abandoned_mineshaft")
    for kind,(_,__,*biomes) in VARIANTS.items():
        key=PREFIX+kind
        b,e=author(kind)
        structure=encode(b,e)
        if kind=="lost_village":
            # Apply the same bounded archaeology and music deltas used for the shipped template.
            raw=brush_overlay(gzip.decompress(structure),key,BRUSH_SITES[key])
            structure=gzip.compress(retarget_lost_crypt(raw),mtime=0)
        products["structures/"+key+".nbt"]=structure
        j("tags/worldgen/biome/has_structure/"+key+".json",{"replace":False,"values":["minecraft:"+v for v in biomes]})
        definition={"type":"riftstrata:adaptive_stock_surface","biomes":"#"+NS+"has_structure/"+key,
                    "step":"surface_structures","spawn_overrides":{},"terrain_adaptation":"none","start_pool":NS+key,"family":kind}
        if kind=="lost_village":
            # Keep the old compact template/pool for existing saved pieces;
            # the actual registered new start is the complete authored village.
            definition["type"]="riftstrata:lost_village_production"
            del definition["start_pool"],definition["family"]
        j("worldgen/structure/"+key+".json",definition)
        j("worldgen/template_pool/"+key+".json",{"name":NS+key,"fallback":"minecraft:empty","elements":[{
            "weight":1,"element":{"element_type":"minecraft:single_pool_element","location":NS+key,
            "processors":NS+"long_night/frame_anchor","projection":"rigid"}}]})
        entries.append({"structure":NS+key,"weight":1})
    j("worldgen/structure_set/long_night_villages.json",{"structures":entries,"placement":{
        "type":"minecraft:random_spread","spacing":48,"separation":20,"salt":27320261,
        "exclusion_zone":{"other_set":"minecraft:villages","chunk_count":6}}})
    j("tags/worldgen/structure/wayfinding/lost_villages.json",
      {"replace":False,"values":[e["structure"] for e in entries]})
    return products

def main():
    check="--check" in sys.argv
    import gzip
    assets=products()
    for path,data in assets.items():
        file=ROOT/path
        if check:
            previous=file.read_bytes()
            if path.endswith(".nbt"): assert gzip.decompress(previous)==gzip.decompress(data),path
            else: assert previous==data,path
        else:
            file.parent.mkdir(parents=True,exist_ok=True)
            file.write_bytes(data)
        print(sha256((file.read_bytes() if check else data)).hexdigest(),path)
if __name__=="__main__": main()
