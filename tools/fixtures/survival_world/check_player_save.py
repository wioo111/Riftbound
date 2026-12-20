"""Read-only comparison for the same disposable Forge QA player after rejoin.

For a meaningful growth migration, spend crystals and keep equipment in the
baseline, then join the copy without trading, combat or changing equipment.
Raw current mana is reported because ordinary regeneration can change it.
Never point this at a personal world for automated acceptance output.
"""
from argparse import ArgumentParser
from hashlib import sha256
from math import isfinite
from pathlib import Path
import json

import nbtlib


KEY = "riftstrata:player_progression"


def verify(ok, message):
    if not ok:
        raise ValueError(message)


def read(path):
    data = nbtlib.load(path)
    player = data["Data"]["Player"] if path.name == "level.dat" else data
    uuid = tuple(int(part) for part in player["UUID"])
    verify(len(uuid) == 4, "Invalid persisted player UUID")
    inventory = {}
    for stack in player["Inventory"]:
        slot = int(stack["Slot"])
        verify(slot not in inventory, f"Duplicate inventory slot {slot}")
        verify(0 < int(stack["Count"]), f"Invalid stack in slot {slot}")
        # Canonical comparison preserves all item NBT fields, not just IDs.
        inventory[slot] = stack.unpack(json=True)
    record = player["ForgeCaps"][KEY]
    life, mana = int(record["lifeCrystals"]), int(record["manaCrystals"])
    current = float(record["currentMana"])
    verify(0 <= life <= 10 and 0 <= mana <= 9, "Persisted growth exceeds limits")
    verify(isfinite(current) and current >= 0, "Invalid persisted mana")
    health = float(player["Health"])
    verify(isfinite(health) and health >= 0, "Invalid persisted health")
    return {"uuid": uuid, "inventory": inventory, "health_crystals": life,
            "mana_crystals": mana, "health": health,
            "mana": current, "input_sha256": sha256(path.read_bytes()).hexdigest()}


def compare(old, new, exact_mana=False, require_grown=False):
    verify(old["uuid"] == new["uuid"], "Different players")
    verify(old["inventory"], "No inventory slots were exercised by baseline")
    if require_grown:
        verify(old["health_crystals"] > 0 and old["mana_crystals"] > 0,
               "Baseline has no evidence of both kinds of spent crystals")
    slots = sorted(set(old["inventory"]) | set(new["inventory"]))
    changed = [slot for slot in slots if old["inventory"].get(slot) != new["inventory"].get(slot)]
    growth_ok = all(old[k] == new[k] for k in ("health_crystals", "mana_crystals"))
    mana_ok = not exact_mana or abs(old["mana"] - new["mana"]) < 1e-5
    def compact(state):
        return {k: v for k, v in state.items() if k not in ("uuid", "inventory")}
    return {"mode": "same QA player persisted, rejoin must be separately attested",
            "baseline": compact(old), "candidate": compact(new), "examined_slots": len(slots),
            "changed_slots": changed, "growth_unchanged": growth_ok,
            "require_exact_mana": exact_mana, "passed": not changed and growth_ok and mana_ok}


def main():
    parser = ArgumentParser(description=__doc__)
    parser.add_argument("before", type=Path)
    parser.add_argument("after", type=Path)
    parser.add_argument("--expect-grown", action="store_true")
    parser.add_argument("--exact-mana", action="store_true", help="Only for fixtures that forbid regen between reads")
    a = parser.parse_args()
    try:
        result = compare(read(a.before), read(a.after), a.exact_mana, a.expect_grown)
    except (KeyError, ValueError, OSError) as exc:
        parser.exit(2, f"Player save comparison failed: {exc}\n")
    print(json.dumps(result, indent=2))
    return 0 if result["passed"] else 1


if __name__ == "__main__":
    raise SystemExit(main())
