"""Generate the original Abyss Stalker Bedrock model, texture and animation clips."""
import argparse
import sys
from math import sin, tau
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import rig


def generate(output=None):
    if output is not None:
        rig.ASSETS = Path(output)
    rig.N = 160
    rig.atlas = Image.new("RGBA", (160, 160))
    rig.colors.update(slate="284451", shoulder="395866", belly="82919b", fin="21313f",
                      stripe="326a78", iris="e7b367", jaw="65434a", teeth="bbd2ce")
    rig.bone("root", [0, 0, 0])
    rig.bone("trunk", [0, 6, 0], "root")
    rig.bone("head", [0, 6, -5], "trunk")
    rig.bone("jaw", [0, 5, -6], "head")
    rig.bone("tail", [0, 6, 5], "trunk")
    rig.bone("fluke", [0, 6, 11], "tail")
    rig.bone("dorsal", [0, 10, 0], "trunk")
    for i in (-1, 1):
        rig.bone("fin_l" if i < 0 else "fin_r", [i*4, 6, 0], "trunk")

    rig.box("trunk", [0, 7, -.5], [10, 6, 11], "slate")
    rig.box("trunk", [0, 4, -1], [8, 2, 9], "belly")
    rig.box("trunk", [0, 9, -.5], [7, 2, 9], "shoulder")
    for i in (-1, 1):
        rig.box("trunk", [i*5, 7, -.5], [1, 1, 8], "stripe")
        fin = "fin_l" if i < 0 else "fin_r"
        rig.box(fin, [i*6.7, 5.4, .6], [6, 1, 4], "fin", [0, -i*18, i*11])
        rig.box(fin, [i*8.2, 5, 2.1], [3, 1, 3], "shoulder", [0, -i*22, i*11])
        rig.box("head", [i*4, 7.6, -8.3], [1, 1, 1], "iris")
        rig.box("head", [i*4, 6.5, -5.4], [1, 2, 1], "fin")
        for z in (-10, -8):
            rig.box("jaw", [i*2.8, 5.2, z], [1, 1, 1], "teeth")
    rig.box("head", [0, 7, -7.3], [8, 4, 6], "shoulder")
    rig.box("head", [0, 6.8, -11], [6, 2, 3], "slate")
    rig.box("jaw", [0, 4.6, -8.4], [6, 1, 6], "belly")
    rig.box("jaw", [0, 5, -8.4], [4, 1, 5], "jaw")
    rig.box("tail", [0, 6.5, 7], [6, 4, 5], "slate")
    rig.box("tail", [0, 6.4, 10.1], [3, 3, 3], "stripe")
    rig.box("fluke", [0, 8.4, 12.8], [1, 6, 3], "fin", [32, 0, 0])
    rig.box("fluke", [0, 4.5, 12.8], [1, 4, 3], "fin", [-28, 0, 0])
    rig.box("dorsal", [0, 11.8, .9], [1, 5, 5], "fin", [13, 0, 0])
    rig.box("dorsal", [0, 13, 2.3], [1, 3, 3], "shoulder", [20, 0, 0])

    for name, duration, swing, bank, mouth, loop in (
        ("swim", 28, 13, 3, 0, True), ("circle", 22, 19, 11, 3, True),
        ("warning", 18, 6, 9, 38, False), ("rush", 10, 22, 0, 42, False),
        ("recover", 22, 16, -15, 0, False), ("hurt", 10, 18, 23, 10, False),
        ("death", 18, 3, 82, 5, False)):
        times = (0, duration//4, duration//2, 3*duration//4, duration)
        tails = {it: [0, round(swing*sin(tau*(k % 4)/4), 2), 0] for k, it in enumerate(times)}
        flukes = {it: [0, round(swing*1.2*sin(tau*(k % 4)/4 - tau/8), 2), 0]
                  for k, it in enumerate(times)}
        tilt = ({0: [0, 0, 0], duration//2: [0, 0, bank], duration: [0, 0, 0]}
                if name != "death" else {0: [0, 0, 0], 9: [8, 0, 40], 18: [20, 0, 82]})
        jaws = ({0: [0, 0, 0], duration//2: [mouth, 0, 0], duration: [0, 0, 0]} if loop
                else {0: [0, 0, 0], duration//2: [mouth, 0, 0], duration: [mouth if name == "warning" else 0, 0, 0]})
        motion = {"tail": tails, "fluke": flukes, "trunk": tilt, "jaw": jaws}
        for side, i in (("fin_l", -1), ("fin_r", 1)):
            motion[side] = {0: [0, 0, 0], duration//2: [0, 0, -i*bank], duration: [0, 0, 0]}
        rig.clip(name, duration, motion, loop=loop)

    info = dict(identifier="geometry.abyss_stalker", texture_width=rig.N, texture_height=rig.N,
                visible_bounds_width=2.6, visible_bounds_height=1.8, visible_bounds_offset=[0, .4, 0])
    rig.save("geo/abyss_stalker.geo.json", {"format_version": "1.12.0", "minecraft:geometry": [
        {"description": info, "bones": list(rig.bones.values())}]})
    rig.save("animations/abyss_stalker.animation.json", {"format_version": "1.8.0", "animations": rig.clips})
    out = rig.ASSETS / "textures/entity/abyss_stalker.png"
    out.parent.mkdir(parents=True, exist_ok=True)
    rig.atlas.save(out)
    mask = Image.new("RGBA", rig.atlas.size)
    for material, bounds in rig.regions:
        if material == "iris":
            mask.paste(rig.atlas.crop(bounds), bounds[:2])
    mask.save(out.with_stem("abyss_stalker_glowmask"))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", type=Path, help="Optional asset root")
    generate(parser.parse_args().output)
