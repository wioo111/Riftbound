"""Read-only bounded evidence from a stopped Forge 1.20.1 Far Rift save."""
from argparse import ArgumentParser
from collections import Counter
from hashlib import sha256
from math import floor, isfinite
from pathlib import Path
from zipfile import ZipFile
import gzip
import json
import re
import struct
import sys
import uuid
import zlib

sys.path.insert(0, str(Path(__file__).resolve().parents[2] / "world"))
from check_abyss import nbt_lite

SPECIES = {
    "star_deer": ("sky_isles", "starlit_woods"),
    "crystal_butterfly": ("shattered_court", "starlit_woods"),
    "floating_whale": ("sky_isles",),
    "rock_shell": ("shattered_court", "void_wastes"),
    "rift_hound": ("starlit_woods", "void_wastes"),
    "void_eel": ("void_wastes",),
    "lost_sentinel": ("shattered_court", "void_wastes"),
    "court_guard": ("shattered_court",),
}
BIOMES = {f"riftstrata:far_rift_{b}" for value in SPECIES.values() for b in value}
DIMENSION = Path("dimensions/riftstrata/far_rift")
AIR = {"minecraft:air", "minecraft:cave_air", "minecraft:void_air"}
LIQUID = {"minecraft:water", "minecraft:lava", "minecraft:bubble_column"}
MAX_RAW = 16 * 1024 * 1024
SUSPECT = re.compile(r"(?:^|[\s:/])(?:summon|spawnpoint|spawnmob|forceload|place|setblock|fill|clone|function|data\s+merge)\s", re.I)


def digest(path):
    out = sha256()
    with path.open("rb") as stream:
        for piece in iter(lambda: stream.read(1024 * 1024), b""):
            out.update(piece)
    return out.hexdigest()


def inflate(data, kind):
    if kind == 3:
        if len(data) > MAX_RAW:
            raise ValueError("Raw region record exceeds reader budget")
        return data
    if kind not in (1, 2):
        raise ValueError(f"Unsupported region compression {kind}; no implicit larger read")
    decomp = zlib.decompressobj(31 if kind == 1 else 15)
    out = decomp.decompress(data, MAX_RAW + 1)
    if len(out) > MAX_RAW or not decomp.eof or decomp.unused_data:
        raise ValueError("Compressed region record is invalid or exceeds reader budget")
    return out


def read_chunk(folder, cx, cz):
    file = folder / f"r.{cx // 32}.{cz // 32}.mca"
    if not file.is_file() or file.stat().st_size == 0:
        return None
    with file.open("rb") as stream:
        stream.seek(4 * ((cx % 32) + 32 * (cz % 32)))
        header = stream.read(4)
        if len(header) != 4:
            raise ValueError(f"Missing region slot header: {file} {(cx,cz)}")
        sector, count = int.from_bytes(header[:3], "big"), header[3]
        if not sector and not count:
            return None
        if sector < 2 or count < 1 or (sector + count) * 4096 > file.stat().st_size:
            raise ValueError(f"Region slot outside allocated sectors: {file} {(cx,cz)}")
        stream.seek(sector * 4096)
        length, kind = struct.unpack(">IB", stream.read(5))
        if length < 2 or length > count * 4096 - 4 or kind & 128:
            raise ValueError(f"Invalid/external region record: {file} {(cx,cz)}")
        encoded = stream.read(length-1)
        if len(encoded) != length-1:
            raise ValueError(f"Truncated region record: {file} {(cx,cz)}")
    return nbt_lite(inflate(encoded, kind))


