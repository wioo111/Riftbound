#!/usr/bin/env python3
"""Audit active Git files and a final player JAR using an externally supplied retired ID.

Historical release artifacts and docs/archive are deliberately excluded from the
active tree audit; pass the exact current complete archive separately. Nested
JARs and gzip NBT are inspected by decoded content, not just their byte stream.
Visible image text requires independent visual review.
"""
import argparse
import gzip
import io
import json
from pathlib import Path
import re
import subprocess
import zipfile

MAX_PAYLOAD = 128 * 1024 * 1024
MAX_DEPTH = 5


def audit(root, archive, retired):
    if not re.fullmatch(r"[a-z][a-z0-9_]+", retired) or retired == "riftstrata":
        raise ValueError("provide the retired namespace from the migration baseline")
    token = retired.encode("ascii").lower()
    counters = {"active_files": 0, "archive_members": 0, "gzip_members": 0,
                "image_payloads": 0, "hits": [], "errors": []}

    def check(label, body, depth=0):
        if len(body) > MAX_PAYLOAD or depth > MAX_DEPTH:
            raise ValueError("inspection limit reached")
        if token in label.lower().encode("utf-8") or token in body.lower():
            counters["hits"].append(label)
        if body.startswith(b"PK\x03\x04"):
            with zipfile.ZipFile(io.BytesIO(body)) as z:
                for entry in z.infolist():
                    if entry.is_dir():
                        continue
                    if entry.file_size > MAX_PAYLOAD:
                        raise ValueError("archive entry exceeds inspection budget")
                    counters["archive_members"] += 1
                    check(label + "!" + entry.filename, z.read(entry), depth + 1)
        elif body.startswith(b"\x1f\x8b"):
            with gzip.GzipFile(fileobj=io.BytesIO(body)) as stream:
                decoded = stream.read(MAX_PAYLOAD + 1)
            counters["gzip_members"] += 1
            check(label + "!decoded", decoded, depth + 1)
        elif body.startswith(b"\x89PNG\r\n\x1a\n") or body.startswith(b"\xff\xd8\xff"):
            counters["image_payloads"] += 1

    def inspect(label, path):
        try:
            if path.is_symlink() or not path.is_file():
                raise ValueError("expected a regular file")
            if path.stat().st_size > MAX_PAYLOAD:
                raise ValueError("file exceeds inspection budget")
            check(label, path.read_bytes())
        except (OSError, ValueError, RuntimeError, zipfile.BadZipFile, EOFError) as exc:
            counters["errors"].append({"path": label, "error": type(exc).__name__})

    tracked = subprocess.check_output(["git", "ls-files", "-z"], cwd=root).split(b"\0")
    for raw in filter(None, tracked):
        name = raw.decode("utf-8")
        if name.startswith(("docs/archive/", "artifacts/")):
            continue
        counters["active_files"] += 1
        inspect(name, root / name)
    inspect(archive.name, archive)
    return counters


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("--root", type=Path, default=Path.cwd())
    p.add_argument("--jar", required=True, type=Path)
    p.add_argument("--retired-id", required=True)
    a = p.parse_args()
    result = audit(a.root.resolve(), a.jar.resolve(), a.retired_id)
    # Output contains paths only; redact a hit in a path so the report itself
    # cannot reintroduce a retired name into the source tree.
    report = json.dumps(result, ensure_ascii=False, indent=2)
    print(re.sub(re.escape(a.retired_id), "[retired-id]", report, flags=re.I))
    return 1 if result["hits"] or result["errors"] else 0


if __name__ == "__main__":
    raise SystemExit(main())
