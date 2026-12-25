"""Verify the integrated Ancient waystation; use --write to regenerate owned assets."""
from argparse import ArgumentParser
from pathlib import Path
from itertools import product
from collections import OrderedDict
import gzip
from hashlib import sha256
import io
import json
import struct
import zlib
from exploration_reward_loot import with_bonus

ROOT = Path(__file__).resolve().parents[1] / "src/main/resources/data/riftstrata"
AIR = "air"
BRICK = "deepslate_bricks"
TILE = "deepslate_tiles"
TRIM = "cut_copper"
STONE = "cobbled_deepslate"
LIGHT = "ochre_froglight"
SUBFLOOR = 10

def s(v):
    b = v.encode()
    return struct.pack(">H", len(b)) + b

def value(t, v):
    if t==1: return struct.pack(">b",v)
    if t==3: return struct.pack(">i",v)
    if t==6: return struct.pack(">d",v)
    if t==8: return s(v)
    if t==9:
        elem, items = v
        return struct.pack(">bi",elem,len(items)) + b"".join(value(elem,x) for x in items)
    if t==10:
        return b"".join(bytes((kind,))+s(k)+value(kind,x) for k,(kind,x) in v.items())+b"\x00"
    raise ValueError(t)

def T(x): return (8,x)
def I(x): return (3,x)
def B(x): return (1,x)
def L(typ,x): return (9,(typ,x))
def C(x): return (10,x)

# Only the CLI's full generation stages outputs. Imported helpers still write to
# their own configured ROOT (e.g. the separate Sunken Palace authoring tool).
_pending = None

def write(path, data):
    if _pending is not None:
        if path in _pending:
            raise ValueError(f"duplicate generated asset: {path}")
        _pending[path] = data
        return
    p=ROOT/path
    p.parent.mkdir(parents=True,exist_ok=True)
    p.write_bytes(data)

def j(path, payload):
    write(path, (json.dumps(payload, ensure_ascii=False, indent=2)+"\n").encode())

class Build:
    def __init__(self,size):
        self.size=size
        self.blocks={}
        self.entities=[]
    def put(self,x,y,z,name,props=None,nbt=None):
        assert all(0<=v<cap for v,cap in zip((x,y,z),self.size))
        assert ":" not in name
        self.blocks[x,y,z]=(name,tuple(sorted((props or {}).items())),nbt)
    def box(self,a,b,name):
        for x,y,z in product(*(range(i,k+1) for i,k in zip(a,b))):
            self.put(x,y,z,name)
    def room(self,a,b):
        self.box(a,b,BRICK)
        self.box(tuple(x+1 for x in a),tuple(x-1 for x in b),AIR)
    def chest(self,x,y,z,table="archive"):
        self.put(x,y,z,"barrel",{"facing":"up","open":"false"},
                 {"id":T("minecraft:barrel"),"LootTable":T("riftstrata:chests/ancient/"+table)})
    def sign(self,x,y,z,text,angle="0"):
        lines=[json.dumps({"text":v},ensure_ascii=False,separators=(",",":")) for v in (text+["","","",""])[:4]]
        self.put(x,y,z,"spruce_sign",{"rotation":angle,"waterlogged":"false"},
            {"id":T("minecraft:sign"),"is_waxed":B(1),"front_text":C({"messages":L(8,lines),"color":T("yellow"),"has_glowing_text":B(1)})})
    def translated_sign(self,x,y,z,keys,angle="0"):
        lines=[json.dumps({"translate":key},ensure_ascii=False,separators=(",",":")) for key in keys]
        lines=(lines+[json.dumps({"text":""})]*4)[:4]
        self.put(x,y,z,"spruce_sign",{"rotation":angle,"waterlogged":"false"},
            {"id":T("minecraft:sign"),"is_waxed":B(1),"front_text":C({"messages":L(8,lines),"color":T("yellow"),"has_glowing_text":B(1)})})
    def jigsaw(self,x,y,z,face,name="exit",target="entry",pool="minecraft:empty",final="minecraft:air"):
        self.put(x,y,z,"jigsaw",{"orientation":face},
             {"id":T("minecraft:jigsaw"),"joint":T("aligned"),"name":T("riftstrata:ancient/"+name),
              "target":T("riftstrata:ancient/"+target),"pool":T(pool),"final_state":T(final)})
    def entity(self, entity_id, position, block_position):
        assert all(0 <= coordinate < cap for coordinate, cap in zip(position, self.size))
        self.entities.append({"pos": L(6, position), "blockPos": L(3, block_position),
                              "nbt": C({"id": T(entity_id), "PersistenceRequired": B(1)})})
    def to_data(self):
        # Match vanilla template placement order: sturdy support before other
        # blocks, then block entities. Connections retain the exact state indices.
        sturdy={BRICK, TILE, TRIM, STONE, LIGHT,"chiseled_deepslate","spruce_planks","yellow_wool","white_wool","moss_block"}
        def order(rec):
            (x,y,z),(n,p,nbt)=rec
            return (2 if nbt is not None else 0 if n in sturdy else 1,y,x,z)
        palette=OrderedDict()
        records=[]
        for pos,(n,p,nbt) in sorted(self.blocks.items(), key=order):
            state=palette.setdefault((n,p),len(palette))
            records.append({"pos":L(3,pos),"state":I(state),**({"nbt":C(nbt)} if nbt else {})})
        return {"DataVersion":I(3465),"size":L(3,self.size),
          "palette":L(10,[{"Name":T("minecraft:"+n),**({"Properties":C({k:T(v) for k,v in prop})} if prop else {})} for n,prop in palette]),
          "blocks":L(10,records),"entities":L(10,self.entities)}
    def write(self,name):
        buf=io.BytesIO()
        with gzip.GzipFile(fileobj=buf,mode="wb",mtime=0) as gz:
            gz.write(b"\x0a\x00\x00"+value(10,self.to_data()))
        write("structures/ancient/"+name+".nbt",buf.getvalue())