def packed(data, index, bits):
    per = 64 // bits
    return (int(data[index // per]) >> (bits * (index % per))) & ((1 << bits) - 1)


def palette(container, index, minimum):
    choices = container["palette"]
    if len(choices) == 1:
        return choices[0]
    bits = max(minimum, (len(choices) - 1).bit_length())
    return choices[packed(container["data"], index, bits)]


class Terrain:
    def __init__(self, chunk):
        self.raw = chunk
        self.full = chunk is not None and chunk.get("Status", "").split(":")[-1] == "full"
        self.section = {int(s["Y"]):s for s in chunk.get("sections", [])} if self.full else {}

    def biome(self, x, y, z):
        if not self.full:
            return None
        sec = self.section.get(y // 16, {})
        data = sec.get("biomes")
        return palette(data, (y % 16 // 4) * 16 + (z % 16 // 4) * 4 + x % 16 // 4, 1) if data else None

    def block(self, x, y, z):
        sec = self.section.get(y // 16, {})
        data = sec.get("block_states")
        if not data:
            return "minecraft:air"
        state = palette(data, (y % 16) * 256 + (z % 16) * 16 + x % 16, 4)
        return "waterlogged" if state.get("Properties", {}).get("waterlogged") == "true" else state["Name"]

    def support_samples(self, cx, cz, min_y, height):
        if not self.full:
            return []
        heights = self.raw.get("Heightmaps", {}).get("MOTION_BLOCKING_NO_LEAVES")
        if not heights:
            return []
        result = []
        bits = height.bit_length()
        for lx in (2, 6, 10, 14):
            for lz in (2, 6, 10, 14):
                y = min_y + packed(heights, lz * 16 + lx, bits)
                if not min_y < y < min_y + height - 2:
                    continue
                x, z = cx * 16 + lx, cz * 16 + lz
                floor_type = self.block(x,y-1,z)
                # Deliberately a saved palette/height approximation, not an isFaceSturdy or light test.
                if floor_type in AIR | LIQUID | {"waterlogged"} or self.block(x,y,z) not in AIR or self.block(x,y+1,z) not in AIR:
                    continue
                b = self.biome(x,y,z)
                if b in BIOMES:
                    result.append((b, floor_type, [x,y,z]))
        return result


def normal_uuid(tags):
    parts = tags.get("UUID")
    if not isinstance(parts,list) or len(parts)!=4:
        raise ValueError("Target entity has no four-component UUID")
    return str(uuid.UUID(bytes=struct.pack(">iiii", *parts)))


def point(e):
    xyz = e.get("Pos")
    if not isinstance(xyz,list) or len(xyz)!=3 or not all(isfinite(c) for c in xyz):
        raise ValueError("Target entity has invalid Pos")
    return xyz


def collect(world, centers, radius, min_y, height):
    center_chunks = [(x//16,z//16) for x,z in centers]
    scope = {(x+dx,z+dz) for x,z in center_chunks for dx in range(-radius,radius+1) for dz in range(-radius,radius+1)}
    if len(scope) > 196:
        raise ValueError("Scope exceeds a maximum of 196 save chunks")
    terrain = {}
    counts = Counter()
    habitat = {}
    observed = {}
    directory = world / DIMENSION
    if not (directory / "region").is_dir():
        raise ValueError("No saved Far Rift region tree")
    doc = nbt_lite(inflate((world / "level.dat").read_bytes(), 1))["Data"]
    seed = int(doc["WorldGenSettings"]["seed"])
    for x,z in sorted(scope):
        d = Terrain(read_chunk(directory / "region",x,z))
        terrain[x,z] = d
        if not d.full:
            counts["unsaved_or_partial"] += 1
            continue
        if (d.raw.get("xPos"),d.raw.get("zPos")) != (x,z):
            raise ValueError(f"Misplaced terrain record {(x,z)}")
        counts["full"] += 1
        for b, floor_type, xyz in d.support_samples(x,z,min_y=min_y,height=height):
            entry = habitat.setdefault(b, {"sample_count":0,"example_solid_substrate_positions":[]})
            entry["sample_count"] += 1
            if len(entry["example_solid_substrate_positions"]) < 3:
                entry["example_solid_substrate_positions"].append({"feet":xyz, "floor_palette":floor_type})
    for x,z in sorted(scope):
        record = read_chunk(directory / "entities",x,z)
        if record is None:
            continue
        if record.get("Position") != [x,z]:
            raise ValueError(f"Misplaced entity chunk {(x,z)}")
        counts["saved_entity_chunks"] += 1
        for e in record.get("Entities",[]):
            key = e.get("id","")
            if not key.startswith("riftstrata:") or key.split(":",1)[1] not in SPECIES:
                continue
            name = key.split(":",1)[1]
            uid = normal_uuid(e)
            if uid in observed:
                raise ValueError(f"Duplicate saved entity UUID {uid}")
            p = point(e)
            bx,by,bz = (floor(v) for v in p)
            local = terrain.get((bx//16,bz//16))
            b = local.biome(bx,by,bz) if local is not None else None
            match = None if b is None else b in {f"riftstrata:far_rift_{bb}" for bb in SPECIES[name]}
            sample = {"species":name,"uuid":uid,"position":p,"entity_chunk":[x,z],"exact_saved_biome":b,
                      "current_position_in_spawn_biome":match,"health":e.get("Health")}
            for marker in ("CruiseAnchor","PatrolPost","PatrolPhase","LeftHanded"):
                if marker in e:
                    sample[marker] = e[marker]
            observed[uid] = sample
    return {"seed":seed,"saved_game_tick":doc.get("Time"),"stored_difficulty":doc.get("Difficulty"),
            "chunk_centers":center_chunks,"bounded_region_chunk_count":len(scope),"counts":dict(counts),
            "saved_candidate_habitat":habitat,"observed_counts_by_species":{s:sum(e["species"]==s for e in observed.values()) for s in SPECIES},
            "entities":sorted(observed.values(),key=lambda e:(e["species"],e["uuid"]))}


def jar_meta(path):
    if path is None:
        return None
    with ZipFile(path) as archive:
        names=set(archive.namelist())
        dim="data/riftstrata/dimension_type/far_rift.json"
        span = json.loads(archive.read(dim)) if dim in names else {"min_y":0,"height":128}
        present = {}
        for key in SPECIES:
            p=f"data/riftstrata/forge/biome_modifier/{key}_spawns.json"
            if p in names:
                present[key] = json.loads(archive.read(p))
        return {"file":path.name,"sha256":digest(path),"dimension_type_present":dim in names,
                "min_y":span["min_y"],"height":span["height"],"packaged_add_spawns":present,
                "contains_species_registration_class":"dev/riftstrata/world/riftlife/RiftLife.class" in names}


def command_receipt(path):
    if path is None:
        return None
    if path.stat().st_size > 1024 * 1024:
        raise ValueError("Keep the dedicated command receipt under 1 MiB")
    text = path.read_text(encoding="utf-8")
    return {"sha256":digest(path),"number_of_lines":len(text.splitlines()),
            "setup_or_population_mutation_lines":[i for i,s in enumerate(text.splitlines(),1) if SUSPECT.search(s)],
            "limit":"Only supplied console commands; no proof that other admin inputs, mods or commands were absent."}


def main():
    parser=ArgumentParser()
    parser.add_argument("world",type=Path,help="Immutable/copy or stopped isolated Forge save; never opened for writing")
    parser.add_argument("--jar",type=Path,help="Exact JAR from this offline save run")
    parser.add_argument("--before",type=Path,help="Older immutable snapshot from the same run; distinguishes first observations from reloads")
    parser.add_argument("--commands",type=Path,help="Complete operator command journal copied from the isolated run")
    parser.add_argument("--mode",choices=("baseline","natural-observation","command-control","peaceful-reload"),required=True)
    parser.add_argument("--center",nargs=2,type=int,action="append",required=True,metavar=("BLOCK_X","BLOCK_Z"))
    parser.add_argument("--radius",type=int,default=2,choices=range(4))
    a=parser.parse_args()
    if len(a.center)>4:
        parser.error("At most four preregistered centers")
    j=jar_meta(a.jar)
    if a.mode!="baseline" and j is None:
        parser.error("Evidence modes other than baseline require the exact candidate JAR")
    options=(j["min_y"],j["height"]) if j is not None else (0,128)
    if options[1]>512 or options[1]<1:
        parser.error("Unexpected Far Rift dimension height")
    obs=collect(a.world.resolve(strict=True),a.center,a.radius,*options)
    commands=command_receipt(a.commands)
    out={"mode":a.mode,"jar":j,"checks":obs,"commands":commands,
         "qualification":"SAVED_OBSERVATIONS_ONLY",
         "limit":"Presence is saved entity evidence; a moved entity's current biome is not its spawn biome. Missing entities may be unsaved/despawned/outside windows. Habitat samples are not natural-spawn proof."}
    if a.mode=="natural-observation":
        out["operator_provenance"]="review-required"
        if commands is None or commands["setup_or_population_mutation_lines"] or j is None or len(j["packaged_add_spawns"])!=8 or not j["contains_species_registration_class"]:
            out["operator_provenance"]="not-eligible-as-natural"
    if a.before:
        if a.before.resolve()==a.world.resolve():
            parser.error("Before and after must be different snapshot directories")
        pre=collect(a.before.resolve(strict=True),a.center,a.radius,*options)
        if pre["seed"]!=obs["seed"] or pre["saved_game_tick"]>obs["saved_game_tick"]:
            parser.error("Before must be an older snapshot with identical seed")
        old,new=({m["uuid"]:m for m in q["entities"]} for q in (pre,obs))
        out["snapshot_diff"]={"common_saved_uuid":sorted(old.keys()&new.keys()),
                              "only_before":sorted(old.keys()-new.keys()),"only_after":sorted(new.keys()-old.keys()),
                              "before_saved_game_tick":pre["saved_game_tick"]}
    print(json.dumps(out,indent=2,sort_keys=True))


if __name__ == "__main__":
    main()
