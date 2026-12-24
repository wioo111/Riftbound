"""Static/source regression for issue #253; does not replace a Forge client."""

import json
import re
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / "src/main/java/dev/riftstrata"
GEO = ROOT / "src/main/resources/assets/riftstrata/geo"


def read(path):
    return (JAVA / path).read_text(encoding="utf-8")


def compact(text):
    return re.sub(r"\s+", "", text)


def outside_legacy_hide_box(camera_x, half_width, distance_squared):
    # At torso height, axis-aligned camera and entity center; no extrapolation to animated mesh.
    return camera_x > half_width and camera_x ** 2 < distance_squared


def verify():
    cases = (
        (.90, .56, 3.0),   # normal Eater section
        (1.10, .56, 4.0),  # large Eater section, same physical dimensions
        (1.40, 1.225, 3.25),  # Eye first-person body
        (1.20, 1.075, 3.8),  # adult Wyrm head
    )
    assert all(outside_legacy_hide_box(*case) for case in cases)
    eater = compact(read("client/EaterRenderer.java"))
    assert "if(eye.form()==Eater.ROOT)return;" in eater
    assert "if(eye.form()==Eater.SPIT&&eye.getPosition(partial)" in eater
    assert eater.count("getMainCamera()") == 1 and "eye.large()?4.0:3.0" not in eater
    assert ".sized(.2f,.2f)" in compact(read("Riftstrata.java"))
    assert ".sized(1.12f,1.12f)" in compact(read("Riftstrata.java"))
    assert "noPhysics=true;" in read("Eater.java")
    assert "getMainCamera()" not in read("client/EyeRenderer.java")
    wyrm = compact(read("client/EidolonRenderer.java"))
    assert "bone.setHidden(!wet);bone.setChildrenHidden(!wet);" in wyrm
    assert "getMainCamera()" not in wyrm
    assert "slot>=trail.size()" in wyrm
    envelope = compact(read("client/ArrivalRenderer.java"))
    assert "if(!mob.shouldRender(x,y,z))returnfalse;" in envelope
    assert "returnfrustum.isVisible(newAABB(" in envelope
    for file, geo_name, radius, lower, upper in (
        ("GuardianRenderer", "froststone_guardian", 3.0, -1.5, 5.5),
        ("RayRenderer", "rift_ray", 7.0, -4.0, 6.0),
    ):
        d = json.loads((GEO / f"{geo_name}.geo.json").read_text(encoding="utf-8"))["minecraft:geometry"][0]["description"]
        assert d["visible_bounds_width"] / 2 == radius
        assert d["visible_bounds_offset"][1] - d["visible_bounds_height"] / 2 == lower
        assert d["visible_bounds_offset"][1] + d["visible_bounds_height"] / 2 == upper
        assert f"visibleRig(boss,frustum,x,y,z,{radius},{lower},{upper})" in compact(read(f"client/{file}.java"))
    assert "boss.getType()==Riftstrata.RAY.get()&&visibleRig" in compact(read("client/RayRenderer.java"))
    assert "booleanisPushable(){returnfalse;}" in compact(read("FroststoneGuardian.java"))
    # King Slime's visible crown sits outside the actual vanilla culling
    # top at full health. Its cosmetic envelope scales with current width,
    # never changes the dynamic hitbox, and uses the existing distance gate.
    slime = compact(read("client/KingSlimeRenderer.java"))
    assert "floatscale=e.width()/4.2f;" in slime
    assert "visibleRig(e,frustum,x,y,z,3.75*scale,-1.0*scale,5.0*scale)" in slime
    assert "super.shouldRender(e,frustum,x,y,z)" in slime
    assert "EntityDimensions.scalable(width(),width()*.64f)" in compact(read("kingslime/KingSlime.java"))
    model=json.loads((GEO/"king_slime.geo.json").read_text(encoding="utf-8"))["minecraft:geometry"][0]
    royal=next(b for b in model["bones"] if b["name"]=="royal")
    crown=max(c["origin"][1]+c["size"][1] for c in royal["cubes"] if "rotation" not in c)/16
    assert crown==3.65625 and 4.2*.64+.5<3.37<crown
    assert model["description"]["visible_bounds_height"]==6 and model["description"]["visible_bounds_offset"][1]==2
    print("Presence 253: source contracts, four legacy exterior-camera counterexamples and dynamic slime crown envelope passed; no runtime or visual claim.")


if __name__ == "__main__":
    verify()
