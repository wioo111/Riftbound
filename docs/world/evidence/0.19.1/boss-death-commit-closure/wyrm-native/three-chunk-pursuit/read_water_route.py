#!/usr/bin/env python3
"""Read-only 12001 route gate: use the same sealed Anvil world that preceded private Forge pursuit."""
from pathlib import Path
import argparse, gzip, hashlib, json, sys

ap = argparse.ArgumentParser()
ap.add_argument("world", type=Path)
ap.add_argument("--decoder", type=Path, default=Path("tools/fixtures/wayfinding/inspect_dry_route.py"))
a = ap.parse_args()
world = a.world.resolve(strict=True)
sys.argv = ["water-route", str(world), "12001"]
namespace = {}
decoder_bytes = a.decoder.read_bytes()
prefix = decoder_bytes.decode().split("# Geometry proof", 1)[0]
exec(compile(prefix, str(a.decoder), "exec"), namespace)
decode = namespace["nbt"]
state = namespace["state"]
get_chunk = namespace["chunk"]
seed = decode(gzip.decompress((world / "level.dat").read_bytes()))["Data"]["WorldGenSettings"]["seed"]
assert seed == 12001, seed
chunks = sorted({(x >> 4, z >> 4) for x in range(330, 380) for z in range(-547, -544)})
assert all(get_chunk("region", cx, cz)["Status"] == "minecraft:full" for cx, cz in chunks), chunks
cells = [(x, y, z) for x in range(330, 380) for y in range(47, 51) for z in range(-547, -544)]
dry = [(p, state(*p)) for p in cells if state(*p) != "minecraft:water"]
assert not dry, dry
print(json.dumps({
  "seed": seed, "full_chunks": chunks, "route_xyz": [[330,48,-546],[379,48,-546]],
  "borders_x": [336,352,368], "actual_water_cells":len(cells), "non_water_cells":len(dry),
  "raw_region_sha256": hashlib.sha256((world/"region/r.0.-2.mca").read_bytes()).hexdigest(),
  "raw_level_dat_sha256": hashlib.sha256((world/"level.dat").read_bytes()).hexdigest(),
  "decoder_sha256": hashlib.sha256(decoder_bytes).hexdigest()
}, indent=2))
