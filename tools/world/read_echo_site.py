"""Read exact #78 Tide/Court evidence from a copied MC 1.20.1 save. Never writes."""
from argparse import ArgumentParser
from hashlib import sha256
import json
from pathlib import Path
import sys
from uuid import UUID

import nbtlib

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "fixtures" / "ancient"))
from verify_natural import Regions

TIDE = "riftbound:abyss_trench"
COURT = "riftbound:far_rift/sites/collapsed_palace"
TEMPLATES = {TIDE: {"riftbound:abyss/trench", "riftbound:abyss/thermal", "riftbound:abyss/trench_living", "riftbound:abyss/thermal_living"}, COURT: {COURT}}
ROTATIONS = {"NONE": lambda x,z:(x,z), "CLOCKWISE_90": lambda x,z:(-z,x),
             "CLOCKWISE_180": lambda x,z:(-x,-z), "COUNTERCLOCKWISE_90": lambda x,z:(z,-x)}
FRAME = {"minecraft:prismarine", "minecraft:prismarine_bricks", "minecraft:dark_prismarine", "minecraft:sea_lantern"}
FLOOR = {"minecraft:smooth_basalt", "minecraft:polished_blackstone_bricks"}
AIR = {"minecraft:air", "minecraft:cave_air", "minecraft:void_air"}
PATH = ([(8,1,z) for z in range(3)] + [(x,1,2) for x in range(9,12)]
        + [(11,1,z) for z in range(3,17)] + [(x,1,16) for x in range(10,7,-1)]
        + [(8,1,z) for z in range(17,19)])


class Hold(ValueError):
    pass


def need(ok, reason):
    if not ok:
        raise Hold(reason)


def sign(n, width):
    return (n ^ (1 << (width-1))) - (1 << (width-1))


def pos(n):
    v = int(n) & ((1 << 64)-1)
    return sign((v>>38)&0x3ffffff,26), sign(v&0xfff,12), sign((v>>12)&0x3ffffff,26)


def uuid(values):
    need(len(values) == 4, "Malformed UUID")
    return str(UUID(int=sum((int(value)&0xffffffff) << ((3-i)*32) for i,value in enumerate(values))))


def digest(path):
    return sha256(path.read_bytes()).hexdigest() if path.is_file() else None


def stored(path, key):
    if not path.is_file():
        return [], None
    saved = nbtlib.load(path)
    need("data" in saved and key in saved["data"], f"Malformed {path.name}: missing {key}")
    return list(saved["data"][key]), digest(path)


def structure(regions, coords, structure_id):
    chunk = regions.chunk(*coords)
    need(chunk is not None and str(chunk.get("Status", "")).split(":")[-1] == "full", "Not a saved FULL start chunk")
    need((int(chunk.get("xPos", 999999999)), int(chunk.get("zPos", 999999999))) == tuple(coords),
         "Start chunk on-disk coordinates mismatch")
    entry = chunk.get("structures",{}).get("starts",{}).get(structure_id)
    need(entry is not None and str(entry.get("id","")) == structure_id, "Requested natural start missing")
    need((int(entry["ChunkX"]), int(entry["ChunkZ"])) == tuple(coords), "Natural start coordinates mismatch")
    need(len(entry["Children"]) == 1, "Expected one exact native pool piece")
    piece = entry["Children"][0]
    template = str(piece["pool_element"].get("location", ""))
    need(template in TEMPLATES[structure_id], f"Incorrect pool template {template}")
    origin = tuple(int(piece[f"Pos{axis}"]) for axis in "XYZ")
    turn = str(piece["rotation"]).upper()
    need(turn in ROTATIONS, "Unknown saved cardinal rotation")
    bounds = tuple(map(int,piece["BB"]))
    need(len(bounds) == 6 and all(bounds[i] <= bounds[i+3] for i in range(3)), "Invalid piece bounding box")

    def inside(p):
        return all(bounds[i] <= p[i] <= bounds[i+3] for i in range(3))

    def transform(local):
        x,y,z = local
        x,z = ROTATIONS[turn](x,z)
        transformed = origin[0]+x, origin[1]+y, origin[2]+z
        need(inside(transformed), f"Canonical anchor outside actual piece: {transformed}")
        return transformed

    info = dict(start_chunk=coords, piece_template=template, piece_origin=origin, rotation=turn, bounding_box=bounds)
    return info, transform, inside


