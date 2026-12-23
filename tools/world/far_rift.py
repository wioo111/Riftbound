"""Generate the Far Rift data pack using vanilla 1.20.1 density operators."""
from pathlib import Path
import json

ROOT = Path(__file__).resolve().parents[2] / "src/main/resources/data/riftstrata"
SPECS = {
    "far_rift_sky_isles": (0.64, 0x46345D, 0x382457, "minecraft:end_stone", [-1.0, -0.04], [-1.0, -0.05]),
    "far_rift_starlit_woods": (0.70, 0x384E68, 0x2F2858, "minecraft:moss_block", [-1.0, -0.04], [-0.05, 1.0]),
    "far_rift_void_wastes": (0.46, 0x493253, 0x34204C, "minecraft:cobbled_deepslate", [-0.04, 1.0], [-1.0, -0.05]),
    "far_rift_shattered_court": (0.55, 0x593F69, 0x46295E, "minecraft:smooth_basalt", [-0.04, 1.0], [-0.05, 1.0]),
}
# Sparse local-only additions, using the vanilla inline SoundEvent codec.
# Preserve cave mood; no loop, custom registration or server tick task.
AIRSTONE = "riftstrata:far_rift_airstone"
STARLIT_POOL = "riftstrata:starlit_pool"
AIRSTONE_BIOMES = {"far_rift_sky_isles", "far_rift_shattered_court"}
ADDITIONS = {
    "far_rift_sky_isles": ("ambient.far_rift.sky_isles", 0.0008),
    "far_rift_void_wastes": ("ambient.far_rift.void_wastes", 0.0005),
    "far_rift_starlit_woods": ("ambient.far_rift.starlit_woods", 0.00065),
    "far_rift_shattered_court": ("ambient.far_rift.shattered_court", 0.00055),
}


def write(path, obj):
    path = ROOT / (path + ".json")
    path.parent.mkdir(parents=True, exist_ok=True)
    # Keep generated, tracked UTF-8/LF bytes stable on Windows and Linux.
    path.write_bytes((json.dumps(obj, ensure_ascii=False, indent=2) + "\n").encode("utf-8"))

def typed(kind, **data):
    return {"type": "minecraft:" + kind, **data}

def noise(name, h, v):
    return typed("noise", noise="minecraft:" + name, xz_scale=h, y_scale=v)

def op(name, a, b):
    return typed(name, argument1=a, argument2=b)

def gradient(a, b, low, high):
    return typed("y_clamped_gradient", from_y=a, to_y=b, from_value=low, to_value=high)

def block(name):
    return typed("block", result_state={"Name": name})

def choose(field, low, high, in_range, other):
    return typed("range_choice", input=field, min_inclusive=low, max_exclusive=high,
                 when_in_range=in_range, when_out_of_range=other)

def write_airstone():
    write("worldgen/configured_feature/far_rift_airstone", typed("simple_block",
        config={"to_place": typed("simple_state_provider", state={"Name": "minecraft:amethyst_block"})}))
    air = ["minecraft:air", "minecraft:cave_air"]
    blocks = ["minecraft:end_stone", "minecraft:smooth_basalt"]
    predicates = [typed("matching_blocks", offset=[0, -1, 0], blocks=blocks)]
    predicates.extend(typed("matching_blocks", offset=[0, y, 0], blocks=air) for y in (0, 1, 2))
    write("worldgen/placed_feature/far_rift_airstone", {"feature": AIRSTONE, "placement": [
        typed("rarity_filter", chance=16), typed("in_square"),
        typed("heightmap", heightmap="MOTION_BLOCKING_NO_LEAVES"),
        typed("block_predicate_filter", predicate=typed("all_of", predicates=predicates)),
        typed("biome")]})


def write_starlit_pool():
    write("worldgen/configured_feature/starlit_pool", {"type": STARLIT_POOL, "config": {}})
    write("worldgen/placed_feature/starlit_pool", {"feature": STARLIT_POOL, "placement": [
        typed("rarity_filter", chance=3), typed("in_square"),
        typed("heightmap", heightmap="MOTION_BLOCKING_NO_LEAVES"), typed("biome")]})


