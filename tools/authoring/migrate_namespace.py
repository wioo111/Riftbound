#!/usr/bin/env python3
"""Convert a frozen source-tree copy and its Java Edition structure templates.

Never point this tool at a Minecraft save. Region, player, registry and world
migration are separate gates. The old sender identity must come from the frozen
source's Gradle properties; do not bundle that source or its audit with a build.
"""
from __future__ import annotations

import argparse
import gzip
import hashlib
import io
import json
from pathlib import Path, PurePosixPath
import re
import struct


TEXT_SUFFIXES = {".java", ".json", ".mcmeta", ".properties", ".gradle", ".toml",
                 ".js", ".py", ".ps1", ".bat", ".md", ".txt", ".mcfunction",
                 ".gitattributes", ".gitignore", ".mf", ".sha256", ".csv", ".log"}
PASSIVE_SUFFIXES = {".png", ".jpg", ".ogg"}
BINARY_REVIEW_SUFFIXES = {".glb", ".jar", ".zip", ".gz", ".dat", ".mca"}
DEST_ID = "riftstrata"
DEST_NAME = "Riftstrata"


def need(ok: bool, why: str) -> None:
    if not ok:
        raise ValueError(why)


def git_blob_hash(raw: bytes) -> str:
    prefix = f"blob {len(raw)}\0".encode("ascii")
    return hashlib.sha256(prefix + raw).hexdigest()


def substitutions(old: str, name: str):
    need(re.fullmatch("[a-z][a-z0-9_]+", old) is not None, "invalid old id")
    need(name.lower() == old and name != old, "noncanonical old project name")
    need(old.lower() != DEST_ID, "source already uses the destination id")
    latin = re.compile(re.escape(old.encode("ascii")), re.IGNORECASE | re.ASCII)

    def swap(raw: bytes) -> bytes:
        def matched(m: re.Match[bytes]) -> bytes:
            word = m.group(0)
            if word.isupper():
                return DEST_ID.upper().encode("ascii")
            if word[:1].isupper():
                return DEST_NAME.encode("ascii")
            return DEST_ID.encode("ascii")
        return latin.sub(matched, raw)

    return swap, latin


def identity(path: Path) -> tuple[str, str]:
    entries = {}
    for line in path.read_text(encoding="utf-8").splitlines():
        if line.startswith(("mod_id=", "mod_name=")):
            k, v = line.split("=", 1)
            need(k not in entries, "duplicated identity property")
            entries[k] = v.strip()
    need(entries.keys() == {"mod_id", "mod_name"}, "source identity properties missing")
    return entries["mod_id"], entries["mod_name"]


def rewrite_nbt(raw: bytes, swap) -> bytes:
    """Walk Java big-endian NBT. Replace only length-delimited MUTF-8 strings."""
    src, dst = io.BytesIO(raw), io.BytesIO()
    sizes = {1: 1, 2: 2, 3: 4, 4: 8, 5: 4, 6: 8}

    def take(n: int) -> bytes:
        need(0 <= n <= len(raw), "invalid NBT length")
        part = src.read(n)
        need(len(part) == n, "truncated NBT")
        return part

    def number(fmt: str) -> int:
        part = take(struct.calcsize(fmt))
        dst.write(part)
        return struct.unpack(fmt, part)[0]

    def string() -> bytes:
        n = struct.unpack(">H", take(2))[0]
        value = swap(take(n))
        need(len(value) <= 65535, "NBT UTF string overflow")
        dst.write(struct.pack(">H", len(value)))
        dst.write(value)
        return value

    def payload(t: int, depth: int) -> None:
        need(depth <= 128, "NBT nesting cap")
        if t in sizes:
            dst.write(take(sizes[t]))
        elif t in (7, 11, 12):
            size = {7: 1, 11: 4, 12: 8}[t]
            count = number(">i")
            dst.write(take(size * count))
        elif t == 8:
            string()
        elif t == 9:
            item = number(">B")
            n = number(">i")
            need(0 <= n <= len(raw), "invalid NBT list length")
            need((1 <= item <= 12) or (item == 0 and n == 0), "invalid NBT list type")
            for _ in range(n):
                payload(item, depth + 1)
        elif t == 10:
            keys = set()
            while key_type := number(">B"):
                need(1 <= key_type <= 12, "invalid NBT compound tag type")
                key = string()
                need(key not in keys, "NBT key collision")
                keys.add(key)
                payload(key_type, depth + 1)
        else:
            raise ValueError("invalid NBT payload type")

    need(number(">B") == 10, "NBT root must be a compound")
    string()
    payload(10, 0)
    need(not src.read(1), "trailing bytes after NBT compound")
    return dst.getvalue()


def structure(raw: bytes, swap) -> bytes:
    if raw.startswith(b"\x1f\x8b"):
        # Bound decompression independently of the size of the archive.
        with gzip.GzipFile(fileobj=io.BytesIO(raw)) as stream:
            original = stream.read(64 * 1024 * 1024 + 1)
        need(len(original) <= 64 * 1024 * 1024, "NBT gzip size cap")
        changed = rewrite_nbt(original, swap)
        return raw if changed == original else gzip.compress(changed, mtime=0)
    return rewrite_nbt(raw, swap)


