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
import struct
from uuid import UUID
from pathlib import Path
from time import monotonic, sleep

from probe_control import Probe
from combat_terminal import disappearance_result
from combat_journal import INSTANCE_LOCK, Journal, exclusive
from ownership import Ownership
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
    "log_start_bytes", "log_end_bytes", "boss_uuid", "observed_old_uuids", "root_present_at_end", "damage_raw_start", "damage_raw_end", "damage_raw_delta",
          "telemetry", "last_living_game_tick", "last_living_hp", "hp_endpoint_change",
          "resource_observation", "mana_spend")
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

def arena_spec(style, seed):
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
    return x, y, z, prefix

def build_arena(probe, style, seed):
    x, y, z, prefix = arena_spec(style, seed)
    # The observer-only setup actor holds chunk tickets without falling into the void.
    # No forceload; actual command checks must acknowledge all four chunks.
    probe.command("gamerule spectatorsGenerateChunks true", "gamemode spectator Dev",
                  prefix + f"tp Dev {x+.5} {y+1} {z+.5} 0 0")
    for cx, cz in ((x-15,z-15),(x-15,z+15),(x+15,z-15),(x+15,z+15)):
        probe.eventually(prefix + f"execute if loaded {cx} {y} {cz}", 1, seconds=45)
    # Separate dry-cave geometry: preserve the qualified saved structure.
    if style != "cave" or seed != -50119:
        raise AssertionError("This supplemental driver permits only fixed dry -50119 cave")
    probe.expect(prefix + "execute if block 64 31 0 minecraft:stone", 1)
    for xx, zz in ((49,-15),(49,15),(79,-15),(79,15)):
        for yy in (34,35,40,41):
            probe.expect(prefix+f"execute if block {xx} {yy} {zz} minecraft:stone",1)
    probe.expect(prefix+"execute if blocks 50 32 -14 78 40 14 50 304 -14 all run time query gametime",1)
    return x,y,z,prefix


