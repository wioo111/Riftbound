"""Build opt-in GameTest structure outside src/main. No game started."""
import argparse
import gzip
from pathlib import Path
import struct


def name(s):
    b = s.encode()
    return struct.pack(">H", len(b)) + b


def int_list(key, values):
    return b"\x09" + name(key) + b"\x03" + struct.pack(">i", len(values)) + b"".join(
        struct.pack(">i", v) for v in values)


def empty_compound_list(key):
    return b"\x09" + name(key) + b"\x0A\x00\x00\x00\x00"


def generate(resources):
    out = resources / "data/riftstrata/structures/wild_sound_fixture.nbt"
    out.parent.mkdir(parents=True, exist_ok=True)
    tag = (b"\x0A\x00\x00" + b"\x03" + name("DataVersion") + struct.pack(">i", 3465)
           + int_list("size", (12, 5, 11))
           + b"\x09" + name("palette") + b"\x0A\x00\x00\x00\x01"
           + b"\x08" + name("Name") + name("minecraft:air") + b"\x00"
           + empty_compound_list("blocks") + empty_compound_list("entities") + b"\x00")
    out.write_bytes(gzip.compress(tag, mtime=0))
    print(out)


if __name__ == "__main__":
    args = argparse.ArgumentParser()
    args.add_argument("qa_resources", type=Path)
    generate(args.parse_args().qa_resources)