def outpost():
    a=Build((25,25,15))
    # Enclosed near-surface hall: only its deliberate shaft cells clear surface.
    a.room((0,0,0),(24,5,14))
    a.box((1,0,1),(23,0,13),TILE)
    a.box((1,1,6),(23,1,8),AIR)
    # Three transverse bands, broken copper motifs, wall lights.
    for x in (2,7,11,16,21):
        for z in (1,13):
            a.put(x,1,z,"chiseled_deepslate")
            a.put(x,2,z,LIGHT)
        for z in (4,7,10):
            a.put(x,0,z,TRIM)
    # Well rises from chamber and the yellow-wool egress directly above it.
    # y18 = expected grade (heightmap first free - 19, ground delta 1).
    for y in range(5,20):
        for x in range(10,15):
            for z in range(5,10):
                if x in (10,14) or z in (5,9): a.put(x,y,z, STONE if y<19 else "chiseled_deepslate")
                else: a.put(x,y,z,AIR)
    for y in range(1,21):
        a.put(11,y,5,STONE)
        a.put(11,y,6,"ladder",{"facing":"south","waterlogged":"false"})
    a.box((11,20,6),(13,22,8),AIR) # Keep the centered well mouth clear on a shallow slope.
    a.put(11,20,6,"ladder",{"facing":"south","waterlogged":"false"})
    # Two short aprons: an upslope landing and a step-down side exit.
    # Each listed height is the walking surface, not the ground block.
    steps=[(12,6,21),(13,6,21),(14,6,20),(14,7,20),(14,8,20),(14,9,20),(13,9,20)]
    for x in (11,12):
        steps += [(x,z,y) for z,y in ((5,21),(4,21),(3,22),(2,22),(1,22),(0,22),
                                    (9,20),(10,20),(11,19),(12,18),(13,17),(14,17))]
    for x,z,walk in steps:
        a.put(x,walk-1,z,"yellow_wool" if (x+z)%2 else STONE)
        a.box((x,walk,z),(x,walk+2,z),AIR)
    a.put(10,19,5,LIGHT)
    a.put(14,19,9,LIGHT)
    a.put(10,19,10,BRICK)
    a.sign(10,20,10,["Archive / 档案","Follow the wool","↓ 羊毛井道"])
    for x,z in ((10,10),(12,10),(13,10),(9,7),(9,8)):
        a.put(x,18,z,"yellow_wool")
    for x,z in ((10,5),(14,5),(10,9)):
        a.put(x,20,z,"spruce_fence",{"east":"false","west":"false","north":"false","south":"false","waterlogged":"false"})
    # Choose marked wool apron, crouch through exposed lane, or throw to
    # waste one of the finite warning shots from safety. Pits/softlocks omitted.
    for x in range(8,19):
        for z in (9,10,11,12):
            a.put(x,0,z,"yellow_wool" if z%2 else "white_wool")
    a.put(12,1,5,BRICK)
    a.sign(12,2,5,["Quiet / 潜行","Wool path / 羊毛","Watch the sensor"],"0")
    # Adjacent sculk powers this horizontal dispenser. Its three arrows
    # are finite and never replenished. Player can mine either block.
    a.put(15,1,6,"sculk_sensor",{"sculk_sensor_phase":"inactive","power":"0","waterlogged":"false"})
    a.put(15,1,7,"dispenser",{"facing":"east","triggered":"false"},
          {"id":T("minecraft:dispenser"),"Items":L(10,[{"Slot":B(0),"id":T("minecraft:arrow"),"Count":B(3)}])})
    # Archive partition: front iron door; left passage open. A clearly
    # visible floor lever drives two dust blocks after replacing one gap
    # (spare dust in an unrestricted barrel). No required reward behind door.
    for y in range(1,5):
        for z in range(1,14):
            if z not in (9,10): a.put(19,y,z,BRICK)
    for h,n in ((1,"lower"),(2,"upper")):
        a.put(19,h,7,"iron_door",{"facing":"east","half":n,"hinge":"left","open":"false","powered":"false"})
    a.put(16,1,7,"lever",{"face":"floor","facing":"east","powered":"false"})
    a.put(17,0,7,TRIM) # visible missing link (dust belongs at foot height)
    a.put(18,1,7,TRIM) # full block transmits the repaired dust line to the door
    a.put(20,1,7,TRIM)
    a.put(21,1,7,"lever",{"face":"wall","facing":"east","powered":"false"})
    a.chest(17,1,6,"supplies")
    a.chest(22,1,7)
    a.put(21,1,12,"bookshelf")
    a.put(22,1,12,"bookshelf")
    a.put(23,1,12,"chiseled_bookshelf",{"facing":"north","slot_0_occupied":"false","slot_1_occupied":"false","slot_2_occupied":"false","slot_3_occupied":"false","slot_4_occupied":"false","slot_5_occupied":"false"},
          {"id":T("minecraft:chiseled_bookshelf")})
    a.sign(21,1,8,["Archive / 档案","Copper marks","Lead to the well","循铜饰返井"])
    for x in range(3,21):
        a.put(x,0,3,TRIM)
    # Covered alternate return along the north wall and through original
    # partition via an opening visible from the Archive's north side.
    for z in range(2,5):
        for y in (1,2,3): a.put(19,y,z,AIR)
    a.put(20,0,4,LIGHT)
    a.put(18,0,4,LIGHT)
    a.put(12,0,4,LIGHT)
    # Optional wings do not carry mandatory clues or interrupt the loop.
    a.jigsaw(3,1,0,"north_up",pool="riftstrata:ancient/works",final="minecraft:air")
    a.put(3,2,0,AIR)
    a.jigsaw(21,1,14,"south_up",pool="riftstrata:ancient/city",final="minecraft:air")
    a.put(21,2,14,AIR)
    return a

