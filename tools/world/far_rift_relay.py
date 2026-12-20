"""Generate an optional, compact Far Rift return relay from reusable vanilla blocks."""
import gzip
import struct
from far_rift_gate import DATA, compound, field, listfield, listints, mwrite, strtag

NAME = "far_rift_relay"
TEMPLATE = "far_rift/relay"


def blocks():
    out = {(x, 0, z): "minecraft:polished_blackstone_bricks"
           for x in range(7) for z in range(7)}
    for k in (0, 6):
        for x, z in ((k, 2), (2, k), (k, 4), (4, k)):
            out[x, 0, z] = "minecraft:chiseled_polished_blackstone"
    out[3, 0, 3] = "minecraft:chiseled_deepslate"
    out[3, 1, 3] = "minecraft:lodestone"
    out[3, 2, 3] = "minecraft:redstone_lamp"
    # The absent lever on the lamp is the only repair. Cardinal center approaches stay clear.
    for x in (1, 5):
        for z in (1, 5):
            out[x, 1, z] = "minecraft:polished_basalt"
            out[x, 2, z] = "minecraft:amethyst_block"
            out[x, 3, z] = "minecraft:polished_blackstone_brick_slab"
    return out


def make():
    voxels = blocks()
    palette = sorted(set(voxels.values()))
    entries = [compound(field(9, "pos", listints(pos)), field(3, "state", struct.pack(">i", palette.index(n))))
               for pos, n in sorted(voxels.items())]
    binary = compound(field(3, "DataVersion", struct.pack(">i", 3465)), field(9, "size", listints((7, 4, 7))),
                      field(9, "palette", listfield(10, [compound(field(8, "Name", strtag(n))) for n in palette])),
                      field(9, "blocks", listfield(10, entries)), field(9, "entities", listfield(10, [])))
    dest = DATA / ("structures/" + TEMPLATE + ".nbt")
    dest.parent.mkdir(parents=True, exist_ok=True)
    dest.write_bytes(gzip.compress(b"\x0a\x00\x00" + binary, compresslevel=9, mtime=0))
    mwrite("worldgen/template_pool/" + TEMPLATE, {"name": "riftstrata:" + TEMPLATE, "fallback": "minecraft:empty",
        "elements": [{"weight": 1, "element": {"element_type": "minecraft:single_pool_element",
        "location": "riftstrata:" + TEMPLATE, "processors": "minecraft:empty", "projection": "rigid"}}]})
    mwrite("tags/worldgen/biome/has_structure/" + NAME, {"replace": False,
        "values": ["riftstrata:far_rift_sky_isles", "riftstrata:far_rift_starlit_woods", "riftstrata:far_rift_shattered_court"]})
    mwrite("worldgen/structure/" + NAME, {"type": "riftstrata:" + NAME,
        "biomes": "#riftstrata:has_structure/" + NAME, "step": "surface_structures",
        "spawn_overrides": {}, "terrain_adaptation": "none", "start_pool": "riftstrata:" + TEMPLATE})
    mwrite("worldgen/structure_set/" + NAME, {"structures": [{"structure": "riftstrata:" + NAME, "weight": 1}],
        "placement": {"type": "minecraft:random_spread", "spacing": 37, "separation": 14, "salt": 127384133}})


if __name__ == "__main__":
    make()
