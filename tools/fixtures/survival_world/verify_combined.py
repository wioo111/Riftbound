"""Isolated, one-JAR Forge world co-presence regression (not a survival playtest)."""
from argparse import ArgumentParser
from collections import defaultdict
from hashlib import sha256
from pathlib import Path
from queue import Empty, Queue
from threading import Thread
from time import monotonic, sleep
from zipfile import ZipFile
import json
import os
import re
import shutil
import socket
import subprocess
import sys

ROOT = Path(__file__).resolve().parents[3]
sys.path.insert(0, str(ROOT / "tools/fixtures/ancient"))
from verify_natural import Regions, format_command


STRUCTURES = tuple(f"riftstrata:{n}" for n in (
    "ancient_waystation", "corruption_rift", "crimson_nest", "abyss_trench"))
BIOMES = ("riftstrata:corruption", "riftstrata:crimson")
ROTATE = {
    "NONE": lambda x, z: (x, z),
    "CLOCKWISE_90": lambda x, z: (-z, x),
    "CLOCKWISE_180": lambda x, z: (-x, -z),
    "COUNTERCLOCKWISE_90": lambda x, z: (z, -x),
}
COORDINATES = re.compile(r"\[(-?\d+),\s*(-?\d+|~),\s*(-?\d+)\]")
FULL = {"full", "minecraft:full"}


def ensure(ok, message):
    if not ok:
        raise RuntimeError(message)


def block_xz(found):
    return found[0], found[-1]


