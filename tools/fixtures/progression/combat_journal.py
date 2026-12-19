"""Crash-safe case attempts and a replace-atomically CSV projection."""
import csv
from collections import Counter
from contextlib import contextmanager
import json
import os
from pathlib import Path
from tempfile import NamedTemporaryFile

VALID = {"victory", "player_death", "policy_timeout"}
INSTANCE_LOCK = "progression-input.lock"

def atomic(path, write):
    path.parent.mkdir(parents=True, exist_ok=True)
    with NamedTemporaryFile(mode="w", encoding="utf-8", newline="", dir=path.parent,
                            prefix=path.name+".", delete=False) as f:
        name = Path(f.name)
        try:
            write(f)
            f.flush()
            os.fsync(f.fileno())
        except BaseException:
            f.close()
            name.unlink(missing_ok=True)
            raise
    try:
        os.replace(name, path)
    finally:
        name.unlink(missing_ok=True)

def write_json(path, obj):
    atomic(path, lambda f: json.dump(obj, f, ensure_ascii=False, sort_keys=True))

@contextmanager
def exclusive(path):
    with path.open("a+b") as f:
        if f.tell() == 0:
            f.write(b"\0")
            f.flush()
        f.seek(0)
        if os.name == "nt":
            import msvcrt
            msvcrt.locking(f.fileno(), msvcrt.LK_NBLCK, 1)
            try:
                yield
            finally:
                f.seek(0)
                msvcrt.locking(f.fileno(), msvcrt.LK_UNLCK, 1)
        else:
            import fcntl
            fcntl.flock(f, fcntl.LOCK_EX | fcntl.LOCK_NB)
            yield

class Journal:
    def __init__(self, csv_path, fields):
        self.csv = csv_path
        self.fields = fields
        self.root = csv_path.with_suffix(".attempts")
        self.root.mkdir(exist_ok=True)

    def bind(self, identity):
        file = self.root/"identity.json"
        if file.exists() and json.loads(file.read_text("utf-8")) != identity:
            raise ValueError("Saved matrix has a different seed, package hash or protocol")
        if not file.exists():
            if self.csv.exists():
                raise ValueError("Existing CSV without trusted journal; choose a distinct --receipt")
            write_json(file, identity)

    @staticmethod
    def key(row):
        return int(row["seed"]), row["boss"], row["kit"]

    def _rows(self):
        return [json.loads(p.read_text("utf-8")) for p in sorted(self.root.glob("case-*.json"))]

    def valid(self):
        return {self.key(row) for row in self._rows() if row["status"] in VALID}

    def start(self, row):
        attempts = self._rows()
        serial = len(attempts)+1
        row.update(attempt=serial, status="running")
        file = self.root/f"case-{serial:06}.json"
        if file.exists():
            raise RuntimeError("Corrupt attempt sequence")
        write_json(file, row)
        return file

    def finish(self, path, row):
        if path.parent != self.root or not path.is_file():
            raise ValueError("No matching durable attempt")
        stored = json.loads(path.read_text("utf-8"))
        if (stored["status"] != "running" or stored["attempt"] != row["attempt"] or
                self.key(stored) != self.key(row)):
            raise ValueError("Only the same running attempt and key can finish once")
        if row["status"] == "running":
            raise ValueError("Cannot commit a running case as complete")
        if row["status"] in VALID and self.key(row) in self.valid():
            raise ValueError("A finished result with this key already exists")
        write_json(path, row)
        self.project()

    def recover(self, reason):
        for path in sorted(self.root.glob("case-*.json")):
            row = json.loads(path.read_text("utf-8"))
            if row["status"] != "running":
                continue
            log = self.csv.parent / row["log_file"]
            row["status"] = reason
            row["note"] = "Previous process stopped before it durably recorded a result; preserved attempt."
            if log.exists():
                row["log_end_bytes"] = log.stat().st_size
            self.finish(path, row)
        self.project()

    def project(self):
        def write(f):
            writer = csv.DictWriter(f, self.fields)
            writer.writeheader()
            for row in self._rows():
                if row["status"] != "running":
                    writer.writerow(row)
        atomic(self.csv, write)

    def progress(self, wanted):
        desired = set(wanted)
        rows = self._rows()
        valid = self.valid() & desired
        statuses = Counter(row["status"] for row in rows if self.key(row) in desired)
        return dict(planned=len(desired), valid=len(valid), remaining=len(desired-valid),
                    attempts_by_status=dict(statuses))
