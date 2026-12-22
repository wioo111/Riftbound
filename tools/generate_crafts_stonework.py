"""Generate #283's native stonework assets. Run after upstream template generators."""
import argparse
import gzip
import io
import json
from pathlib import Path
import random
import struct

from PIL import Image, ImageDraw
from crafts_stonework_veins import apply

ROOT = Path(__file__).resolve().parents[1]
DATA = ROOT / "src/main/resources/data/riftstrata"
ASSET = ROOT / "src/main/resources/assets/riftstrata"
NS = "riftstrata:"
FAMILIES = (
    ("frost_rock", "Frost Rock", "霜岩", (133, 165, 178), "雪花", "Snowflake", "冰封神庙可见霜岩。", "Found in ice temples.",
     {"minecraft:stone":4,"minecraft:ice":2,"minecraft:snow_block":2}),
    ("corruption_rock", "Corruption Rock", "腐化岩", (83, 67, 105), "环蛇", "Coiled Serpent", "腐化裂谷露出的暗岩。", "Exposed in corruption ravines.",
     {"minecraft:deepslate":6,"minecraft:rotten_flesh":1,NS+"shadow_scale":1}),
    ("crimson_rock", "Crimson Rock", "猩红岩", (139, 72, 68), "脉纹", "Veined", "猩红巢域露出的赤岩。", "Exposed in crimson nests.",
     {"minecraft:red_terracotta":4,"minecraft:deepslate":3,"minecraft:redstone":1}),
    ("abyss_rock", "Abyss Rock", "深渊岩", (45, 94, 101), "海浪", "Wave", "深海海沟壁上可见。", "Found on deep-sea trench walls.",
     {"minecraft:deepslate":4,"minecraft:prismarine":2,NS+"rock_shell_fragment":2}),
)

def dump(obj):
    return (json.dumps(obj, indent=2, ensure_ascii=False) + "\n").encode()

def model(parent, texture=None):
    obj = {"parent": parent}
    if texture:
        obj["textures"] = {"all": texture}
    return obj

def texture(base, color, style):
    image = Image.new("RGB", (16,16))
    rand = random.Random(base+style)
    def shade(delta):
        return tuple(max(0,min(255,c+delta)) for c in color)
    for y in range(16):
        for x in range(16):
            seams = (y in [0,7,8,15] or (x+(4 if y>=8 else 0))%8 in [0,7]) if style=="bricks" else False
            distress = rand.randint(-15,16) if style == "raw" else rand.randint(-6,7)
            delta = (-20 if seams else 3) + distress
            if style=="raw" and (x+2*y)%11==0: delta+=13
            if style in ("polished","chiseled") and (x in (0,15) or y in (0,15)): delta-=17
            image.putpixel((x,y),shade(delta))
    d=ImageDraw.Draw(image)
    if style=="chiseled":
        def line(coords):
            d.line([(x+1,y+1) for x,y in coords], fill=shade(-28))
            d.line(coords, fill=shade(32))
        if base=="frost_rock":
            for p in [[(7,3),(7,12)],[(3,5),(11,10)],[(3,10),(11,5)],[(5,3),(7,5),(9,3)],[(5,12),(7,10),(9,12)]]: line(p)
        elif base=="corruption_rock":
            line([(11,5),(8,3),(5,3),(3,5),(3,10),(6,12),(10,12),(12,10),(12,7),(10,6),(7,6),(6,8),(8,9)])
            d.point((11,5),fill=shade(56))
        elif base=="crimson_rock":
            for p in [[(3,12),(6,9),(7,6),(10,3),(12,3)],[(6,9),(9,9),(12,6)],[(7,6),(5,4),(4,3)],[(9,9),(10,12),(12,13)]]: line(p)
        else:
            for y in (4,9): line([(2,y+2),(5,y),(7,y),(10,y+2),(12,y+2),(13,y+1)])
    b=io.BytesIO(); image.save(b,format="PNG"); return b.getvalue()

