"""Offline stable-output and contract check. Does not launch Minecraft."""
import json
import os
from pathlib import Path
import subprocess
import sys
from tempfile import TemporaryDirectory

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "src/main/resources/assets/riftbound"
DATA = ROOT / "src/main/resources/data/riftbound"
JAVA = ROOT / "src/main/java/dev/riftbound"

GEOMETRY = "geo/lantern_jelly.geo.json"
ANIMATION = "animations/lantern_jelly.animation.json"
TEXTURE = "textures/entity/lantern_jelly.png"
GLOW = "textures/entity/lantern_jelly_glowmask.png"


def read(path):
    return json.loads(path.read_bytes())


def check():
    geo = read(ASSETS / GEOMETRY)["minecraft:geometry"][0]
    clips = read(ASSETS / ANIMATION)["animations"]
    bones = geo["bones"]
    assert geo["description"]["identifier"] == "geometry.lantern_jelly"
    texture = Image.open(ASSETS / TEXTURE).convert("RGBA")
    glow = Image.open(ASSETS / GLOW).convert("RGBA")
    assert texture.size == glow.size == (128, 128)
    base_bytes, glow_bytes = texture.tobytes(), glow.tobytes()
    assert all(not glow_bytes[i+3] or glow_bytes[i:i+4] == base_bytes[i:i+4]
               for i in range(0, len(glow_bytes), 4))
    base_count = sum(alpha != 0 for alpha in base_bytes[3::4])
    glow_count = sum(alpha != 0 for alpha in glow_bytes[3::4])
    assert 1 <= glow_count < base_count / 4
    seen = {}
    uv = set()
    cubes = 0
    for bone in bones:
        name = bone["name"]
        assert name not in seen
        assert "parent" not in bone or bone["parent"] in seen
        seen[name] = bone
        for cube in bone["cubes"]:
            w, h, d = cube["size"]
            u0, v0 = cube["uv"]
            assert w >= 1 and h >= 1 and d >= 1
            assert u0 + 2*(w+d) <= texture.width and v0 + h+d <= texture.height
            footprint = {(u, v) for u in range(u0, u0+2*(w+d)) for v in range(v0, v0+h+d)}
            assert not uv & footprint
            uv |= footprint
            cubes += 1
    assert len(seen) == 11 and cubes >= 20
    assert set(clips) == {"idle", "swim", "hurt", "death"}
    for name, clip in clips.items():
        assert clip["loop"] == (name in ("idle", "swim"))
        for bone, tracks in clip["bones"].items():
            assert bone in seen
            for frames in tracks.values():
                assert min(map(float, frames)) == 0
                assert abs(max(map(float, frames)) - clip["animation_length"]) < 1e-8
                if clip["loop"]:
                    assert next(iter(frames.values())) == list(frames.values())[-1]

    assert read(DATA / "forge/biome_modifier/lantern_jelly.json") == {
        "type": "forge:add_spawns", "biomes": "#riftbound:has_structure/abyss_trench",
        "spawners": {"type": "riftbound:lantern_jelly", "weight": 3, "minCount": 1, "maxCount": 2}}
    assert set(read(DATA / "tags/worldgen/biome/has_structure/abyss_trench.json")["values"]) == {
        "minecraft:deep_ocean", "minecraft:deep_cold_ocean", "minecraft:deep_lukewarm_ocean"}
    assert read(DATA / "loot_tables/entities/lantern_jelly.json")["pools"] == []
    entity = (JAVA / "world/abyss/LanternJelly.java").read_text()
    registry = (JAVA / "world/abyss/AbyssEcology.java").read_text()
    renderer = (JAVA / "client/LanternJellyRenderer.java").read_text()
    assert "depth >= 6 && depth <= 30" in entity
    assert entity.count("is(FluidTags.WATER)") == 3
    assert "RandomSwimmingGoal(this, 0.85, 65)" in entity
    assert not any(v in entity for v in ("setBlock(", "getEntities(", "doHurtTarget(", "getChunk("))
    assert "MobCategory.WATER_AMBIENT" in registry and "SpawnPlacements.Type.IN_WATER" in registry
    assert "AutoGlowingGeoLayer" in renderer
    with TemporaryDirectory() as target:
        subprocess.run([sys.executable, str(ROOT / "tools/world/lantern_jelly.py"), "--output", target],
                       check=True, env=dict(os.environ, PYTHONDONTWRITEBYTECODE="1"))
        for relative in (GEOMETRY, ANIMATION, TEXTURE, GLOW):
            assert (Path(target) / relative).read_bytes() == (ASSETS / relative).read_bytes(), relative
    print(f"PASS lantern_jelly: {len(bones)} bones; {cubes} independent box-UV meshes; {len(clips)} clips; "
          f"{glow_count}/{base_count} emissive pixels; online natural-spawn/test still pending")


if __name__ == "__main__":
    check()
