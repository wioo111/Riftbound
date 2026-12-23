#!/usr/bin/env python3
"""Offline namespace conversion of a backed-up Java 1.20.1 save into a new directory.

Never modifies the source. Unsupported chunk compression, ambiguous paths,
malformed data and key collisions stop conversion. No output is exposed until
the entire staged copy passes parsing and a repeat-conversion check.
"""
import argparse
import gzip
import io
import json
from pathlib import Path
from hashlib import sha256
import re
import shutil
import struct
import tempfile
import zlib

from migrate_namespace import DEST_ID, identity, need, rewrite_nbt, structure

SECTOR = 4096
LIMIT = 64 * 1024 * 1024


def bounded_zlib(data):
    d = zlib.decompressobj()
    result = d.decompress(data, LIMIT + 1)
    need(len(result) <= LIMIT and d.eof and not d.unused_data and not d.unconsumed_tail,
         "invalid or oversized compressed chunk")
    return result


def conversion(old, target=DEST_ID):
    need(re.fullmatch(r"[a-z][a-z0-9_]+", old) is not None and re.fullmatch(r"[a-z][a-z0-9_]+", target) and old != target,
         "invalid retired namespace")
    # Exact identity, namespace, persistent underscore keys, translation keys
    # and command tokens. Do not change substrings of unrelated identifiers.
    # Match persisted CamelCase tags without treating an unrelated lowercase
    # word starting with the retired ID as part of the mod namespace.
    pattern = re.compile(rb"(?<![a-zA-Z0-9_])(?i:" + re.escape(old.encode("ascii")) +
                         rb")(?=$|[:._/\s\"'<>]|[A-Z])")
    new = target.encode("ascii")
    def swap(value):
        def replace(m):
            swap.matches += 1
            return new.upper() if m[0].isupper() else new.capitalize() if m[0][:1].isupper() else new
        return pattern.sub(replace, value)
    swap.matches = 0
    return swap


def chunk_bytes(payload, method, swap):
    if method == 1:
        with gzip.GzipFile(fileobj=io.BytesIO(payload)) as stream:
            original = stream.read(LIMIT + 1)
    elif method == 2:
        original = bounded_zlib(payload)
    elif method == 3:
        original = payload
    else:
        raise ValueError("unsupported Java 1.20.1 compression")
    need(len(original) <= LIMIT, "chunk exceeds inspection cap")
    changed = rewrite_nbt(original, swap)
    need(rewrite_nbt(changed, swap) == changed, "chunk conversion is not idempotent")
    if changed == original:
        return payload
    return gzip.compress(changed, mtime=0) if method == 1 else zlib.compress(changed) if method == 2 else changed


def region(raw, swap, external=None):
    if not raw:
        return raw  # Vanilla creates empty POI/entity region files.
    need(len(raw) >= 2*SECTOR and len(raw) % SECTOR == 0, "invalid region size")
    out = bytearray(raw[:2*SECTOR])
    occupied = {0, 1}
    for idx in range(1024):
        off = int.from_bytes(raw[idx*4:idx*4+3], "big")
        n = raw[idx*4+3]
        if off == n == 0:
            continue
        need(off >= 2 and n != 0 and (off+n)*SECTOR <= len(raw), "invalid region sector reference")
        slots = set(range(off, off+n))
        need(not occupied.intersection(slots), "overlapping region sectors")
        occupied.update(slots)
        start = off*SECTOR
        size = struct.unpack_from(">I", raw, start)[0]
        need(1 <= size <= n*SECTOR - 4, "invalid region chunk length")
        method = raw[start+4]
        if method & 0x80:
            need(size == 1 and n == 1, "invalid external region chunk stub")
            need(external is not None, "external region chunk requires its matching sidecar")
            # The sidecar stores compressed payload only. Java derives its name
            # from the region coordinates and the 32×32 local chunk index.
            external(idx, method & 0x7f)
            packet = struct.pack(">I", 1) + bytes([method])
        else:
            body = chunk_bytes(raw[start+5:start+4+size], method, swap)
            packet = struct.pack(">I", len(body)+1) + bytes([method]) + body
        count = (len(packet)+SECTOR-1)//SECTOR
        offset = len(out)//SECTOR
        need(count <= 255 and offset < 2**24, "converted region beyond internal sector limits")
        out[idx*4:idx*4+4] = offset.to_bytes(3,"big")+bytes([count])
        out.extend(packet)
        out.extend(b"\0"*(count*SECTOR-len(packet)))
    return bytes(out)


def json_data(raw, swap):
    def pairs(rows):
        result = {}
        for key, val in rows:
            new = swap(key.encode("utf-8")).decode("utf-8")
            need(new not in result, "JSON key collision")
            result[new] = val
        return result
    def values(obj):
        if isinstance(obj, str):
            return swap(obj.encode("utf-8")).decode("utf-8")
        if isinstance(obj, list):
            return [values(v) for v in obj]
        if isinstance(obj, dict):
            return {k:values(v) for k,v in obj.items()}
        return obj
    parsed = values(json.loads(raw, object_pairs_hook=pairs))
    return (json.dumps(parsed, ensure_ascii=False, separators=(",", ":"))+"\n").encode("utf-8")


