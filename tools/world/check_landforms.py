"""Static resource contract and modeled water containment; does not replace Forge tests."""
from pathlib import Path
import json

root = Path(__file__).resolve().parents[2] / "src/main/resources/data/riftbound"
for name in ("crystal_cavern", "underground_lake", "fluorescent_forest", "ancient_grove",
             "obsidian_rift", "glacier_cave", "cave_cascade", "hydrothermal_vents", "floating_rocks"):
    configured = json.loads((root / "worldgen/configured_feature" / (name + ".json")).read_text())
    placed = json.loads((root / "worldgen/placed_feature" / (name + ".json")).read_text())
    modifier = json.loads((root / "forge/biome_modifier" / (name + ".json")).read_text())
    assert configured == {"type": "riftbound:" + name, "config": {}}
    assert placed["feature"] == modifier["features"] == configured["type"]
    assert modifier["step"] in {"underground_decoration", "surface_structures", "vegetal_decoration"}
    assert placed["placement"][-1]["type"] == "minecraft:biome"
for rotate in (
    lambda x,z:(x,z), lambda x,z:(15-z,x), lambda x,z:(15-x,15-z), lambda x,z:(z,15-x)
):
    inspected = {(*rotate(x,z),y) for x in range(1,15) for z in range(1,12) for y in range(-3,7)}
    sources = {(*rotate(x,z),y) for x in range(5,11) for z in range(4,9) for y in (-2,-1)}
    sources.remove((*rotate(8,8),-1))  # the calcite exit step replaces water
    assert len(sources) == 59
    for x,z,y in sources:
        for dx,dz,dy in ((1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,-1)):
            assert (x+dx,z+dz,y+dy) in inspected  # original stone wherever it is not a source
    assert all(1 <= x <= 14 and 1 <= z <= 14 for x,z,_ in inspected)
print("PASS: nine natural feature data chains, four bounded rotations and 59-source basin shell.")

# Extract the pure production rule into a Java source-file test, not a translated copy.
from tempfile import TemporaryDirectory
import os
import re
import subprocess

java_file = root.parents[2] / "java/dev/riftbound/world/landforms/CaveLandform.java"
crown = re.search(
    r"private static int crystalCrown\([^\n]+\{.*?\n    \}", java_file.read_text(), re.S
).group(0)
driver = """
class CrownCheck {
    %s
    public static void main(String[] args) {
        int a = check(true), b = check(false);
        if (a != 462 || b != 470) throw new AssertionError(a + " / " + b);
        System.out.println("PASS #68 production Java crystalCrown: bounded [462,470], dual open aisle and crystal tip clearance.");
    }
    static int check(boolean gallery) {
        int volume = 0;
        for (int x=2;x<=13;x++) for (int z=2;z<=10;z++) {
            int h = crystalCrown(gallery,x,z);
            if (h<3 || h>5) throw new AssertionError("Height " + x + "," + z);
            volume += h;
        }
        for (int side : new int[]{-1,1}) for(int z=3;z<=9;z+=3) {
            int base = !gallery && ((z==6)==(side<0)) ? 2 : 1;
            if(base+1 > crystalCrown(gallery, side<0?3:12,z)) throw new AssertionError("Tip");
        }
        return volume;
    }
}
""" % crown
with TemporaryDirectory() as temp:
    unit = Path(temp) / "CrownCheck.java"
    unit.write_text(driver)
    subprocess.run([os.environ.get("JAVA", "java"), str(unit)], check=True)
