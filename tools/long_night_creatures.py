"""Generate the eight original Long Night creatures. Audio masters are checked in."""
from __future__ import annotations

import argparse
from pathlib import Path

import wildlife_assets as pipeline
from wildlife_assets import Rig, p, r, s, dump

ASSET, DATA = pipeline.ASSET, pipeline.DATA
TOOLS = Path(__file__).with_name("long_night_creatures")
MODELS = {
    "wendigo": ("Wendigo", "温迪戈", "4a4440 a6a38e 261e22 644f41 b18665", 83, "pounce",39, 24, "Boughs strain", "枯枝绷响"),
    "wraith": ("Wraith", "虚灵", "303b48 aec4ce 1a232e 5e697c f0ead7", 197, "veil",30, 22, "Veil parts", "薄幕裂响"),
    "coffin_revenant": ("Coffin Revenant", "棺甲亡灵", "584238 b3976e 252521 70605b b58044", 105, "guard",31, 16, "Coffin plate strikes", "棺板撞响"),
    "werewolf": ("Werewolf", "狼人", "574b44 9e8174 282326 795750 c8aa51", 122, "pounce",33, 17, "Werewolf lunges", "狼爪扑落"),
    "mimic": ("Mimic", "拟声者", "604332 9c7959 29201f 877064 e2b68b", 171, "dig",27, 22, "Mimic rasps", "拟声者哑鸣"),
    "night_hag": ("Night Hag", "夜婆", "3a3d52 92828f 22202d 56546c c4abc0", 230, "bow",29, 28, "Hag spits a curse", "夜婆低咒"),
    "drowner": ("Drowner", "水鬼", "3c5d55 7c9d83 222f30 5f6d7b 99c078", 137, "acid",24, 18, "Water breaks", "浅水翻响"),
    "shriek_wraith": ("Shrieking Revenant", "尖啸亡灵", "494d4e c0b5a0 28272b 615c65 cfaa9c", 262, "veil",31, 30, "A hollow shriek", "空腔尖啸"),
}
ZERO = [0,0,0]
OLD_ASSET = pipeline.ASSET