def payload(path, raw, swap):
    name = path.name.lower()
    if name.endswith(".mca"):
        return region(raw, swap)
    if name.endswith(".mcc"):
        raise ValueError("external chunk file detected")
    if name.endswith((".dat", ".dat_old", ".nbt")):
        return structure(raw, swap)
    if name.endswith((".json", ".mcmeta")):
        return json_data(raw, swap)
    if name.endswith((".mcfunction", ".properties", ".toml", ".txt")):
        return swap(raw)
    # Unknown binary formats cannot be silently treated as migrated.
    if name.endswith((".zip", ".jar", ".gz", ".litematic")) or swap(raw) != raw:
        raise ValueError("unsupported file requires explicit review")
    return raw


def migrate(source, dest, old, *, target_id=DEST_ID):
    swap = conversion(old, target_id)
    source, dest = source.resolve(), dest.resolve()
    need(source.is_dir() and (source/"level.dat").is_file(), "not a Java save")
    need(not dest.exists() and dest != source and source not in dest.parents and dest not in source.parents,
         "destination must be a new, disjoint directory")
    need(dest.parent.is_dir(), "destination parent must exist")
    paths = {}
    original_stat = {}
    for part in sorted(source.rglob("*")):
        need(not part.is_symlink(), "symbolic links are not allowed")
        relative = part.relative_to(source)
        if relative.as_posix() == "session.lock":
            continue
        new = Path(*(swap(p.encode()).decode() for p in relative.parts))
        need(new.as_posix().casefold() not in paths, "path collision")
        paths[new.as_posix().casefold()] = (part,new)
        if part.is_file():
            stat=part.stat()
            original_stat[part]=(stat.st_size,stat.st_mtime_ns)
    # New copy is generated with complete parses; never open an active world.
    stage = Path(tempfile.mkdtemp(prefix=".world-convert-", dir=dest.parent))
    try:
        files = changed = 0
        input_hashes = {}
        external_data = {}
        # Region headers are processed first, so each external chunk sidecar is
        # proven to belong to exactly one live region entry before copying.
        ordered = sorted(paths.values(), key=lambda x: (not x[0].is_dir(), x[0].suffix != ".mca", x[0].as_posix()))
        for part,new in ordered:
            target = stage/new
            if part.is_dir():
                target.mkdir(parents=True, exist_ok=True)
                continue
            need(part.is_file(), "non-regular save file")
            stat=part.stat()
            need((stat.st_size,stat.st_mtime_ns)==original_stat[part], "source changed during conversion; stop the game first")
            raw = part.read_bytes()
            input_hashes[part]=sha256(raw).digest()
            if part.suffix == ".mca":
                coords=re.fullmatch(r"r\.(-?\d+)\.(-?\d+)\.mca",part.name)
                need(coords is not None, "invalid region filename")
                rx,rz=map(int,coords.groups())
                def sidecar(idx):
                    return part.with_name(f"c.{rx*32+idx%32}.{rz*32+idx//32}.mcc")
                def convert_external(idx,method):
                    side=sidecar(idx)
                    need(side in original_stat and side not in external_data, "missing or duplicate external chunk sidecar")
                    external_data[side]=(method,chunk_bytes(side.read_bytes(),method,swap))
                data=region(raw,swap,convert_external)
                def verify_external(idx,method):
                    m,b=external_data[sidecar(idx)]
                    need(m==method and chunk_bytes(b,m,swap)==b, "external chunk conversion is not idempotent")
                need(region(data,swap,verify_external)==data, "region conversion is not idempotent")
            elif part.suffix == ".mcc":
                need(part in external_data,"orphan external chunk sidecar")
                method,data=external_data.pop(part)
                need(chunk_bytes(raw,method,swap)==data, "external chunk sidecar changed during conversion")
            else:
                data = payload(part,raw,swap)
                need(payload(new,data,swap) == data, "file conversion is not idempotent")
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(data)
            files += 1
            changed += (raw != data or new != part.relative_to(source))
        need(not external_data,"uncopied region sidecar")
        for part, digest in input_hashes.items():
            need(sha256(part.read_bytes()).digest()==digest, "source changed during conversion; stop the game first")
        need(swap.matches > 0, "no retired identity found; already converted or wrong baseline")
        need(not dest.exists(), "destination appeared during conversion")
        stage.rename(dest)
        return {"files":files,"changed":changed,"identity_matches":swap.matches,"source_untouched":True}
    except BaseException:
        shutil.rmtree(stage, ignore_errors=True)
        raise


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source",required=True,type=Path)
    parser.add_argument("--destination",required=True,type=Path)
    parser.add_argument("--historical-gradle",required=True,type=Path)
    args=parser.parse_args()
    old,_=identity(args.historical_gradle)
    print(json.dumps(migrate(args.source,args.destination,old)))


if __name__=="__main__":
    main()