def railway(upper, *, living_signs=False):
    a=Build((25,25+SUBFLOOR,15))
    for (x,y,z),cell in upper.blocks.items():
        a.blocks[x,y+SUBFLOOR,z]=cell
    # Tight original horizontal footprint, double-thick floor, one sealed room.
    a.room((0,1,0),(24,9,14))
    a.box((0,0,0),(24,0,14),STONE)
    a.box((1,1,1),(23,1,13),TILE)
    a.box((2,1,7),(22,1,7),TRIM)
    a.box((2,1,9),(22,1,10),"yellow_wool")
    # Stepped pedestrian connections from both ends of the former hall.
    for tx in (2,22):
        direction=1 if tx==2 else -1
        a.put(tx,11,11,LIGHT)
        for step in range(10):
            x=tx+direction*step
            y=11-step
            for z in (12,13):
                a.put(x,y-1,z,STONE)
                a.box((x,y,z),(x,y+2,z),AIR)
    # Put each button beside its launch rail: direct vanilla power, plus
    # a separate solid bumper behind the cart to choose launch direction.
    for stop,end in ((1,2),(23,22)):
        a.put(stop,2,7,BRICK)
        a.put(end,2,8,"stone_button",{"face":"floor","facing":"north","powered":"false"})
    for x in range(2,23):
        if x==11: continue
        powered=x in (2,6,17,22)
        props={"shape":"east_west","waterlogged":"false"}
        if powered:props["powered"]="true" if x in (6,17) else "false"
        a.put(x,2,7,"powered_rail" if powered else "rail",props)
    for x in (6,11,17):
        a.put(x,1,6,TRIM)
        if x!=11:a.put(x,2,6,"redstone_torch",{"lit":"true"})
    a.put(11,1,7,"yellow_terracotta")
    a.put(11,1,6,"yellow_terracotta")
    for x,z in ((2,9),(6,9),(10,9),(15,9),(19,9),(22,9)):
        a.put(x,1,z,LIGHT)
    a.chest(3,2,5,"rail_repair")
    a.chest(20,2,5,"rail_workshop")
    a.put(20,2,3,"crafting_table")
    a.put(22,2,5,"barrel",{"facing":"up","open":"false"},{"id":T("minecraft:barrel")})
    a.put(22,3,5,"hopper",{"facing":"down","enabled":"true"},{"id":T("minecraft:hopper")})
    # A separate, mineable vibration demonstration: no linkage to traffic.
    a.put(15,2,3,"sculk_sensor",{"sculk_sensor_phase":"inactive","power":"0","waterlogged":"false"})
    a.put(16,2,3,"redstone_lamp",{"lit":"false"})
    a.box((13,1,4),(17,1,4),"white_wool")
    a.sign(2,2,5,["Rail / 矿车线","Cart then button","放车后按按钮"],"4")
    a.sign(10,2,5,[("Yellow: repair" if living_signs else "Yellow marks repair"),"Powered rail","Redstone torch","补动力轨和火把"],"0")
    a.sign(21,2,5,["Unloading / 卸货","Return rail","原路可返"],"12")
    return a

