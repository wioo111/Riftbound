"""#259: ordinary one-time vanilla display remnants in the actual hunter arm only."""
from struct import pack
import gzip,io
import wild_dungeon_loot as loot
# (explicit AIR slot, support, vanilla outward hanging direction, item, damage).
PROPS=(((8,9,15),(8,9,14),3,"minecraft:arrow",None),
       ((8,9,9),(8,9,10),2,"minecraft:shield",335))
PROC="riftstrata:long_night/frame_anchor" # processor LIST resource, not the registered processor TYPE
MARK='RiftstrataHunterProp'
def iv(v):return int.from_bytes(v,"big",signed=True)
def coords(values):return tuple(map(iv,values))
def actual_id(entry):return entry["nbt"][1]["id"][1]
def byte_tag(name,value):return b"\x01"+loot.btext(name)+pack(">b",value)
def int_tag(name,value):return b"\x03"+loot.btext(name)+pack(">i",value)
def record(slot,face,item,damage):
    x,y,z=slot
    # StructureTemplate transforms blockPos and pos; the existing processor
    # repairs TileXYZ before vanilla transforms the item frame's direction.
    center=(x+.5,y+.5,z+(.03125 if face==3 else .96875))
    stack=loot.string_tag("id",item)+byte_tag("Count",1)
    if damage is not None:stack+=b"\x0a"+loot.btext("tag")+int_tag("Damage",damage)+b"\x00"
    return (b"\x09"+loot.btext("pos")+pack(">Biddd",6,3,*center)
            +b"\x09"+loot.btext("blockPos")+pack(">Biiii",3,3,*slot)
            +b"\x0a"+loot.btext("nbt")+loot.string_tag("id","minecraft:item_frame")
            +byte_tag("Facing",face)+int_tag("TileX",x)+int_tag("TileY",y)+int_tag("TileZ",z)
            +byte_tag(MARK,1)+b"\x0a"+loot.btext("Item")+stack+b"\x00\x00\x00")
def check_prop(entry,spec):
    slot,support,face,item,damage=spec
    n=entry["nbt"][1];stack=n["Item"][1]
    assert set(n)=={"id","Facing","TileX","TileY","TileZ",MARK,"Item"}
    assert actual_id(entry)=="minecraft:item_frame" and coords(entry["blockPos"][1])==slot
    assert tuple(iv(n[key][1]) for key in ("TileX","TileY","TileZ"))==slot and iv(n["Facing"][1])==face and iv(n[MARK][1])==1
    assert stack["id"][1]==item and iv(stack["Count"][1])==1
    assert set(stack)==({"id","Count"} if damage is None else {"id","Count","tag"})
    if damage is not None:assert set(stack["tag"][1])=={"Damage"} and iv(stack["tag"][1]["Damage"][1])==damage
    assert "Fixed" not in n and "Invulnerable" not in n and "ItemDropChance" not in n
def split_actors(root,expected,props):
    actors=root["entities"][1];wanted=[("riftstrata:"+name,pos) for name,pos in expected]
    assert [(actual_id(v),coords(v["blockPos"][1])) for v in actors[:len(wanted)]]==wanted
    assert len(actors)==len(wanted)+(len(PROPS) if props else 0)
    if props:
        for row,spec in zip(actors[len(wanted):],PROPS):check_prop(row,spec)
    return actors
def geometry(root):
    pal=[v["Name"][1] for v in root["palette"][1]]
    layout={coords(v["pos"][1]):pal[iv(v["state"][1])] for v in root["blocks"][1]}
    for slot,support,face,item,damage in PROPS:
        assert layout[slot]=="minecraft:air" and layout[support]=="minecraft:dark_oak_planks"
        assert slot[1]==support[1]==9
        assert (slot[0]-support[0],slot[2]-support[2])==((0,1) if face==3 else (0,-1))
    assert layout[(5,8,10)]=="minecraft:air" and layout[(5,7,10)]=="minecraft:dark_oak_planks"
    # From the street and the northern bell route, the two original authored
    # wall surfaces are in front; the two existing footpaths stay air.
    assert all(layout[x,y,z]=="minecraft:air" for x,z in ((7,15),(7,16),(7,17),(7,18),(7,9),(8,9)) for y in (8,9))
def install(data,wanted):
    raw=gzip.decompress(data);root=loot.parse_spans(raw);geometry(root)
    kind,actors,start,end=root["entities"]
    assert kind==9
    if len(actors)==len(wanted)+len(PROPS):
        split_actors(root,wanted,True);return data
    split_actors(root,wanted,False)
    header=b"\x09"+loot.btext("entities")+pack(">Bi",10,len(actors))
    assert raw[start:start+len(header)]==header
    newheader=b"\x09"+loot.btext("entities")+pack(">Bi",10,len(actors)+len(PROPS))
    new=raw[:start]+newheader+raw[start+len(header):end]+b"".join(record(p,f,i,d) for p,_,f,i,d in PROPS)+raw[end:]
    parsed=loot.parse_spans(new);split_actors(parsed,wanted,True);geometry(parsed)
    assert all(root[k][1]==parsed[k][1] for k in root if k!="entities")
    assert parsed["entities"][1][:len(actors)]==actors
    fp=io.BytesIO()
    with gzip.GzipFile(fileobj=fp,mode="wb",filename="",mtime=0) as gz:gz.write(new)
    return fp.getvalue()
