from pathlib import Path
from datetime import datetime,timezone
from hashlib import sha256
import re
import argparse,json,queue,shutil,subprocess,threading,time
p=argparse.ArgumentParser()
p.add_argument("arm",choices=["base","fixed"])
p.add_argument("--perf",action="store_true")
p.add_argument("--slot-allocated",action="store_true")
p.add_argument("--observer-sha",required=True)
a=p.parse_args()
if not a.slot_allocated:p.error("obtain the root's exclusive server slot first")
r=Path.cwd()/"qa-stealth254-scope"
receipt={"baseline_sha256":"d40db99aac15ea9b872ab80454bd47aabe22e07c0c79d9e4b42c18a3b9742294","candidate_sha256":"a5be27b229dfc2b96d84091bcc64a294a541a53badbea817bac18067d6e88eb6","performance_observer_sha256":a.observer_sha}
if not a.perf:p.error("performance only")
base=Path("/tmp/rift-next-combined-build/PRIVATE-IMMERSION-3b5062f0-complete.jar")
fixed=Path("/tmp/rift-hunter-miner-settle-build/PRIVATE-IMMERSION-aece1fb7-complete.jar");watch=r/"NEVER-SHIP-Stealth254Observer.jar"
if a.perf: watch=Path(__file__).resolve().parent/"build/NEVER-SHIP-Stealth254PerformanceR3.jar"
prod={"base":base,"fixed":fixed}[a.arm]
match=receipt["baseline_sha256" if a.arm=="base" else "candidate_sha256"]
assert sha256(prod.read_bytes()).hexdigest()==match
assert sha256(watch.read_bytes()).hexdigest()==(receipt["performance_observer_sha256"] if a.perf else receipt["observer_sha256"])
def mem():
 return int(next(x.split()[1] for x in Path("/proc/meminfo").read_text().splitlines() if x.startswith("MemAvailable:")))//1024
first=mem();time.sleep(2);second=mem()
if min(first,second)<3584 or min(shutil.disk_usage(r.parent).free,shutil.disk_usage("/tmp").free)<170*1024**2:raise SystemExit(f"HOLD: below 3584 MiB dual start gate {first}/{second}")
tmp=Path("/tmp/rift254-perf-r3-ready/native")/(datetime.now(timezone.utc).strftime("%Y%m%d-%H%M%S-%f")+"-"+a.arm+("-perf" if a.perf else ""))
tmp.mkdir(parents=True)
world=tmp/"Stealth254Synthetic"
src=r.parent/"qa-wildweapon258-rest/run/WildRestSynthetic"
def snapshot(path):
 return {str(x.relative_to(path)):sha256(x.read_bytes()).hexdigest() for x in path.rglob("*") if x.is_file() and not x.is_symlink()}
before=snapshot(src); stable={k:v for k,v in before.items() if k!="session.lock"};assert len(stable)==26 and sha256(json.dumps(stable,sort_keys=True,separators=(",",":" )).encode()).hexdigest()=="932eb295ea4272603c7c278e16732107c84be807ad1199f288de20909aef2b3c"
shutil.copytree(src,world,ignore=shutil.ignore_patterns("playerdata","stats","advancements","session.lock"))
(tmp/"libraries").symlink_to(r.parent/"qa-common/forge-server/libraries",target_is_directory=True)
(tmp/"eula.txt").write_text("eula=true\n")
(tmp/"server.properties").write_text("online-mode=false\nserver-ip=127.0.0.1\nserver-port=0\nlevel-name=Stealth254Synthetic\nview-distance=5\nsimulation-distance=5\ngamemode=survival\ndifficulty=normal\nspawn-protection=0\n")
mods=tmp/"mods";mods.mkdir();(mods/"riftstrata-qa.jar").symlink_to(prod.resolve());(mods/watch.name).symlink_to(watch.resolve())
java=next((r.parent/"qa-common/jdk").glob("*/bin/java"))
cmd=[str(java),"-Xms256m","-Xmx1100m","-XX:ActiveProcessorCount=1","-Driftstrata.qa.stealth=true",f"-Driftstrata.qa.stealth.perf={str(a.perf).lower()}",f"-Driftstrata.qa.stealth.fixed={str(a.arm=='fixed').lower()}","@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt","nogui"]
print("STEALTH254_LAUNCH",tmp,a.arm,match,mem(),flush=True)
if mem()<3584:raise SystemExit("HOLD: below 3584 MiB on second start gate")
proc=subprocess.Popen(cmd,cwd=tmp,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,bufsize=1)
q=queue.Queue()
def logs():
 with (tmp/"native-console.log").open("w") as f:
  for line in proc.stdout:f.write(line);f.flush();q.put(line)
