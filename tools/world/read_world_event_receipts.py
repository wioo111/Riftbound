"""Read three copied #59 native SavedData snapshots; nbtlib 2.x, no game or writes."""
import argparse
import gzip
import hashlib
import io
import json
from pathlib import Path
from uuid import UUID

import nbtlib

TIMINGS = {0: ("starfall", 200, 1600), 1: ("tremor", 100, 500), 2: ("cold_front", 100, 700),
           3: ("tide", 60, 400), 4: ("blood", 200, 1400),
           5: ("trench_tide", 60, 400), 6: ("vanilla_tide", 60, 400)}

if not __debug__:
    raise SystemExit("World event verification must run without Python optimization")


def typed(data, key, tag, default=None):
    if key not in data:
        return default
    value = data[key]
    if not isinstance(value, tag):
        raise ValueError(f"{key}: expected {tag.__name__}, got {type(value).__name__}")
    return value


def number(data, key, tag, default=None):
    value = typed(data, key, tag)
    return default if value is None else int(value)


def read(path, tick):
    return decode(path.read_bytes(), tick)


def decode(raw, tick):
    # Native Minecraft SavedData is a gzip-compressed NBT document.
    with gzip.GzipFile(fileobj=io.BytesIO(raw)) as stream:
        data = nbtlib.File.parse(stream)["data"]
    if not isinstance(data, nbtlib.Compound):
        raise ValueError("data: expected Compound")
    owner = typed(data, "Owner", nbtlib.IntArray)
    identity = None
    if owner is not None:
        if len(owner) != 4:
            raise ValueError("Owner: expected four signed int components")
        value = sum((int(component) & 0xffffffff) << ((3-i)*32) for i, component in enumerate(owner))
        identity = str(UUID(int=value))
    row = dict(sha256=hashlib.sha256(raw).hexdigest(), tick=tick, owner=identity,
               kind=number(data, "WorldEventKind", nbtlib.Int),
               due=number(data, "Due", nbtlib.Long, 0), expires=number(data, "Expires", nbtlib.Long, 0),
               next=number(data, "Next", nbtlib.Long, 0),
               day_at_warning=number(data, "WorldEventDayTime", nbtlib.Long),
               site=number(data, "Site", nbtlib.Long),
               tide_chest=number(data, "TideChest", nbtlib.Long))
    if identity and row["kind"] is None:
        row["kind"] = 0
    return row


def verify(warning, active, terminal):
    assert warning["owner"] and warning["owner"] == active["owner"] and terminal["owner"] is None
    assert warning["kind"] in TIMINGS and warning["kind"] == active["kind"] and terminal["kind"] is None
    key, delay, duration = TIMINGS[warning["kind"]]
    assert warning["due"] - delay <= warning["tick"] < warning["due"]
    assert warning["expires"] == warning["due"] + duration
    assert warning["due"] <= active["tick"] < active["expires"] and warning["tick"] < active["tick"] < terminal["tick"]
    assert active["due"] == 0 and active["expires"] == warning["expires"]
    assert warning["day_at_warning"] == active["day_at_warning"]
    assert warning["site"] == active["site"]
    assert warning["tide_chest"] == active["tide_chest"]
    assert (warning["tide_chest"] is not None) == (warning["kind"] == 5)
    assert terminal["tide_chest"] is None
    assert (warning["site"] is None) == (warning["kind"] in (0, 4))
    assert (terminal["due"], terminal["expires"], terminal["day_at_warning"], terminal["site"]) == (0, 0, None, None)
    # Terminal may be a natural expiry, sleep or immediate departure. Snapshot promptly (within 40 game ticks).
    assert active["tick"] <= terminal["next"] - 48000 <= terminal["tick"]
    assert terminal["next"] - 48000 >= terminal["tick"] - 40
    return key


if __name__ == "__main__":
    p = argparse.ArgumentParser()
    for window in ("warning", "active", "terminal"):
        p.add_argument(window, type=Path)
        p.add_argument(f"{window}_game_tick", type=int)
    a = p.parse_args()
    rows = [read(getattr(a, window), getattr(a, f"{window}_game_tick"))
            for window in ("warning", "active", "terminal")]
    key = verify(*rows)
    print(json.dumps(dict(event=key, snapshots=rows,
          note="Only saved lifecycle accepted. Consult independent native logs/client/action receipts."), indent=2))
