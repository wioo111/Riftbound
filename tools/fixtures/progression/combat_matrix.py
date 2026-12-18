"""Run a real-client screening matrix with an isolated Riftbound QA save.

One invocation handles 1/3 seeds. Use a different disposable save and log per seed.
The harness uses commands for arena construction and spawning, then only client input
during the fight. Stop/invalid starts are recorded separately; nothing is imputed.
"""
import argparse
import csv
import re
from pathlib import Path
from time import monotonic, sleep

from probe_control import Probe

SEEDS = (12001, 948123, -50119)
TIMEOUT_TICKS = 900
WATCHDOG_SECONDS = 90
STABLE_SECONDS = 7
OCEAN_SITES = {12001: (352, -544), 948123: (-2336, -416), -50119: (-1104, -1920)}
BOSSES = {
    "froststone_guardian": ("FroststoneGuardian", "open", "riftbound:rimeblade", "riftbound:amethyst_staff"),
    "rift_ray": ("RiftRay", "open", "riftbound:rimeblade", "riftbound:amethyst_staff"),
    "eye_of_cthulhu": ("CthulhuEye", "open", "riftbound:rimeblade", "riftbound:starlight_staff"),
    "deerclops": ("Deerclops", "open", "riftbound:rimeblade", "riftbound:starlight_staff"),
    "king_slime": ("KingSlime,CrownSlime", "open", "riftbound:rimeblade", "riftbound:amethyst_staff"),
    "eater_of_worlds": ("Eater", "cave", "riftbound:rimeblade", "riftbound:starlight_staff"),
    "brain_of_cthulhu": ("CthulhuBrain,BrainGuard", "cave", "riftbound:rimeblade", "riftbound:starlight_staff"),
    "the_destroyer": ("Destroyer", "open", "riftbound:rimeblade", "riftbound:starlight_staff"),
    "eidolon_wyrm": ("EidolonWyrm", "water", "riftbound:rimeblade", "riftbound:prism_lance"),
    "moon_lord": ("MoonLord,MoonPart", "end", "riftbound:rimeblade", "riftbound:prism_lance"),
}
KITS = ("iron", "diamond", "enchanted_diamond", "netherite", "mod_melee", "mod_magic")
FIELDS = ("boss", "kit", "seed", "status", "arena", "elapsed_wall_s", "sample_id",
          "start_tick", "end_tick", "elapsed_server_ticks", "start_hp", "start_max_hp",
    "start_mp", "start_max_mp", "start_cooldowns", "note", "log_start_bytes", "log_end_bytes")
DIMENSION = {"end": "minecraft:the_end"}
TRANSIENT = ("froststone_guardian", "rift_ray", "ray_pup", "eye_of_cthulhu", "servant_of_cthulhu",
             "deerclops", "king_slime", "crown_slime", "eater_of_worlds", "eater_segment", "vile_spit",
             "brain_of_cthulhu", "brain_guard", "the_destroyer", "destroyer_probe", "destroyer_segment",
             "eidolon_wyrm", "eidolon_young", "moon_lord", "moon_true_eye")

def record(writer, stream, trial):
    writer.writerow(trial)
    stream.flush()
    print(trial, flush=True)

def build_arena(probe, style, seed):
    # 31 x 31, unique per style, exact same fixture across seeds.
    x = {"open": 0, "cave": 64, "water": 128, "end": 0}[style]
    y = {"open": 120, "cave": 32, "water": 37, "end": 96}[style]
    z = 0
    if style == "water":
        x, z = OCEAN_SITES[seed]
    dim = DIMENSION.get(style, "minecraft:overworld")
    prefix = f"execute in {dim} run "
    probe.command(prefix + f"tp Dev {x+.5} {y+1} {z+.5} 0 0")
    sleep(2.0)
    probe.command(prefix + f"fill {x-15} {y-1} {z-15} {x+15} {y-1} {z+15} minecraft:stone",
                  prefix + f"fill {x-15} {y} {z-15} {x+15} {y+15} {z+15} minecraft:air")
    if style in ("open", "cave", "end"):
        for xa, xb, za, zb in ((x-15, x-15, -15, 15), (x+15, x+15, -15, 15),
                               (x-14, x+14, -15, -15), (x-14, x+14, 15, 15)):
            # Clear floor and prevent leaving the arena without changing combat reach.
            probe.command(prefix + f"fill {xa} {y-1} {z+za} {xb} {y+2} {z+zb} minecraft:stone")
    if style == "cave":
        probe.command(prefix + f"fill {x-15} {y+9} {z-15} {x+15} {y+9} {z+15} minecraft:stone")
    if style == "water":
        for xa, xb, za, zb in ((x-15, x-15, -15, 15), (x+15, x+15, -15, 15),
                               (x-14, x+14, -15, -15), (x-14, x+14, 15, 15)):
            probe.command(prefix + f"fill {xa} {y-1} {z+za} {xb} {y+22} {z+zb} minecraft:glass")
        probe.command(prefix + f"fill {x-14} {y} {z-14} {x+14} {y+22} {z+14} minecraft:water")
    if style == "water":
        if not any(probe.result(prefix + f"execute if biome {x} {y+5} {z} minecraft:{biome}") == 1
                   for biome in ("deep_ocean", "deep_cold_ocean", "deep_frozen_ocean", "deep_lukewarm_ocean")):
            raise AssertionError("Water arena is not in a supported deep-ocean biome")
        probe.expect(prefix + f"execute if block {x} {y+5} {z} minecraft:water", 1)
    probe.expect(prefix + f"execute if block {x} {y-1} {z} minecraft:stone", 1)
    return x, y, z, prefix

