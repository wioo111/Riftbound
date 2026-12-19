"""Scope-only v8 addendum for the next independently approved cave Boss. Eater pending. No launch by default."""
from pathlib import Path
import argparse, datetime, json, re, sys
from hashlib import sha256
from time import monotonic
R=Path(__file__).resolve().parent
SOURCE=R/"coordinator.py"
COORD_SHA="e856984ae18dd5bff40a9532640eefdc330694e9dde0420422cebcc13a1cbeaa"
COHORT_SHA="93874f4007fdc8ee1e37b59df20c50276b2a0024f465e42262379ed76d528749"
PREFIX_CASES="8676389be6c9848209bfc341eeca66e7055dd6f771dc40d4a5bb3a06fa5436c5"
DEADLINE=datetime.datetime.fromisoformat("2026-12-18T23:55:37.8646538-08:00")
allowed_seed=-50119
allowed_boss="eidolon_wyrm"

def digest(p):return sha256(p.read_bytes()).hexdigest()
sys.path.insert(0,str(R/"driver"))
from combat_matrix import BOSSES, SERVER_BOSS_DISPLAY, KITS, arena_spec
from combat_journal import exclusive,write_json

def target_key(k,m):
    if (type(k[0]) is not int or k[0]!=allowed_seed or k[1]!=allowed_boss or k[2] not in KITS or
            list(k) not in m["keys"] or [k[0],k[1],"iron"]!=m["keys"][168]):
        raise ValueError("wrong frozen next key or order")
    if BOSSES[k[1]][1]!="water":
        raise ValueError("Adult Eidolon Wyrm addendum does not authorize a different native environment")

def death_marker(boss):
    # Exact native label supplied by immutable driver. No aliases or inference.
    return "[minecraft/MinecraftServer]: Dev was slain by "+SERVER_BOSS_DISPLAY[boss]

def require_official(ctx):
    if ctx.get("cohort")!="official":
        raise ValueError("Pilot results cannot enter this reducer")

def load_protocol():
    assert digest(SOURCE)==COORD_SHA and digest(R/"cohort.json")==COHORT_SHA
    old=SOURCE.read_text("utf-8")
    edits=(
        ('    assert (int(row["seed"]),row["boss"],row["kit"],row["arena"])==(s,b,kit,"open")',
         '    assert (int(row["seed"]),row["boss"],row["kit"],row["arena"])==(s,b,kit,BOSSES[b][1])'),
        ('[0,120,0,"execute in minecraft:overworld run "])','list(expected_arena(b,s)))'),
        ('    assert k[1]=="froststone_guardian" and list(k) in m["keys"]','    target_key(k,m)'),
        ('    assert report.get("cohort")=="official"','    require_official(report)'),
        ('    assert "command=1 execute in minecraft:overworld run execute if entity @e[type=riftbound:froststone_guardian,tag=bench_trial,tag=bench_attempt_1,nbt={UUID:[I;"+arr+"]}]" in native',
         '    assert "command=1 execute in minecraft:overworld run execute if entity @e[type=riftbound:"+b+",tag=bench_trial,tag=bench_attempt_1,nbt={UUID:[I;"+arr+"]}]" in native'),
        ('        assert "[minecraft/MinecraftServer]: Dev was slain by Froststone Guardian" in native and "command=1 scoreboard players get Dev bdeath" in native',
         '        assert death_marker(b) in native and "command=1 scoreboard players get Dev bdeath" in native'),
    )
    generated=old
    for a,b in edits:
        if generated.count(a)!=1:
            raise RuntimeError("Frozen scope helper did not exactly match audit overlay")
        generated=generated.replace(a,b)
    scope=dict(__file__=str(SOURCE),__name__="v8_immutable_coordinator_parameters",target_key=target_key,
               death_marker=death_marker,require_official=require_official,expected_arena=lambda b,s:arena_spec(BOSSES[b][1],s))
    exec(compile(generated,str(SOURCE),"exec"),scope)
    return scope