def living_railway(upper):
    a = railway(upper,living_signs=True)
    # Stock redstone directly above the empty repair torch socket; keep the legacy railway unchanged.
    a.put(11, 3, 6, "redstone_lamp", {"lit": "false"})
    # Leave the original template frozen for saved pieces. The three optional
    # north branches are connected at the same level as the existing track.
    for x, role in ((5, "power"), (12, "storage"), (19, "quarters")):
        a.jigsaw(x, 2, 0, "north_up", target=f"living_{role}_entry",
                 pool=f"riftstrata:ancient/living_{role}")
        a.put(x, 3, 0, AIR)
        a.put(x, 1, 1, "yellow_wool" if role == "power" else "white_wool")
    return a


def living_rail_room(role):
    a = Build((7, 5, 9))
    a.room((0, 0, 0), (6, 4, 8))
    a.jigsaw(3, 1, 8, "south_up", name=f"living_{role}_entry")
    a.put(3, 2, 8, AIR)
    a.box((1, 0, 1), (5, 0, 7), TILE)
    for x in (1, 5):
        a.put(x, 3, 7, LIGHT)
    if role == "power":
        # Wall lever is mounted directly on the lamp: no hidden timer.
        a.put(3, 2, 1, "redstone_lamp", {"lit": "false"})
        a.put(3, 2, 2, "lever", {"face": "wall", "facing": "south", "powered": "false"})
        a.put(2, 1, 1, "lightning_rod", {"facing": "up", "powered": "false", "waterlogged": "false"})
        a.put(4, 1, 1, "lightning_rod", {"facing": "up", "powered": "false", "waterlogged": "false"})
        a.box((1, 0, 3), (5, 0, 3), "yellow_terracotta")
        a.sign(5, 1, 3, ["Power station", "Switch the lamp", "动力站：扳动拉杆"])
        a.entity("riftstrata:copper_sentinel", (1.5, 1.0, 4.5), (1, 1, 4))
    elif role == "storage":
        # No idle cart or ticking hopper is generated. The marked dock lets
        # players install and operate their own vanilla loading system.
        for z in range(2, 7):
            a.put(2, 1, z, "rail", {"shape": "north_south", "waterlogged": "false"})
        a.put(2, 1, 1, BRICK)
        a.put(2, 1, 7, BRICK)
        a.put(2, 0, 4, TRIM)
        a.put(3, 0, 4, "yellow_terracotta")
        a.put(4, 1, 4, "barrel", {"facing": "up", "open": "false"})
        a.put(5, 1, 2, "barrel", {"facing": "up", "open": "false"})
        a.put(5, 1, 6, "barrel", {"facing": "up", "open": "false"})
        a.sign(5, 1, 4, ["Loading dock", "Cart by barrel", "仓储区：车桶相邻"])
    elif role == "quarters":
        for x in (1, 5):
            for z in (2, 5):
                a.put(x, 1, z, "spruce_stairs", {"facing": "east" if x == 1 else "west",
                      "half": "bottom", "shape": "straight", "waterlogged": "false"})
                a.put(x, 1, z + 1, "brown_wool")
        a.put(3, 1, 2, "bookshelf")
        a.put(1, 2, 1, "bookshelf")
        a.put(5, 2, 1, "bookshelf")
        a.box((2, 0, 4), (4, 0, 6), "moss_block")
        a.sign(5, 1, 7, ["Living quarters", "失落居住区"])
        a.entity("riftstrata:ruin_scavenger", (3.5, 1.0, 5.5), (3, 1, 5))
    else:
        raise ValueError(role)
    return a


