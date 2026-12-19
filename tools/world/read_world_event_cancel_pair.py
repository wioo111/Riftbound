"""Read pre/post native SavedData during a two-client death-clone check. No game or writes."""
import argparse
import json
from pathlib import Path
from uuid import UUID

from read_world_event_receipts import read


def verify(before, after, owner, observer):
    assert owner != observer, "Need two distinct authenticated players"
    assert before["owner"] == owner and before["due"] == 0, "Require an active event owned by the killed player"
    assert before["tick"] < before["expires"] and after["tick"] < before["expires"], "Natural expiry is a confound"
    assert before["tick"] < after["tick"], "Need ordered native ticks"
    assert before["tick"] // 20 == after["tick"] // 20, "Ordinary twenty-tick poll crossed; no instant-clone evidence"
    assert after["owner"] is None and after["kind"] is None and after["site"] is None
    assert (after["due"], after["expires"], after["day_at_warning"]) == (0, 0, None)
    assert before["tick"] <= after["next"] - 48000 <= after["tick"], "No fresh cancellation cooldown evidence"


if __name__ == "__main__":
    p = argparse.ArgumentParser()
    p.add_argument("before", type=Path)
    p.add_argument("before_native_tick", type=int)
    p.add_argument("after", type=Path)
    p.add_argument("after_native_tick", type=int)
    p.add_argument("--owner", required=True, type=UUID)
    p.add_argument("--observer", required=True, type=UUID)
    a = p.parse_args()
    before, after = read(a.before, a.before_native_tick), read(a.after, a.after_native_tick)
    verify(before, after, str(a.owner), str(a.observer))
    print(json.dumps({"scope": "NBT interval and cancellation only; verify death/respawn and observer from raw native logs",
                     "before": before, "after": after, "observer": str(a.observer)}, indent=2))
