"""Original gear-backed copper quadruped, editable Bedrock and GeckoLib assets."""
import json
from pathlib import Path
import sys

from PIL import Image

TOOLS = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(TOOLS))
import rig
from rig import bone, box, clip

ID = "copper_sentinel"
N = 256
rig.N = N
rig.atlas = Image.new("RGBA", (N, N), (0, 0, 0, 0))
rig.colors.update(plate="985833", bright_rim="cf8250", oxidized="4c8b75", rivet="dca66d",
                  inner="29312e", ring="805032", lens="ffc16f", green_lens="a3f2cb")

bone("root", [0, 0, 0])
bone("chassis", [0, 9, 0], "root")
box("chassis", [0, 11.5, 0], [10, 7, 8], "plate")
box("chassis", [0, 13, 0], [12, 2, 10], "oxidized")
box("chassis", [0, 7.5, 0], [9, 1, 8], "inner")
for side in (-1, 1):
    box("chassis", [side * 5.5, 10, 1], [1, 4, 6], "bright_rim")
    for z in (-2, 3):
        box("chassis", [side * 6.1, 10, z], [1, 1, 1], "rivet")

bone("dynamo", [0, 13, 4], "chassis")
box("dynamo", [0, 14.5, 4.5], [7, 5, 4], "ring")
box("dynamo", [0, 14.5, 6.9], [5, 5, 1], "oxidized")
box("dynamo", [0, 14.5, 7.5], [1, 4, 1], "rivet")
box("dynamo", [0, 14.5, 7.6], [4, 1, 1], "rivet")

bone("head", [0, 15, -3.5], "chassis")
box("head", [0, 17.4, -4.0], [8, 6, 5], "plate")
box("head", [0, 20.8, -4], [9, 1, 6], "bright_rim")
box("head", [0, 18.05, -6.6], [7, 2, 1], "inner")
box("head", [-2.1, 18, -7.4], [2, 1, 1], "green_lens")
box("head", [2.1, 18, -7.4], [2, 1, 1], "green_lens")
box("head", [0, 16, -6.7], [4, 1, 1], "bronze")

bone("piston", [4.5, 12, -2], "chassis")
box("piston", [6.15, 11.5, -3.2], [3, 4, 5], "plate")
box("piston", [6.15, 11.5, -6.3], [2, 2, 4], "inner")
box("piston", [6.15, 11.5, -8.8], [3, 3, 2], "bright_rim")
box("piston", [6.15, 11.5, -10], [2, 2, 1], "lens")

legs = []
for x, h in ((-4.2, "l"), (4.2, "r")):
    for z, section in ((-2.6, "front"), (2.6, "rear")):
        leg = f"{h}_{section}"
        legs.append(leg)
        bone(leg, [x, 8.5, z], "root")
        box(leg, [x, 6.0, z], [3, 6, 3], "oxidized")
        box(leg, [x, 3.2, z], [2, 3, 2], "inner")
        box(leg, [x, 1, z - .6], [3, 2, 4], "bright_rim")
        box(leg, [x, 1.4, z - 2.4], [2, 1, 1], "plate")


def axes(x=0, y=0, z=0):
    return [x, y, z]


def motion(name, duration, channels, loop=False):
    clip("sentinel." + name, duration, channels, loop=loop)


motion("sleep", 60, {"head": {0: axes(17), 30: axes(18), 60: axes(17)},
                      "chassis.position": {0: axes(y=-.8), 60: axes(y=-.8)}}, True)
motion("awake", 44, {"head": {0: axes(), 22: axes(y=7, z=-2), 44: axes()},
                      "chassis.position": {0: axes(), 22: axes(y=.4), 44: axes()}}, True)
motion("warning", 16, {"head": {0: axes(17), 5: axes(3, y=-8), 11: axes(-9, y=7), 16: axes()},
                       "piston": {0: axes(), 8: axes(-23), 16: axes()},
                       "chassis.position": {0: axes(y=-.8), 8: axes(y=.8), 16: axes()},
                       "dynamo": {0: axes(), 7: axes(z=90), 16: axes(z=180)}})
walking = {"chassis": {0: axes(z=-3), 6: axes(z=3), 12: axes(z=-3)},
           "head": {0: axes(z=3), 6: axes(z=-3), 12: axes(z=3)},
           "chassis.position": {0: axes(), 3: axes(y=.65), 6: axes(), 9: axes(y=.65), 12: axes()}}
for i, leg in enumerate(legs):
    sign = 1 if i in (0, 3) else -1
    walking[leg] = {0: axes(22 * sign), 3: axes(), 6: axes(-22 * sign),
                    9: axes(), 12: axes(22 * sign)}
motion("walk", 12, walking, True)
# Server resolution occurs on tick 14; hold the contact silhouette until tick 16.
motion("swing", 28, {"piston": {0: axes(), 8: axes(-36, y=38), 12: axes(-29, y=34),
                               14: axes(3, y=-13), 16: axes(7, y=-14), 28: axes()},
                     "piston.position": {0: axes(), 12: axes(z=1.5), 14: axes(z=-3), 16: axes(z=-2.5), 28: axes()},
                     "chassis": {0: axes(), 12: axes(-5, y=16, z=-9), 14: axes(8, y=-11, z=5), 28: axes()},
                     "head": {0: axes(), 12: axes(y=-11), 14: axes(y=11), 28: axes()}})
motion("hurt", 10, {"chassis": {0: axes(), 3: axes(-10, z=9), 10: axes()},
                    "head": {0: axes(), 3: axes(13, z=-11), 10: axes()}})
motion("death", 20, {"chassis": {0: axes(), 5: axes(z=-15), 13: axes(19, z=-39), 20: axes(22, z=-44)},
                     "chassis.position": {0: axes(), 8: axes(y=-2), 20: axes(y=-6)},
                     "head": {0: axes(), 8: axes(-15), 20: axes(28, y=10)},
                     **{leg: {0: axes(), 9: axes(-10, z=(-14 if leg[0] == "l" else 14)),
                               20: axes(15, z=(-42 if leg[0] == "l" else 42))} for leg in legs}})


def write(root):
    def save(path, data):
        target = root / path
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")

    save(f"geo/{ID}.geo.json", {"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": f"geometry.{ID}", "texture_width": N, "texture_height": N,
                        "visible_bounds_width": 2, "visible_bounds_height": 2.5,
                        "visible_bounds_offset": [0, .5, 0]},
        "bones": list(rig.bones.values()),
    }]})
    save(f"animations/{ID}.animation.json", {"format_version": "1.8.0", "animations": rig.clips})
    target = root / f"textures/entity/{ID}.png"
    target.parent.mkdir(parents=True, exist_ok=True)
    rig.atlas.save(target, optimize=True)
    glow = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    for material, region in rig.regions:
        if material in ("lens", "green_lens"):
            glow.paste(rig.atlas.crop(region), region)
    glow.save(target.with_name(f"{ID}_glowmask.png"), optimize=True)


if __name__ == "__main__":
    write(Path(sys.argv[1]) if len(sys.argv) > 1 else rig.ASSETS)
