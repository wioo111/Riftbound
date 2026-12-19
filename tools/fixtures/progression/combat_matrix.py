"""Run a real-client screening matrix with an isolated Riftbound QA save.

One invocation handles 1/3 seeds. Use a different disposable save and log per seed.
The harness uses commands for arena construction and spawning, then only client input
during the fight. Stop/invalid starts are recorded separately; nothing is imputed.

Keep one QA instance per seed; do not start multiple clients. After each restart,
use a fresh client log (the same filename in the launcher and --session-log) and
the same --receipt path. Run in batches of N with --max-cases N; use
--status-only between or during batches. Let the client quit normally before
switching seeds; never attach to a personal game. A capped, background-capable
test client is not evidence of a particular machine-wide performance percentage.
"""
import argparse
import json
import re
from pathlib import Path
from time import monotonic, sleep

from probe_control import Probe
from combat_terminal import disappearance_result
from combat_journal import INSTANCE_LOCK, Journal, exclusive
from combat_identity import drivers, launch_receipt, load_identity, sha, validate_fresh_seed

SEEDS = (12001, 948123, -50119)
TIMEOUT_TICKS = 900
LIMITS = {"moon_lord": 3600, "eidolon_wyrm": 1800}
WATCHDOG_SECONDS = 90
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
    "moon_lord": ("MoonLord,MoonPart", "end", "riftbound:rimeblade", "riftbound:starlight_staff"),
}
KITS = ("iron", "diamond", "enchanted_diamond", "netherite", "mod_melee", "mod_magic")
FIELDS = ("boss", "kit", "seed", "status", "arena", "elapsed_wall_s", "sample_id",
          "start_tick", "end_tick", "elapsed_server_ticks", "limit_ticks", "start_hp", "start_max_hp",
    "start_mp", "start_max_mp", "start_cooldowns", "attempt", "note", "log_file",
    "log_start_bytes", "log_end_bytes")
DIMENSION = {"end": "minecraft:the_end"}
SERVER_BOSS_DISPLAY = {
    "froststone_guardian": "Froststone Guardian", "rift_ray": "Rift Ray",
    "eye_of_cthulhu": "Eye of Cthulhu", "deerclops": "Deerclops",
    "king_slime": "King Slime", "eater_of_worlds": "Eater of Worlds",
    "brain_of_cthulhu": "Brain of Cthulhu", "the_destroyer": "The Destroyer",
    "eidolon_wyrm": "Adult Eidolon Wyrm", "moon_lord": "Moon Lord",
}
TRANSIENT = ("froststone_guardian", "rift_ray", "ray_pup", "eye_of_cthulhu", "servant_of_cthulhu",
             "deerclops", "king_slime", "crown_slime", "eater_of_worlds", "eater_segment", "vile_spit",
             "brain_of_cthulhu", "brain_guard", "the_destroyer", "destroyer_probe", "destroyer_segment",
             "eidolon_wyrm", "eidolon_young", "moon_lord", "moon_true_eye")

def build_arena(probe, style, seed):
    # 31 x 31, unique per style, exact same fixture across seeds.
    x = {"open": 0, "cave": 64, "water": 128, "end": 0}[style]
    y = {"open": 120, "cave": 32, "water": 37, "end": 96}[style]
    z = 0
    if style == "end":
        x, z = 512, 512  # away from the End dragon and exit portal
    if style == "water":
        x, z = OCEAN_SITES[seed]
    dim = DIMENSION.get(style, "minecraft:overworld")
    prefix = f"execute in {dim} run "
    # The observer-only setup actor holds chunk tickets without falling into the void.
    # No forceload; actual command checks must acknowledge all four chunks.
    probe.command("gamerule spectatorsGenerateChunks true", "gamemode spectator Dev",
                  prefix + f"tp Dev {x+.5} {y+1} {z+.5} 0 0")
    for cx, cz in ((x-15,z-15),(x-15,z+15),(x+15,z-15),(x+15,z+15)):
        probe.eventually(prefix + f"execute if loaded {cx} {y} {cz}", 1, seconds=45)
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
        probe.command(prefix + f"fill {x-14} {y} {z-14} {x+14} {y+22} {z+14} minecraft:water",
                      prefix + f"setblock {x} {y+27} {z} minecraft:stone")
    if style == "water":
        if not any(probe.result(prefix + f"execute if biome {x} {y+5} {z} minecraft:{biome}") == 1
                   for biome in ("deep_ocean", "deep_cold_ocean", "deep_frozen_ocean", "deep_lukewarm_ocean")):
            raise AssertionError("Water arena is not in a supported deep-ocean biome")
        probe.expect(prefix + f"execute if block {x} {y+5} {z} minecraft:water", 1)
    floor = y+27 if style == "water" else y-1
    probe.expect(prefix + f"execute if block {x} {floor} {z} minecraft:stone", 1)
    return x, y, z, prefix

