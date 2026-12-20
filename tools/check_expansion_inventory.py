"""Read-only single-JAR inventory. File evidence only; no entity-registry or runtime proof."""
from argparse import ArgumentParser
from hashlib import sha256
from io import BytesIO
import json
from pathlib import Path, PurePosixPath
import re
import tomllib
from zipfile import BadZipFile, ZipFile

# Re-use the same dependency pins as the only authorized packager.
from package_riftstrata_single import (
    GECKOLIB_PATH, GECKOLIB_SHA, MCLIB_NOTICE_SHA, MCLIB_SHA, METADATA_PATH,
)

BASELINE = {
    "froststone_guardian":"FroststoneGuardian",
    "rift_ray":"RiftRay",
    "eye_of_cthulhu":"CthulhuEye",
    "deerclops":"Deerclops",
    "king_slime":"kingslime/KingSlime",
    "eater_of_worlds":"Eater",
    "brain_of_cthulhu":"brain/CthulhuBrain",
    "the_destroyer":"Destroyer",
    "eidolon_wyrm":"wyrm/EidolonWyrm",
    "moon_lord":"moon/MoonLord",
}
ADDITIONS = {
    "sky_whale":"boss/skywhale/SkyWhale",
    "crystal_matriarch":"matriarch/CrystalMatriarch",
    "court_lord":"boss/courtlord/CourtLord",
    "wall_of_flesh":"wall/WallOfFlesh",
}

# Scope is the actual source namespaces and resource filenames, not an assertion
# about arbitrary undocumented names hiding code inside a JAR.
ADDITION_OWNER = {
    "sky_whale":("dev/riftstrata/boss/skywhale/","dev/riftstrata/client/SkyWhaleRenderer"),
    "crystal_matriarch":("dev/riftstrata/matriarch/","assets/riftstrata/sounds/matriarch/"),
    "court_lord":("dev/riftstrata/boss/courtlord/","dev/riftstrata/client/CourtLordRenderer"),
    "wall_of_flesh":("dev/riftstrata/wall/","dev/riftstrata/client/WallOfFleshRenderer",
                     "assets/riftstrata/sounds/entity/wall_","data/riftstrata/advancements/wall_stilled.json"),
}
ADDITION_CUE = {"sky_whale":"sky_whale","crystal_matriarch":"matriarch","court_lord":"court_lord","wall_of_flesh":"wall"}
QA_DIRS = {"probe","qa","test","tests","testing","fixtures","testkit"}
SOURCE_ASSETS = {".stl",".bbmodel",".kra",".blend"}

def is_denied(name):
    parts=name.lower().split("/")
    return PurePosixPath(name.lower()).suffix in SOURCE_ASSETS or (
        not name.endswith("/") and (parts[0] in {"tools","evidence"} or any(p in QA_DIRS for p in parts[:-1]))
    )

def owned_resources(entity,names):
    return sorted(n for n in names if not n.endswith("/") and
        (n.startswith(ADDITION_OWNER[entity]) or n.startswith(("assets/riftstrata/","data/riftstrata/"))
         and re.search(rf"^(?:defeat_)?{entity}(?:[._]|$)",n.rsplit("/",1)[-1])))


def fingerprint(payload):
    return sha256(payload).hexdigest()


def require(condition, message):
    if not condition:
        raise ValueError(message)


