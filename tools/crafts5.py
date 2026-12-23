"""Generate deterministic vendor-free 16 px models, icons, loot, recipes and bilingual fragments for #285."""
import json
import pathlib
import random
import struct
import zlib

ROOT = pathlib.Path(__file__).resolve().parents[1]
RES = ROOT / "src/main/resources"
AS = RES / "assets/riftstrata"
DATA = RES / "data/riftstrata"
SET = {
    "blood_moon_sensor": ("血月感应器", "Blood Moon Sensor",
        "预兆7，升起与深夜15，退潮归零。", "Omen: 7. Rising and peak: 15. Ebb: 0.",
        (87,36,52),(206,76,99),(255,162,146),["daylight_detector","redstone","redstone","spider_eye","copper_ingot","copper_ingot"],1),
    "anomaly_detector": ("异种探测器", "Anomaly Detector",
        "12格内有敌对异种时输出15。", "Outputs 15 when a hostile aberration is within 12 blocks.",
        (46,52,72),(121,101,167),(201,186,250),["sculk_sensor","amethyst_shard","amethyst_shard","bone","bone","copper_ingot","copper_ingot"],1),
    "starlight_lamp": ("星辉灯", "Starlight Lamp",
        "亮度跟随红石信号。", "Light follows the strength of the redstone signal.",
        (30,43,70),(105,155,204),(215,242,255),["redstone_lamp","redstone_lamp","riftstrata:fallen_star","amethyst_shard","amethyst_shard"],2),
    "spirit_bell": ("驱灵钟", "Spirit Bell",
        "信号初起震退近处可见灵体，冷却30秒。", "On power-up, repels visible spirits. Cooldown: 30 s.",
        (72,60,49),(163,128,83),(233,221,173),["bell","riftstrata:holy_salt_bottle","iron_ingot","iron_ingot"],1),
    "rift_sensor": ("裂隙感应器", "Rift Sensor",
        "主世界32格内裂隙门共鸣时输出15。", "Overworld: a resonating gate within 32 blocks gives 15.",
        (37,34,52),(110,77,165),(219,175,255),["comparator","ender_eye","amethyst_shard","amethyst_shard","obsidian","obsidian"],1),
    "miner_beacon_lamp": ("矿工信标灯", "Miner's Beacon",
        "蓝白灯火，可挂可立。", "Blue-white light; hangs or stands like a lantern.",
        (31,49,67),(75,149,182),(209,250,255),["lantern","lantern","lantern","lantern","glow_ink_sac","copper_ingot"],4),
}

def write(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, ensure_ascii=False, indent=2)+"\n",encoding="utf-8")

def open_png(path, pixels):
    def chunk(kind,data):
        return struct.pack(">I",len(data))+kind+data+struct.pack(">I",zlib.crc32(kind+data))
    rows=b"".join(b"\0"+bytes(c for pixel in row for c in pixel) for row in pixels)
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_bytes(b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack(">2I5B",16,16,8,6,0,0,0))
        +chunk(b"IDAT",zlib.compress(rows,9))+chunk(b"IEND",b""))

def surface(base, accent, light, idx, icon=False, power=0):
    rng=random.Random(idx*157+193)
    shape=[]
    for y in range(16):
        row=[]
        for x in range(16):
            frame=x in (0,1,14,15) or y in (0,1,14,15)
            edge=min(x,15-x,y,15-y)
            colors=base
            if frame: colors=tuple(max(0,c-12) for c in base)
            if x in (2,13) or y in (2,13): colors=accent
            if (x,y) in ((3,3),(12,3),(3,12),(12,12)): colors=light
            r=abs(x-7.5)+abs(y-7.5)
            marks=(idx==0 and (abs(r-5)<1 or abs(r-6)<1) and x<=10 or
                   idx==1 and r<5 and (x in (6,9) or y in (6,9)) or
                   idx==2 and (r<3 or (abs(x-7.5)<=.5 or abs(y-7.5)<=.5) and edge>=3) or
                   idx==3 and x in range(5,11) and (y in (4,5,10,11) or x in (5,10) and 5<y<10) or
                   idx==4 and (5<=x<=10 and y in (4,11) or (x,y) in ((4,5),(11,5),(4,10),(11,10))) or
                   idx==5 and 5<=x<=10 and 5<=y<=10)
            if marks: colors=(light if power or idx in (0,5) else accent)
            n=rng.randrange(-7,8)
            if power and idx==2 and marks:
                colors=tuple(round(a+(b-a)*power/15) for a,b in zip(accent,light))
            a=255
            if icon and idx==5 and not (4<=x<=11 and 4<=y<=13 or 6<=x<=9 and 1<=y<=4):
                a=0
            row.append(tuple(max(0,min(255,k+n)) for k in colors)+(a,))
        shape.append(row)
    return shape