def equipment(probe, kit, special, casting, water):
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
    if water:
        probe.command('item replace entity Dev hotbar.2 with minecraft:potion{Potion:"minecraft:water_breathing"}')
        probe.input("select 2", "hold_use_on")
        sleep(2.0)
        probe.input("hold_use_off")
        probe.eventually("execute if data entity Dev ActiveEffects[{Id:13}]", 1)
        probe.expect("clear Dev minecraft:potion 0", 0)
    probe.input("select 0")

def measure(probe, label):
    probe.input(f"measure {label}")
    pattern = (r"PROGRESSION_PROBE " + re.escape(label) +
               r" life=(\d+) maxHp=([\d.]+) hp=([\d.]+) manaCrystals=(\d+) "
               r"mana=([\d.]+) maxMana=(\d+) dimension=(.*?) gameTick=(\d+) cooldowns=(\d+)"
               r" actor=([0-9a-f]+) ground=(true|false) fire=(-?\d+)"
               r" lastAttacker=(true|false) effects=(\d+) motion=(-?[\d.]+),(-?[\d.]+),(-?[\d.]+)")
    values = probe.wait_for_pattern(pattern, 8).groups()
    keys = ("life","max_hp","hp","crystals","mana","max_mana","dim","tick","cooldowns",
            "actor","ground","fire","attacker","effects","vx","vy","vz")
    return dict(zip(keys, values))

def reset_actor(probe, label):
    prev = measure(probe, label+"_before_fixture_respawn")
    # Intentional reset occurs outside combat, before death/kill counters are set.
    probe.command("gamemode survival Dev", "effect clear Dev", "kill Dev")
    for attempt in range(8):
        now = measure(probe, f"{label}_after_fixture_respawn_{attempt}")
        if now["actor"] != prev["actor"] and float(now["hp"]) == 20.0:
            if now["attacker"] != "false" or int(now["fire"]) > 0 or int(now["effects"]) != 0:
                raise AssertionError("Clean respawn still has attribution, fire or potion residue")
            return now["actor"]
        sleep(.35)
    raise AssertionError("Fixture reset did not produce a clean new server-player instance")

def preflight(probe, label, trial, actor, expected_effects, dim):
    for attempt in range(20):
        m = measure(probe, f"{label}_preflight_{attempt}")
        trial.update(start_hp=float(m["hp"]), start_max_hp=float(m["max_hp"]),
                     start_mp=float(m["mana"]), start_max_mp=float(m["max_mana"]),
                     start_cooldowns=int(m["cooldowns"]))
        if (m["actor"] == actor and dim in m["dim"] and m["ground"] == "true" and
                int(m["fire"]) <= 0 and m["attacker"] == "false" and
                abs(float(m["vx"])) <= .01 and abs(float(m["vz"])) <= .01 and abs(float(m["vy"])) <= .09 and
                int(m["effects"]) == expected_effects and
                tuple(float(m[k]) for k in ("life","max_hp","hp","crystals","mana","max_mana","cooldowns"))
                == (0,20,20,0,20,20,0)):
            return
        sleep(.35)
    raise AssertionError(f"Start gate rejected ground/motion/attribution/20 HP/MP/cooldown/effects: {m}")