def equipment(probe, kit, special, casting, water):
    armor = kit if kit in ("iron", "diamond", "netherite") else "diamond"
    sword = special if kit == "mod_melee" else casting if kit == "mod_magic" else f"minecraft:{armor}_sword"
    armour_nbt = '{Enchantments:[{id:"minecraft:protection",lvl:4s}]}' if kit == "enchanted_diamond" else ''
    sword_nbt = '{Enchantments:[{id:"minecraft:sharpness",lvl:5s}]}' if kit == "enchanted_diamond" else ''
    probe.command("clear Dev", "effect clear Dev",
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

def isolation_targets(style, arena):
    x,y,z,prefix=arena
    # An exact, bounded volume in this isolated QA world. Only these known
    # scenario types and explicitly tagged trial roots are ever removed.
    dy=(55 if style=="water" else 47)
    scope=f"x={x-24},y={y-16},z={z-24},dx=48,dy={dy},dz=48"
    through=tuple(f"@e[type=riftbound:{kind},{scope}]" for kind in TRANSIENT)
    return (f"@e[tag=bench_trial,{scope}]",)+through

def load_isolation(probe, style, arena):
    x,y,z,prefix=arena
    floor=y+27 if style=="water" else y-1
    probe.input("benchmark_stop")
    probe.command("gamemode spectator Dev", prefix+f"tp Dev {x+.5} {floor+1} {z+.5} 0 0")
    for cx in range((x-24)//16,(x+24)//16+1):
        for cz in range((z-24)//16,(z+24)//16+1):
            probe.eventually(prefix+f"execute if loaded {cx*16+8} {floor} {cz*16+8}",1,seconds=30)
    probe.expect(prefix+f"execute if block {x} {floor} {z} minecraft:stone",1)

def assert_root_zero(probe, style, arena):
    x,y,z,prefix=arena
    selector=isolation_targets(style,arena)[0]
    probe.expect(prefix+"execute unless entity "+selector,1)

UUID_DATA = re.compile(r"has the following entity data: \[I;\s*(-?\d+),\s*(-?\d+),\s*(-?\d+),\s*(-?\d+)\]\s*$",re.M)

def firmware_uuids(probe,prefix,selector):
    expected=probe.result(prefix+"execute if entity "+selector)
    if expected<0:
        raise AssertionError("Root count is not a valid native receipt")
    if not expected:
        probe.expect(prefix+"execute unless entity "+selector,1)
        return set()
    offset=probe.log.stat().st_size
    received=probe.result(prefix+"execute as "+selector+" run data get entity @s UUID")
    new=probe.log.read_bytes()[offset:].decode("utf-8","replace")
    vals=[tuple(map(int,o)) for o in UUID_DATA.findall(new)]
    if received<=0 or len(vals)!=expected or len(set(vals))!=expected:
        raise AssertionError(f"Mismatch in current UUID receipts: count={expected}, execute={received}, NBT={len(vals)}")
    if not all(-2**31<=part<2**31 for parts in vals for part in parts):
        raise AssertionError("UUID NBT is not a signed int array")
    return {str(UUID(bytes=struct.pack(">iiii",*parts))) for parts in vals}

def uuid_selector(base, value):
    # Match still requires the unique trial tag and the exact actual native UUID array.
    b=UUID(value).bytes
    bits=struct.unpack(">iiii",b)
    lead=(base[:-1]+"," if base.endswith("]") else base+"[")
    return lead+"nbt={UUID:[I;"+",".join(map(str,bits))+"]}]"

def require_new_root(found, old):
    if len(found)!=1:
        raise AssertionError(f"Expected one native root UUID, got {len(found)}")
    actual=next(iter(found))
    if actual in old:
        raise AssertionError(f"Only present root is stale: {actual}")
    return actual

def assert_zero_snapshot(probe,prefix,selectors):
    second=None
    observed_ticks=[]
    for _ in range(2):
        tick=probe.result(prefix+"time query gametime")
        if second is not None and tick<=second:
            raise AssertionError("Isolation gate did not sample a distinct actual tick")
        for sel in selectors:
            probe.eventually(prefix+"execute unless entity "+sel,1,seconds=12)
        second=tick
        observed_ticks.append(tick)
    return observed_ticks

OWNER_FIELDS={"brain_guard":"BrainOwner","crown_slime":"CrownParent","ray_pup":"Owner","moon_true_eye":"MoonParent"}

def ownership_plan(records,roots):
    by_uid={r["uuid"]:r for r in records}
    if roots-by_uid.keys():
        raise AssertionError("Unowned tagged roots left untouched: "+str(sorted(roots-by_uid.keys())))
    if any(r["uuid"] not in roots and r["state"]!="victory_seen_recheck_needed" for r in records):
        raise AssertionError("An owned nonterminal UUID was not observable after verified loading; left untouched")
    return by_uid

def clean_loaded_arena(probe,style,arena,ledger,run_id):
    load_isolation(probe,style,arena)
    prefix=arena[3]
    selectors=isolation_targets(style,arena)
    roots=firmware_uuids(probe,prefix,selectors[0])
    owned=ownership_plan(ledger.arena_records(arena),roots)
    known_exact={}
    # Check all matching gates before mutating anything.
    for value in sorted(roots):
        r=owned[value]
        tag=f'@e[type=riftbound:{r["kind"]},tag=bench_trial,tag={r["tag"]}'
        # reuse only the fixed verified bounds of this QA arena
        bounded=tag+","+selectors[0].split(",",1)[1]
        exact=uuid_selector(bounded,value)
        probe.expect(prefix+"execute if entity "+exact,1)
        known_exact[value]=exact
    for value, exact in known_exact.items():
        owner=",".join(map(str,struct.unpack(">iiii",UUID(value).bytes)))
        for sel in selectors[1:]:
            kind=sel.split("type=riftbound:",1)[1].split(",",1)[0]
            if kind in OWNER_FIELDS:
                child=sel[:-1]+",nbt={"+OWNER_FIELDS[kind]+":[I;"+owner+"]}]"
                probe.command(prefix+"kill "+child)
        probe.command(prefix+"kill "+exact)
    checks=list(selectors)
    checks.extend(uuid_selector("@e",value) for value in owned)
    ticks=assert_zero_snapshot(probe,prefix,checks)
    for uid in sorted(owned): ledger.resolve(uid,uid in roots,ticks,arena,run_id)
    print(f"v7 ledger verified {style} removed {sorted(roots)} across ticks {ticks}",flush=True)
    return roots

INVENTORY_LINE=re.compile(r"Dev has the following entity data: (\[.*\])\s*$",re.M)
def metrics_read(probe,label,expected_actor):
    now=measure(probe,label)
    raw=probe.result("scoreboard players get Dev bdamage")
    if raw<0:
        raise AssertionError("Missing native cumulative damage counter")
    pos=probe.log.stat().st_size
    received=probe.result("data get entity Dev Inventory")
    text=probe.log.read_bytes()[pos:].decode("utf-8","replace")
    hits=INVENTORY_LINE.findall(text)
    hp=float(now["hp"])
    return dict(tick=int(now["tick"]),hp=hp,mp_endpoint=float(now["mana"]),
                same_instance=(now["actor"]==expected_actor),living=(hp>0 and now["life"]=="0"),
                damage_raw=raw,inventory=hits[0] if received>0 and len(hits)==1 else None)

def collect_metric(trial,records,sample):
    if records and (sample["tick"]<records[-1]["tick"] or sample["damage_raw"]<records[-1]["damage_raw"]):
        raise AssertionError("Telemetry tick or native damage counter decreased")
    records.append(sample)
    trial["telemetry"]=json.dumps(records,separators=(",",":"))
    if sample["same_instance"] and sample["living"]:
        trial["last_living_game_tick"]=sample["tick"]
        trial["last_living_hp"]=sample["hp"]

def finalize_metrics(trial,records):
    first,last=records[0],records[-1]
    trial.update(damage_raw_start=first["damage_raw"],damage_raw_end=last["damage_raw"],
                 damage_raw_delta=last["damage_raw"]-first["damage_raw"],
                 mana_spend="unavailable: successful cast debits not instrumented")
    if last["same_instance"] and last["living"]:
        trial["hp_endpoint_change"]=round(last["hp"]-first["hp"],6)
        trial["resource_observation"]=("same-instance endpoint SNBT; use item identity/slot matching; MP endpoints not spend"
            if first["inventory"] is not None and last["inventory"] is not None
            else "unavailable: native inventory receipt missing")
    else:
        trial["hp_endpoint_change"]="unavailable: endpoint after death/respawn"
        trial["resource_observation"]="unavailable: last living inventory sample is not a terminal resource receipt"

def combat(probe, name, kit, label, arena, trial, actor, old_uuids, ledger, run_id):
    classes, style, sword, spell = BOSSES[name]
    x, y, z, prefix = arena
    target = f"@e[type=riftbound:{name},tag=bench_trial]"
    floor = y+27 if style == "water" else y-1
    probe.command("gamemode spectator Dev", "time set 18000",
                  prefix + f"tp Dev {x+.5} {floor+1} {z+.5} 0 0")
    probe.eventually(prefix + f"execute if loaded {x} {floor} {z}", 1, seconds=45)
    probe.expect(prefix + f"execute if block {x} {floor} {z} minecraft:stone", 1)
    probe.command("gamemode survival Dev")
    equipment(probe, kit, sword, spell, style=='water')
    preflight(probe, label, trial, actor, int(style == "water"), DIMENSION.get(style,"minecraft:overworld"))
    probe.command("scoreboard players set Dev bdamage 0", "scoreboard players set Dev bdeath 0",
                  "scoreboard players set Dev bkill 0")
    sample(probe, label, "start")
    records=[]
    collect_metric(trial,records,metrics_read(probe,label+"_metrics_start",actor))
    if records[0]["damage_raw"]!=0 or not records[0]["same_instance"] or not records[0]["living"]:
        raise AssertionError("Native damage/start actor gate did not read 0 on the live case instance")
    if style == "water":
        probe.command(prefix + f"tp Dev {x+.5} {y+6} {z+.5} 0 0")
    if probe.result("data get entity Dev Air") != 300:
        raise AssertionError("dry-control player Air is not 300 at actual fight entry")
    probe.expect(prefix+"execute if blocks 50 32 -14 78 40 14 50 304 -14 all run time query gametime",1)
    assert_root_zero(probe,style,arena)
    attempt_tag=f"bench_attempt_{trial['attempt']}"
    facing = ",Rotation:[180.0f,0.0f]" if name == "moon_lord" else ""
    probe.command(prefix + f'summon riftbound:{name} {x+.5} {y+(style=="water")*5} {z+9.5} {{Tags:["bench_trial","{attempt_tag}"]{facing}}}')
    probe.expect(prefix + f"execute if entity {target}", 1)
    actual=require_new_root(firmware_uuids(probe,prefix,target),old_uuids)
    trial["boss_uuid"]=actual
    target=uuid_selector(target[:-1]+f",tag={attempt_tag}]",actual)
    probe.expect(prefix+f"execute if entity {target}",1)
    ledger.bind(arena,name,attempt_tag,run_id,label,actual)
    print(f"v7 unique new boss ownership persisted: {label} {actual}",flush=True)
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
                collect_metric(trial,records,metrics_read(probe,label+f"_metrics_{tick}",actor))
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
        trial["root_present_at_end"]=probe.result(prefix+f"execute if entity {target}")==1
        sample(probe, label, "end")
        collect_metric(trial,records,metrics_read(probe,label+"_metrics_end",actor))
        finalize_metrics(trial,records)
        if trial["status"]=="victory":ledger.mark_victory_pending(actual,run_id,trial["end_tick"])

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
        if not args.pilot or args.seed != -50119 or args.boss != ["brain_of_cthulhu"] or args.kit != ["iron"] or args.max_cases != 1:
            raise ValueError("fixed independent non-scoring iron dry Brain pilot only")
        identity["cohort"] = "pilot"
        probe.input("benchmark_stop")
        seed_before = len(probe._text())
        actual_seed = probe.result("seed")
        validate_fresh_seed(args.seed, actual_seed, probe._text()[seed_before:])
        journal.bind(identity)
        journal.recover(args.previous_interruption or "interrupted_unknown")
        marker=probe.path/"riftbound-qa-world-id"
        if not marker.is_file(): raise ValueError("Missing pre-registered immutable QA world identity")
        run_id=json.loads(launch_receipt(probe.log).read_text("utf-8"))["run_id"]
        ledger=Ownership(journal.root/"owned-roots.json",args.seed,marker.read_text("ascii").strip())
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
        historical=journal._rows()
        previous_style=historical[-1]["arena"] if historical else None

        seen={r["boss_uuid"] for r in historical if r.get("boss_uuid")}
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
                if previous_style is not None and previous_style != style:
                    seen.update(clean_loaded_arena(probe,previous_style,arena_spec(previous_style,seed),ledger,run_id))
                if style not in known:
                    known[style]=build_arena(probe,style,seed)
                observed=clean_loaded_arena(probe,style,known[style],ledger,run_id)
                seen.update(observed)
                trial["observed_old_uuids"]=";".join(sorted(observed))
                actor=reset_actor(probe,case_label)
                previous_style=style
                combat(probe, boss, kit, case_label, known[style], trial, actor, seen, ledger, run_id)
                seen.add(trial["boss_uuid"])

            except AssertionError as err:
                trial.update(status="invalid_fixture", note=str(err))
                stop_batch = True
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