def relative(name: str) -> PurePosixPath:
    p = PurePosixPath(name)
    need(name == p.as_posix() and not p.is_absolute() and
         all(part not in {".git", ".", ".."} and ":" not in part and "\\" not in part
             for part in p.parts), f"invalid tracked path {name!r}")
    return p


def archive_only(p: PurePosixPath) -> bool:
    # This deliberately excludes active docs/world gameplay instructions.
    return (p.parts[0] in {"artifacts", "evidence"} or
            p.parts[:2] == ("docs", "releases") or
            (p.suffix == ".log" and p.parts[0] == "docs"))


def migrate(source: Path, manifest_path: Path, dest: Path, audit_path: Path) -> dict:
    source = source.resolve(strict=True)
    dest = dest.resolve()
    audit_path = audit_path.resolve()
    need(source not in (dest, audit_path) and source not in dest.parents and
         source not in audit_path.parents and dest not in source.parents and
         dest not in (audit_path, *audit_path.parents), "inputs/results must be separate")
    need(not dest.exists() and not audit_path.exists(), "will not overwrite a result")
    need(not any((source / name).exists() for name in ("level.dat", "region", "playerdata")),
         "world data is out of scope")
    old, name = identity(source / "gradle.properties")
    swap, token = substitutions(old, name)
    document = json.loads(manifest_path.read_text(encoding="utf-8"))
    need(document.get("truncated") is False, "frozen Git tree is truncated")
    records = [r for r in document.get("tree", []) if r["type"] == "blob"]
    need(records, "manifest has no blobs")
    paths, folded, holds, files, archive = {}, {}, [], [], []
    for record in records:
        p = relative(record["path"])
        need(p not in paths and record["mode"] in {"100644", "100755"},
             "duplicate or unsupported Git blob mode")
        q = relative(swap(str(p).encode("utf-8")).decode("utf-8"))
        colliding = folded.setdefault(str(q).casefold(), p)
        need(colliding == p, f"case-folded path collision: {p}")
        paths[p] = q
    need(len(paths) == len(records), "incomplete destination namespace")
    for record in records:
        p = relative(record["path"])
        q = paths[p]
        absolute = source.joinpath(*p.parts)
        need(absolute.is_file() and absolute.resolve() == absolute, f"missing or linked file: {p}")
        raw = absolute.read_bytes()
        need(git_blob_hash(raw) == record["sha"], f"source blob mismatch: {p}")
        suffix = p.suffix.lower()
        if archive_only(p):
            archive.append({"path": str(p), "sha256": hashlib.sha256(raw).hexdigest(),
                            "git_blob": record["sha"], "bytes": len(raw)})
            if p.name.lower() == "mclib-mit.txt":
                license_path = PurePosixPath("licenses/McLib-MIT.txt")
                need(license_path not in paths.values() and
                     not any(target == license_path for _, target, _, _ in files),
                     "duplicate license destination")
                files.append((p, license_path, raw, False))
            continue
        if suffix in TEXT_SUFFIXES or p.name in {"gradlew", ".gitignore", ".gitattributes"}:
            raw.decode("utf-8", errors="strict")
            updated = swap(raw)
        elif suffix == ".nbt":
            updated = structure(raw, swap)
        else:
            updated = raw
            if suffix in BINARY_REVIEW_SUFFIXES:
                holds.append({"path": str(q), "reason": "explicit binary format review"})
            elif suffix in PASSIVE_SUFFIXES:
                if token.search(raw):
                    holds.append({"path": str(q), "reason": "binary text or metadata hit"})
                if suffix in {".png", ".jpg"}:
                    holds.append({"path": str(q), "reason": "visible image text not checked"})
            else:
                holds.append({"path": str(q), "reason": "unknown format"})
        if token.search(str(q).encode("utf-8")) or (
            (suffix in TEXT_SUFFIXES or p.name == "gradlew") and token.search(updated)
        ):
            raise ValueError(f"remaining source token: {q}")
        files.append((p, q, updated, git_blob_hash(updated) != record["sha"]))
    dest.mkdir(parents=False)
    for p, q, data, changed in files:
        target = dest.joinpath(*q.parts)
        target.parent.mkdir(parents=True, exist_ok=True)
        with target.open("xb") as file:
            file.write(data)
    result = {"state": "hold" if holds else "converted",
              "manifest_tree": document["sha"], "files": len(files),
              "renamed_paths": sum(p != q for p, q, _, _ in files),
              "retained_in_active_tree": len(files),
              "archive_preserved_at_frozen_tree": archive,
              "rewritten_contents": sum(c for _, _, _, c in files),
              "binary_review": holds}
    with audit_path.open("x", encoding="utf-8") as report:
        json.dump(result, report, ensure_ascii=False, indent=2)
        report.write("\n")
    return result


def main() -> int:
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("--source", type=Path, required=True)
    cli.add_argument("--tree", type=Path, required=True, help="frozen Git tree JSON, kept external")
    cli.add_argument("--destination", type=Path, required=True)
    cli.add_argument("--external-audit", type=Path, required=True)
    args = cli.parse_args()
    result = migrate(args.source, args.tree, args.destination, args.external_audit)
    print(json.dumps({k: v for k, v in result.items() if k not in {"binary_review", "archive_preserved_at_frozen_tree"}}))
    return 2 if result["state"] == "hold" else 0


if __name__ == "__main__":
    raise SystemExit(main())
