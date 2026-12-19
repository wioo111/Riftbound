"""Make the original Lantern Jelly Bedrock rig, pixel atlas, glow mask and clips."""
from pathlib import Path
from math import sin, tau
import argparse
import sys

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import rig


def make_assets(destination=None):
    if destination is not None:
        rig.ASSETS = Path(destination)
    rig.N = 128
    rig.atlas = Image.new("RGBA", (rig.N, rig.N), (0, 0, 0, 0))
    rig.colors.update(bell_dark="17455b", bell_mid="246b78", bell_top="4bac9d",
                      rim="5f92a8", frill="425675", stem="354a75",
                      aurora="82efc7", core="f5d272", bud="be9871")
    rig.bone("root", [0, 0, 0])
    rig.bone("bell", [0, 9, 0], "root")
    rig.bone("light", [0, 8, 0], "bell")
    # A stepped, scalloped bell, with a separate hanging lantern and radial channels.
    rig.box("bell", [0, 9.0, 0], [10, 2, 10], "bell_dark")
    rig.box("bell", [0, 11, 0], [12, 2, 12], "bell_mid")
    rig.box("bell", [0, 13, 0], [8, 2, 8], "bell_top")
    rig.box("bell", [0, 14.5, 0], [4, 1, 4], "bell_top")
    for side in (-1, 1):
        rig.box("bell", [5.5 * side, 9.5, 0], [2, 1, 7], "rim")
        rig.box("bell", [0, 9.5, 5.5 * side], [7, 1, 2], "rim")
        rig.box("light", [5.7 * side, 11, 0], [1, 1, 4], "aurora")
        rig.box("light", [0, 11, 5.7 * side], [4, 1, 1], "aurora")
    rig.box("light", [0, 7.5, 0], [3, 2, 3], "core")
    rig.box("light", [0, 6.0, 0], [2, 1, 2], "aurora")
    arms = ("frill_nw", "frill_ne", "frill_sw", "frill_se")
    for bone, (x, z) in zip(arms, ((-4, -4), (4, -4), (-4, 4), (4, 4))):
        rig.bone(bone, [x, 9, z], "bell")
        tip = bone + "_tip"
        rig.bone(tip, [x, 5, z], bone)
        rig.box(bone, [x, 7, z], [2, 4, 2], "frill")
        rig.box(tip, [x, 3.5, z], [1, 3, 1], "stem")
        rig.box(tip, [x, 1.5, z], [1, 1, 1], "bud")

    # Loop endpoints are equal and the arms trail the pulse instead of all swinging in lockstep.
    for action, duration, nod, spread in (("idle", 44, .32, 7), ("swim", 26, .72, 19)):
        tracks = {"bell.scale": {0: [1, 1, 1], duration//2: [1.07, .88, 1.07], duration: [1, 1, 1]},
                  "root.position": {0: [0, 0, 0], duration//2: [0, nod, 0], duration: [0, 0, 0]}}
        for phase, name in enumerate(arms):
            frames = {}
            tips = {}
            for i, time in enumerate((0, duration//4, duration//2, 3*duration//4, duration)):
                angle = tau*(i % 4)/4 + phase*tau/8
                frames[time] = [round(spread*sin(angle), 3), 0, round(spread*sin(angle + tau/4), 3)]
                tips[time] = [round(spread*sin(angle - tau/6), 3), 0, 0]
            tracks[name] = frames
            tracks[name+"_tip"] = tips
        rig.clip(action, duration, tracks, loop=True)

    rig.clip("hurt", 10, {"bell.scale": {0: [1, 1, 1], 3: [.78, .65, .78], 10: [1, 1, 1]},
                         "root.rotation": {0: [0, 0, 0], 3: [0, 0, 11], 10: [0, 0, 0]},
                         **{name: {0: [0, 0, 0], 4: [24, 0, 0], 10: [0, 0, 0]} for name in arms}})
    rig.clip("death", 18, {"root.rotation": {0: [0, 0, 0], 8: [12, 0, 27], 18: [25, 0, 62]},
                           "root.scale": {0: [1, 1, 1], 12: [.65, .56, .65], 18: [.1, .1, .1]},
                           "root.position": {0: [0, 0, 0], 18: [0, -3, 0]}})

    label = dict(identifier="geometry.lantern_jelly", texture_width=rig.N, texture_height=rig.N,
                 visible_bounds_width=1.6, visible_bounds_height=1.8, visible_bounds_offset=[0, .5, 0])
    rig.save("geo/lantern_jelly.geo.json", {"format_version": "1.12.0", "minecraft:geometry": [
        {"description": label, "bones": list(rig.bones.values())}]})
    rig.save("animations/lantern_jelly.animation.json", {"format_version": "1.8.0", "animations": rig.clips})
    out = rig.ASSETS / "textures/entity/lantern_jelly.png"
    out.parent.mkdir(parents=True, exist_ok=True)
    rig.atlas.save(out)
    glow = Image.new("RGBA", rig.atlas.size, (0, 0, 0, 0))
    for material, bounds in rig.regions:
        if material in ("aurora", "core"):
            glow.paste(rig.atlas.crop(bounds), bounds[:2])
    glow.save(out.with_stem("lantern_jelly_glowmask"))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", type=Path, help="optional assets root (defaults to repository)")
    make_assets(parser.parse_args().output)
