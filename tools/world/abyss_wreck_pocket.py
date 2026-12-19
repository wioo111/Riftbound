"""Optional flooded storeroom behind the old wreck's upper-hull opening."""

RID = "trench_wreck_pocket"
POCKET_MIN = (9, 24, 0)
POCKET_MAX = (17, 29, 3)
HATCH_X = (12, 15)
CACHE = (10, 26, 1)
CACHE_APPROACH = (10, 26, 2)

def append_wreck_pocket(build, tagmap, strtag):
    """Append only: every original structure cell is an immutable constraint."""
    def add(x, y, z, block, entity=None, **state):
        if (x,y,z) in build.blocks:
            raise ValueError(f"Wreck pocket would replace an original block at {(x,y,z)}")
        build.put(x,y,z,block,entity,**state)

    for x in range(9,18):
        for y in range(24,30):
            for z in range(0,4):
                if z==3 and x in HATCH_X and y in (27,28):
                    block="water"
                elif (x,y,z)==CACHE:
                    add(x,y,z,"barrel",tagmap({
                        "id":strtag("minecraft:barrel"),
                        "LootTable":strtag("riftbound:chests/abyss/supply"),
                    }), facing="up", open="false")
                    continue
                elif (x,y,z)==(11,28,3):
                    block="sea_lantern"  # stable old palette, passive cue beside the nearer hatch
                elif x in (9,17) or z in (0,3) or y in (24,29):
                    block="dark_oak_planks"
                elif z==1 and x in (11,13) and y in (25,26,27):
                    add(x,y,z,"stripped_dark_oak_log",axis="y")  # short sight baffles, never a gate
                    continue
                else:
                    block="water"
                add(x,y,z,block)

    # Lower approach cells in the hull itself were already water in both reference routes.
    # Add their upper water clearance only where the original template did not own a block.
    for x in HATCH_X:
        for z in (4,5):
            low=build.blocks.get((x,27,z))
            if not low or low[0][0]!="minecraft:water":
                raise ValueError(f"Original wreck water seam missing at {(x,27,z)}")
            add(x,28,z,"water")