def wing(name,role,north):
    w=Build((9,7,11))
    w.room((0,0,0),(8,6,10))
    # Single centered accepting socket: aligned up, rotates with the wing.
    face,z=("north_up",0) if north else ("south_up",10)
    w.jigsaw(4,1,z,face,name="entry")
    w.put(4,2,z,AIR)
    for x,y,z in ((1,1,2),(7,1,2),(1,1,8),(7,1,8)):
        w.put(x,y,z,LIGHT)
        w.put(x,0,z,TRIM)
    for z in range(1,10):
        w.put(4,0,z,TRIM)
    if role=="rail":
        for z in range(2,9): w.put(2,1,z,"rail",{"shape":"north_south","waterlogged":"false"})
        w.put(2,1,1,"furnace",{"facing":"south","lit":"false"},{"id":T("minecraft:furnace")})
        w.chest(6,1,5,"works")
    if role=="forge":
        for z in range(3,8,2):
            w.put(2,1,z,"redstone_lamp",{"lit":"false"})
            w.put(3,1,z,"lever",{"face":"floor","facing":"north","powered":"false"})
            w.put(6,1,z,"smithing_table")
        w.chest(6,1,2,"works")
    if role=="jail":
        for z in (2,8):
            for y in (1,2,3):
                for x in (1,2,3):
                    w.put(x,y,z,"iron_bars",{"north":"false","south":"false","east":"true","west":"true","waterlogged":"false"})
        w.chest(2,1,5,"works")
    if role=="library":
        for x in (1,7):
            for z in range(2,9):
                for y in (1,2,3): w.put(x,y,z,"bookshelf")
        # Fill the existing desk; only its state and block entity change.
        pages = [
            "返程 1｜轻走\n从来时的门出去，沿羊毛路走；靠近幽匿感测体时潜行。\n\nReturn 1: Leave through the same door. Follow the wool and sneak near sculk sensors.",
            "返程 2｜找井\n循铜饰和灯找羊毛井道，沿梯子回地面。不必先修机器。\n\nReturn 2: Use the copper trim and lights to find the wool-marked ladder. Repairs are optional.",
        ]
        note = {"id":T("minecraft:written_book"), "Count":B(1), "tag":C({
            "title":T("返程笔记 / Return Notes"), "author":T("Waystation Archive"),
            "generation":I(0), "resolved":B(1),
            "pages":L(8,[json.dumps({"text":p},ensure_ascii=False,separators=(",",":")) for p in pages]),
        })}
        w.put(5,1,5,"lectern",{"facing":"west","has_book":"true","powered":"false"},
            {"id":T("minecraft:lectern"),"Book":C(note),"Page":I(0)})
        w.chest(3,1,5)
        if name == "library_reading_nook":
            # Restore the original optional five-cell reading corner. Never
            # overwrite another authored cell or add/change the archive barrel.
            from ancient_reading_nook import append_reading_nook
            append_reading_nook(w, T, I, B, L, C)
    if role=="tomb":
        w.box((1,1,3),(3,1,7),"polished_deepslate")
        for z in (3,5,7):
            w.put(2,2,z,"chiseled_deepslate")
            w.put(1,2,z,"candle",{"candles":"1","lit":"true","waterlogged":"false"})
        w.chest(6,1,5,"tomb")
    if role=="court":
        for z in (2,5,8):
            for x in (1,7):
                w.box((x,1,z),(x,4,z),"polished_deepslate")
                w.put(x,5,z,LIGHT)
        w.put(4,1,8,"chiseled_deepslate")
        w.put(4,2,8,"spruce_stairs",{"facing":"south","half":"bottom","shape":"straight","waterlogged":"false"})
        w.chest(2,1,7,"tomb")
    w.write(name)

