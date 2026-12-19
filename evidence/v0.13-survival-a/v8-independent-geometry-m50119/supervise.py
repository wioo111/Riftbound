"""One leased, finite A-drive Forge batch; no Task Scheduler, never starts by default."""
from pathlib import Path
from datetime import datetime, timezone
import argparse, csv, json, os, shutil, subprocess, sys, time

BASE=Path(__file__).resolve().parents[3]
# script is repository/.local/formal-a-terminal-013/recovery-b02/supervise.py
ROOT=Path(__file__).resolve().parent
QA=ROOT/"combat--50119"
SELF=Path(__file__).resolve()
sys.path.insert(0,str(ROOT/"driver"))
from probe_control import Probe
from combat_journal import exclusive, INSTANCE_LOCK, write_json
from combat_identity import sha, drivers, launch_receipt

PACKAGE=ROOT/"Riftbound-0.12.0-survival-A-QA.jar"
AGENT=ROOT/"agent/benchmark-probe-case-reset.jar"
OFFLINE_LOG=QA/"v5--50119-b01.log"
SESSION="ledger--50119-a.log"
PHASE=sys.argv[sys.argv.index("--phase")+1] if "--phase" in sys.argv else "a"
assert PHASE in ("a","b1","b2")
SESSION=f"v8-native-geometry-pilot--50119-{PHASE}.log"
BATCH=SELF.parent/("runtime-"+PHASE)
PK="ed3a969f2db8fcc9b34824bc66d01ca14667668b8844e6feceaec1bf0008a63b"
AG="987792ca8c631100eab81ae3bf2dea4f2843e92b2da1c36186a0da2e58ca3544"
OLD_LOG="559f6500b72399a923bab6841787be93812ffea7a0e85a37145cea5c9ea1bbe2"

from hashlib import file_digest
INPUTS={
 "driver/combat_identity.py":"55d838ea47ad61f6974ff5ec1834a3a05f3b714e1f20cdcf619a0eb9aaebe967",
 "driver/combat_journal.py":"0bda439e7f782b7127e6bb2ae69d90c399975c44c42824182b4d00ab372f61dc",
 "driver/combat_matrix.py":"8a4432cc01ec6873ca476ed9707d8cc34d8717ddfa6d980e57108a2c62fa1f93",
 "driver/combat_terminal.py":"b07eae884f75fa2157ec1ff84fb91a4db14a9269208612767e15845fdcbae83a",
 "driver/probe_control.py":"19d29c2ebf76541002e5ef6734262a3e5c4c046ee27c883649c425522402f422",
 "driver/ownership.py":"1627b8ce4e236c754b31ca439cb5d6338f1dbd0b3c531a15bf30a65545926dbb",
 "launch_combat.py":"49a8da2df02756a360f8362522b909b9843eff98321eacd8bb0c2231ebc8868d",
}
def preflight():
    assert all(p.drive.upper()=="A:" for p in (BASE,ROOT,QA,BATCH))
    assert sha(PACKAGE)==PK and sha(AGENT)==AG
    assert {k:sha(ROOT/k) for k in INPUTS}==INPUTS
    parent=ROOT.parent
    source=parent.parent/'v7-ledger-template-seedm50119'
    pth=parent/"template-manifest.json"
    m=json.loads(pth.read_text("utf-8"))
    assert m["seed"]==-50119 and m["owner_audit"]["trial_owners"]==0
    assert (QA/"riftbound-qa-world-id").read_text("ascii").strip()==m["clone_world_ids"][ROOT.name]
    src=source/"CombatLab"
    dst=QA/"saves/CombatLab"
    assert all(sha(src/name)==weight for name,weight in m["files"].items())
    if PHASE in ("a","b1"):
        assert not (QA/"combat-pilot.csv").exists() and all(sha(dst/name)==weight for name,weight in m["files"].items())
    else:
        prior=json.loads((ROOT/"runtime-b1/finished.json").read_text("utf-8"))
        assert prior["raw_save_seen"] and prior["launcher_exit"]==0 and prior["driver"]=="completed" and prior["cases_invoked"]==1
        assert sha(QA/"combat-pilot.csv")==prior["csv_sha256"]
        assert sha(QA/"combat-pilot.attempts/owned-roots.json")==prior["ownership_sha256"]
    with exclusive(source/INSTANCE_LOCK),exclusive(QA/INSTANCE_LOCK):
        pass
    v8=parent.parent/"formal-v8-canonical-013"
    snapshot=json.loads((v8/"certified-results.json").read_text("utf-8"))
    assert len(snapshot["verified"])>=18 and all(r["key"][1]=="froststone_guardian" for r in snapshot["verified"][:18])
    prefix=json.loads((v8/"certified-results-18-frozen.json").read_text("utf-8"))
    assert snapshot["verified"][:18]==prefix["verified"]
    assert snapshot["cohort"]=="6054a903bba341b68bab6803e86c7a16"
    report=json.loads((v8/"window-01-terminal.json").read_text("utf-8"))
    assert report["verified"]==18
    with exclusive(v8/"cohort.lock"):
        pass
    probe=Probe(QA,SESSION)
    assert not (probe.log.exists() or launch_receipt(probe.log).exists())
    return probe

