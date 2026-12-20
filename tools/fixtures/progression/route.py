"""Opt-in presentation route in the seed -50119 fixture.

The cave and stars are natural. Teleports and the supplied tools and
non-crystal recipe materials are test setup. The player mines and crafts
through the normal client inputs.
"""
import argparse
from pathlib import Path
import re
from time import monotonic, sleep

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("game", type=Path)
args = parser.parse_args()
game = args.game
assert (game / "riftstrata-progression-test").is_file()
commands = game / "progression.input"
console = game / "probe-console.log"


def wait(action, timeout=30):
    deadline = monotonic() + timeout
    while monotonic() < deadline:
        if value := action():
            return value
        sleep(.08)
    raise TimeoutError(str(console))


def send(*lines):
    wait(lambda: not commands.exists())
    staged = commands.with_suffix(".next")
    staged.write_text("\n".join(lines) + "\n", encoding="utf-8")
    staged.replace(commands)
    wait(lambda: not commands.exists())


def cmd(*lines):
    send(*["cmd " + line for line in lines])
    sleep(.48)


def text():
    raw = console.read_bytes()
    return raw.decode("utf-16" if raw.startswith(b"\xff\xfe") else "utf-8", errors="ignore")


def result(command):
    count = text().count(command)
    cmd(command)
    match = wait(lambda: (re.findall(r"PROGRESSION_PROBE command=(\d+) " + re.escape(command), text()) or [None])[-1]
                 if text().count(command) > count else None)
    return int(match)


def measure(label, life, mana):
    send("measure " + label)
    row = wait(lambda: re.search(r"PROGRESSION_PROBE " + label + r" .*", text()))
    print(row[0], flush=True)
    assert "life=" + str(life) + " " in row[0] and "manaCrystals=" + str(mana) + " " in row[0], row[0]


wait(lambda: "PROGRESSION_PROBE ready" in text() and "logged in with entity id" in text(), 115)
sleep(3)
measure("natural_world_initial", 0, 0)
cmd("gamemode survival Dev", "gamerule doMobSpawning false", "gamerule keepInventory true",
    "gamerule doImmediateRespawn true", "effect give Dev minecraft:night_vision 140 0 true",
    "item replace entity Dev hotbar.0 with minecraft:iron_pickaxe", "tp Dev -17.5 -19 -213.5 0 28.59")
send("select 0")
assert result("execute if block -18 -19 -212 riftstrata:life_crystal_block") == 1
print("Cave crystal visible", flush=True)
sleep(5)
send("hold_attack_on")
sleep(1.6)
send("hold_attack_off")
assert result("execute unless block -18 -19 -212 riftstrata:life_crystal_block") == 1
cmd("tp Dev -17.5 -19 -211.5 0 0")
assert result("clear Dev riftstrata:life_crystal 0") == 1
send("select 1")
sleep(.35)
send("use")
sleep(.55)
measure("naturally_mined_crystal_used", 1, 0)
cmd("effect clear Dev minecraft:night_vision", "time set 14200", "gamerule doDaylightCycle false",
    "fill -31 119 -31 31 119 31 minecraft:stone", "tp Dev 0.5 120 0.5 0 -16")
print("Waiting for three naturally generated stars", flush=True)
stars = "execute as Dev at @s at @e[type=riftstrata:falling_star,nbt={Landed:1b},sort=nearest,limit=1,distance=..64] run tp Dev ~ ~ ~"
collected = 0
deadline = monotonic() + 190
while collected < 3 and monotonic() < deadline:
    sleep(4)
    result(stars)
    found = result("clear Dev riftstrata:fallen_star 0")
    if found > collected:
        cmd("tp Dev .5 120 .5 0 -16")
    collected = max(collected, found)
    print(f"Fallen stars collected: {collected}", flush=True)
assert collected == 3, collected
cmd("tp Dev 0.5 120 0.5 0 21", "setblock 0 120 2 minecraft:crafting_table",
    "give Dev minecraft:amethyst_shard 5", "give Dev minecraft:lapis_lazuli 3", "give Dev minecraft:stick 3")
send("select 0", "use")
sleep(.7)
for recipe in ("mana_crystal", "amethyst_staff"):
    send("craft " + recipe)
    sleep(.6)
    send("take")
    sleep(.6)
send("close")
assert result("clear Dev riftstrata:mana_crystal 0") >= 1
assert result("clear Dev riftstrata:amethyst_staff 0") >= 1
cmd("setblock 0 120 2 minecraft:air", "tp Dev 0.5 120 .5 0 0")
for item in ("mana_crystal", "amethyst_staff"):
    slot = next((slot for slot in range(8, -1, -1) if result(
        f'execute if data entity Dev Inventory[{{Slot:{slot}b,id:"riftstrata:{item}"}}]') == 1), None)
    assert slot is not None, item
    send("select " + str(slot))
    sleep(.35)
    if item == "amethyst_staff":
        cmd('summon minecraft:zombie 0.5 120 6 {NoAI:1b,Tags:["route_target"]}',
            "tp Dev 0.5 120 .5 0 0")
    send("use")
    sleep(1)
measure("crafted_mana_crystal_used", 1, 1)
health = result("data get entity @e[tag=route_target,limit=1] Health")
assert 0 < health < 20, health
send("measure naturally_crafted_staff_cast")
cmd("time set day")
sleep(2)
assert result("execute unless entity @e[type=riftstrata:falling_star]") == 1
print("Natural cave crystal, three natural stars, recipes, spell impact, and dawn cleanup passed.", flush=True)