def stairs(ids):
    result={}
    shapes=("straight","inner_left","inner_right","outer_left","outer_right")
    for face, direction in {"east":0,"south":90,"west":180,"north":270}.items():
        for half in ("bottom","top"):
            for shape in shapes:
                turn=direction
                if shape.endswith("left"): turn-=90
                if shape!="straight" and half=="top": turn+=90
                suffix=shape.split("_")[0] if shape!="straight" else None
                cfg={"model":ids+("_"+suffix if suffix else "")}
                if half=="top": cfg["x"]=180
                if turn%360: cfg["y"]=turn%360
                if turn%360 or half=="top": cfg["uvlock"]=True
                result[f"facing={face},half={half},shape={shape}"]=cfg
    return {"variants":result}

def wall(ids):
    parts=[{"when":{"up":"true"},"apply":{"model":ids+"_post"}}]
    for side, deg in (("north",0),("east",90),("south",180),("west",270)):
        for height, suffix in (("low","side"),("tall","side_tall")):
            apply={"model":ids+"_"+suffix,"uvlock":True}
            if deg: apply["y"]=deg
            parts.append({"when":{side:height},"apply":apply})
    return {"multipart":parts}

def loot(which, slab):
    pool={"rolls":1,"conditions":[{"condition":"minecraft:survives_explosion"}],
          "entries":[{"type":"minecraft:item","name":NS+which}]}
    if slab:
        pool["conditions"]=[]
        pool["entries"][0]["functions"]=[
            {"function":"minecraft:set_count","count":2,"conditions":[
                {"condition":"minecraft:block_state_property","block":NS+which,"properties":{"type":"double"}}]},
            {"function":"minecraft:explosion_decay"}]
    return {"type":"minecraft:block","pools":[pool]}

