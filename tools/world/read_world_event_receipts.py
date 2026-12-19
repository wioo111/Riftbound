"""Read three copied #59 native SavedData snapshots; nbtlib 2.x, no game or writes."""
import argparse
import hashlib
import json
from pathlib import Path
from uuid import UUID

import nbtlib

TIMINGS = {0: ("starfall", 200, 1600), 1: ("tremor", 100, 500), 2: ("cold_front", 100, 700),
           3: ("tide", 60, 400), 4: ("blood", 200, 1400)}


def read(path, tick):
    raw = nbtlib.load(path)
    data = raw["data"]
    owner = data.get("Owner")
    identity = None
    if owner is not None:
        assert len(owner) == 4
        value = sum((int(component) & 0xffffffff) << ((3-i)*32) for i, component in enumerate(owner))
        identity = str(UUID(int=value))
    row = dict(sha256=hashlib.sha256(path.read_bytes()).hexdigest(), tick=tick, owner=identity,
               kind=int(data["WorldEventKind"]) if "WorldEventKind" in data else None,
               due=int(data.get("Due", 0)), expires=int(data.get("Expires", 0)), next=int(data.get("Next", 0)),
               day_at_warning=int(data["WorldEventDayTime"]) if "WorldEventDayTime" in data else None,
               site=int(data["Site"]) if "Site" in data else None)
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