def pool(name,names):
    j("worldgen/template_pool/ancient/"+name+".json",
       {"name":"riftstrata:ancient/"+name,"fallback":"minecraft:empty",
        "elements":[{"weight":1,"element":{"element_type":"minecraft:single_pool_element",
          "location":"riftstrata:ancient/"+v,"processors":"minecraft:empty","projection":"rigid"}} for v in names]})

def loot(name,entries):
    pools=[]
    for rolls, items in entries:
        rows=[]
        for item,n,weight in items:
            rows.append({"type":"minecraft:item","name":"minecraft:"+item,"weight":weight,"functions":[
                {"function":"minecraft:set_count","count":n}]})
        pools.append({"rolls":rolls,"entries":rows})
    if name == "tomb":
        # Optional original enchanted-book reward; leave the two old rolls
        # and every existing reward unchanged. Vanilla turns BOOK into a
        # stored-enchantment book; avoid curses and rare treasure enchantments.
        pools.append({"rolls":1,"entries":[
            {"type":"minecraft:empty","weight":4},
            {"type":"minecraft:item","name":"minecraft:book","weight":1,
             "functions":[{"function":"minecraft:enchant_randomly","enchantments":[
                "minecraft:protection","minecraft:unbreaking","minecraft:efficiency",
                "minecraft:feather_falling"
             ]}]}
        ]})
    j("loot_tables/chests/ancient/"+name+".json",with_bonus("ancient/"+name, {"type":"minecraft:chest","pools":pools}))

def watchtower():
    # Detached old survey tower; both entries and deck are accessible with vanilla movement.
    a=Build((7,12,7))
    a.box((0,0,0),(6,0,6),BRICK)
    a.box((0,1,0),(6,11,6),AIR)
    for y in range(1,8):
        for x,z in ((0,0),(0,6),(6,0),(6,6)):
            a.put(x,y,z,BRICK if y%3 else 'chiseled_deepslate')
        for z in (0,6):
            for x in (1,5):
                solid=y<3 or y in (4,7)
                a.put(x,y,z,BRICK if solid else 'spruce_fence',None if solid else {'east':'false','north':'false','south':'false','west':'false','waterlogged':'false'})
        for x in (0,6):
            for z in (1,5):a.put(x,y,z,BRICK)
    for z in (0,6):
        a.box((2,1,z),(3,2,z),AIR)
        a.put(2,0,z,'yellow_wool');a.put(3,0,z,TRIM)
        a.box((2,3,z),(3,3,z),TRIM)
    for x in (0,6):
        for y in range(1,10):a.put(x,y,3,STONE)
    a.box((0,8,0),(6,8,6),TILE)
    for y in range(1,10):a.put(1,y,3,'ladder',{'facing':'east','waterlogged':'false'})
    for x in range(7):
        for z in range(7):
            if x in (0,6) or z in (0,6):
                a.put(x,9,z,'spruce_fence',{'east':str(z in (0,6) and x<6).lower(),'west':str(z in (0,6) and x>0).lower(),'north':str(x in (0,6) and z>0).lower(),'south':str(x in (0,6) and z<6).lower(),'waterlogged':'false'})
    a.put(0,9,3,STONE)
    for x,z in ((0,0),(0,6),(6,0),(6,6)):
        a.put(x,9,z,BRICK);a.put(x,10,z,TRIM);a.put(x,11,z,LIGHT)
    a.put(4,0,3,'yellow_wool')
    # Reuse archive pool including real ordinary map/compass, not a fabricated destination.
    a.chest(5,1,4,'archive')
    prefix="riftstrata.wayfinding.sign.watchtower_"
    a.translated_sign(4,1,2,[prefix+v for v in ("title","wells","wool","records")])
    a.translated_sign(4,9,4,[prefix+v for v in ("waystation","copper","quiet","return")])
    a.put(4,4,3,LIGHT)
    for y in range(5,8):a.put(4,y,3,"chain",{"axis":"y","waterlogged":"false"})
    # A real lower masonry course supports the walking floor one block above
    # the projected terrain. The surface may rise by one block across the
    # footprint without cutting into playable interior space.
    raised=Build((7,13,7))
    raised.box((0,0,0),(6,0,6),STONE)
    for (x,y,z),data in a.blocks.items():
        raised.blocks[x,y+1,z]=data
    raised.write('watchtower')
    pool('watchtower',['watchtower'])
    j('tags/worldgen/biome/has_structure/ancient_watchtower.json',{'replace':False,'values':['minecraft:meadow','minecraft:windswept_hills','minecraft:windswept_gravelly_hills','minecraft:windswept_forest','minecraft:grove','minecraft:stony_peaks','minecraft:jagged_peaks','minecraft:forest','minecraft:birch_forest','minecraft:taiga','minecraft:plains']})
    j('worldgen/structure/ancient_watchtower.json',{'type':'riftstrata:ancient_watchtower','biomes':'#riftstrata:has_structure/ancient_watchtower','step':'surface_structures','spawn_overrides':{},'terrain_adaptation':'none','start_pool':'riftstrata:ancient/watchtower'})
    j('worldgen/structure_set/ancient_watchtowers.json',{'structures':[{'structure':'riftstrata:ancient_watchtower','weight':1}],'placement':{'type':'minecraft:random_spread','spacing':30,'separation':12,'salt':23841027,'exclusion_zone':{'other_set':'minecraft:ancient_cities','chunk_count':8}}})