def rig_for(identifier,palette,h,windup):
    g=Rig(identifier,palette)
    def bone(name, pos, parent): g.joint(name,pos,parent)
    def box(name, origin, extent, material, angle=None): g.box(name,origin,extent,material,angle)
    quadruped=identifier in {"wendigo","werewolf","drowner"}
    floating=identifier=="wraith"
    torso=h//2
    breadth = 10 if identifier=="coffin_revenant" else 8
    bone("root",(0,0,0),None); bone("body",(0,torso,0),"root")
    box("body",(-breadth//2,torso-3,-3),(breadth,h//4,6),0)
    box("body",(-3,torso-1,-4),(6,6,1),2)
    bone("head",(0,h-8,0),"body")
    box("head",(-4,h-9,-3),(8,7,7 if quadruped else 6),1)
    box("head",(-3,h-7,-4),(6,2,1),2)
    for sign,side in ((-1,"l"),(1,"r")):
        box("head",(sign*2-1,h-7,-5),(2,1,1),4)
        shoulder=sign*(breadth//2+1)
        bone("arm_"+side,(shoulder,h-10,0),"body")
        box("arm_"+side,(shoulder-2,torso-2,-2),(4,h-9-torso+2,4),0,(0,0,sign*8))
        bone("hand_"+side,(shoulder,torso-1,0),"arm_"+side)
        box("hand_"+side,(shoulder-1,torso-7,-2),(3,6,4),1)
        for i in range(2):
            box("hand_"+side,(shoulder-1+i*2,torso-8,-2),(1,2,3),4)
        bone("leg_"+side,(sign*2,torso-2,0),"body")
        if not floating:
            box("leg_"+side,(sign*2-1,3,-2),(3,torso-4,4),0)
            box("leg_"+side,(sign*2-1,0,-3),(3,4,5),3)
        else:
            box("leg_"+side,(sign*3-1,5,-2),(3,torso-4,4),3,(0,0,sign*20))
    bone("mark",(0,torso+3,-4),"body")
    if identifier=="wendigo":
        for i,sign in enumerate((-1,1)):
            name=f"antler_{i}"
            bone(name,(sign*4,h-3,0),"head")
            box(name,(sign*4-1,h-4,-1),(2,5,3),1,(0,0,sign*32))
            box(name,(sign*6-1,h-1,-1),(2,3,2),1,(20,0,sign*25))
        box("head",(-2,h-10,-7),(4,5,4),1)
        box("mark",(-2,torso+1,-5),(4,6,2),2)
    elif identifier=="wraith":
        box("mark",(-5,torso-2,-5),(10,7,2),3)
        box("head",(-5,h-9,-3),(1,7,6),3)
        box("head",(4,h-9,-3),(1,7,6),3)
        box("body",(-4,torso+2,3),(8,8,2),2)
    elif identifier=="coffin_revenant":
        box("mark",(-5,torso-5,-6),(10,15,2),3)
        box("mark",(-4,torso+7,-7),(8,4,2),3)
        for dy in (-3,4,9):
            box("mark",(-4,torso+dy,-7),(8,1,1),4)
    elif identifier=="werewolf":
        box("head",(-3,h-10,-8),(6,4,5),0)
        box("head",(-2,h-9,-9),(4,2,1),2)
        box("head",(-4,h-3,-1),(2,4,3),0,(0,0,-14))
        box("head",(2,h-3,-1),(2,4,3),0,(0,0,14))
        box("mark",(-2,torso+4,2),(4,5,5),2)
    elif identifier=="mimic":
        box("mark",(-5,torso-2,-5),(10,10,2),3)
        box("mark",(-2,torso+2,-7),(4,3,2),2)
        for i in range(3):
            box("head",(i*2-3,h-9,-5),(1,2,2),4)
    elif identifier=="night_hag":
        box("head",(-6,h-3,-4),(12,2,9),2)
        box("head",(-3,h-1,-2),(6,3,5),3,(0,0,12))
        box("head",(-1,h-8,-6),(2,3,3),1,(27,0,0))
        box("mark",(-2,torso+4,-6),(4,5,3),3)
    elif identifier=="drowner":
        box("head",(-5,h-9,-2),(2,6,5),3)
        box("head",(3,h-9,-2),(2,6,5),3)
        for i in range(3):
            box("mark",(-3,torso+i*2,-5),(6,1,1),4)
        box("body",(-1,torso+1,2),(2,8,4),2,(-23,0,0))
    else:
        box("head",(-3,h-11,-5),(6,6,2),2)
        box("head",(-2,h-11,-6),(4,4,1),4)
        box("mark",(-4,torso+1,-6),(8,7,2),2)
        for i in range(3):
            box("mark",(-3,torso+1+i*2,-7),(6,1,1),1)
    lean={"wendigo":37,"werewolf":29,"mimic":-14,"night_hag":-20,"drowner":28,"shriek_wraith":-33}.get(identifier,10)
    g.clip("idle",48,(r("body",{0:ZERO,24:[3,0,2],48:ZERO}),r("head",{0:ZERO,24:[-4,9,0],48:ZERO})),True)
    if floating:
        g.clip("walk",22,(p("body",{0:[0,1,0],11:[0,-1,0],22:[0,1,0]}),
                         r("arm_l",{0:[-24,0,-10],11:[-19,0,-14],22:[-24,0,-10]})),True)
    else:
        g.clip("walk",22,tuple(r(f"{limb}_{side}",{0:[amp*sign,0,0],11:[-amp*sign,0,0],22:[amp*sign,0,0]})
                   for limb,amp in (("leg",25),("arm",-19)) for side,sign in (("l",1),("r",-1))),True)
    g.clip("listen",windup,(r("body",{0:ZERO,windup//2:[lean//2,0,0],windup-1:[lean,0,0],windup:[lean,0,0]}),
                         r("head",{0:ZERO,windup//2:[-lean//2,9,0],windup:[-lean//2,0,0]}),
                         r("arm_l",{0:ZERO,windup//2:[-36,0,-17],windup:[-58,0,-18]}),
                         r("arm_r",{0:ZERO,windup//2:[-30,0,17],windup:[-65,0,18]})))
    g.clip("action",18,(r("body",{0:[lean,0,0],5:[lean+15,0,3],18:ZERO}),
                       r("arm_r",{0:[-65,0,18],4:[-107,0,9],18:ZERO}),
                       r("arm_l",{0:[-58,0,-18],5:[-91,0,-8],18:ZERO})))
    g.clip("attack",13,(r("arm_r",{0:[-76,0,8],3:[-96,0,0],13:ZERO}),))
    g.clip("hurt",9,(r("body",{0:ZERO,2:[-14,0,12],9:ZERO}),))
    g.clip("death",19,(r("root",{0:ZERO,8:[-8,0,-25],19:[0,0,-84]}),
                       p("root",{0:ZERO,12:[0,-2,0],19:[0,2,0]})))
    g.save(3.25 if identifier=="wendigo" else 2.7, 2.9)

BIOMES={
 "wendigo":["taiga","snowy_taiga","old_growth_pine_taiga","old_growth_spruce_taiga","grove","dark_forest"],
 "wraith":["dark_forest","swamp","snowy_plains","taiga"],
 "coffin_revenant":["plains","snowy_plains","taiga","meadow","desert","savanna","badlands","wooded_badlands","eroded_badlands"],
 "werewolf":["forest","birch_forest","dark_forest","plains","meadow","taiga"],
 "mimic":["plains","snowy_plains","taiga","meadow","desert","savanna","badlands","wooded_badlands","eroded_badlands"],
 "night_hag":["plains","snowy_plains","taiga","meadow","desert","savanna","swamp","badlands","wooded_badlands","eroded_badlands"],
 "drowner":["river","frozen_river","swamp","mangrove_swamp","beach"],
 "shriek_wraith":["dripstone_caves","lush_caves","deep_dark"],
}

def generate(with_audio=False):
    en,zh,sounds={},{},{}
    for identifier,(english,chinese,palette,frequency,style,height,windup,action_en,action_zh) in MODELS.items():
        rig_for(identifier,palette,height,windup)
        en[f"entity.riftstrata.{identifier}"]=english; zh[f"entity.riftstrata.{identifier}"]=chinese
        for cue,(line_en,line_zh) in {"hurt":(english+" recoils",chinese+"受击"),
                "death":(english+" falls",chinese+"倒下"), "alert":(english+" stirs",chinese+"惊动"),
                "action":(action_en,action_zh)}.items():
            key=f"subtitles.riftstrata.night.{identifier}.{cue}"
            en[key],zh[key]=line_en,line_zh
            sounds[f"night.{identifier}.{cue}"]={"subtitle":key,"sounds":[f"riftstrata:wild/{identifier}/{cue}"]}
            if with_audio: pipeline.audio(identifier,cue,frequency,style)
        item="minecraft:string" if identifier in {"wraith","night_hag","shriek_wraith"} else "minecraft:bone" if identifier in {"wendigo","coffin_revenant"} else "minecraft:rotten_flesh"
        dump(DATA / f"loot_tables/entities/{identifier}.json", {"type":"minecraft:entity","pools":[
            {"rolls":1,"entries":[{"type":"minecraft:item","name":item}],"conditions":[
                {"condition":"minecraft:killed_by_player"},
                {"condition":"minecraft:random_chance_with_looting","chance":.25,"looting_multiplier":.075}]}]})
        dump(DATA / f"forge/biome_modifier/long_night_{identifier}.json",{"type":"forge:add_spawns",
            "biomes":[f"minecraft:{biome}" for biome in BIOMES[identifier]],
            "spawners":{"type":f"riftstrata:{identifier}","weight": 4 if identifier in {"coffin_revenant","mimic","night_hag"} else 2,"minCount":1,"maxCount":1}})
    dump(TOOLS / "en_us.json",en); dump(TOOLS / "zh_cn.json",zh); dump(TOOLS / "sounds.json",sounds)

if __name__=="__main__":
    parser=argparse.ArgumentParser()
    parser.add_argument("--audio",action="store_true")
    generate(parser.parse_args().audio)
