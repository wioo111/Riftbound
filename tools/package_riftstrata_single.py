"""Build the single installable Forge JAR without altering its production payload."""
from argparse import ArgumentParser
from copy import copy
from hashlib import sha256
from pathlib import Path, PurePosixPath
from zipfile import BadZipFile, ZipFile, ZipInfo, ZIP_DEFLATED, ZIP_STORED
import json
import re
import tomllib
from release_payload_paths import is_denied

HISTORICAL_VERSION = "0.12.0"
HISTORICAL_SOURCE_SHA = "550f3859f6db4a38d826381342d8c3fe06a012dbcdf1e730588dd984aeb3de8f"
GECKOLIB_SHA = "6a7b96faf47ff6f925a0934795a3a61fca098fb82881f5be5b48bb6e18ab4019"
MCLIB_SHA = "74fac6a10e6e365045c220370c86a4f7739cf89d2a2ad8b63e0cebebc947b949"
MCLIB_NOTICE_SHA = "2005c6f7604c359b3af3cb7c92626e3616a2cf9f034ec16c00e10c6193f8727a"
GECKOLIB_PATH = "META-INF/jarjar/geckolib-forge-1.20.1-4.8.6.jar"
METADATA_PATH = "META-INF/jarjar/metadata.json"


def digest(data):
    return sha256(data).hexdigest()


def require(condition, message):
    if not condition:
        raise ValueError(message)


def verify_source(original, version):
    names = original.namelist()
    require(names and len(set(names)) == len(names), "Invalid or duplicate archive entries")
    for name in names:
        rel = PurePosixPath(name)
        upper = name.upper()
        require(
            not rel.is_absolute() and not {"..", "."}.intersection(name.split("/"))
            and "\\" not in name and not upper.startswith("META-INF/JARJAR/")
            and not upper.endswith((".SF", ".RSA", ".DSA")),
            f"Unexpected archive member: {name}",
        )
    require("dev/riftstrata/Riftstrata.class" in names, "Riftstrata classes are missing")
    require(not any(is_denied(n) for n in names),
            "Testing assets cannot ship inside the production archive")
    source = tomllib.loads(original.read("META-INF/mods.toml").decode("utf-8-sig"))
    mods = source.get("mods", [])
    require([(m.get("modId"), m.get("version")) for m in mods] == [("riftstrata", version)],
            f"Source metadata does not identify Riftstrata {version}")
    require(source.get("modLoader") == "javafml", "Expected Forge JavaFML metadata")
    deps = {d.get("modId"): d for d in source.get("dependencies", {}).get("riftstrata", [])}
    for identity in ("minecraft", "forge", "geckolib"):
        require(deps.get(identity, {}).get("mandatory") is True,
                f"Missing mandatory dependency metadata: {identity}")
    return names


def add(z, name, data, compression):
    info = ZipInfo(name, (1980, 1, 1, 0, 0, 0))
    info.compress_type = compression
    info.create_system = 0
    z.writestr(info, data)


def pack(riftstrata, geckolib, mclib_notice, output, version, expected_source):
    require(len({p.resolve() for p in (riftstrata, geckolib, mclib_notice, output)}) == 4,
            "Input, notices and output must be four distinct paths")
    require(not output.exists(), "Refusing to overwrite an existing release file")
    require(digest(riftstrata.read_bytes()) == expected_source, "Production JAR SHA-256 mismatch")
    gecko = geckolib.read_bytes()
    notice = mclib_notice.read_bytes()
    require(digest(gecko) == GECKOLIB_SHA, "GeckoLib 4.8.6 SHA-256 mismatch")
    require(digest(notice) == MCLIB_NOTICE_SHA, "McLib license notice SHA-256 mismatch")
    with ZipFile(geckolib) as dependency:
        require(dependency.testzip() is None, "Corrupt GeckoLib archive")
        require(digest(dependency.read("META-INF/jarjar/mclib-20.jar")) == MCLIB_SHA,
                "Embedded McLib SHA-256 mismatch")
        license_text = dependency.read("LICENSE")
    metadata = {"jars": [{
        "identifier": {"group": "software.bernie.geckolib", "artifact": "geckolib-forge-1.20.1"},
        "version": {"range": "[4.8.6,5)", "artifactVersion": "4.8.6"},
        "path": GECKOLIB_PATH,
        "isObfuscated": True,
    }]}
    extras = {
        GECKOLIB_PATH: gecko,
        METADATA_PATH: json.dumps(metadata, indent=2).encode() + b"\n",
        "META-INF/licenses/GeckoLib-MIT.txt": license_text,
        "META-INF/licenses/McLib-MIT.txt": notice,
    }
    with ZipFile(riftstrata) as original:
        names = verify_source(original, version)
        require(not set(names) & extras.keys(), "Source already contains release packaging content")
        with ZipFile(output, "x") as packaged:
            for info in original.infolist():
                packaged.writestr(copy(info), original.read(info))
            for name, data in sorted(extras.items()):
                add(packaged, name, data, ZIP_STORED if name == GECKOLIB_PATH else ZIP_DEFLATED)
        with ZipFile(output) as packaged:
            require(packaged.testzip() is None and len(packaged.namelist()) == len(names) + len(extras),
                    "Corrupt output or unexpected member count")
            require(all(packaged.read(name) == original.read(name) for name in names),
                    "A production archive entry changed")
            require(all(packaged.read(name) == data for name, data in extras.items()),
                    "Embedded dependency metadata or bytes changed")
    return digest(output.read_bytes())


def main():
    p = ArgumentParser(description=__doc__)
    for arg in ("riftstrata", "geckolib", "mclib_notice", "output"):
        p.add_argument(arg, type=Path)
    p.add_argument("--version", help="Required for releases after 0.12.0")
    p.add_argument("--input-sha256", help="Expected intermediate SHA-256 from the independently verified build")
    args = p.parse_args()
    if args.version is None and args.input_sha256 is None:
        version, expected_source = HISTORICAL_VERSION, HISTORICAL_SOURCE_SHA
    elif (re.fullmatch(r"\d+\.\d+\.\d+", args.version or "")
          and re.fullmatch(r"[0-9a-fA-F]{64}", args.input_sha256 or "")):
        version, expected_source = args.version, args.input_sha256.lower()
        if version == HISTORICAL_VERSION and expected_source != HISTORICAL_SOURCE_SHA:
            p.error("historical 0.12.0 input pin cannot be changed")
    else:
        p.error("--version and a complete --input-sha256 must be supplied together")
    try:
        fingerprint = pack(args.riftstrata, args.geckolib, args.mclib_notice,
                           args.output, version, expected_source)
    except (ValueError, OSError, BadZipFile, KeyError) as exc:
        p.exit(2, f"Package rejected: {exc}\n")
    print("SINGLE_SHA256=" + fingerprint)
    print("SIZE=" + str(args.output.stat().st_size))


if __name__ == "__main__":
    main()