def equipment(probe, kit, special, casting):
    armor = kit if kit in ("iron", "diamond", "netherite") else "diamond"
    sword = special if kit == "mod_melee" else casting if kit == "mod_magic" else f"minecraft:{armor}_sword"
    armour_nbt = '{Enchantments:[{id:"minecraft:protection",lvl:4s}]}' if kit == "enchanted_diamond" else ''
    sword_nbt = '{Enchantments:[{id:"minecraft:sharpness",lvl:5s}]}' if kit == "enchanted_diamond" else ''
    probe.command("clear Dev", "effect clear Dev", "effect give Dev minecraft:instant_health 1 4 true",
                  "effect give Dev minecraft:saturation 1 4 true",
                  f"item replace entity Dev hotbar.0 with {sword}{sword_nbt}",
                  "item replace entity Dev hotbar.1 with minecraft:bread 8",
                  *[f"item replace entity Dev armor.{slot} with minecraft:{armor}_{piece}{armour_nbt}"
                    for slot, piece in (("head", "helmet"), ("chest", "chestplate"), ("legs", "leggings"), ("feet", "boots"))])
    probe.input("select 0")

def preflight(probe, label, trial):
    # This delay exceeds the longest weapon cooldown used in the matrix. The
    # authoritative precheck still rejects slow/failed regen or an unclean actor.
    sleep(STABLE_SECONDS)
    probe.input(f"measure {label}_preflight")
    pattern = (r"PROGRESSION_PROBE " + re.escape(label) +
               r"_preflight life=(\d+) maxHp=([\d.]+) hp=([\d.]+) manaCrystals=(\d+) "
               r"mana=([\d.]+) maxMana=(\d+) dimension=.* gameTick=(\d+) cooldowns=(\d+)")
    match = probe.wait_for_pattern(pattern, 8)
    life, max_hp, hp, crystals, mana, max_mana, _tick, cooldowns = map(float, match.groups())
    trial.update(start_hp=hp, start_max_hp=max_hp, start_mp=mana,
                 start_max_mp=max_mana, start_cooldowns=int(cooldowns))
    if (life, max_hp, hp, crystals, mana, max_mana, cooldowns) != (0, 20, 20, 0, 20, 20, 0):
        raise AssertionError("Start gate requires fresh 20/20 HP, 20/20 MP and zero active cooldowns")

