"""Static verification of the three optional v0.16 railway rooms."""
import gzip
import json
import tempfile
from pathlib import Path
import generate_ancient as source


def block(build, position):
    return build.blocks[position][0]


def check():
    root = source.ROOT
    old = source.railway(source.outpost())
    candidate = source.living_railway(source.outpost())
    assert old.size == candidate.size
    changed = {pos for pos, value in candidate.blocks.items() if old.blocks.get(pos) != value}
    assert changed == {(x, y, z) for x in (5, 12, 19) for y, z in ((2, 0), (3, 0), (1, 1))}
    assert block(candidate, (11, 2, 7)) == "air"  # preserve the repair gap
    roles = ((5, "power"), (12, "storage"), (19, "quarters"))
    footprints = []
    for x, role in roles:
        room = source.living_rail_room(role)
        assert room.size == (7, 5, 9)
        parent = candidate.blocks[x, 2, 0]
        child = room.blocks[3, 1, 8]
        assert parent[2]["target"] == child[2]["name"]
        assert parent[2]["pool"] == source.T("riftbound:ancient/living_" + role)
        assert dict(parent[1])["orientation"] == "north_up"
        assert dict(child[1])["orientation"] == "south_up"
        assert block(room, (3, 2, 8)) == "air"  # two-block opening with air final state
        assert child[2]["final_state"] == source.T("minecraft:air")
        assert all(block(room, (3, 1, z)) == "air" for z in (4, 5, 6, 7))
        footprint = {(xx, zz) for xx in range(x - 3, x + 4) for zz in range(-9, 0)}
        assert not any(footprint & prior for prior in footprints)
        footprints.append(footprint)
        assert not any(name == "hopper" for name, _, _ in room.blocks.values())
        if role == "power":
            assert len(room.entities) == 1
            entity = room.entities[0]
            assert entity["nbt"] == source.C({"id": source.T("riftbound:copper_sentinel"), "PersistenceRequired": source.B(1)})
            assert entity["pos"] == source.L(6, (1.5, 1.0, 4.5))
            assert all(block(room, (1, y, 4)) == "air" for y in (1, 2))
        elif role == "quarters":
            assert len(room.entities) == 1
            assert room.entities[0]["nbt"] == source.C({"id": source.T("riftbound:ruin_scavenger"), "PersistenceRequired": source.B(1)})
            assert room.entities[0]["pos"] == source.L(6, (3.5, 1.0, 5.5))
            assert block(room, (3, 0, 5)) == "moss_block" and block(room, (3, 1, 5)) == "air"
        else:
            assert not room.entities
    power = source.living_rail_room("power")
    assert block(power, (3, 2, 1)) == "redstone_lamp"
    assert block(power, (3, 2, 2)) == "lever"
    assert dict(power.blocks[3, 2, 2][1]) == {"face": "wall", "facing": "south", "powered": "false"}
    assert json.loads((root / "worldgen/template_pool/ancient/start.json").read_bytes())["elements"][0]["element"]["location"] == "riftbound:ancient/waystation_living_railway"
    names = ["waystation_living_railway"] + ["living_" + role for _, role in roles]
    with tempfile.TemporaryDirectory() as temporary:
        source.ROOT = Path(temporary)
        try:
            source.main()
            for name in names:
                path = Path("structures/ancient", name + ".nbt")
                assert gzip.decompress((root / path).read_bytes()) == gzip.decompress((source.ROOT / path).read_bytes()), name
        finally:
            source.ROOT = root
    print("PASS: sockets, walkable entry lines, independent footprints, power layout, original track gap, reproducible NBT")


if __name__ == "__main__":
    check()
