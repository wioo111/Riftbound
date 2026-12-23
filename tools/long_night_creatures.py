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
    "drowner": ("Drowner", "水鬼", "3c5d55 7c9d83 222f30 5f6d7b 99c078", 137, "acid",24, 18, "Drowner swipes", "水鬼挥击"),
    "shriek_wraith": ("Shrieking Revenant", "尖啸亡灵", "494d4e c0b5a0 28272b 615c65 cfaa9c", 262, "veil",31, 30, "A hollow shriek", "空腔尖啸"),
}
ZERO = [0,0,0]

def extra_reactions(identifier):
    """Per-species linked skeletal movements. Keep the original primary contact
    and root trajectories, the original 13/9/19 tick timing, and all telegraphs."""
    def attack(a,b,c): return {0:a,3:b,7:c,13:ZERO}
    def hurt(a,b): return {0:ZERO,2:a,5:b,9:ZERO}
    def death(a,b,c): return {0:ZERO,5:a,11:b,19:c}
    authored = {
        "wendigo": (
            {"body":attack([16,0,0],[25,0,-5],[9,0,2]),"head":attack([-12,0,0],[-19,0,4],[-5,0,0]),
             "arm_l":attack([-45,0,-18],[-79,0,-14],[-23,0,-5]),"leg_l":attack([-12,0,0],[-25,0,0],[5,0,0])},
            {"head":hurt([15,-9,3],[-7,5,0]),"arm_l":hurt([24,0,-16],[-9,0,8]),"arm_r":hurt([19,0,18],[-9,0,-8]),
             "antler_0":hurt([4,0,-6],[-2,0,2]),"antler_1":hurt([4,0,6],[-2,0,-2])},
            {"head":death([8,5,0],[31,12,-8],[38,8,-9]),"arm_l":death([-12,0,-8],[-36,0,-22],[-69,0,-28]),
             "arm_r":death([-9,0,10],[-37,0,17],[-57,0,23]),"leg_l":death([12,0,0],[48,0,0],[67,0,0]),
             "leg_r":death([-12,0,0],[-40,0,0],[-54,0,0]),"antler_0":death([3,0,0],[8,0,-10],[10,0,-12]),
             "antler_1":death([3,0,0],[8,0,10],[10,0,12])}),
        "wraith": (
            {"body":attack([-5,0,3],[9,14,4],[4,5,-3]),"head":attack([0,-10,0],[-4,-19,0],[0,-5,0]),
             "arm_l":attack([-32,15,-14],[-76,22,-16],[-20,8,-5]),"mark":attack([0,0,7],[0,-12,14],[0,-4,5])},
            {"head":hurt([-5,14,7],[3,-5,-2]),"arm_l":hurt([15,0,-34],[-9,0,12]),"arm_r":hurt([9,0,28],[-4,0,-10]),
             "leg_l":hurt([8,0,-9],[-2,0,3]),"leg_r":hurt([5,0,12],[-3,0,-4]),"mark":hurt([0,18,0],[0,-6,0])},
            {"body":death([4,3,7],[17,-9,19],[25,-15,31]),"head":death([4,12,0],[-8,19,-5],[19,24,-11]),
             "arm_l":death([10,0,-12],[36,0,-42],[64,0,-61]),"arm_r":death([12,0,12],[28,0,39],[57,0,58]),
             "leg_l":death([4,0,-8],[17,0,-15],[29,0,-22]),"leg_r":death([3,0,8],[15,0,15],[26,0,24]),
             "mark":death([0,-4,12],[0,-15,22],[0,-26,36])}),
        "coffin_revenant": (
            {"body":attack([3,-8,0],[15,-15,3],[7,-5,0]),"head":attack([0,7,0],[5,10,0],[2,4,0]),
             "arm_l":attack([-33,0,-12],[-58,0,-26],[-25,0,-8]),"mark":attack([0,4,0],[0,9,0],[0,3,0])},
            {"head":hurt([6,-4,0],[-3,2,0]),"arm_l":hurt([-10,0,-20],[5,0,8]),"arm_r":hurt([-9,0,18],[4,0,-7]),
             "hand_l":hurt([15,0,0],[-5,0,0]),"mark":hurt([-8,0,6],[3,0,-2])},
            {"body":death([4,0,0],[21,0,-7],[32,0,-11]),"head":death([8,0,0],[17,0,-5],[29,0,-9]),
             "arm_l":death([7,0,-5],[18,0,-16],[38,0,-28]),"arm_r":death([9,0,8],[26,0,17],[42,0,25]),
             "leg_l":death([-10,0,0],[-32,0,0],[-52,0,0]),"leg_r":death([9,0,0],[21,0,0],[36,0,0]),
             "mark":death([0,0,0],[4,0,-3],[9,0,-6])}),
        "werewolf": (
            {"body":attack([20,0,0],[31,0,6],[12,0,-2]),"head":attack([-8,0,0],[-16,0,-5],[-4,0,0]),
             "arm_l":attack([-48,0,-12],[-89,0,-20],[-30,0,-6]),"leg_r":attack([18,0,0],[35,0,0],[10,0,0])},
            {"head":hurt([13,11,-4],[-5,-4,2]),"arm_l":hurt([28,0,-15],[-12,0,6]),"arm_r":hurt([24,0,17],[-10,0,-6]),
             "leg_l":hurt([-24,0,0],[10,0,0]),"leg_r":hurt([15,0,0],[-6,0,0])},
            {"head":death([13,0,0],[31,-8,-5],[42,-8,-10]),"arm_l":death([-21,0,0],[-54,0,-13],[-72,0,-24]),
             "arm_r":death([-16,0,0],[-45,0,11],[-62,0,20]),"leg_l":death([17,0,0],[43,0,0],[59,0,0]),
             "leg_r":death([12,0,0],[35,0,0],[51,0,0]),"hand_l":death([14,0,0],[32,0,0],[43,0,0])}),
        "mimic": (
            {"body":attack([4,14,0],[17,23,7],[8,8,-4]),"head":attack([8,-21,0],[16,-34,-8],[7,-13,0]),
             "arm_l":attack([-15,0,-21],[-46,0,-28],[-12,0,-8]),"mark":attack([0,16,0],[0,30,0],[0,12,0])},
            {"head":hurt([-12,18,7],[6,-9,-4]),"arm_l":hurt([19,0,-29],[-6,0,11]),"arm_r":hurt([11,0,22],[-5,0,-9]),
             "mark":hurt([11,-10,0],[-4,5,0]),"hand_r":hurt([20,0,0],[-8,0,0])},
            {"head":death([9,18,0],[22,28,-6],[34,35,-16]),"body":death([8,0,0],[17,-12,-10],[27,-16,-19]),
             "arm_l":death([10,0,-9],[33,0,-25],[61,0,-34]),"arm_r":death([-8,0,8],[-28,0,18],[-38,0,29]),
             "leg_l":death([-13,0,0],[-39,0,0],[-56,0,0]),"leg_r":death([9,0,0],[34,0,0],[46,0,0]),
             "mark":death([0,11,0],[15,17,0],[27,22,0])}),
        "night_hag": (
            {"body":attack([8,0,7],[17,-14,12],[6,-4,5]),"head":attack([3,13,0],[11,21,-7],[3,7,0]),
             "arm_l":attack([-53,0,-24],[-84,0,-35],[-27,0,-12]),"hand_l":attack([24,0,0],[39,0,0],[13,0,0])},
            {"head":hurt([17,-11,-7],[-6,4,3]),"arm_l":hurt([12,0,-37],[-7,0,15]),"arm_r":hurt([7,0,33],[-4,0,-12]),
             "hand_l":hurt([24,0,0],[-8,0,0]),"hand_r":hurt([21,0,0],[-6,0,0])},
            {"body":death([10,0,0],[29,0,-7],[47,0,-12]),"head":death([15,0,0],[36,8,-10],[52,7,-15]),
             "arm_l":death([11,0,-11],[46,0,-35],[69,0,-46]),"arm_r":death([9,0,9],[40,0,31],[60,0,43]),
             "leg_l":death([-11,0,0],[-38,0,0],[-59,0,0]),"leg_r":death([-7,0,0],[-32,0,0],[-49,0,0]),
             "hand_l":death([12,0,0],[28,0,0],[42,0,0])}),
        "drowner": (
            {"body":attack([17,0,2],[28,-7,7],[11,0,-3]),"head":attack([-10,0,0],[-15,0,-4],[-3,0,0]),
             "arm_l":attack([-63,0,-10],[-106,0,-12],[-37,0,-4]),"leg_l":attack([12,0,0],[24,0,0],[7,0,0])},
            {"head":hurt([10,10,-5],[-5,-4,2]),"arm_l":hurt([-24,0,-12],[9,0,5]),"arm_r":hurt([-22,0,14],[8,0,-6]),
             "leg_l":hurt([22,0,0],[-7,0,0]),"leg_r":hurt([-17,0,0],[6,0,0])},
            {"body":death([11,0,0],[23,0,-8],[34,0,-15]),"head":death([6,0,0],[19,0,-5],[25,0,-10]),
             "arm_l":death([-17,0,-10],[-55,0,-24],[-78,0,-32]),"arm_r":death([-10,0,8],[-42,0,20],[-66,0,29]),
             "leg_l":death([12,0,0],[31,0,0],[56,0,0]),"leg_r":death([-10,0,0],[-27,0,0],[-44,0,0]),
             "hand_r":death([9,0,0],[22,0,0],[38,0,0])}),
        "shriek_wraith": (
            {"body":attack([-9,0,0],[18,0,10],[3,0,-5]),"head":attack([-17,0,0],[-31,0,2],[-11,0,0]),
             "arm_l":attack([-32,0,-30],[-63,0,-45],[-17,0,-15]),"mark":attack([0,0,-8],[0,0,-17],[0,0,-4])},
            {"head":hurt([-19,11,0],[8,-4,0]),"arm_l":hurt([22,0,-35],[-7,0,12]),"arm_r":hurt([12,0,37],[-4,0,-13]),
             "mark":hurt([9,0,-10],[-4,0,5]),"hand_l":hurt([18,0,0],[-6,0,0])},
            {"body":death([-7,0,0],[15,-9,-10],[31,-13,-23]),"head":death([-14,0,0],[13,18,-9],[38,20,-15]),
             "arm_l":death([7,0,-17],[35,0,-44],[62,0,-57]),"arm_r":death([6,0,14],[27,0,40],[55,0,52]),
             "leg_l":death([3,0,0],[28,0,0],[43,0,0]),"leg_r":death([-4,0,0],[-21,0,0],[-36,0,0]),
             "mark":death([8,0,-8],[21,0,-17],[31,0,-29])}),
    }
    # Compensate the below-floor arc of each newly articulated model without
    # changing the original root rotation or root translation keyframes.
    # Editable model-coordinate offsets keep the fallen legs/torso clear of terrain.
    ground_clearance = {'wendigo': {0: [-0.0, 0.0, 0.0], 4: [0.23, 1.04, -0.07], 8: [0.91, 1.93, -0.27], 12: [1.25, 1.18, -0.11], 15: [0.26, 0.13, -0.01], 19: [4.52, 0.47, 0.0]}, 'wraith': {0: [-0.0, 0.0, 0.0], 4: [-0.0, 0.0, 0.0], 8: [-0.0, 0.0, 0.0], 12: [0.45, 0.42, -0.04], 15: [1.17, 0.61, -0.03], 19: [3.57, 0.37, 0.0]}, 'coffin_revenant': {0: [-0.0, 0.0, 0.0], 4: [0.22, 0.97, -0.07], 8: [0.85, 1.8, -0.25], 12: [1.74, 1.65, -0.15], 15: [0.36, 0.18, -0.01], 19: [5.12, 0.54, 0.0]}, 'werewolf': {0: [-0.0, 0.0, 0.0], 4: [0.25, 1.12, -0.08], 8: [0.98, 2.08, -0.29], 12: [2.02, 1.92, -0.17], 15: [1.19, 0.62, -0.03], 19: [2.73, 0.29, 0.0]}, 'mimic': {0: [-0.0, 0.0, 0.0], 4: [0.22, 0.99, -0.07], 8: [0.77, 1.64, -0.23], 12: [1.02, 0.97, -0.09], 15: [-0.0, 0.0, 0.0], 19: [4.02, 0.42, 0.0]}, 'night_hag': {0: [-0.0, 0.0, 0.0], 4: [0.21, 0.94, -0.07], 8: [0.89, 1.88, -0.26], 12: [1.8, 1.71, -0.15], 15: [0.39, 0.2, -0.01], 19: [4.96, 0.52, 0.0]}, 'drowner': {0: [-0.0, 0.0, 0.0], 4: [0.27, 1.23, -0.09], 8: [0.9, 1.91, -0.27], 12: [1.19, 1.13, -0.1], 15: [0.99, 0.51, -0.03], 19: [4.41, 0.46, 0.0]}, 'shriek_wraith': {0: [-0.0, 0.0, 0.0], 4: [0.21, 0.94, -0.07], 8: [0.92, 1.96, -0.28], 12: [1.54, 1.46, -0.13], 15: [0.04, 0.02, -0.0], 19: [4.14, 0.44, 0.0]}}
    attack_tracks, hurt_tracks, death_tracks = tuple(tuple(r(bone,frames) for bone,frames in tracks.items())
                                                   for tracks in authored[identifier])
    return attack_tracks, hurt_tracks, (*death_tracks, p("body",ground_clearance[identifier]))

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
    attack_extra, hurt_extra, death_extra = extra_reactions(identifier)
    g.clip("attack",13,(r("arm_r",{0:[-76,0,8],3:[-96,0,0],13:ZERO}), *attack_extra))
    g.clip("hurt",9,(r("body",{0:ZERO,2:[-14,0,12],9:ZERO}), *hurt_extra))
    g.clip("death",19,(r("root",{0:ZERO,8:[-8,0,-25],19:[0,0,-84]}),
                       p("root",{0:ZERO,12:[0,-2,0],19:[0,2,0]}), *death_extra))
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