def block(regions, point):
    found = regions.block(*point)
    need(found is not None, f"Block not read from a saved FULL chunk: {point}")
    return found


def tide(regions, transform, inside, save, now, expect, fixture, decoy_core=None, decoy_gap=None):
    rows, doc_hash = stored(save / "data/riftbound_tidal_echo.dat", "Cores")
    need(len(rows) <= 8, "Tide ledger exceeds runtime capacity")
    core, gap, footing, opposite = map(transform, ((25,13,6),(25,13,8),(25,12,8),(25,13,4)))
    states = {name:block(regions,p) for name,p in zip(("core","gap","footing","opposite"),(core,gap,footing,opposite))}
    seen = {}
    for entry in rows:
        coords = pos(entry["Pos"])
        need(coords not in seen, "Duplicate tide core in durable ledger")
        need("Gap" in entry and "Expiry" in entry and "Active" in entry, "Incomplete persisted tide entry")
        seen[coords] = dict(gap=pos(entry["Gap"]), expires=int(entry["Expiry"]), active=bool(entry["Active"]))
    record = seen.get(core)
    fixture_notes = {}
    if fixture == "legacy":
        need(expect == "absent" and states["core"] != "minecraft:conduit"
             and states["footing"] == "minecraft:tuff" and states["opposite"] != "minecraft:prismarine",
             "Not an original pre-conduit shared-ID specimen")
    else:
        need(states["core"] == "minecraft:conduit" and states["footing"] == "minecraft:shroomlight"
             and states["opposite"] == "minecraft:prismarine", "Missing native post-conduit fingerprints")
        if fixture == "decoy":
            need(expect == "absent" and decoy_core and decoy_gap, "Supply both observed wrong anchors")
            need(decoy_core != core and decoy_gap != gap and inside(decoy_core) and inside(decoy_gap),
                 "Decoy must be in the same natural piece and distinct from both canonical anchors")
            need(block(regions,decoy_core) == "minecraft:conduit" and block(regions,decoy_gap) in FRAME,
                 "Decoy physical core or frame not observed")
            need(decoy_core not in seen, "Wrong in-piece core appears in Tide ledger")
            fixture_notes = dict(decoy_core=decoy_core,decoy_gap=decoy_gap)
    if expect == "active":
        need(states["gap"] in FRAME, "Exact frame gap not repaired")
        need(record and record["active"] and record["gap"] == gap and 0 < record["expires"] - now <= 1200,
              "Missing/wrong/expired active natural Tide receipt")
    else:
        need(record is None, "Expected no selected tide record")
    return dict(file_sha256=doc_hash, exact_core=core, exact_gap=gap, current_blocks=states,
                site_record=record, ledger_rows=len(rows), **fixture_notes)


def court(regions, transform, save, expect, victory, route, before_save=None):
    def book(root):
        entries, digest_ = stored(root / "data/riftbound_court_bypass_echo.dat", "Courts")
        need(len(entries) <= 256, "Court ledger exceeds runtime capacity")
        records, actors = {}, set()
        for entry in entries:
            home, actor = pos(entry["Home"]), uuid(entry["Victory"])
            need(home not in records and actor not in actors, "Duplicate court home or victory UUID")
            records[home] = actor
            actors.add(actor)
        return records, digest_

    records, doc_hash = book(save)
    home, lamp = map(transform, ((8,1,9),(6,1,8)))
    found = records.get(home)
    need(block(regions,lamp) == "minecraft:sea_lantern", "Exact original court lamp absent")
    if expect == "victory":
        need(victory and found == str(victory), "No exact persisted court victory UUID")
    else:
        need(found is None and (not victory or str(victory) not in records.values()), "Unexpected court discovery")
    blocked = []
    for tile in PATH:
        p = transform(tile)
        floor, feet, head = [block(regions,(p[0],p[1]+dy,p[2])) for dy in (-1,0,1)]
        if floor not in FLOOR or feet not in AIR or head not in AIR:
            blocked.append(dict(pos=p,floor=floor,feet=feet,head=head))
    need((route == "clear") == (not blocked), "Saved bypass clearance differs from expected")
    before_receipt = None
    if before_save is not None:
        before, before_sha = book(before_save)
        need({k:v for k,v in before.items() if k != home} == {k:v for k,v in records.items() if k != home},
             "Unrelated court records changed during this isolated case")
        old = before.get(home)
        need(old is None or old == found, "Repeat victory rewrote existing durable discovery UUID")
        before_receipt = dict(file_sha256=before_sha, previous_site_victory=old)
    return dict(file_sha256=doc_hash, exact_home=home, exact_lamp=lamp, site_victory=found, path_tiles=len(PATH),
                route="blocked" if blocked else "clear", blockers=blocked, ledger_rows=len(records), before=before_receipt)


