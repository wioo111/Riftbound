"""Drive the marked Forge client via its external progression probe."""
import argparse
from pathlib import Path
import re
from time import monotonic, sleep

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("instance", type=Path)
parser.add_argument("phase", choices=["growth", "combat", "reload", "portal", "iris"])
args = parser.parse_args()
root = args.instance
assert (root / "riftstrata-progression-test").is_file()
input_file = root / "progression.input"
console = root / "probe-console.log"


def wait(predicate, timeout=25):
    end = monotonic() + timeout
    while monotonic() < end:
        if value := predicate():
            return value
        sleep(.08)
    raise TimeoutError(str(console))


def logs():
    data = console.read_bytes()
    codec = "utf-16" if data.startswith(b"\xff\xfe") else "utf-8"
    return data.decode(codec, errors="ignore").replace("\x00", "")


def send(*lines):
    wait(lambda: not input_file.exists())
    staged = input_file.with_suffix(".next")
    staged.write_text("\n".join(lines) + "\n", encoding="utf-8")
    staged.replace(input_file)
    wait(lambda: not input_file.exists())


def measure(label):
    send("measure " + label)
    match = wait(lambda: re.search(r"PROGRESSION_PROBE " + label +
        r" life=(\d+) maxHp=([0-9.]+) hp=([0-9.]+) manaCrystals=(\d+) mana=([0-9.]+) maxMana=(\d+) dimension=(.*)", logs()))
    print(match[0], flush=True)
    return tuple(map(float, match.groups()[:6]))


def cmd(*commands):
    send(*["cmd " + line for line in commands])
    sleep(.45)


def use(count):
    for _ in range(count):
        send("use")
        sleep(.23)


def check(label, expected):
    values = measure(label)
    for index, expectation in expected.items():
        assert values[index] == expectation, (label, values, index, expectation)
    return values


wait(lambda: "Loaded 33 advancements" in logs() or ("PROGRESSION_PROBE ready" in logs() and "logged in with entity id" in logs()), 90)
if args.phase == "reload":
    values = measure("reloaded")
    assert values[:2] == (10, 40) and values[3] == 9 and values[5] == 200
    cmd("execute in minecraft:overworld run tp Dev 5 82 5")
    raise SystemExit(0)

if args.phase == "portal":
    initial = measure("portal_initial")
    cmd("execute in minecraft:the_end run forceload add -16 -16 16 16")
    sleep(2)
    cmd("execute in minecraft:the_end run fill -3 89 -3 3 89 3 minecraft:stone",
        "execute in minecraft:the_end run setblock 0 90 0 minecraft:end_portal",
        "execute in minecraft:the_end run tp Dev .5 91 .5 0 0")
    sleep(3.25)
    send("respawn")
    sleep(2)
    check("verified_end_portal_return", {0: initial[0], 1: initial[1], 3: initial[3], 5: initial[5]})
    assert re.search(r"PROGRESSION_PROBE verified_end_portal_return .*minecraft:overworld", logs())
    cmd("execute in minecraft:the_end run forceload remove -16 -16 16 16")
    raise SystemExit(0)