class TimedGeometryProbe(Probe):
    hard=datetime.fromisoformat("2026-12-18T23:12:50.3937856-08:00")
    def safe_work_remaining(self):
        left=(self.hard-datetime.now(timezone.utc)).total_seconds()-85
        if left<12:
            raise TimeoutError("Geometry gate paused at reserved save/quit boundary")
        return left
    def result(self, command):
        self.safe_work_remaining()
        return super().result(command)
    def eventually(self,command,expected,seconds=10):
        return super().eventually(command,expected,min(seconds,self.safe_work_remaining()))
    def command(self,*commands):
        if commands!=("gamemode spectator Dev",):
            self.safe_work_remaining()
        return super().command(*commands)

def launch_and_drive():
    base=preflight()
    probe=TimedGeometryProbe(base.path,base.log.name)
    windows=shutil.which("powershell.exe")
    if not windows:
        raise RuntimeError("Cannot verify the sandbox Java process inventory")
    java=subprocess.check_output([windows,"-NoProfile","-NonInteractive","-Command",
            "([Diagnostics.Process]::GetProcessesByName('java') + [Diagnostics.Process]::GetProcessesByName('javaw')).Id"],
            text=True).strip()
    assert not java, "Another Java process exists; no overlap"
    start_wall=time.monotonic()
    os.environ["PYTHONDONTWRITEBYTECODE"]="1"
    t=str((QA/"tmp").resolve(strict=True))
    os.environ.update(TMP=t,TEMP=t,TMPDIR=t)
    with (BATCH/"launcher-console.log").open("xb") as launcher_log:
        child=subprocess.Popen([sys.executable,"-B",str(ROOT/"launch_combat.py"),"combat--50119",
              str(PACKAGE),"--session-log",SESSION,"--launch"],cwd=BASE,
              stdin=subprocess.DEVNULL,stdout=launcher_log,stderr=subprocess.STDOUT)
    attempt_count=0
    result={"supervisor_pid":os.getpid(),"launcher_pid":child.pid,"session":SESSION}
    write_json(BATCH/"active.json",result)
    try:
        ready_deadline=time.monotonic()+85
        while not launch_receipt(probe.log).is_file() or "Dev joined the game" not in probe._text():
            probe.safe_work_remaining()
            if child.poll() is not None or time.monotonic()>ready_deadline:
                raise RuntimeError("Forge launch/readiness did not complete; inspect launcher and raw log")
            time.sleep(.4)
        from combat_matrix import arena_spec,build_arena, clean_loaded_arena
        from ownership import Ownership
        from combat_identity import validate_fresh_seed,load_identity
        with exclusive(QA/INSTANCE_LOCK):
            r=launch_receipt(probe.log)
            rt=load_identity(r,probe._text(),SESSION,-50119,{PACKAGE.name:PK},drivers(ROOT/"driver"))
            receipt=json.loads(r.read_text("utf-8"))
            world=(QA/"riftbound-qa-world-id").read_text("ascii").strip()
            position=probe.log.stat().st_size
            actual_seed=probe.result("seed")
            fresh=probe.log.read_bytes()[position:].decode("utf-8","replace")
            validate_fresh_seed(-50119,actual_seed,fresh)
            # Empty per-geometry owned-root ledger; the world is only queried
            # for entities, never cleaned by deleting unknown/natural ones.
            ledger=Ownership(BATCH/"geometry-owned-roots.json",-50119,world)
            probe.command("difficulty normal","gamerule doMobSpawning false","gamerule doWeatherCycle false","gamerule doDaylightCycle false","weather clear","time set 18000")
            before=()
            output=[]
            for style in ("cave","water","end"):
                try:
                    a=build_arena(probe,style,-50119)
                    assert a==arena_spec(style,-50119)
                    old=clean_loaded_arena(probe,style,a,ledger,receipt["run_id"])
                    assert not old and not ledger.arena_records(a)
                    pref=a[3];x,y,z,_=a
                    if style=="cave":
                        probe.expect(pref+f"execute if block {x} {y+9} {z} minecraft:stone",1)
                    if style=="water":
                        how=[b for b in ("deep_ocean","deep_cold_ocean","deep_frozen_ocean","deep_lukewarm_ocean")
                             if probe.result(pref+f"execute if biome {x} {y+5} {z} minecraft:{b}")==1]
                        assert len(how)==1,"natural deep biome not uniquely recognized"
                        probe.expect(pref+f"execute if block {x} {y+5} {z} minecraft:water",1)
                        # Separate, safe oxygen point-check of this disposable fixture, not Boss combat.
                        probe.command("gamemode spectator Dev","clear Dev","effect clear Dev")
                        support=y+27
                        probe.expect(pref+f"execute if block {x} {support+1} {z} minecraft:air",1)
                        probe.expect(pref+f"execute if block {x} {support+2} {z} minecraft:air",1)
                        probe.command(pref+f"tp Dev {x+.5} {support+1} {z+.5} 0 0","gamemode survival Dev")
                        probe.eventually("data get entity Dev Air",300,seconds=8)
                        dry=probe.result("data get entity Dev Air")
                        probe.expect(pref+f"execute if block {x} {y+7} {z} minecraft:water",1)
                        probe.command(pref+f"tp Dev {x+.5} {y+6} {z+.5} 0 0")
                        wet1=probe.result("data get entity Dev Air")
                        wet2=probe.result("data get entity Dev Air")
                        assert 120<wet2<wet1<dry, "water fixture did not give verifiable bounded drop in breathable air"
                        probe.command(pref+f"tp Dev {x+.5} {support+1} {z+.5} 0 0")
                        probe.eventually("data get entity Dev Air",300,seconds=10)
                        recovered=probe.result("data get entity Dev Air")
                        air=dict(dry=dry,wet1=wet1,wet2=wet2,recovered=recovered,water_y=y+7,dry_y=support+1)
                        probe.command("gamemode spectator Dev")
                    else:how=[];air=None
                    if style=="end":
                        assert "minecraft:the_end" in pref and (x,z)==(512,512)
                    output.append(dict(style=style,status="fixture_observed",x=x,y=y,z=z,dimension_command=pref,biome=how,air_probe=air,live_seed=actual_seed,world=world))
                    write_json(BATCH/"geometry-observations.json",dict(scope="fixture geometry only; no Boss summoned and no fight scored",tests=output))
                    print("GEOMETRY",style,output[-1],flush=True)
                except AssertionError as exc:
                    output.append(dict(style=style,status="isolated_fixture_failed",reason=str(exc),live_seed=actual_seed,world=world))
                    write_json(BATCH/"geometry-observations.json",dict(scope="fixture geometry only; no Boss summoned and no fight scored",tests=output))
                    print("GEOMETRY BLOCK",style,str(exc),flush=True)
                finally:
                    # Always remove the oxygen test actor from a dangerous survival state before continuing.
                    probe.command("gamemode spectator Dev")
        result["driver"]="completed"
    except BaseException as exc:
        result["driver"]=f"{type(exc).__name__}: {exc}"
        print(result["driver"],flush=True)
    finally:
        if child.poll() is None and "Dev joined the game" in probe._text():
            try:
                with exclusive(QA/INSTANCE_LOCK):
                    probe.input("quit")
            except (TimeoutError,OSError) as exc:
                result["quit_request"]=f"{type(exc).__name__}: {exc}"
        try:
            result["launcher_exit"]=child.wait(timeout=45)
        except subprocess.TimeoutExpired:
            result["launcher_exit"]="unverified_still_running"
        result["raw_save_seen"]="All dimensions are saved" in probe._text()
        result["cases_invoked"]=attempt_count
        proof=QA/"combat-pilot.attempts/owned-roots.json"
        if proof.exists():result["ownership_sha256"]=sha(proof)
        if (QA/"combat-pilot.csv").is_file(): result["csv_sha256"]=sha(QA/"combat-pilot.csv")
        write_json(BATCH/"finished.json",result)
        print(result,flush=True)

def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("--leased-start",choices=["A-v8-next-gate"])
    p.add_argument("--phase",choices=["a","b1","b2"],default="a")
    args=p.parse_args()
    if args.leased_start is None:
        preflight()
        print("Offline preflight: pinned v7 identity, preserved v5 CSV/log, exclusive locks available. No JVM.")
        return
    launch_and_drive()

if __name__=="__main__":
    main()