def combat(probe, name, kit, label, arena, trial):
    classes, style, sword, spell = BOSSES[name]
    x, y, z, prefix = arena
    target = f"@e[type=riftbound:{name},tag=bench_trial]"
    probe.command(*(prefix + f"kill @e[type=riftbound:{e}]" for e in TRANSIENT))
    probe.command(prefix + "kill @e[type=minecraft:item]", "time set 18000",
                  prefix + f"tp Dev {x+.5} {y+(style=='water')*23} {z+.5} 0 0")
    equipment(probe, kit, sword, spell)
    preflight(probe, label, trial)
    probe.command("scoreboard players set Dev bdamage 0", "scoreboard players set Dev bdeath 0",
                  "scoreboard players set Dev bkill 0")
    sample(probe, label, "start")
    if style == "water":
        probe.command(prefix + f"tp Dev {x+.5} {y+6} {z+.5} 0 0")
    probe.command(prefix + f'summon riftbound:{name} {x+.5} {y+(style=="water")*5} {z+9.5} {{Tags:["bench_trial"]}}')
    probe.expect(prefix + f"execute if entity {target}", 1)
    tick_at_start = probe.result(prefix + "time query gametime")
    trial["start_tick"] = tick_at_start
    start = monotonic()
    probe.input(f"benchmark_start {'magic' if kit=='mod_magic' else 'melee'} {style} {classes}")
    try:
        while True:
            tick = probe.result(prefix + "time query gametime")
            if probe.result("scoreboard players get Dev bdeath") > 0:
                trial["status"] = "player_death"
                break
            if probe.result(prefix + f"execute unless entity {target}") == 1:
                credited = probe.result("scoreboard players get Dev bkill") > 0
                trial["status"] = "victory" if credited else "root_absent"
                break
            if tick - tick_at_start >= TIMEOUT_TICKS:
                trial["status"] = "policy_timeout"
                break
            if monotonic() - start > WATCHDOG_SECONDS:
                trial["status"] = "invalid_watchdog"
                trial["note"] = "Server did not reach 900 game ticks before the wall-clock watchdog."
                break
            sleep(.6)
    finally:
        probe.input("benchmark_stop")
        trial["elapsed_wall_s"] = round(monotonic() - start, 3)
        trial["end_tick"] = probe.result(prefix + "time query gametime")
        trial["elapsed_server_ticks"] = trial["end_tick"] - tick_at_start
        sample(probe, label, "end")

def sample(probe, label, stage):
    probe.input(f"measure {label}_{stage}")
    probe.command("data get entity Dev Inventory", "data get entity Dev foodLevel",
                  "data get entity Dev Health", "data get entity Dev Air",
                  "scoreboard players get Dev bdamage", "scoreboard players get Dev bkill")

def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument("instance", type=Path)
    p.add_argument("--seed", type=int, required=True, choices=SEEDS)
    p.add_argument("--boss", action="append", choices=BOSSES, help="Bounded pilot filter")
    p.add_argument("--kit", action="append", choices=KITS, help="Bounded pilot filter")
    p.add_argument("--receipt", default="combat-matrix.csv")
    args = p.parse_args()
    probe = Probe(args.instance)
    if not (args.instance / "riftbound-combat-test").is_file():
        raise SystemExit("Missing second marker riftbound-combat-test; refuse arena commands.")
    probe.wait_for_login()
    probe.command("seed")
    if not re.search(r"Seed: \[" + str(args.seed) + r"\]", probe._text()):
        raise SystemExit("Requested seed does not match log from game.")
    probe.command("difficulty normal", "gamemode survival Dev", "gamerule doMobSpawning false",
                  "gamerule doDaylightCycle false", "gamerule keepInventory true",
                  "gamerule doWeatherCycle false", "gamerule doImmediateRespawn true",
                  "scoreboard objectives add bdamage minecraft.custom:minecraft.damage_taken",
                  "scoreboard objectives add bdeath deathCount")
    result = args.instance / args.receipt
    if result.resolve().parent != args.instance.resolve():
        raise SystemExit("Receipt must remain inside the isolated client directory.")
    known = {}
    with result.open("x", newline="", encoding="utf-8") as out:
        w = csv.DictWriter(out, FIELDS)
        w.writeheader()
        for boss in args.boss or BOSSES:
            style = BOSSES[boss][1]
            probe.command("scoreboard objectives remove bkill",
                          f"scoreboard objectives add bkill minecraft.killed:riftbound.{boss}")
            for kit in args.kit or KITS:
                label=f"{boss}_{kit}_{str(args.seed).replace('-', 'n')}"
                trial = dict(boss=boss, kit=kit, seed=args.seed, arena=style, sample_id=label,
                             log_start_bytes=probe.log.stat().st_size)
                try:
                    probe.command("scoreboard players set Dev bdamage 0",
                                  "scoreboard players set Dev bdeath 0",
                                  "scoreboard players set Dev bkill 0")
                    if style not in known: known[style] = build_arena(probe, style, args.seed)
                    combat(probe, boss, kit, label, known[style], trial)
                except (TimeoutError, AssertionError) as err:
                    trial["status"], trial["note"] = "invalid_fixture", str(err)
                    probe.input("benchmark_stop")
                trial["log_end_bytes"] = probe.log.stat().st_size
                record(w, out, trial)
    probe.command("save-all")

if __name__ == "__main__":
    main()