def combat(probe, name, kit, label, arena, trial, actor):
    classes, style, sword, spell = BOSSES[name]
    x, y, z, prefix = arena
    target = f"@e[type=riftbound:{name},tag=bench_trial]"
    probe.command(*(prefix + f"kill @e[type=riftbound:{e}]" for e in TRANSIENT))
    floor = y+27 if style == "water" else y-1
    probe.command("gamemode spectator Dev", prefix + "kill @e[type=minecraft:item]", "time set 18000",
                  prefix + f"tp Dev {x+.5} {floor+1} {z+.5} 0 0")
    probe.eventually(prefix + f"execute if loaded {x} {floor} {z}", 1, seconds=45)
    probe.expect(prefix + f"execute if block {x} {floor} {z} minecraft:stone", 1)
    probe.command("gamemode survival Dev")
    equipment(probe, kit, sword, spell, style=='water')
    preflight(probe, label, trial, actor, int(style == "water"), DIMENSION.get(style,"minecraft:overworld"))
    probe.command("scoreboard players set Dev bdamage 0", "scoreboard players set Dev bdeath 0",
                  "scoreboard players set Dev bkill 0")
    sample(probe, label, "start")
    if style == "water":
        probe.command(prefix + f"tp Dev {x+.5} {y+6} {z+.5} 0 0")
    facing = ",Rotation:[180.0f,0.0f]" if name == "moon_lord" else ""
    probe.command(prefix + f'summon riftbound:{name} {x+.5} {y+(style=="water")*5} {z+9.5} {{Tags:["bench_trial"]{facing}}}')
    probe.expect(prefix + f"execute if entity {target}", 1)
    tick_at_start = probe.result(prefix + "time query gametime")
    trial["start_tick"] = tick_at_start
    timeout_ticks = trial["limit_ticks"] = LIMITS.get(name, TIMEOUT_TICKS)
    watchdog_seconds = max(WATCHDOG_SECONDS, timeout_ticks / 10)
    phase_next = tick_at_start
    fresh_log_offset = len(probe._text())
    start = monotonic()
    probe.input(f"benchmark_start {'magic' if kit=='mod_magic' else 'melee'} {style} {classes}")
    try:
        while True:
            tick = probe.result(prefix + "time query gametime")
            if probe.result("scoreboard players get Dev bdeath") > 0:
                trial["status"] = "player_death"
                break
            if probe.result(prefix + f"execute unless entity {target}") == 1:
                trial["status"], trial["note"] = disappearance_result(
                    probe, prefix, tick_at_start, fresh_log_offset, SERVER_BOSS_DISPLAY[name])
                break
            if tick >= phase_next:
                phase_next = tick + 100
                if name == "moon_lord":
                    probe.command(*(prefix + f"data get entity {target.replace(']', ',limit=1]')} {key}"
                                    for key in ("OrganHp0", "OrganHp1", "OrganHp2", "CoreGrace", "Health")))
                elif name == "eidolon_wyrm":
                    probe.command(*(prefix + f"data get entity {target.replace(']', ',limit=1]')} {key}"
                                    for key in ("EidolonPhase", "Health")),
                                  "data get entity Dev Pos", "data get entity Dev Air")
            if tick - tick_at_start >= timeout_ticks:
                trial["status"] = "policy_timeout"
                break
            if monotonic() - start > watchdog_seconds:
                trial["status"] = "invalid_watchdog"
                trial["note"] = f"Server did not reach {timeout_ticks} game ticks before {watchdog_seconds:g}s watchdog."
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
    p.add_argument("--receipt")
    p.add_argument("--pilot", action="store_true", help="Keep startup pilot explicitly outside the official matrix")
    p.add_argument("--session-log", default="probe-console.log")
    p.add_argument("--max-cases", type=int, default=60)
    p.add_argument("--status-only", action="store_true", help="Read existing journal without starting game inputs")
    p.add_argument("--previous-interruption", choices=("worker_lost", "host_offline_confirmed"),
                   help="Use only if the external cause was verified; default stays unknown")
    args = p.parse_args()
    if not 1 <= args.max_cases <= 60:
        p.error("--max-cases must be between 1 and 60")
    probe = Probe(args.instance, args.session_log)
    if not (args.instance / "riftbound-combat-test").is_file():
        raise SystemExit("Missing second marker riftbound-combat-test; refuse arena commands.")
    receipt_name = args.receipt or ("combat-pilot.csv" if args.pilot else "combat-matrix.csv")
    if args.pilot and receipt_name == "combat-matrix.csv":
        p.error("Pilot cannot write to the official combat-matrix.csv")
    result = args.instance / receipt_name
    if (result.resolve().parent != args.instance.resolve() or result.suffix != ".csv"
            or result == probe.log):
        raise SystemExit("Use a separate .csv inside the isolated instance.")
    planned_bosses = (args.boss or ["king_slime"]) if args.pilot else BOSSES
    planned_kits = (args.kit or ["iron"]) if args.pilot else KITS
    wanted = list(dict.fromkeys((args.seed, boss, kit) for boss in planned_bosses for kit in planned_kits))
    if args.status_only and not result.with_suffix(".attempts").exists():
        print(dict(planned=len(wanted), valid=0, remaining=len(wanted), attempts_by_status={}, identity=None))
        return
    journal = Journal(result, FIELDS)
    if args.status_only:
        pinned = journal.root / "identity.json"
        print(dict(**journal.progress(wanted), identity=json.loads(pinned.read_text('utf-8')) if pinned.is_file() else None), flush=True)
        return
    # Every receipt talks to the same progression.input file. The lease is
    # therefore tied to the physical isolated game directory, not the receipt.
    with exclusive(probe.path.resolve() / INSTANCE_LOCK):
        mods = sorted((args.instance/"mods").glob("*.jar"))
        if not mods:
            raise SystemExit("Missing explicitly installed QA JAR.")
        packages = {path.name: sha(path) for path in mods}
        probe.wait_for_login()
        identity = load_identity(launch_receipt(probe.log), probe._text(), probe.log.name, args.seed,
                                 packages, drivers(Path(__file__).resolve().parent))
        identity["cohort"] = "pilot" if args.pilot else "official"
        probe.input("benchmark_stop")
        seed_before = len(probe._text())
        actual_seed = probe.result("seed")
        validate_fresh_seed(args.seed, actual_seed, probe._text()[seed_before:])
        journal.bind(identity)
        journal.recover(args.previous_interruption or "interrupted_unknown")
        valid = journal.valid()
        print(journal.progress(wanted), flush=True)
        pending = [(seed,boss,kit) for seed,boss,kit in wanted
                   if (seed,boss,kit) not in valid and (not args.boss or boss in args.boss)
                   and (not args.kit or kit in args.kit)]
        if not pending:
            return
        probe.command("difficulty normal", "gamemode survival Dev", "gamerule doMobSpawning false",
                      "gamerule doDaylightCycle false", "gamerule keepInventory true",
                      "gamerule doWeatherCycle false", "gamerule doImmediateRespawn true",
                      "scoreboard objectives add bdamage minecraft.custom:minecraft.damage_taken",
                      "scoreboard objectives add bdeath deathCount")
        known = {}
        for seed, boss, kit in pending[:args.max_cases]:
            style = BOSSES[boss][1]
            label = f"{boss}_{kit}_{str(seed).replace('-', 'n')}"
            trial = dict(boss=boss, kit=kit, seed=seed, arena=style, sample_id=label,
                         log_file=probe.log.name, log_start_bytes=probe.log.stat().st_size)
            path = journal.start(trial)
            stop_batch = False
            try:
                probe.command("scoreboard objectives remove bkill",
                              f"scoreboard objectives add bkill minecraft.killed:riftbound.{boss}")
                case_label = f"{label}_a{trial['attempt']}"
                actor = reset_actor(probe, case_label)
                if style not in known: known[style] = build_arena(probe, style, seed)
                combat(probe, boss, kit, case_label, known[style], trial, actor)
            except AssertionError as err:
                trial.update(status="invalid_fixture", note=str(err))
            except (TimeoutError, OSError) as err:
                trial.update(status="transport_unresponsive", note=str(err))
                stop_batch = True
            except KeyboardInterrupt:
                trial.update(status="driver_interrupted", note="Host driver interrupted")
                stop_batch = True
            if stop_batch or trial["status"].startswith("invalid"):
                try:
                    probe.input("benchmark_stop")
                except (TimeoutError, OSError, KeyboardInterrupt):
                    stop_batch = True
            trial["log_end_bytes"] = probe.log.stat().st_size if probe.log.exists() else trial["log_start_bytes"]
            journal.finish(path, trial)
            print(trial, flush=True)
            print(journal.progress(wanted), flush=True)
            if stop_batch:
                break

if __name__ == "__main__":
    main()