if args.phase == "iris":
    # Fresh QA profile only. The test changes held items, effects, position and time.
    # This second marker is deliberately required as an opt-in for the new route.
    assert (root / "riftstrata-iris-disposable").is_file()
    check("iris_initial", {0: 0, 1: 20, 3: 0, 4: 20, 5: 20})
    cmd("gamemode survival Dev", "difficulty normal", "effect clear Dev",
        "fill -3 80 -3 3 80 3 minecraft:stone", "tp Dev 0.5 81 0.5 0 0",
        "item replace entity Dev armor.chest with minecraft:air",
        "item replace entity Dev weapon.offhand with minecraft:air",
        "item replace entity Dev weapon.mainhand with riftstrata:iris_focus")
    use(1)
    check("iris_unaffordable", {4: 20, 5: 20})
    cmd("execute as Dev unless data entity @s ActiveEffects[{Id:16}] run say IRIS_UNAFFORDABLE_NO_VISION",
        "execute as Dev unless data entity @s SelectedItem.tag{Damage:1} run say IRIS_UNAFFORDABLE_NO_WEAR")
    send("hold_sneak_on")
    sleep(.4)
    try:
        use(1)
    finally:
        send("hold_sneak_off")
    check("iris_sneak_free", {4: 20, 5: 20})
    cmd("execute as Dev if data entity @s ActiveEffects[{Id:16}] run say IRIS_FREE_NIGHT_VISION",
        "execute as Dev if data entity @s SelectedItem.tag{Damage:1} run say IRIS_SUCCESS_ONE_WEAR",
        'item replace entity Dev weapon.mainhand with riftstrata:iris_focus{Enchantments:[{id:"riftstrata:mana_efficiency",lvl:2s}]}')
    use(1)
    check("iris_shared_cooldown_affordable_cast_blocked", {4: 20, 5: 20})
    cmd("execute as Dev unless data entity @s SelectedItem.tag{Damage:1} run say IRIS_COPY_NO_WEAR")
    for marker in ("IRIS_UNAFFORDABLE_NO_VISION", "IRIS_UNAFFORDABLE_NO_WEAR", "IRIS_FREE_NIGHT_VISION",
                   "IRIS_SUCCESS_ONE_WEAR", "IRIS_COPY_NO_WEAR"):
        # The probe also prints attempted commands; only the actual chat output is evidence.
        assert any(marker in line and "[Dev]" in line and "PROGRESSION_PROBE" not in line for line in logs().splitlines()), marker
    print("PASS: failed 25 MP cast, free and single-use sneak night vision, shared cooldown across a 20-MP enchanted copy.")
    raise SystemExit(0)

if args.phase == "growth":
    check("old_world_initial", {0: 0, 1: 20, 3: 0, 4: 20, 5: 20})
    cmd("gamemode survival Dev", "difficulty normal", "gamerule keepInventory true",
        "gamerule doImmediateRespawn true", "fill -5 79 -5 15 79 15 minecraft:stone", "tp Dev 5 80 5 0 0",
        "time set day", "item replace entity Dev weapon.mainhand with riftstrata:life_crystal 11")
    use(10)
    check("ten_life_crystals", {0: 10, 1: 40})
    use(1)
    check("life_cap_protected", {0: 10, 1: 40})
    cmd("clear Dev riftstrata:life_crystal 0", "item replace entity Dev weapon.mainhand with riftstrata:mana_crystal 10")
    use(9)
    check("nine_mana_crystals", {3: 9, 4: 200, 5: 200})
    use(1)
    check("mana_cap_protected", {3: 9, 4: 200, 5: 200})
    cmd("clear Dev riftstrata:mana_crystal 0", "effect give Dev minecraft:health_boost 20 0 true",
        "effect give Dev minecraft:absorption 20 0 true")
    check("health_boost_and_absorption", {0: 10, 1: 44})
    cmd("effect clear Dev", "item replace entity Dev armor.chest with minecraft:golden_chestplate{Enchantments:[{id:\"riftstrata:mana_capacity\",lvl:3s}]}")
    capacity = check("capacity_equipped", {3: 9, 5: 230})
    assert 200 <= capacity[4] < 215, capacity
cmd("item replace entity Dev armor.chest with minecraft:air", "kill Dev")
sleep(3)
check("death_respawn", {0: 10, 1: 40, 2: 40, 3: 9, 4: 200, 5: 200})

cmd("execute in minecraft:the_nether run tp Dev 0 110 0")
check("nether", {0: 10, 3: 9, 4: 200})
cmd("execute in minecraft:the_end run tp Dev 0 92 0")
check("the_end", {0: 10, 3: 9, 4: 200})
cmd("execute in minecraft:overworld run tp Dev 5 80 5 0 0",
    "summon minecraft:zombie 5 80 10 {Tags:[\"progression_target\"],NoAI:1b,Silent:1b,PersistenceRequired:1b,Invulnerable:0b}",
    "time set 13000",
    "item replace entity Dev weapon.mainhand with riftstrata:amethyst_staff")
use(1)
v = measure("amethyst_cast")
assert 195 <= v[4] < 200, v
cmd("data get entity @e[tag=progression_target,limit=1] Health",
    "item replace entity Dev weapon.mainhand with riftstrata:starlight_staff")
use(1)
v = measure("starlight_cast")
assert v[4] < 195, v
sleep(6)
check("recovered_after_casts", {4: 200})
cmd("data get entity @e[tag=progression_target,limit=1] Health",
    "item replace entity Dev weapon.mainhand with minecraft:potion{Potion:\"riftstrata:mana\"}")
