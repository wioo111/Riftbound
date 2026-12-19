"""Original mossback scavenger; use existing rig UV tools, not external assets."""
import json
from pathlib import Path
import sys

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import rig
from rig import bone, box, clip

ID = "ruin_scavenger"
N = 128
rig.N = N
rig.atlas = Image.new("RGBA", (N, N), (0, 0, 0, 0))
rig.colors.update(fur="665242", snout="b58b68", bark="443a32", leaf="719457",
                  moss="4e6942", eye="171819", speck="b5be78", nose="573736")

bone("root", [0, 0, 0])
bone("body", [0, 4, 0], "root")
box("body", [0, 4.5, 0], [6, 5, 8], "fur")
box("body", [0, 7, 1], [5, 2, 5], "moss")
box("body", [-1, 8.5, 0.6], [2, 2, 3], "leaf", [0, -8, -12])
box("body", [1.6, 8.1, 1.4], [2, 1, 2], "speck", [0, 13, 8])
for x in (-2.2, 2.2):
    box("body", [x, 4.7, 2], [2, 2, 3], "bark")
bone("head", [0, 5.5, -3.5], "body")
box("head", [0, 5.2, -4.1], [5, 4, 4], "fur")
box("head", [0, 4.3, -6.9], [3, 2, 3], "snout")
box("head", [0, 4.6, -8.6], [2, 1, 1], "nose")
for x, side in ((-2.2, -1), (2.2, 1)):
    box("head", [x, 6.3, -5.2], [1, 1, 1], "eye")
    box("head", [x * 1.35, 7.6, -3.2], [2, 2, 2], "bark", [10, 0, side * 28])
bone("tail", [0, 4.2, 4], "body")
box("tail", [0, 4.2, 5.5], [3, 2, 3], "bark")
box("tail", [0, 3.6, 7.4], [2, 2, 2], "fur", [14, 0, 0])
box("tail", [0, 3.3, 8.5], [1, 1, 1], "snout")
legs = []
for x, side in ((-2.25, "l"), (2.25, "r")):
    for z, slot in ((-2.55, "front"), (2.85, "back")):
        leg = f"{side}_{slot}"
        legs.append(leg)
        bone(leg, [x, 3.2, z], "root")
        box(leg, [x, 2.1, z], [2, 3, 2], "bark")
        box(leg, [x, .55, z - .35], [2, 1, 3], "snout")


def a(x=0, y=0, z=0):
    return [x, y, z]


def act(name, duration, tracks, loop=False):
    clip("scavenger." + name, duration, tracks, loop)


act("idle", 36, {"body.position": {0: a(), 18: a(y=.3), 36: a()},
                 "head": {0: a(), 14: a(y=12), 26: a(y=-7), 36: a()},
                 "tail": {0: a(), 18: a(y=17), 36: a()}}, True)
for name, length, travel in (("walk", 16, 21), ("bolt", 8, 37)):
    mid, half = length // 4, length // 2
    tracks = {"body.position": {0: a(), mid: a(y=.7), half: a(), length: a()},
              "head": {0: a(-9), mid: a(6), half: a(-9), length: a(-9)},
              "tail": {0: a(y=-16), half: a(y=16), length: a(y=-16)}}
    for i, leg in enumerate(legs):
        sign = -1 if i in (0, 3) else 1
        tracks[leg] = {0: a(sign * travel), mid: a(), half: a(-sign * travel),
                       mid + half: a(), length: a(sign * travel)}
    act(name, length, tracks, True)
act("rootle", 16, {"head": {0: a(19), 4: a(32), 8: a(17, y=5), 12: a(31), 16: a(19)},
                   "tail": {0: a(y=-15), 8: a(y=15), 16: a(y=-15)},
                   "body.position": {0: a(), 4: a(y=-.45), 12: a(y=-.45), 16: a()}}, True)
act("hurt", 10, {"body": {0: a(), 3: a(-13, z=16), 10: a()},
                 "tail": {0: a(), 3: a(25), 10: a()}})
act("death", 20, {"root": {0: a(), 7: a(z=-12), 20: a(z=-56)},
                  "root.position": {0: a(), 8: a(y=-1), 20: a(y=-1.2)},
                  "head": {0: a(), 7: a(15), 20: a(30)},
                  "tail": {0: a(), 20: a(y=-24)}})


def write(root):
    def save(path, data):
        p = root / path
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")

    save(f"geo/{ID}.geo.json", {"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": f"geometry.{ID}", "texture_width": N, "texture_height": N,
                        "visible_bounds_width": 1.55, "visible_bounds_height": 1.35,
                        "visible_bounds_offset": [0, .26, 0]},
        "bones": list(rig.bones.values()),
    }]})
    save(f"animations/{ID}.animation.json", {"format_version": "1.8.0", "animations": rig.clips})
    path = root / f"textures/entity/{ID}.png"
    path.parent.mkdir(parents=True, exist_ok=True)
    rig.atlas.save(path, optimize=True)


if __name__ == "__main__":
    write(Path(sys.argv[1]) if len(sys.argv) > 1 else rig.ASSETS)
