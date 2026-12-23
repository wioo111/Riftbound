"""Requires explicitly assigned single-server slot and an isolated freshly prepared Forge root."""
from pathlib import Path
import argparse, hashlib, queue, subprocess, threading, time
HERE = Path(__file__).resolve().parent
p = argparse.ArgumentParser()
p.add_argument("--run", type=Path, required=True)
p.add_argument("--production-sha", required=True)
p.add_argument("--slot", choices=["root-approved"], required=True)
p.add_argument("--cold", action="store_true", help="Repeat against this runner’s own successfully stopped synthetic mother world.")
p.add_argument("--fixture-log",type=Path,help="Allow one copied synthetic STOPped fixture, preserving the original.");
a = p.parse_args()
r = a.run.resolve()
assert r.is_relative_to(HERE) and r != HERE, r
mods = list((r/"mods").glob("*.jar"))
assert len(mods) == 2 and (r/"mods"/"privatesummonqa.jar") in mods
def sha(path): return hashlib.sha256(path.read_bytes()).hexdigest()
assert sha(r/"mods"/"privatesummonqa.jar")==sha(HERE/"runtime.jar")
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
assert mem()>=3*1024*1024, "Insufficient available memory to start"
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
def command(s):
    process.stdin.write(s+"\n");process.stdin.flush()
with (r/log_name).open("x") as log:
    while True:
        try: line=q.get(timeout=.5)
        except queue.Empty: line=""
        if line is None:break
        log.write(line);log.flush()
        if "Done (" in line and not sent:
            command("summonnativeqa");sent=True
        if "SUMMON_NATIVE_" in line: print(line.rstrip(),flush=True)
        if stop_at is None:
            if "SUMMON_NATIVE_PASS" in line:
                passed=True;command("save-all flush");command("stop");stop_at=time.monotonic()
            elif mem()<1536*1024 or time.monotonic()-started>420 or "SUMMON_NATIVE_HOLD" in line or "Unknown or incomplete command" in line:
                command("stop");stop_at=time.monotonic()
        elif time.monotonic()-stop_at>150:
            process.terminate()
            break
code=process.wait(timeout=30)
print("SUMMON_NATIVE_RESULT", passed, code)
if passed and code==0 and not a.cold:
    with (r/"summon-native.receipt").open("x") as f: f.write(a.production_sha+"\n")
raise SystemExit(0 if passed and code==0 else 1)