def mechanical_yard():
    a=Build((5,3,5))
    a.box((0,0,0),(4,0,4),STONE)
    a.box((0,1,0),(4,1,4),TILE)
    a.box((0,2,0),(4,2,4),AIR)
    for z in (0,1,3,4):a.put(2,1,z,TRIM)
    a.put(2,1,2,'redstone_lamp',{'lit':'false'})
    a.put(3,1,2,TRIM)
    a.put(3,2,2,'lever',{'face':'floor','facing':'north','powered':'false'})
    for p in ((0,1,0),(4,1,4)):a.put(*p,LIGHT)
    prefix='riftstrata.wayfinding.sign.mechanical_yard_'
    a.translated_sign(0,2,2,[prefix+x for x in ('switch','night','outward')])
    a.write('mechanical_yard');pool('mechanical_yard',['mechanical_yard'])

def generate():
    watchtower()
    mechanical_yard()
    legacy = outpost()
    legacy.write("waystation") # Stable ID/bytes: old saved Jigsaw children still resolve here.
    railway(legacy).write("waystation_railway")
    for n,r,north in (("rail_station","rail",False),("mechanical_forge","forge",False),("cells","jail",False),
        ("library","library",True),("library_reading_nook","library",True),("tomb","tomb",True),("lower_court","court",True)):
        wing(n,r,north)
    living_railway(legacy).write("waystation_living_railway")
    for role in ("power", "storage", "quarters"):
        name = f"living_{role}"
        living_rail_room(role).write(name)
        pool(name, [name])
    pool("start", ["waystation_living_railway"])
    pool("works",["rail_station","mechanical_forge","cells","facility_warehouse_works"])
    # Retain the reviewed 1:1:1 family distribution while adding the
    # archived reading nook as one third of the library family's candidates.
    city_weights = (("library",2),("tomb",3),("lower_court_cache",3),("library_reading_nook",1))
    j("worldgen/template_pool/ancient/city.json",
       {"name":"riftstrata:ancient/city","fallback":"minecraft:empty",
        "elements":[{"weight":weight,"element":{"element_type":"minecraft:single_pool_element",
         "location":"riftstrata:ancient/"+name,"processors":"minecraft:empty","projection":"rigid"}}
         for name,weight in city_weights]})
    j("tags/worldgen/biome/has_structure/ancient_waystation.json",{"replace":False,
        "values":["minecraft:windswept_hills","minecraft:windswept_gravelly_hills",
                  "minecraft:meadow","minecraft:grove","minecraft:stony_peaks","minecraft:jagged_peaks"]})
    j("worldgen/structure/ancient_waystation.json",{"type":"riftstrata:ancient_waystation",
        "biomes":"#riftstrata:has_structure/ancient_waystation","step":"surface_structures",
        "spawn_overrides":{},"terrain_adaptation":"none","start_pool":"riftstrata:ancient/start"})
    j("worldgen/structure_set/ancient_waystations.json",{"structures":[{"structure":"riftstrata:ancient_waystation","weight":1}],
        "placement":{"type":"minecraft:random_spread","spacing":38,"separation":14,"salt":23841021,
          "exclusion_zone":{"other_set":"minecraft:ancient_cities","chunk_count":8}}})
    loot("supplies",[(1,[("redstone",3,1)]),(1,[("yellow_wool",3,1)]),(1,[("torch",4,1)])])
    loot("archive",[(1,[("compass",1,1)]),(1,[("map",1,1)]),(3,[("book",2,4),("paper",4,4),("iron_ingot",3,3),("lapis_lazuli",4,2),("redstone",4,3)])])
    loot("rail_repair",[(1,[("powered_rail",1,1)]),(1,[("redstone_torch",1,1)]),(1,[("minecart",1,1)])])
    loot("rail_workshop",[(1,[("rail",4,1)]),(1,[("redstone",3,1)]),(1,[("repeater",1,1)])])
    loot("works",[(3,[("iron_ingot",3,4),("redstone",5,4),("copper_ingot",5,3),("piston",1,1),("repeater",1,2)])])
    loot("tomb",[(2,[("amethyst_shard",4,3),("gold_ingot",2,2),("book",2,3),("name_tag",1,1)])])
    j("advancements/ancient_waystation.json",{"criteria":{"arrival":{"trigger":"minecraft:location",
        "conditions":{"player":{"location":{"structure":"riftstrata:ancient_waystation"}}}}},
        "display":{"icon":{"item":"minecraft:compass"},"title":"山下的档案 / The Archive Below",
            "description":"顺着羊毛线索找到地下驿站 / Follow the wool down to a forgotten waystation",
            "frame":"task","show_toast":True,"announce_to_chat":False,"hidden":False},
        "parent":"minecraft:adventure/root"})

