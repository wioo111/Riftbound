"""Original authored Riftstrata wildlife rigs, box UVs, clips and sound sources.

Run python tools/wildlife_assets.py; --audio renders authored waveforms into Vorbis
with ffmpeg. Main package regeneration can import generate(), which leaves
committed Oggs intact and writes disjoint locale/sound fragments for Integration.
"""
from __future__ import annotations

import argparse
import array
import json
import math
from pathlib import Path
import random
import subprocess
import sys
import tempfile
import wave

from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
ASSET = ROOT / "src/main/resources/assets/riftstrata"
DATA = ROOT / "src/main/resources/data/riftstrata"
TOOLS = ROOT / "tools/wildlife"
ART = ROOT / "art/wildlife"
N = 128

# Per-material palette: cloth hide, lit trim, deepest seam, kit, hot or spectral.
MODELS = {
    "silent_miner": ("Silent Miner", "缄默矿工", "50504b a49060 2b2826 5b4634 82aab8", 137, "dig"),
    "bell_keeper": ("Bell Keeper", "吊钟看守", "60402e ae9051 26232b 7b6531 d5ac55 456e58", 179, "bell"),
    "iron_mask_prisoner": ("Iron-Masked Prisoner", "铁面囚徒", "51483d 79808a 272628 73513b a32927", 111, "guard"),
    "ash_feather_hunter": ("Ash-Feather Hunter", "灰羽猎手", "575862 a9a0a0 302e35 74533f ce8955", 218, "bow"),
    "acid_beetle": ("Acid Beetle", "腐囊巨虫", "66733a a9a444 323d2d 504431 c0d64b", 91, "acid"),
    "stele_bearer": ("Stele Bearer", "负碑者", "596154 939984 282c29 575247 9e8052", 82, "stele"),
    "lampless_watchman": ("Lampless Watchman", "无灯巡夜人", "414c51 79919c 24292b 533d35 f4bf60", 196, "lamp"),
    "bone_stitcher": ("Bone Stitcher", "缝骨兽", "817d70 b1a98b 363435 4a3b34 b16150", 153, "pounce"),
    "red_clad_ghost": ("Red-Clad Ghost", "红衣幽魂", "762e38 b65e65 351e29 523045 e1bcac", 252, "veil"),
    "corpse_dog": ("Corpse Dog", "食尸犬", "514049 78605d 2a2532 59413c b8ae77", 108, "sniff"),
}

SUBS = {
    "hurt": ("%s recoils", "%s受击"),
    "death": ("%s falls", "%s倒下"),
    "alert": ("%s stirs", "%s警觉"),
    "action": ("%s moves", "%s行动"),
}
ACTION_SUBS = {
    "silent_miner": ("Pick strikes stone", "镐击岩石"),
    "bell_keeper": ("Bronze clatters", "铜铃作响"),
    "iron_mask_prisoner": ("Iron mask clangs", "铁面铿响"),
    "ash_feather_hunter": ("Crossbow snaps", "弩弦迸响"),
    "acid_beetle": ("Acid hisses", "酸液嘶响"),
    "stele_bearer": ("Stone plate knocks", "石碑闷响"),
    "lampless_watchman": ("Empty lantern rattles", "空灯晃响"),
    "bone_stitcher": ("Loose bones knock", "骨节碰响"),
    "red_clad_ghost": ("Cloth whispers", "衣袍窸窣"),
    "corpse_dog": ("Corpse dog sniffs", "食尸犬嗅闻"),
}


def dump(path: Path, payload) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(payload, ensure_ascii=False, indent=2) + "\n", encoding="utf8")