log_thread=threading.Thread(target=logs,daemon=True);log_thread.start()
def send(s):
 proc.stdin.write(s+"\n");proc.stdin.flush()
ready=False;result="HOLD no native receipt";timeout=time.monotonic()+(450 if a.perf else 350)
try:
 while proc.poll() is None and time.monotonic()<timeout:
  if mem()<1536 or min(shutil.disk_usage(r.parent).free,shutil.disk_usage("/tmp").free)<100*1024**2:result="HOLD memory guard ordered save";break
  try:line=q.get(timeout=.5)
  except queue.Empty:continue
  if not ready and "Done (" in line:send("stealth254qa");ready=True
  if "STEALTH254_ASSERT " in line or "STEALTH254_PERF" in line:print(line.strip(),flush=True)
  if "STEALTH254_PASS " in line or "STEALTH254_HOLD " in line:result=line.strip();break
finally:
 if proc.poll() is None:
  send("forceload query");send("save-all flush");send("stop")
  try:proc.wait(timeout=110)
  except subprocess.TimeoutExpired:raise SystemExit(f"HOLD native save pending on PID {proc.pid}; do not force kill")
log_thread.join(timeout=10)
assert not log_thread.is_alive(),"HOLD log EOF not yet verified"
raw=tmp/"native-console.log"
log=raw.read_text(errors="replace")
dims=sorted(set(re.findall(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",log)))
zero=any(token in log for token in ("No force loaded chunks","No chunks are force loaded"))
after=snapshot(src)
rows=[x for x in log.splitlines() if x.startswith("STEALTH254_PERF ")]
coverage=[x for x in log.splitlines() if x.startswith("STEALTH254_PERF_COVERAGE ")]
windows=["empty-before","dense-fixed-event","dense-after-reset","empty-after"]
full_metrics=len(rows)==len(coverage)==4 and all(("window="+key+" ") in row and ("window="+key+" ") in cov for key,row,cov in zip(windows,rows,coverage))
aggregate=[x for x in log.splitlines() if x.startswith("STEALTH254_PERF_AGGREGATE ")]
original_minimum=full_metrics and len(aggregate)==1 and "originalMinimum=true" in aggregate[0] and all("originalMinimum=true" in cov for cov in coverage)
full24=full_metrics and len(aggregate)==1 and "full24=true" in aggregate[0] and all("full24=true" in cov for cov in coverage)
proof=dict(metrics=rows,coverage=coverage,full_metrics=full_metrics,original_minimum=original_minimum,strict_full24=full24,aggregate=aggregate,production_sha=match,observer_sha=receipt["performance_observer_sha256"],arm=a.arm,result=result,exit=proc.returncode,dimensions=dims,no_force=zero,donor_unchanged=before==after,log_sha=sha256(raw.read_bytes()).hexdigest(),scope="Controlled native performance A/B, not natural encounter statistics.")
(tmp/"receipt.json").write_text(json.dumps(proof,indent=2)+"\n")
print("STEALTH254_EXIT",json.dumps(proof),flush=True)
raise SystemExit(0 if proc.returncode==0 and "STEALTH254_PASS " in result and len(dims)==4 and zero and before==after and full_metrics and full24 else 2)