def make():
    biomes = []
    # Independently varying seeded horizontal climate fields, no per-player or per-chunk Java scan.
    temperature = noise("temperature", 0.74, 0.0)
    humidity = noise("vegetation", 0.63, 0.0)
    for biome, (heat, fog, sky, surface, t, h) in SPECS.items():
        key = "riftstrata:" + biome
        biomes.append({"biome": key, "parameters": {"temperature": t, "humidity": h, "continentalness": 0,
            "erosion": 0, "weirdness": 0, "depth": 0, "offset": 0}})
        # No vanilla End spike/dragon features and no unrelated default spawn tables.
        effects = {"fog_color": fog, "sky_color": sky, "water_color": 0x39778E, "water_fog_color": 0x25475C,
            "mood_sound": {"sound": "minecraft:ambient.cave", "tick_delay": 6000, "block_search_extent": 8, "offset": 2.0}}
        if biome in ADDITIONS:
            sound, chance = ADDITIONS[biome]
            effects["additions_sound"] = {"sound": {"sound_id": "riftstrata:" + sound}, "tick_chance": chance}
        additions = [[] for _ in range(11)]
        airstone = biome in AIRSTONE_BIOMES
        if airstone:
            additions[9].append(AIRSTONE)  # VEGETAL_DECORATION
            effects["mood_sound"]["offset"] = 2  # Retain merged resource formatting.
        if biome == "far_rift_starlit_woods":
            additions[9].append(STARLIT_POOL)
        write("worldgen/biome/" + biome, {"temperature": heat, "downfall": 0 if airstone else 0.0, "has_precipitation": False,
            "effects": effects,
            "carvers": {}, "features": additions, "spawners": {}, "spawn_costs": {}})
        write("tags/worldgen/biome/has_structure/" + biome, {"replace": False, "values": [key]})
    write_airstone()
    write_starlit_pool()
    write("tags/worldgen/biome/far_rift", {"replace": False, "values": [b["biome"] for b in biomes]})
    write("dimension/far_rift", {"type":"riftstrata:far_rift", "generator":{"type":"minecraft:noise",
        "biome_source":{"type": "minecraft:multi_noise", "biomes": biomes}, "settings":"riftstrata:far_rift"}})
    write("dimension_type/far_rift", {"ambient_light":0.13, "bed_works":False, "coordinate_scale":1.0,
        "effects":"riftstrata:far_rift", "fixed_time":13000, "has_ceiling":False, "has_raids":False, "has_skylight":True,
        "height":128, "logical_height":128, "min_y":0, "infiniburn":"#minecraft:infiniburn_overworld",
        "monster_spawn_block_light_limit":0, "monster_spawn_light_level":{"type":"minecraft:uniform",
        "value":{"min_inclusive":0,"max_inclusive":7}}, "natural":False, "piglin_safe":False,
        "respawn_anchor_works":False, "ultrawarm":False})
    # A horizontal continental footprint creates gaps; vertical attenuation confines the mass to floating shelves.
    shelf = typed("cache_2d", argument=op("add", -0.20, op("mul", 1.30, noise("continentalness", 2.80, 0.0))))
    # Vanilla end-islands density stabilizes the central landing island.
    # Decorative shelf noise still creates gaps away from the central platform.
    center_island = typed("cache_2d", argument=op("add", -0.21,
        op("mul", 0.64, typed("end_islands"))))
    shelf = op("max", shelf, center_island)
    # Climate and terrain are independent; a resolved Wastes biome can otherwise
    # be several full chunks of air with no habitat. Add a lower shelf deep
    # inside that biome's climate bands, retaining openings and the existing mass.
    quiet_gaps = choose(noise("erosion", 3.45, 0.0), -.34, 10.0, .32, -2.0)
    wastes = choose(temperature, .04, 10.0, choose(humidity, -10.0, -.09, quiet_gaps, -2.0), -2.0)
    shelf = op("max", shelf, typed("cache_2d", argument=wastes))
    joints = op("mul", 0.26, noise("ridge", 1.4, 1.10))
    low = gradient(38, 62, -1.65, 0.0)
    high = gradient(70, 101, 0.0, -1.65)
    body = op("add", op("add", low, high), shelf)
    final = typed("interpolated", argument=op("add", body, joints))
    fields = {k:0.0 for k in ("barrier","fluid_level_floodedness","fluid_level_spread","lava",
        "continents","erosion","depth","ridges","vein_toggle","vein_ridged","vein_gap")}
    fields.update(temperature=temperature, vegetation=humidity, initial_density_without_jaggedness=body, final_density=final)
    floor_rules=[typed("condition", if_true={"type":"minecraft:biome", "biome_is":["riftstrata:"+name]}, then_run=block(v[3]))
        for name,v in SPECS.items()]
    floor=typed("condition", if_true={"type":"minecraft:stone_depth", "offset":0,"add_surface_depth":False,
        "secondary_depth_range":0,"surface_type":"floor"}, then_run=typed("sequence",sequence=floor_rules))
    write("worldgen/noise_settings/far_rift", {"aquifers_enabled":False,"default_block":{"Name":"minecraft:end_stone"},
        "default_fluid":{"Name":"minecraft:air"},"disable_mob_generation":False,"legacy_random_source":False,
        "noise":{"min_y":0,"height":128,"size_horizontal":2,"size_vertical":1},"noise_router":fields,
        "ore_veins_enabled":False,"sea_level":0,"spawn_target":[],"surface_rule":typed("sequence",sequence=[floor,block("minecraft:end_stone")])})

if __name__ == "__main__":
    make()