# These are committed author-owned inputs, outside this generator's write set.
EXTERNAL_TEMPLATES = {
    "facility_warehouse_works": "61653978271a1b52725b37564caeda83c2ff283ce59927a7a8e488685a834b6d",
    "lower_court_cache": "2c52a58e3ae3521d939455aae23fdcf351183f4b15b86328e48fd937aa773e13",
}


def equivalent(path, old, new):
    if old == new:
        return True
    if old is not None and path.endswith(".nbt"):
        try:
            # Equal raw NBT may have different DEFLATE bytes across zlib builds.
            # Keep the existing compressed representation for saved-template parity.
            return gzip.decompress(old) == gzip.decompress(new)
        except (EOFError, OSError, zlib.error):
            return False
    return False


def main():
    parser = ArgumentParser(description=__doc__)
    parser.add_argument("--write", action="store_true", help="write changed generator-owned assets")
    args = parser.parse_args()
    for name, expected in EXTERNAL_TEMPLATES.items():
        path = ROOT / f"structures/ancient/{name}.nbt"
        try:
            actual = sha256(gzip.decompress(path.read_bytes())).hexdigest()
            if actual != expected:
                raise ValueError("uncompressed NBT does not match the reviewed template")
        except (EOFError, OSError, ValueError, zlib.error) as exc:
            parser.error(f"restore the committed Ancient input {path.name} first: {exc}")

    global _pending
    outputs = {}
    _pending = outputs
    try:
        generate()
    finally:
        _pending = None

    # Archaeology owns the reviewed brushable marker on this generated template.
    # Apply its existing idempotent overlay before comparison so a re-generation
    # cannot silently restore the old air cell or change the released template.
    from generate_crafts_archaeology import overlay, SITES
    key = "ancient/waystation_living_railway"
    asset = "structures/" + key + ".nbt"
    outputs[asset] = gzip.compress(overlay(gzip.decompress(outputs[asset]), key, SITES[key]), mtime=0)

    changes = []
    for path, new in outputs.items():
        dst = ROOT / path
        old = dst.read_bytes() if dst.exists() else None
        if not equivalent(path, old, new):
            changes.append(path)
    if changes and not args.write:
        parser.error("generated asset differs (use --write for intentional edits): " + ", ".join(changes))
    for path in changes:
        write(path, outputs[path])
    print(f"Ancient: {len(outputs)} generator-owned assets; {len(changes)} updated")


if __name__=="__main__":
    main()