def main():
    p = ArgumentParser()
    p.add_argument("case", choices=("tide","court"))
    p.add_argument("save_copy", type=Path)
    p.add_argument("--start-chunk", nargs=2, type=int, required=True)
    p.add_argument("--seed", type=int, required=True)
    p.add_argument("--expect", choices=("active","victory","absent"), required=True)
    p.add_argument("--fixture", choices=("current","legacy","decoy"), default="current")
    p.add_argument("--decoy-core", nargs=3, type=int)
    p.add_argument("--decoy-gap", nargs=3, type=int)
    p.add_argument("--route", choices=("clear","blocked"), default="clear")
    p.add_argument("--victory", type=UUID)
    p.add_argument("--before-copy", type=Path)
    args = p.parse_args()
    level = args.save_copy / "level.dat"
    d = nbtlib.load(level)["Data"]
    need(int(d["WorldGenSettings"]["seed"]) == args.seed, "Wrong saved world seed")
    if args.before_copy:
        other = nbtlib.load(args.before_copy / "level.dat")["Data"]
        need(int(other["WorldGenSettings"]["seed"]) == args.seed and int(other["Time"]) <= int(d["Time"]),
             "Baseline seed or saved game-tick order mismatch")
    dimension = args.save_copy if args.case == "tide" else args.save_copy / "dimensions/riftbound/far_rift"
    world = Regions(dimension / "region")
    key = TIDE if args.case == "tide" else COURT
    site, transform, inside = structure(world,args.start_chunk,key)
    if key == TIDE:
        need(args.expect in ("active","absent") and not args.before_copy, "Tide accepts active/absent single snapshot")
        result = tide(world,transform,inside,dimension,int(d["Time"]),args.expect,args.fixture,
                      tuple(args.decoy_core) if args.decoy_core else None,tuple(args.decoy_gap) if args.decoy_gap else None)
    else:
        need(args.expect in ("victory","absent") and args.fixture == "current", "Court expects victory/absent")
        baseline = args.before_copy
        if baseline:
            baseline = baseline / "dimensions/riftbound/far_rift"
            old_site,_,_ = structure(Regions(baseline / "region"),args.start_chunk,COURT)
            need(old_site == site, "Copied baseline court template/rotation/coordinates mismatch")
        result = court(world,transform,dimension,args.expect,args.victory,args.route,baseline)
    cx,cz = args.start_chunk
    origin_sha = digest(dimension / "region" / f"r.{cx//32}.{cz//32}.mca")
    print(json.dumps(dict(result="saved-evidence-match",case=args.case,seed=args.seed,tick=int(d["Time"]),
                          level_dat_sha256=digest(level), start_region_sha256=origin_sha,
                          natural_structure=site, receipt=result,
                          limitations="Saved snapshot only; verify exact Forge/JAR, live action, death or conduit and copy chain separately."),
                     indent=2))


if __name__ == "__main__":
    try:
        main()
    except (Hold, KeyError, TypeError, IndexError, OSError, RuntimeError) as error:
        raise SystemExit(f"HOLD: {error}") from None