def windows_for(locations):
    out = set()
    for x, z in locations:
        for dx in range(-2, 3):
            for dz in range(-2, 3):
                out.add((x // 16 + dx, z // 16 + dz))
    return out


def biome_at(regions, x, y, z):
    chunk = regions.chunk(x // 16, z // 16)
    if chunk is None or str(chunk.get("Status")) not in FULL:
        return None
    for section in chunk["sections"]:
        if int(section["Y"]) != y // 16:
            continue
        container = section.get("biomes")
        if not container or not container["palette"]:
            return None
        palette = container["palette"]
        if len(palette) == 1:
            return str(palette[0])
        bits = (len(palette) - 1).bit_length()
        per = 64 // bits
        pos = ((y & 15) // 4 * 4 + (z & 15) // 4) * 4 + (x & 15) // 4
        index = (int(container["data"][pos // per]) >> ((pos % per) * bits)) & ((1 << bits) - 1)
        return str(palette[index])
    return None


def crimson_hall(regions, start):
    # Read the saved template origin and rotation; never assume a fixed spawn.
    piece, = start["Children"]
    template = str(piece["pool_element"]["location"])
    ensure(template in ("riftstrata:world/corruption/nest_deep_0", "riftstrata:world/corruption/nest_deep_1"),
           f"Unexpected Crimson hall template: {template}")
    dx, dz = ROTATE[str(piece["rotation"]).upper()](15, 15)
    x, y, z = int(piece["PosX"]) + dx, int(piece["PosY"]) + 5, int(piece["PosZ"]) + dz
    ensure(regions.block(x, y, z) == "minecraft:chiseled_red_sandstone",
           f"Crimson hall did not save its core floor at {(x, y, z)}")
    stand = (x, y + 1, z)
    ensure(stand[1] <= 35, f"Crimson hall exceeded the existing summon Y limit: {stand}")
    biome = biome_at(regions, *stand)
    ensure(biome == BIOMES[1], f"Crimson hall {stand} saved biome {biome}")
    return {"stand": stand, "saved_standing_quart": biome, "template": template}


def observe(region_path, structures, biomes):
    regions = Regions(region_path)
    starts = defaultdict(dict)
    locations = list(map(block_xz, structures.values())) + list(map(block_xz, biomes.values()))
    chunks = windows_for(locations)
    examined = 0
    for x, z in sorted(chunks):
        chunk = regions.chunk(x, z)
        if chunk is None or str(chunk.get("Status")) not in FULL:
            continue
        examined += 1
        for name, entry in chunk.get("structures", {}).get("starts", {}).items():
            if name not in STRUCTURES or str(entry.get("id")) != name:
                continue
            piece_bounds = [tuple(map(int, child["BB"])) for child in entry["Children"]]
            starts[name][(x, z)] = (entry, piece_bounds)
    ensure(examined == len(chunks), f"Only {examined}/{len(chunks)} sampled chunks reached FULL")
    result = {}
    all_bounds = []
    for name in STRUCTURES:
        x, z = block_xz(structures[name])
        near = [(k, v) for k, v in starts[name].items()
                if max(abs(k[0] - x // 16), abs(k[1] - z // 16)) <= 2]
        ensure(len(near) == 1 and near[0][1][1], f"Unexpected natural start count for {name}: {len(near)}")
        start, (entry, boxes) = near[0]
        result[name] = {"locate": structures[name], "chunk": start, "child_bounds": boxes}
        if name == STRUCTURES[2]:
            result[name]["survival_hall"] = crimson_hall(regions, entry)
        all_bounds.extend((name, bb) for bb in boxes)
    contacts = []
    for i, (left, a) in enumerate(all_bounds):
        for right, b in all_bounds[i+1:]:
            if left != right and all(a[j] <= b[j+3] and b[j] <= a[j+3] for j in range(3)):
                contacts.append((left, right, a, b))
    saved = {}
    for name, structure in zip(BIOMES, STRUCTURES[1:3]):
        spot = biomes[name]
        seen = biome_at(regions, *spot)
        ensure(seen == name, f"Locate reported {name} but saved palette contained {seen} at {spot}")
        x, z = block_xz(structures[structure])
        paired = biome_at(regions, x, 0, z)
        ensure(paired == name, f"{structure} underground column={(x, 0, z)} saved biome {paired}")
        saved[name] = {"locate": spot, "saved_palette": seen, "paired_structure_column": (x, 0, z)}
    return {"structures": result, "biomes": saved,
            "sampled_full_chunks": examined, "cross_target_box_intersections": contacts,
            "pass": not contacts}


def run(a, out):
    temp = out / "tmp"
    temp.mkdir()
    mods = out / "mods"
    mods.mkdir()
    shutil.copyfile(a.jar, mods / a.jar.name)
    ensure([p.name for p in mods.iterdir()] == [a.jar.name], "Expected one installed JAR")
    shutil.copyfile(a.accepted_eula, out / "eula.txt")
    with socket.socket() as probe:
        probe.bind(("127.0.0.1", 0))
        port = probe.getsockname()[1]
    properties = {"server-ip":"127.0.0.1", "server-port":port,
                  "online-mode":"true", "white-list":"true", "enforce-whitelist":"true",
                  "enable-rcon":"false", "enable-query":"false", "max-players":1,
                  "view-distance":5, "simulation-distance":4, "level-type":"minecraft:normal",
                  "level-name":"world", "level-seed":a.seed, "generate-structures":"true",
                  "gamemode":"survival", "spawn-protection":0}
    (out / "server.properties").write_text(
        "".join(f"{k}={v}\n" for k, v in properties.items()), encoding="ascii")
    q = Queue()
    env = dict(os.environ, TEMP=str(temp), TMP=str(temp), TMPDIR=str(temp),
               PYTHONDONTWRITEBYTECODE="1")
    with (out / "forge.log").open("xb") as output:
        proc = subprocess.Popen(format_command(a.java, a.forge_libraries, temp),
                                cwd=out, env=env, stdin=subprocess.PIPE,
                                stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
        def listener():
            for line in proc.stdout:
                output.write(line)
                output.flush()
                q.put(line.decode("utf-8", "replace"))
            q.put(None)
        reader = Thread(target=listener, daemon=True)
        reader.start()
        def wait(wanted, seconds):
            end = monotonic() + seconds
            while monotonic() < end:
                try:
                    line = q.get(timeout=max(0.05, end - monotonic()))
                except Empty:
                    break
                ensure(line is not None, f"Forge exited before expected reply: {wanted.pattern}")
                if wanted.search(line):
                    return line.strip()
            raise TimeoutError(wanted.pattern)
        def command(raw, wanted, seconds=30):
            proc.stdin.write((raw + "\n").encode())
            proc.stdin.flush()
            return wait(re.compile(wanted, re.I), seconds)
        def locate(kind, key, prefix=""):
            line = command(f"{prefix}locate {kind} {key}", "(nearest|could not find|not find).*"+re.escape(key), 100)
            m = COORDINATES.search(line)
            ensure(m is not None, f"Missing natural {kind} {key}: {line}")
            return tuple(int(v) for v in m.groups() if v != "~")
        try:
            wait(re.compile('For help, type "help"'), 170)
            print(f"Forge PID {proc.pid}; only isolated worlds, seed {a.seed}", flush=True)
            structures = {key: locate("structure", key) for key in STRUCTURES}
            biomes = {}
            for biome, structure in zip(BIOMES, STRUCTURES[1:3]):
                x, z = block_xz(structures[structure])
                spot = locate("biome", biome, f"execute positioned {x} 0 {z} run ")
                ensure(len(spot) == 3, f"Biome locate has no exact Y: {spot}")
                biomes[biome] = spot
            for x, z in sorted(set(map(block_xz, tuple(structures.values())+tuple(biomes.values())))):
                edge_x, edge_z = x//16*16, z//16*16
                command(f"forceload add {edge_x-32} {edge_z-32} {edge_x+32} {edge_z+32}",
                        r"(marked.*force load|already marked|already force-loaded|no chunks were marked)")
            sleep(6)
            command("save-all flush", "Saved the game", 100)
        finally:
            if proc.poll() is None:
                try:
                    proc.stdin.write(b"stop\n")
                    proc.stdin.flush()
                    proc.wait(timeout=55)
                except (BrokenPipeError, subprocess.TimeoutExpired):
                    proc.terminate()
                    proc.wait(timeout=8)
            reader.join(timeout=8)
        ensure(proc.returncode == 0 and not reader.is_alive(), f"Forge did not save and stop cleanly: {proc.returncode}")
    receipt = observe(out / "world/region", structures, biomes)
    receipt.update({"mode":"natural production world, scripted locate + Anvil readback, no survival claims",
                    "seed":a.seed, "jar_sha256":a.sha256.lower(), "mods":[a.jar.name],
                    "clean_exit_code":proc.returncode})
    (out / "combined-receipt.json").write_text(json.dumps(receipt, indent=2)+"\n", encoding="utf-8")
    print(json.dumps(receipt), flush=True)
    ensure(receipt["pass"], "Structure piece bounding boxes crossed (requires review)")


def main():
    p = ArgumentParser(description=__doc__)
    for name in ("jar", "java", "forge_libraries", "accepted_eula", "out"):
        p.add_argument("--"+name.replace("_", "-"), dest=name, type=Path, required=True)
    p.add_argument("--sha256", required=True)
    p.add_argument("--seed", type=int, choices=(12001, 948123, -50119), required=True)
    p.add_argument("--lease", action="store_true", help="Required exclusive single Forge runtime lease")
    a = p.parse_args()
    ensure(a.lease, "This check needs an exclusive real Forge runtime lease")
    out = a.out.resolve()
    safe = (ROOT / ".local").resolve()
    ensure(out.is_relative_to(safe) and out != safe and not out.exists(), "Use a fresh .local subdirectory")
    ensure(a.accepted_eula.read_text().strip() == "eula=true", "Supply the already accepted QA EULA")
    ensure(re.fullmatch(r"[0-9a-fA-F]{64}", a.sha256) and sha256(a.jar.read_bytes()).hexdigest() == a.sha256.lower(),
           "Exact candidate JAR fingerprint required")
    with ZipFile(a.jar) as z:
        ensure("META-INF/jarjar/metadata.json" in z.namelist(), "Use the final one-file packaging")
    for name in ("java", "forge_libraries"):
        setattr(a, name, getattr(a, name).resolve(strict=True))
    out.mkdir(parents=True)
    run(a, out)


if __name__ == "__main__":
    main()
