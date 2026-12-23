"""Requires explicitly assigned single-server slot and an isolated freshly prepared Forge root."""
from pathlib import Path
import argparse, hashlib, json, queue, re, subprocess, threading, time
HERE = Path(__file__).resolve().parent
p = argparse.ArgumentParser()
p.add_argument("--run", type=Path, required=True)
p.add_argument("--production-sha", required=True)
p.add_argument("--slot", choices=["root-approved"], required=True)
p.add_argument("--cold", action="store_true", help="Repeat against this runner’s own successfully stopped synthetic mother world.")
p.add_argument("--fixture-log",type=Path,help="Allow one copied synthetic STOPped fixture, preserving the original.");
a = p.parse_args()
EXACT_PROD="07a71bb5f3f1050e5a4b13d45b7ff35d4d509ad5ee8cc9c5f0f6d177459e8b56"
EXACT_QA="802bbc7d380821380db2f098c7d0a5d3cd787fbb4c0f40712eba9991b75afb7b"
assert a.production_sha == EXACT_PROD
assert not a.cold and a.fixture_log is None, "Independent first-cause evidence uses a new synthetic world"
r = a.run.resolve()
assert r.is_relative_to(HERE) and r != HERE, r
mods = list((r/"mods").glob("*.jar"))
assert len(mods) == 2 and (r/"mods"/"privatesummonqa.jar") in mods
def sha(path): return hashlib.sha256(path.read_bytes()).hexdigest()
assert sha(r/"mods"/"privatesummonqa.jar")==sha(HERE/"runtime.jar")==EXACT_QA
assert any(sha(m)==a.production_sha for m in mods if m.name!="privatesummonqa.jar")
if a.cold:
    assert (r/"world/level.dat").is_file() and (r/"summon-native.receipt").read_text().strip()==a.production_sha
elif a.fixture_log is not None:
    evidence=a.fixture_log.resolve()
    assert evidence == HERE/"source-fixture-save.log"
    early=evidence.read_text()
    assert "NightTool2Synthetic" in early and "All dimensions are saved" in early
    assert (r/"world/level.dat").is_file() and r != evidence.parent
else:
    assert not (r/"world").exists(), "Use a fresh, isolated world."
log_name="summon-native-cold.log" if a.cold else "summon-native.log"
assert not (r/log_name).exists(), "Preserve prior evidence."
def mem():
    return next(int(row.split()[1]) for row in Path("/proc/meminfo").read_text().splitlines() if row.startswith("MemAvailable:"))
# A worker-specific guard; this never kills an unrelated process.
for _ in range(2):
    assert mem()>=3670016, "Insufficient available memory to start"
    time.sleep(1)
java=next((HERE.parent.parent/"qa-common/jdk").glob("jdk-*/bin/java"))
forge="libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt"
assert (r/forge).is_file()
process=subprocess.Popen([str(java),"-Xms256m","-Xmx1200m","-XX:ActiveProcessorCount=1","-Driftstrata.qa.summon=true","@"+forge,"nogui"],cwd=r,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,bufsize=1)
q=queue.Queue()
def pump():
    for line in process.stdout:q.put(line)
    q.put(None)
threading.Thread(target=pump,daemon=True).start()
started=time.monotonic(); stop_at=None; sent=False; passed=False
eof=False; forced=False; cases=[]; dims=set(); complete_save=False
expected=[
"mechanical_worm:destroyer.wait_night","slime_crown:king_slime.non_peaceful",
"slime_crown:king_slime.top_face","slime_crown:king_slime.swamp","slime_crown:king_slime.ground",
"success:king_slime","slime_crown:king_slime.nearby","slime_crown:king_slime.wait_night",
"mechanical_worm:destroyer.retry","success:the_destroyer","mechanical_worm:destroyer.near","mechanical_worm:destroyer.wait_night",
]
all_dims={"minecraft:overworld","minecraft:the_nether","minecraft:the_end","riftstrata:far_rift"}
def command(s):
    process.stdin.write(s+"\n");process.stdin.flush()
with (r/log_name).open("x") as log:
    while True:
        try: line=q.get(timeout=.5)
        except queue.Empty: line=""
        if line is None:
            eof=True; break
        log.write(line);log.flush()
        if "Done (" in line and not sent:
            command("summonnativeqa");sent=True
        if "SUMMON_NATIVE_" in line: print(line.rstrip(),flush=True)
        if "SUMMON_NATIVE_CASE " in line:
            detail=line.split("SUMMON_NATIVE_CASE ",1)[1].strip()
            rcase=re.fullmatch(r"Receipt\[id=([^,]+), result=([A-Z_]+), overlays=\[riftstrata\.([^\]]+)\], stackSize=2, activeBosses=\d+\]",detail)
            success=re.fullmatch(r"success (king_slime|the_destroyer) count=2->1 entity=\[([0-9a-f-]{36})\] overlay=\[(.*)\]",detail)
            if rcase and rcase[1].split(":",1)[1]==rcase[3]: cases.append(rcase[1])
            elif success and success[3]==({"king_slime":"","the_destroyer":"riftstrata.destroyer.arrived"}[success[1]]): cases.append("success:"+success[1])
            else: cases.append("UNRECOGNIZED:"+detail)
        m=re.search(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",line)
        if m: dims.add(m[1])
        if stop_at is not None and "All dimensions are saved" in line: complete_save=True
        if stop_at is None:
            if "SUMMON_NATIVE_PASS" in line:
                passed="cases=12 scope=multi_boss_conditional_boundaries" in line;command("save-all flush");command("stop");stop_at=time.monotonic()
            elif mem()<1536*1024 or time.monotonic()-started>420 or "SUMMON_NATIVE_HOLD" in line or "Unknown or incomplete command" in line:
                command("stop");stop_at=time.monotonic()
        elif time.monotonic()-stop_at>150:
            forced=True;process.terminate()
            break
code=process.wait(timeout=30)
pass_all=passed and code==0 and eof and not forced and dims==all_dims and complete_save and cases==expected
report={"passed":pass_all,"exit":code,"eof":eof,"forced":forced,"dimensions":sorted(dims),
        "reported_full_save":complete_save,"cases":cases,"production":EXACT_PROD,"observer":EXACT_QA,
        "log_sha256":sha(r/log_name),"scope":"synthetic controlled server-side boss item use; no natural discovery claim"}
with (r/"first-cause-terminal.json").open("x") as f: json.dump(report,f,indent=2,ensure_ascii=False)
print("SUMMON_NATIVE_RESULT",json.dumps(report),flush=True)
raise SystemExit(0 if pass_all else 1)