def cube(parts, texture):
    faces={d:{"texture":"#main"} for d in ("up","down","north","south","east","west")}
    return {"parent":"minecraft:block/block","textures":{"main":texture,"particle":texture},
        "elements":[{"from":a,"to":b,"faces":faces} for a,b in parts]}

def resource(id):
    return id if ":" in id else "minecraft:"+id

formats = {"zh_cn": {}, "en_us":{}}
for n,(id,(zh,en,zh_tip,en_tip,base,accent,light,ingredients,count)) in enumerate(SET.items()):
    t="riftstrata:block/"+id
    block_model="riftstrata:block/"+id
    open_png(AS/"textures/block"/(id+".png"),surface(base,accent,light,n))
    blockstate={"variants":{"":{"model":block_model}}}
    if id=="blood_moon_sensor":
        model=cube([([1,0,1],[15,3,15]),([2,3,2],[14,6,14])],t)
    elif id=="spirit_bell":
        model=cube([([2,0,2],[14,2,14]),([2,2,6],[4,14,10]),([12,2,6],[14,14,10]),([2,13,6],[14,15,10]),
            ([7,11,7],[9,13,9]),([5,5,5],[11,11,11]),([4,4,4],[12,6,12]),([7,2,7],[9,5,9])],t)
        blockstate={"variants":{"":{"model":block_model}}}
    elif id=="miner_beacon_lamp":
        model=cube([([5,0,5],[11,1,11]),([5,1,5],[11,7,11]),([6,7,6],[10,8,10]),([7,8,7],[9,10,9])],t)
        write(AS/"models/block"/(id+"_hanging.json"),cube([([5,1,5],[11,2,11]),([5,2,5],[11,8,11]),
            ([6,8,6],[10,9,10]),([7,9,7],[9,16,9])],t))
        blockstate={"variants":{"hanging=false":{"model":block_model},"hanging=true":{"model":block_model+"_hanging"}}}
        open_png(AS/"textures/item"/(id+".png"),surface(base,accent,light,n,True))
    else:
        model={"parent":"minecraft:block/cube_all","textures":{"all":t}}
        if id=="starlight_lamp":
            variants={}
            for intensity in range(16):
                suffix="" if intensity==0 else "_"+str(intensity)
                sid=id+suffix
                if intensity:
                    open_png(AS/"textures/block"/(sid+".png"),surface(base,accent,light,n,power=intensity))
                    write(AS/"models/block"/(sid+".json"),{"parent":"minecraft:block/cube_all","textures":{"all":t+suffix}})
                variants[f"level={intensity}"]={"model":block_model+suffix}
            blockstate={"variants":variants}
    write(AS/"models/block"/(id+".json"),model)
    write(AS/"blockstates"/(id+".json"),blockstate)
    if id=="miner_beacon_lamp":
        write(AS/"models/item"/(id+".json"),{"parent":"minecraft:item/generated","textures":{"layer0":"riftstrata:item/"+id}})
    else:
        write(AS/"models/item"/(id+".json"),{"parent":block_model})
    write(DATA/"loot_tables/blocks"/(id+".json"),{"type":"minecraft:block","pools":[{"rolls":1,
       "entries":[{"type":"minecraft:item","name":"riftstrata:"+id}],"conditions":[{"condition":"minecraft:survives_explosion"}]}]})
    write(DATA/"recipes"/(id+".json"),{"type":"minecraft:crafting_shapeless","category":"redstone",
        "ingredients":[{"item":resource(x)} for x in ingredients],"result":{"item":"riftstrata:"+id,"count":count}})
    starter=next((x for x in ingredients if ":" in x),ingredients[0])
    write(DATA/"advancements/crafts5"/(id+".json"),{"criteria":{"materials":{"trigger":"minecraft:inventory_changed",
        "conditions":{"items":[{"items":[resource(starter)]}]}}},"rewards":{"recipes":["riftstrata:"+id]}})
    for locale,name,tip in (("zh_cn",zh,zh_tip),("en_us",en,en_tip)):
        formats[locale].update({"block.riftstrata."+id:name,"tooltip.riftstrata."+id:tip})

for locale, value in formats.items():
    write(ROOT/"art/crafts5"/(locale+".json"),value)
write(DATA/"tags/entity_types"/"crafts_anomalies.json",{"replace":False,"values":[
    "#riftstrata:wild_weapon_awareness",
    *["riftstrata:"+i for i in ("wendigo","wraith","coffin_revenant","werewolf","mimic","night_hag","drowner","shriek_wraith")]]})