class Rig:
    def __init__(self, identifier, palette):
        self.id = identifier
        self.palette = [tuple(bytes.fromhex(c)) for c in palette.split()]
        self.skin = Image.new("RGBA", (N, N))
        self.rng = random.Random(identifier)
        self.shelf = [0, 0, 0]
        self.bones: dict[str, dict] = {}
        self.clips = {}

    def joint(self, name, pivot, parent=None):
        self.bones[name] = {"name": name, "pivot": list(pivot), "cubes": []}
        if parent:
            self.bones[name]["parent"] = parent

    def box(self, name, corner, size, mat, rot=None):
        x, y, height = self.shelf
        w, h, d = size
        stride, rows = 2 * (w + d), h + d
        if x + stride >= N:
            x, y, height = 0, y + height + 1, 0
        assert y + rows < N, (self.id, name, y, rows)
        material = self.palette[mat]
        faces = ((d, 0, w, d, 18), (d + w, 0, w, d, -27), (0, d, d, h, -12),
                 (d, d, w, h, 1), (d + w, d, d, h, -7), (2 * d + w, d, w, h, -6))
        for a, b, fw, fh, ambient in faces:
            for j in range(fh):
                for i in range(fw):
                    edge = 11 if j == 0 or i == 0 else -14 if j == fh - 1 else 0
                    if mat in (0, 2):
                        motif = -10 if (j * 3 + i) % 11 == 0 else (6 if (j // 2 + i // 3) % 5 == 0 else 0)
                    elif mat == 3:
                        motif = 19 if j % 4 == 0 else -11 if j % 4 == 1 else 0
                    else:
                        motif = 19 if i in (0, fw // 2) else 0
                    v = ambient + edge + motif + self.rng.randrange(-7, 8)
                    self.skin.putpixel((x+a+i, y+b+j), (*[max(0, min(255, k + v)) for k in material], 255))
        self.shelf[:] = [x + stride + 1, y, max(rows, height)]
        cube = {"origin": list(corner), "size": list(size), "uv": [x, y]}
        if rot:
            cube["pivot"] = self.bones[name]["pivot"]
            cube["rotation"] = list(rot)
        self.bones[name]["cubes"].append(cube)

    def clip(self, name, ticks, tracks, loop=False):
        bones = {}
        for bone, channel, frames in tracks:
            assert bone in self.bones and max(frames) <= ticks
            bones.setdefault(bone, {})[channel] = {str(t / 20): value for t, value in sorted(frames.items())}
        self.clips[name] = {"loop": loop, "animation_length": ticks/20, "bones": bones}

    def save(self, height, width):
        dump(ASSET / f"geo/{self.id}.geo.json", {"format_version": "1.12.0", "minecraft:geometry": [{
            "description": {"identifier": f"geometry.{self.id}", "texture_width": N, "texture_height": N,
                            "visible_bounds_width": width, "visible_bounds_height": height,
                            "visible_bounds_offset": [0, height * .43, 0]},
            "bones": list(self.bones.values())}]})
        dump(ASSET / f"animations/{self.id}.animation.json",
             {"format_version": "1.8.0", "animations": self.clips})
        self.skin.save(ASSET / f"textures/entity/{self.id}.png", optimize=False)


def r(bone, frames):
    return bone, "rotation", frames


def p(bone, frames):
    return bone, "position", frames


def s(bone, frames):
    return bone, "scale", frames


ZERO = [0, 0, 0]


def walker(rig: Rig, height: int, broad: int, style: str):
    if style == "bell":
        bell_keeper_rig(rig)
        return
    j, b = rig.joint, rig.box
    hips = height // 2 - 2
    shoulder = height - 8
    j("root", [0, 0, 0])
    j("body", [0, hips, 0], "root")
    j("head", [0, shoulder, 0], "body")
    j("arm_l", [broad / 2 + 1, shoulder - 1, 0], "body")
    j("arm_r", [-broad / 2 - 1, shoulder - 1, 0], "body")
    j("leg_l", [broad / 4, hips, 0], "root")
    j("leg_r", [-broad / 4, hips, 0], "root")
    b("body", (-broad / 2, hips, -2), (broad, shoulder - hips, 5), 0)
    b("body", (-broad / 2, hips, -3), (broad, 2, 1), 3)
    b("head", (-3, shoulder, -3), (6, 6, 6), 2 if style == "veil" else 0)
    for side, x, sign in (("l", broad / 2, 1), ("r", -broad / 2 - 3, -1)):
        b("arm_" + side, (x, shoulder-8, -2), (3, 7, 4), 0)
        b("arm_" + side, (x, shoulder-10, -2), (3, 3, 3), 1)
        for leg, lx in ((side, 0 if side == "l" else -4),):
            b("leg_" + leg, (lx, 2, -2), (4, hips-1, 4), 2)
            b("leg_" + leg, (lx, 0, -3), (4, 3, 5), 3)
    if style == "dig":
        b("head", (-4, height-3, -4), (8, 2, 8), 1)
        b("head", (-2, height-4, -5), (4, 3, 2), 3)
        b("head", (-1, height-3, -5.5), (2, 1, 1), 4)
        b("body", (-3, hips+3, 3), (6, 7, 3), 3)
        j("kit", [broad/2+1, shoulder-8, -2], "arm_l")
        b("kit", (broad/2+1, shoulder-15, -2), (2, 14, 2), 3, (0, 0, 18))
        b("kit", (broad/2-1, shoulder-4, -3), (9, 2, 2), 1, (0, 0, -12))
        b("kit", (broad/2+6, shoulder-6, -3), (2, 4, 2), 1, (0, 0, 20))
    elif style == "guard":
        b("head", (-3, shoulder, -5), (6, 6, 2), 1)
        b("head", (-2, shoulder+3, -6), (4, 1, 1), 2)
        b("head", (-1, shoulder, -6), (2, 3, 1), 3)
        b("body", (-broad/2, hips+1, -4), (broad, 5, 2), 3)
        for x in (-5, 3):
            b("body", (x, shoulder-5, -4), (2, 8, 1), 1)
        b("leg_r", (-5, 2, -3), (6, 2, 6), 1)
    elif style == "bow":
        b("head", (-4, shoulder+4, -4), (8, 3, 8), 0)
        b("head", (-2, shoulder+1, -5), (4, 2, 3), 1)
        for x, angle in ((-5, -22), (2, 22)):
            b("body", (x, hips+1, 3), (3, 14, 2), 1, (10, 0, angle))
        j("kit", [broad/2+1, shoulder-8, -2], "arm_l")
        b("kit", (broad/2-1, shoulder-11, -7), (4, 4, 10), 3)
        b("kit", (broad/2-5, shoulder-10, -7), (12, 2, 3), 1)
        b("kit", (broad/2, shoulder-9, -11), (1, 1, 9), 4)
    elif style == "stele":
        b("head", (-4, shoulder+3, -4), (8, 4, 8), 1)
        j("kit", [4, hips+5, 0], "body")
        b("kit", (3, hips-4, -2), (8, 20, 4), 1, (4, -20, -16))
        b("kit", (4, hips+1, -3), (5, 14, 1), 2, (4, -20, -16))
        b("kit", (6, hips+4, -4), (2, 6, 1), 4, (4, -20, -16))
        b("arm_r", (-broad/2-4, shoulder-7, -3), (3, 5, 1), 3)
    elif style == "lamp":
        b("head", (-4, shoulder-1, -4), (8, 8, 8), 0)
        b("head", (-3, shoulder+1, -5), (6, 3, 1), 2)
        b("body", (-4, hips-7, 2), (8, 18, 3), 2)
        j("kit", [broad/2+1, shoulder-9, -2], "arm_l")
        b("kit", (broad/2-1, shoulder-13, -4), (4, 6, 4), 2)
        b("kit", (broad/2-2, shoulder-14, -5), (6, 2, 6), 1)
        b("kit", (broad/2-2, shoulder-8, -5), (6, 2, 6), 1)
    elif style == "veil":
        b("head", (-4, shoulder-1, -4), (8, 8, 7), 0)
        b("head", (-2, shoulder+2, -4.5), (1, 1, 1), 4)
        b("head", (1, shoulder+2, -4.5), (1, 1, 1), 4)
        j("kit", [0, hips, 1], "body")
        b("kit", (-4, 4, -3), (8, 12, 6), 0)
        b("kit", (-4, 1, 2), (3, 8, 2), 0, (6, 0, 15))
        b("kit", (1, 2, 2), (3, 7, 2), 0, (-5, 0, -18))
        b("arm_l", (broad/2, shoulder-9, -4), (4, 8, 6), 0)
        b("arm_r", (-broad/2-4, shoulder-9, -4), (4, 8, 6), 0)
    rig.clip("idle", 50, (r("body", {0: ZERO, 25: [2,0,0], 50: ZERO}),
                         r("head", {0: [3,-4,0], 25: [-2,3,2], 50: [3,-4,0]})), True)
    arm_swing = 21 if style in {"stele", "guard"} else 35
    for name, amp in (("walk", arm_swing),):
        rig.clip(name, 22, (r("leg_l", {0:[amp,0,0],11:[-amp,0,0],22:[amp,0,0]}),
                            r("leg_r", {0:[-amp,0,0],11:[amp,0,0],22:[-amp,0,0]}),
                            r("arm_l", {0:[-amp/2,0,0],11:[amp/2,0,0],22:[-amp/2,0,0]}),
                            r("arm_r", {0:[amp/2,0,0],11:[-amp/2,0,0],22:[amp/2,0,0]}),
                            p("body", {0:ZERO,6:[0,.9,0],11:ZERO,16:[0,.9,0],22:ZERO})), True)
    rig.clip("listen", 13, (r("head", {0:ZERO,4:[-12,16,4],9:[-8,8,0],13:ZERO}),
                            r("arm_l", {0:ZERO,4:[13,-8,0],13:ZERO})))
    rig.clip("hurt", 9, (r("body", {0:ZERO,2:[-13,8,10],9:ZERO}),))
    rig.clip("death", 19, (r("root", {0:ZERO,6:[10,0,10],19:[0,0,84]}),
                          p("root", {0:ZERO,19:[0,-4,0]})))
    strike = -82 if style in {"dig","bow","bell"} else -49
    rig.clip("attack", 16, (r("arm_l", {0:ZERO,5:[strike,0,-14],8:[-28,0,12],16:ZERO}),
                            r("body", {0:ZERO,5:[-10,15,0],8:[13,-19,0],16:ZERO})))
    rig.clip("action", 19, (r("arm_r", {0:ZERO,8:[-78,0,15],12:[-30,0,0],19:ZERO}),
                            r("body", {0:ZERO,8:[-8,17,0],19:ZERO})))
    if style == "dig":
        rig.clip("dig", 28, (r("arm_l", {0:[-14,0,-5],8:[-111,-8,-16],12:[-51,0,11],28:[-14,0,-5]}),
                            r("body", {0:ZERO,8:[-10,22,0],12:[21,-17,0],28:ZERO})), True)
    if style == "veil":
        rig.clip("veil", 18, (s("body", {0:[1,1,1],6:[.60,1.08,.52],14:[.73,1.07,.62],18:[1,1,1]}),
                             p("root", {0:ZERO,9:[0,2,0],18:ZERO})), True)


def bell_keeper_rig(rig: Rig):
    """Compact timber yoke, copper shell and separately swinging striker."""
    j,b = rig.joint,rig.box
    j("root",[0,0,0]); j("body",[0,14,0],"root")
    j("head",[0,25,-2],"body")
    j("arm_l",[4,23,-1],"body"); j("arm_r",[-4,23,-1],"body")
    j("leg_l",[2,14,0],"root"); j("leg_r",[-2,14,0],"root")
    j("frame",[0,28,1],"body")
    j("bell",[0,27,3],"frame")
    j("clapper",[0,25,3],"bell")
    j("rope",[0,23,-4],"body")
    b("body",(-2,13,-3),(4,12,5),0)
    b("head",(-2,29,-4),(4,2,4),0)
    b("head",(-3,25,-5),(6,4,5),0)
    b("head",(-2,24,-5),(4,3,1),2)
    b("head",(-3,21,-5),(1,5,2),0)
    b("head",(2,22,-5),(1,4,2),0)
    for side, x in (("l",3),("r",-6)):
        b("arm_"+side,(x,16,-3),(3,8,3),0)
        b("arm_"+side,(x,14,-5),(3,3,3),1)
    for side,x in (("l",0),("r",-4)):
        b("leg_"+side,(x,0,-2),(4,14,4),2)
        b("leg_"+side,(x,0,-3),(4,3,5),3)
    for x in (-6,4):
        b("frame",(x,23,2),(1,8,2),3)
    b("frame",(-6,30,2),(12,2,3),3)
    b("frame",(-2,27,2),(4,3,3),3)
    # Stepped shoulder, widening descent and thick belled skirt, with visible cavity.
    b("bell",(-2,25,2),(4,2,3),1)
    b("bell",(-3,22,1),(6,3,5),1)
    b("bell",(-4,17,0),(8,5,6),1)
    b("bell",(-5,15,0),(10,2,6),1)
    for x in (-6,4):
        b("bell",(x,12,0),(2,3,6),1)
    for z in (0,5):
        b("bell",(-4,12,z),(8,3,1),1)
    # Cast dark oxide band, patina patches and a raised pair of brass rivets.
    b("bell",(-4,17,6),(8,1,1),3)
    b("bell",(-3,20,6),(2,2,1),5)
    b("bell",(2,16,6),(2,1,1),5)
    b("bell",(-5,14,6),(1,1,1),4)
    b("bell",(4,14,6),(1,1,1),4)
    b("clapper",(-1,17,2),(2,8,2),3)
    b("clapper",(-1,10,2),(2,3,3),4)
    b("rope",(-1,15,-5),(1,13,1),3)
    rig.clip("idle",64,(r("head",{0:[0,0,0],32:[0,9,2],64:ZERO}),r("bell",{0:ZERO,32:[0,0,1],64:ZERO}),r("arm_l",{0:[6,0,-24],64:[6,0,-24]}),r("arm_r",{0:[6,0,24],64:[6,0,24]})),True)
    rig.clip("walk",24,(r("leg_l",{0:[22,0,0],12:[-22,0,0],24:[22,0,0]}),
        r("leg_r",{0:[-22,0,0],12:[22,0,0],24:[-22,0,0]}),
        r("body",{0:[7,0,-2],12:[7,0,2],24:[7,0,-2]}),
        p("body",{0:ZERO,6:[0,.3,0],12:ZERO,18:[0,.3,0],24:ZERO}),
        r("bell",{0:[3,0,4],6:[-3,0,3],12:[3,0,-4],18:[-3,0,-3],24:[3,0,4]}),
        r("clapper",{0:[-7,0,-8],6:[9,0,-4],12:[-7,0,8],18:[9,0,4],24:[-7,0,-8]}),
        r("arm_l",{0:[6,0,-24],12:[9,0,-25],24:[6,0,-24]}),r("arm_r",{0:[9,0,25],12:[6,0,24],24:[9,0,25]})),True)
    rig.clip("listen",8,(r("head",{0:ZERO,4:[-6,8,0],8:[-8,0,0]}),
        r("body",{0:ZERO,8:[-8,0,-4]}),
        r("arm_l",{0:[6,0,-24],8:[-48,0,-16]}),r("arm_r",{0:[6,0,24],8:[4,0,12]})))
    rig.clip("action",25,(
        r("arm_l",{0:[6,0,-24],6:[20,0,-34],12:[6,0,-25],25:[6,0,-24]}),
        r("arm_r",{0:[6,0,24],6:[20,0,34],12:[6,0,25],25:[6,0,24]}),
        s("rope",{0:[1,1,1],6:[1,.72,1],12:[1,1.25,1],25:[1,1,1]}),p("rope",{0:ZERO,6:[0,1.4,0],12:[0,-1.8,0],25:ZERO}),
        r("body",{0:ZERO,6:[-5,0,0],12:[12,0,0],25:ZERO}),
        r("bell",{0:ZERO,6:[-4,0,0],12:[10,0,0],17:[-7,0,0],25:ZERO}),
        r("clapper",{0:ZERO,6:[-10,0,0],12:[38,0,0],17:[-27,0,0],25:ZERO})))
    rig.clip("attack",20,(r("arm_l",{0:[-48,0,-16],2:[-26,0,8],9:[6,0,-24],20:[6,0,-24]}),
        r("body",{0:[-8,0,-4],2:[12,-10,0],12:ZERO,20:ZERO}),
        r("bell",{0:ZERO,4:[8,0,3],12:[-4,0,0],20:ZERO})))
    rig.clip("hurt",9,(r("body",{0:ZERO,2:[-12,0,7],9:ZERO}),r("bell",{0:ZERO,3:[8,0,10],9:ZERO})))
    rig.clip("death",19,(r("root",{0:ZERO,8:[10,0,12],19:[0,0,84]}),p("root",{0:ZERO,19:[0,-4,0]}),
        r("bell",{0:ZERO,8:[12,0,0],19:[-9,0,0]})))


def beast(rig: Rig, style: str):
    j, b = rig.joint, rig.box
    j("root", [0, 0, 0])
    j("body", [0, 6, 0], "root")
    j("head", [0, 8, -5], "body")
    j("jaw", [0, 6, -7], "head")
    short = style == "acid"
    b("body", (-5 if short else -4, 4, -5), (10 if short else 8, 6, 12), 0)
    b("head", (-3, 5, -10), (6, 5 if short else 6, 6), 1 if style == "pounce" else 0)
    b("jaw", (-2, 4, -11), (4, 3, 4), 3)
    b("head", (-3, 8, -10), (1, 1, 1), 4)
    b("head", (2, 8, -10), (1, 1, 1), 4)
    legs = []
    for side, x, angle in (("l", 4, 1), ("r", -4, -1)):
        for i, z in enumerate((-4, 1, 5) if short else (-4, 5)):
            name = f"leg_{side}{i}"
            legs.append(name)
            j(name, [x, 6, z], "body")
            b(name, (x-1, 1, z-1), (3 if short else 2, 6, 3), 2, (0, 0, angle*(36 if short else 15)))
            b(name, (x-1+angle, 0, z-2), (2, 2, 4), 3)
    j("kit", [0, 8, 5], "body")
    if short:
        b("kit", (-4, 8, -1), (8, 5, 8), 4)
        b("kit", (-4, 8, -3), (3, 5, 9), 3, (0, -8, 8))
        b("kit", (1, 8, -3), (3, 5, 9), 3, (0, 8, -8))
        for x in (-3, 2):
            b("head", (x, 9, -12), (1, 4, 1), 3, (-48, 0, 0))
    elif style == "pounce":
        for i in range(4):
            b("body", (-4, 7, -4 + i*3), (8, 3, 1), 1, (0, 0, -8 + i*5))
        for x, angle in ((-4, -22), (3, 22)):
            b("head", (x, 8, -8), (1, 5, 3), 1, (0, 0, angle))
        b("kit", (-1, 7, 6), (2, 3, 6), 1, (-18, 0, 0))
    else:
        b("head", (-2, 6, -13), (4, 3, 4), 1)
        for x, angle in ((-3, -22), (1, 22)):
            b("head", (x, 9, -7), (2, 5, 2), 2, (-18, 0, angle))
        b("body", (-4, 8, -4), (8, 4, 8), 3)
        b("kit", (-1, 7, 6), (2, 2, 7), 2, (-32, 0, 0))
    rig.clip("idle", 48, (r("head", {0: [1,-5,0],24:[-4,4,0],48:[1,-5,0]}),
                           p("body", {0: ZERO, 24:[0,.55,0],48:ZERO})), True)
    rig.clip("walk", 20, tuple(r(name, {0:[25 * (-1)**i,0,0],10:[-25 * (-1)**i,0,0],20:[25*(-1)**i,0,0]})
                                for i, name in enumerate(legs)) +
             (r("kit", {0:[0,9,0],10:[0,-9,0],20:[0,9,0]}),), True)
    rig.clip("hurt", 8, (r("body", {0: ZERO, 2:[-12,0,8],8:ZERO}), r("head", {0:ZERO, 3:[-15,0,0],8:ZERO})))
    rig.clip("death", 19, (r("root", {0:ZERO,7:[0,0,-14],19:[0,0,-88]}),
                           s("kit", {0:[1,1,1],12:[1.24,1.27,1.25] if short else [1,1,1],19:[.9,.9,.9]})))
    rig.clip("attack", 20, (r("jaw", {0:ZERO,11:[21,0,0],16:[38,0,0],20:ZERO}),
                            r("body", {0:ZERO,11:[-17,0,0],16:[12,0,0],20:ZERO})))
    rig.clip("listen", 13, (r("head", {0:ZERO,8:[-24,6,0],13:[-9,0,0]}),
                            p("body", {0:ZERO,11:[0,2,0],13:ZERO})))
    rig.clip("action", 17, (r("head", {0:ZERO,5:[33,0,0],13:[27,0,0],17:ZERO}),
                            r("kit", {0:ZERO,9:[4,14,1],17:ZERO})))
    if style == "pounce":
        rig.clip("crouch", 44, (p("body", {0:[0,-2,0],22:[0,-1.7,0],44:[0,-2,0]}),
                                r("head", {0:[16,0,0],22:[14,0,0],44:[16,0,0]})), True)


def audio(name, cue, base, style):
    sr = 22050
    times = {"hurt": .23, "death": .59, "alert": .39, "action": .31}
    if style == "bell" and cue in ("step", "ring"):
        times.update(step=.28, ring=1.5)
    duration = times[cue]
    seed = random.Random(name + cue)
    decay = {"hurt": 12, "death": 7, "alert": 7.2, "action": 16, "step": 22, "ring": 3.2}[cue]
    pitch = {"hurt": 1.25, "death": .7, "alert": 1, "action": 1.62, "step": 1.85, "ring": .82}[cue]
    if style in ("bell", "guard", "stele", "lamp"):
        partials, noise = (1, 2.41, 4.73, 6.01), .09
    elif style in ("dig", "bow", "pounce"):
        partials, noise = (1, 1.84, 3.7, 5.8), .27
    elif style == "veil":
        partials, noise = (1, 1.51, 2.21, 3.03), .34
    else:
        partials, noise = (1, 1.38, 2.2, 4.12), .43
    pcm = array.array("h")
    prior = 0
    for i in range(int(sr * duration)):
        t = i / sr
        envelope = (1 - math.exp(-t * 270)) * math.exp(-t * decay) * max(0, 1 - (t/duration)**6)
        phase = math.tau * base * pitch * (t - (.24 if cue == "death" else .06) * t*t/duration)
        tone = sum(math.sin(phase * partial) / ((k+1) ** 1.45) for k, partial in enumerate(partials))
        flutter = 1 + .15 * math.sin(math.tau * (39 if style == "acid" else 13) * t)
        prior = .59 * prior + .41 * seed.uniform(-1, 1)
        sample = envelope * flutter * (tone * (1 - noise) + prior * 2.1 * noise)
        pcm.append(max(-30000, min(30000, int(sample * 10000))))
    if sys.byteorder == "big":
        pcm.byteswap()
    path = ASSET / "sounds/wild" / name / f"{cue}.ogg"
    path.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix="wildlife_audio_") as tmp:
        wav = Path(tmp) / "source.wav"
        with wave.open(str(wav), "wb") as out:
            out.setparams((1, 2, sr, 0, "NONE", "not compressed"))
            out.writeframes(pcm.tobytes())
        subprocess.run(["ffmpeg", "-hide_banner", "-loglevel", "error", "-y", "-i", str(wav),
                        "-c:a", "libvorbis", "-q:a", "4", str(path)], check=True)


def entity_loot(name, style):
    # One usable, thematic vanilla reward on a player kill; retain the old chance pool as a bonus.
    guaranteed = "minecraft:" + {"silent_miner": "coal", "bell_keeper": "copper_ingot", "iron_mask_prisoner": "iron_nugget", "ash_feather_hunter": "feather", "acid_beetle": "gunpowder", "stele_bearer": "bone", "lampless_watchman": "coal", "bone_stitcher": "bone", "red_clad_ghost": "string", "corpse_dog": "bone"}[name]
    item = "minecraft:bone" if style in {"pounce", "sniff"} else "minecraft:rotten_flesh" if style != "acid" else "minecraft:gunpowder"
    loot = {"type": "minecraft:entity", "pools": [{
        "rolls": 1, "entries": [{"type": "minecraft:item", "name": guaranteed}],
        "conditions": [{"condition": "minecraft:killed_by_player"}]}, {
        "rolls": 1, "entries": [{"type": "minecraft:item", "name": item}],
        "conditions": [{"condition": "minecraft:killed_by_player"},
                       {"condition": "minecraft:random_chance_with_looting", "chance": .24, "looting_multiplier": .08}]}]}
    if name == "iron_mask_prisoner":
        loot["pools"].append({"name": "riftstrata_334_prisoner_repair", "rolls": 1,
            "entries": [{"type": "minecraft:item", "name": "minecraft:iron_ingot"}],
            "conditions": [{"condition": "minecraft:killed_by_player"},
                           {"condition": "minecraft:random_chance", "chance": .25}]})
    return loot


def generate(with_audio=False):
    en, zh, sounds = {}, {}, {}
    for name, (english, chinese, palette, base, style) in MODELS.items():
        rig = Rig(name, palette)
        if name=="acid_beetle":
            from immersion import acid_beetle
            acid_beetle.model()
            if with_audio:acid_beetle.audio()
        elif name=="stele_bearer":
            from immersion import stele_bearer
            stele_bearer.model()
        elif style in {"acid", "sniff", "pounce"}:
            beast(rig, style)
            rig.save(1.5, 2.1)
        else:
            walker(rig, 34 if style in {"bell", "stele"} else 31, 10 if style == "stele" else 8, style)
            rig.save(2.8, 2.35)
        en[f"entity.riftstrata.{name}"], zh[f"entity.riftstrata.{name}"] = english, chinese
        cues = dict(SUBS)
        if style == "bell":
            cues.update(step=("Brass lightly knocks", "铜钟轻碰"), ring=("Keeper’s warning bell rings", "看守警钟轰鸣"))
        for cue, (en_line, zh_line) in cues.items():
            key = f"subtitles.riftstrata.wild.{name}.{cue}"
            en[key], zh[key] = ACTION_SUBS[name] if cue == "action" else (en_line % english, zh_line % chinese) if "%s" in en_line else (en_line, zh_line)
            sounds[f"wild.{name}.{cue}"] = {"subtitle": key, "sounds": [f"riftstrata:wild/{name}/{cue}"]}
            if with_audio:
                audio(name, cue, base, style)
        dump(DATA / f"loot_tables/entities/{name}.json", entity_loot(name, style))
    from immersion_red_ghost import generate as red_ghost
    red_ghost.generate(); red_ghost.fragments()
    if with_audio: red_ghost.audio()
    import immersion_silent_miner
    immersion_silent_miner.miner()
    if with_audio: immersion_silent_miner.sounds()
    from immersion_watchman import generate as watchman
    watchman.generate();watchman.fragments()
    if with_audio:watchman.audio()
    import immersion_iron_prisoner
    immersion_iron_prisoner.prisoner()
    if with_audio: immersion_iron_prisoner.sounds()
    import immersion_bone_stitcher
    immersion_bone_stitcher.stitcher()
    if with_audio:immersion_bone_stitcher.sounds()
    import generate_corpse_dog_immersion
    import generate_ash_feather_hunter_immersion  # independent authored layer after base assets
    dump(TOOLS / "en_us.json", en)
    dump(TOOLS / "zh_cn.json", zh)
    dump(TOOLS / "sounds.json", sounds)


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("--audio", action="store_true")
    generate(parser.parse_args().audio)