def inspect(path, version, expected_sha, ship, exclude):
    mods = {**BASELINE, **ADDITIONS}
    require(len(ship) == len(set(ship)), "Repeated addition in shipping scope")
    require(set(ship).isdisjoint(exclude) and set(ship) | set(exclude) == ADDITIONS.keys(),
            "Every new Boss needs one explicit ship/exclude decision")
    require(all(exclude.values()), "Exclusion reasons cannot be empty")
    # No extraction, imports from the JAR, or execution of downloaded content.
    require(path.stat().st_size <= 64 * 1024*1024, "Input archive exceeds read-only audit size bound")
    payload = path.read_bytes()
    archive_sha = fingerprint(payload)
    require(archive_sha == expected_sha.lower(), "Outer JAR SHA-256 mismatch")
    with ZipFile(BytesIO(payload)) as jar:
        names = jar.namelist()
        require(len(names) == len(set(names)), "Duplicate archive member")
        require(sum(i.file_size for i in jar.infolist()) <= 96*1024*1024, "Expanded archive exceeds audit bound")
        require(not any(PurePosixPath(n).is_absolute() or {"..","."}.intersection(n.split("/")) or "\\" in n
                        for n in names), "Unsafe archive member path")
        require(jar.testzip() is None, "Archive CRC failed")
        require(not any(is_denied(n) for n in names), "Known raw model/editor or QA path in player JAR")
        text = tomllib.loads(jar.read("META-INF/mods.toml").decode("utf-8-sig"))
        metadata = text.get("mods",[])
        require(text["modLoader"] == "javafml" and
                [(x.get("modId"),x.get("version")) for x in metadata] == [("riftstrata",version)],
                "Root must identify exactly one Riftstrata mod with the expected version")
        require([n for n in names if n.lower().endswith(".jar")] == [GECKOLIB_PATH],
                "Root must contain only the pinned GeckoLib nested JAR")
        nested = json.loads(jar.read(METADATA_PATH))["jars"]
        require(len(nested) == 1 and nested[0]["path"] == GECKOLIB_PATH
                and nested[0]["version"]["artifactVersion"] == "4.8.6", "Unexpected embedded mod locator")
        gecko = jar.read(GECKOLIB_PATH)
        require(fingerprint(gecko) == GECKOLIB_SHA, "GeckoLib pin mismatch")
        require(fingerprint(jar.read("META-INF/licenses/McLib-MIT.txt")) == MCLIB_NOTICE_SHA,
                "McLib license pin mismatch")
        with ZipFile(BytesIO(gecko)) as inner:
            require(fingerprint(inner.read("META-INF/jarjar/mclib-20.jar")) == MCLIB_SHA, "McLib pin mismatch")
            require(jar.read("META-INF/licenses/GeckoLib-MIT.txt") == inner.read("LICENSE"),
                    "GeckoLib license is missing or changed")
        languages = [json.loads(jar.read(f"assets/riftstrata/lang/{lang}.json")) for lang in ("en_us","zh_cn")]
        sound_keys=json.loads(jar.read("assets/riftstrata/sounds.json")).keys()
        rows = []
        for entity, owner_class in mods.items():
            identity = f"entity.riftstrata.{entity}"
            files = [
                f"dev/riftstrata/{owner_class}.class",
                f"data/riftstrata/loot_tables/entities/{entity}.json",
            ]
            addon_assets = [f"assets/riftstrata/{dir}/{entity}{ext}" for dir,ext in
                            (("geo",".geo.json"),("animations",".animation.json"),("textures/entity",".png"))]
            signals = {f: f in names for f in (files + addon_assets if entity in ADDITIONS else files)}
            signals.update({lang: bool(content.get(identity)) for lang,content in zip(("en_us","zh_cn"),languages)})
            should_ship = entity in BASELINE or entity in ship
            actual = sum(signals.values())
            require(actual == (len(signals) if should_ship else 0),
                    f"{entity}: {'missing or incomplete' if should_ship else 'excluded but present'}: {signals}")
            if not should_ship:
                stray = owned_resources(entity,names)
                cue = ADDITION_CUE[entity]+"."
                sound_prefixes = (cue, "matriarch_") if entity == "crystal_matriarch" else (cue,)
                stray += [f"sounds.json:{key}" for key in sound_keys if key.startswith(sound_prefixes)]
                prefixes=("riftstrata."+cue,"subtitles.riftstrata."+cue)
                stray += [f"{locale}:{key}" for locale,lang in zip(("en_us","zh_cn"),languages)
                          for key in lang if key.startswith(prefixes)]
                require(not stray, f"{entity}: excluded but owned content is present: {stray}")
            if should_ship:
                require(jar.read(files[0]).startswith(bytes.fromhex("cafebabe")) and
                        isinstance(json.loads(jar.read(files[1])).get("pools"),list),
                        f"{entity}: class or loot marker malformed")
            rows.append({"id":f"riftstrata:{entity}","expected_ship":should_ship,"markers":signals,
                         "exclusion_reason":exclude.get(entity)})
    return {"version":version,"sha256":archive_sha,"bytes":len(payload),
            "expected_bosses":len(BASELINE)+len(ship),"rows":rows,
            "limits":"Known package paths and static Boss markers only; no proof of Forge registration, source checkout, live loot, gameplay or arbitrarily named content."}


def main():
    p=ArgumentParser(description=__doc__)
    p.add_argument("jar",type=Path)
    p.add_argument("--version",required=True)
    p.add_argument("--expected-sha256",required=True,help="From an independent exact build receipt")
    p.add_argument("--ship",action="append",default=[],choices=sorted(ADDITIONS))
    p.add_argument("--exclude",action="append",default=[],metavar="ID=REASON")
    args=p.parse_args()
    try:
        require(re.fullmatch(r"[0-9a-fA-F]{64}",args.expected_sha256), "Expected full SHA-256")
        exclude={}
        for entry in args.exclude:
            name,_,reason=entry.partition("=")
            require(name not in exclude and name in ADDITIONS and bool(reason.strip()), "Bad exclusion decision")
            exclude[name]=reason.strip()
        print(json.dumps(inspect(args.jar,args.version,args.expected_sha256,args.ship,exclude),indent=2,
                         ensure_ascii=False,sort_keys=True))
    except (KeyError,TypeError,ValueError,OSError,BadZipFile) as err:
        p.exit(2,f"Package inventory rejected: {err}\n")


if __name__ == "__main__":
    main()