def replay_checks(m):
    state=R/"certified-results-144-frozen.json"
    assert digest(state)==PREFIX_CASES
    prefix=json.loads(state.read_text("utf-8"))["verified"]
    live=json.loads((R/"certified-results.json").read_text("utf-8"))["verified"]
    assert len(prefix)==144 and live[:144]==prefix
    if len(live)==144:
        assert (R/"certified-results.json").read_bytes()==state.read_bytes()
    assert death_marker(allowed_boss)=="[minecraft/MinecraftServer]: Dev was slain by Adult Eidolon Wyrm"
    wanted=(-50119,"eidolon_wyrm","iron")
    target_key(wanted,m)
    for bad in ((948123,"eidolon_wyrm","iron"),("-50119","eidolon_wyrm","iron"),(-50119,"Brain","UnknownKit"),
                (-50119,"eye_of_cthulhu","iron"),(-50119,"eidolon_wyrm","unknown")):
        try:target_key(bad,m)
        except ValueError:continue
        raise RuntimeError("replay wrongly accepted "+str(bad))
    try:require_official({"cohort":"pilot"})
    except ValueError:pass
    else:raise RuntimeError("pilot input accepted")
    require_official({"cohort":"official"})
    return len(live)

def gate(dev):
    # Non-scoring entry evidence cannot be imported as a scored case.
    gate=R.parent/"v8-window10-wyrmm50119-fixture-gates/open"
    f=gate/"runtime-a/finished.json"
    x=json.loads(f.read_text("utf-8"))
    assert x["raw_save_seen"] and x["launcher_exit"]==0 and x["driver"]=="completed" and x["cases_invoked"]==1
    q=gate/"combat--50119"
    state=json.loads((q/"combat-pilot.attempts/identity.json").read_text("utf-8"))
    assert state["cohort"]=="pilot" and state["drivers"]==dev["drivers"]
    assert state["packages"]=={"Riftbound-0.12.0-survival-A-QA.jar":dev["candidate_sha256"]}
    import csv
    rows=list(csv.DictReader((q/"combat-pilot.csv").open(encoding="utf-8")))
    assert len(rows)==1 and (rows[0]["seed"],rows[0]["boss"],rows[0]["kit"],rows[0]["arena"])==("-50119","eidolon_wyrm","iron","water")
    assert rows[0]["status"] in ("victory","player_death","policy_timeout")
    assert rows[0]["boss_uuid"]
    assert rows[0]["arena"]=="water"
    if rows[0]["status"]=="player_death":
        native=(q/x["session"]).read_bytes()[int(rows[0]["log_start_bytes"]):int(rows[0]["log_end_bytes"])].decode("utf-8","replace")
        assert death_marker(allowed_boss) in native, "Pilot death not attributable by frozen direct Boss-name criterion; no formal start"
    full=(q/x["session"]).read_text("utf-8",errors="replace")
    xx,yy,zz,pp=arena_spec("water",allowed_seed)
    assert any(f"command=1 {pp}execute if biome {xx} {yy+5} {zz} minecraft:{bio}" in full
       for bio in ("deep_ocean","deep_cold_ocean","deep_frozen_ocean","deep_lukewarm_ocean"))
    assert f"command=1 {pp}execute if block {xx} {yy+5} {zz} minecraft:water" in full
    assert json.loads((gate/"runtime-a/native-time.json").read_text("utf-8"))["daytime"]==18000
    return digest(f)

if __name__=="__main__":
    arg=argparse.ArgumentParser();arg.add_argument("--go",action="store_true")
    arg.add_argument("--kits",choices=KITS,nargs="+",default=list(KITS))
    options=arg.parse_args()
    sc=load_protocol()
    m=sc["validate_frozen"]()
    n=replay_checks(m)
    if not options.go:
        print("Read-only v8 prefix replay unchanged; rejects wrong seed/Boss/kit, gameplay alias, and pilot context.",n)
        raise SystemExit()
    native_gate=gate(m)
    assert tuple(options.kits)==tuple(k for k in KITS if k in options.kits)
    print("V8 bounded Adult Eidolon Wyrm unit: eligible fixture proof",native_gate,"before canonical",n,flush=True)
    started=monotonic()
    with exclusive(R/"cohort.lock"):
        for kit in options.kits:
            now=datetime.datetime.now(datetime.timezone.utc)
            if (DEADLINE-now).total_seconds()<275 or (R/"STOP").exists():
                print("Does not cross safe start boundary; no new case",flush=True)
                break
            k=(allowed_seed,allowed_boss,kit); target_key(k,m)
            file=R/"receipts"/(sc["stable_case"](k)+".json")
            if file.exists():
                print("Existing immutable attempt; not repeated",k,flush=True)
                continue
            sc["run_key"](m,k,R/"receipts")
    end=replay_checks(m)
    write_json(R/"window-10-wyrmm50119-terminal.json",dict(n=end,pid=__import__("os").getpid(),elapsed_seconds=monotonic()-started,utc=datetime.datetime.now(datetime.timezone.utc).isoformat()))