def build():
    out={}
    def j(p,v):out[p]=dump(v)
    lang={"en_us":{},"zh_cn":{}}
    en,zh=lang.values()
    pre="tooltip.riftstrata.stonework."
    en.update({pre+"polished":"Cut at a stonecutter to carve a motif.",pre+"finished":"A building stone."})
    zh.update({pre+"polished":"可在切石机雕出纹样。",pre+"finished":"可用来砌筑。"})
    for i,(base,name,cn,color,mark,mark_en,cn_hint,en_hint,material) in enumerate(FAMILIES):
        polished,brick,stair,slab,wall_id,carved = ("polished_"+base,base+"_bricks",base+"_brick_stairs",base+"_brick_slab",base+"_brick_wall","chiseled_"+base)
        ids=(base,polished,brick,stair,slab,wall_id,carved)
        for mid,en_name,cn_name in zip(ids,(name,"Polished "+name,name+" Bricks",name+" Brick Stairs",name+" Brick Slab",name+" Brick Wall",mark_en+" "+name),
                                           (cn,"磨制"+cn,cn+"砖",cn+"砖楼梯",cn+"砖台阶",cn+"砖墙",mark+"雕"+cn)):
            k="block.riftstrata."+mid
            en[k]=en_name; zh[k]=cn_name
            j(DATA/f"loot_tables/blocks/{mid}.json",loot(mid,mid==slab))
        en[pre+base+".source"]=en_hint; zh[pre+base+".source"]=cn_hint
        for mid,style in ((base,"raw"),(polished,"polished"),(brick,"bricks"),(carved,"chiseled")):
            tex=f"{NS}block/{mid}"
            out[ASSET/f"textures/block/{mid}.png"]=texture(base,color,style)
            j(ASSET/f"models/block/{mid}.json",model("minecraft:block/cube_all",tex))
            j(ASSET/f"blockstates/{mid}.json",{"variants":{"":{"model":tex}}})
        src=NS+"block/"+brick
        for mid,parts,tex_key in (
            (stair,{"":"stairs","_inner":"inner_stairs","_outer":"outer_stairs"}, ("bottom","top","side")),
            (slab,{"":"slab","_top":"slab_top"}, ("bottom","top","side")),
            (wall_id,{"_post":"template_wall_post","_side":"template_wall_side","_side_tall":"template_wall_side_tall","_inventory":"wall_inventory"},("wall",))):
            for suffix,parent in parts.items():
                j(ASSET/f"models/block/{mid}{suffix}.json",{"parent":"minecraft:block/"+parent,"textures":dict.fromkeys(tex_key,src)})
        stairs_id,slab_id,wall_model = (NS+"block/"+x for x in (stair,slab,wall_id))
        j(ASSET/f"blockstates/{stair}.json",stairs(stairs_id))
        j(ASSET/f"blockstates/{slab}.json",{"variants":{"type=bottom":{"model":slab_id},"type=top":{"model":slab_id+"_top"},"type=double":{"model":src}}})
        j(ASSET/f"blockstates/{wall_id}.json",wall(wall_model))
        for mid in ids:
            j(ASSET/f"models/item/{mid}.json",model(NS+"block/"+mid+("_inventory" if mid==wall_id else "")))
        recipes=[(42+i,base, {"type":"minecraft:crafting_shapeless","category":"building",
                   "ingredients":[{"item":k} for k,n in material.items() for _ in range(n)],"result":{"item":NS+base,"count":8}},next(reversed(material))),
                 (50+i,polished,{"type":"minecraft:smelting","category":"blocks","ingredient":{"item":NS+base},
                  "result":NS+polished,"experience":0.1,"cookingtime":200},NS+base)]
        for offset,product in enumerate((brick,stair,slab,wall_id,carved)):
            ingredient=NS+(polished if product==carved else base)
            recipes.append((88+i*5+offset,product,{"type":"minecraft:stonecutting","ingredient":{"item":ingredient},"result":NS+product,"count":2 if product==slab else 1},ingredient))
        for num,product,recipe,unlock in recipes:
            rid=f"crafts/stonework/{num:03d}_{product}"
            j(DATA/f"recipes/{rid}.json",recipe)
            j(DATA/f"advancements/recipes/{rid}.json",{"parent":"minecraft:recipes/root","criteria":{
                "has_input":{"trigger":"minecraft:inventory_changed","conditions":{"items":[{"items":[unlock]}]}},
                "has_the_recipe":{"trigger":"minecraft:recipe_unlocked","conditions":{"recipe":NS+rid}}},
                "requirements":[["has_input","has_the_recipe"]],"rewards":{"recipes":[NS+rid]},"sends_telemetry_event":False})
    mineable_path=ROOT/"src/main/resources/data/minecraft/tags/blocks/mineable/pickaxe.json"
    mineable=json.loads(mineable_path.read_text())
    for f,*_ in FAMILIES:
        for block_id in (f, "polished_"+f, f+"_bricks", f+"_brick_stairs", f+"_brick_slab", f+"_brick_wall", "chiseled_"+f):
            if NS+block_id not in mineable["values"]: mineable["values"].append(NS+block_id)
    j(mineable_path,mineable)
    walls_path=ROOT/"src/main/resources/data/minecraft/tags/blocks/walls.json"
    wall_tag=json.loads(walls_path.read_text()) if walls_path.exists() else {"replace":False,"values":[]}
    for f,*_ in FAMILIES:
        value=NS+f+"_brick_wall"
        if value not in wall_tag["values"]: wall_tag["values"].append(value)
    j(walls_path,wall_tag)
    j(ROOT/"tools/crafts_stonework_lang.json",lang)
    return out

def main():
    parser=argparse.ArgumentParser()
    parser.add_argument("--check",action="store_true")
    args=parser.parse_args()
    for path, data in build().items():
        if args.check:
            assert path.read_bytes()==data, path
        else:
            path.parent.mkdir(parents=True,exist_ok=True)
            path.write_bytes(data)
    count=apply(DATA/"structures",args.check)
    print(f"#283: {len(build())} data/model/texture outputs; {count} locked natural vein positions")

if __name__=="__main__":
    main()
