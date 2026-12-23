from pathlib import Path
from datetime import datetime,timezone
from hashlib import sha256
import argparse,json,queue,shutil,subprocess,threading,time
p=argparse.ArgumentParser()
p.add_argument("arm",choices=["base","fixed"])
p.add_argument("--slot-allocated",action="store_true")
a=p.parse_args()
if not a.slot_allocated:p.error("obtain the root's exclusive server slot first")
r=Path(__file__).resolve().parent
if (r.parent/"qa-relic256-fix/HOLD_NEXT").exists():raise SystemExit("root's game slot unavailable")
receipt=json.loads((r/"release-private-receipt.json").read_text())
base=r.parent/"qa-integrated-20261223/offline-d726db65-full/riftstrata-0.19.1-candidate-complete.jar"
fixed=r/"PRIVATE-Stealth254-complete.jar";watch=r/"NEVER-SHIP-Stealth254Observer.jar"
prod={"base":base,"fixed":fixed}[a.arm]
match=receipt["base_sha256" if a.arm=="base" else "candidate_sha256"]
assert sha256(prod.read_bytes()).hexdigest()==match
assert sha256(watch.read_bytes()).hexdigest()==receipt["observer_sha256"]
def mem():
 return int(next(x.split()[1] for x in Path("/proc/meminfo").read_text().splitlines() if x.startswith("MemAvailable:")))//1024
if mem()<3584:raise SystemExit("HOLD: below 3584 MiB start gate")
tmp=r/"runs"/(datetime.now(timezone.utc).strftime("%Y%m%d-%H%M%S-%f")+"-"+a.arm)
tmp.mkdir(parents=True)
world=tmp/"Stealth254Synthetic"
src=r.parent/"qa-wildweapon258-rest/run/WildRestSynthetic"
shutil.copytree(src,world,ignore=shutil.ignore_patterns("playerdata","stats","advancements","session.lock"))
(tmp/"libraries").symlink_to(r.parent/"qa-common/forge-server/libraries",target_is_directory=True)
(tmp/"eula.txt").write_text("eula=true\n")
(tmp/"server.properties").write_text("online-mode=false\nserver-ip=127.0.0.1\nserver-port=0\nlevel-name=Stealth254Synthetic\nview-distance=5\nsimulation-distance=5\ngamemode=survival\ndifficulty=normal\nspawn-protection=0\n")
mods=tmp/"mods";mods.mkdir();shutil.copyfile(prod,mods/"riftstrata-qa.jar");shutil.copyfile(watch,mods/watch.name)
java=next((r.parent/"qa-common/jdk").glob("*/bin/java"))
cmd=[str(java),"-Xms256m","-Xmx1100m","-XX:ActiveProcessorCount=1","-Driftstrata.qa.stealth=true",f"-Driftstrata.qa.stealth.fixed={str(a.arm=='fixed').lower()}","@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt","nogui"]
print("STEALTH254_LAUNCH",tmp,a.arm,match,mem(),flush=True)
proc=subprocess.Popen(cmd,cwd=tmp,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,bufsize=1)
q=queue.Queue()
def logs():
 with (tmp/"native-console.log").open("w") as f:
  for line in proc.stdout:f.write(line);f.flush();q.put(line)
threading.Thread(target=logs,daemon=True).start()
def send(s):
 proc.stdin.write(s+"\n");proc.stdin.flush()
ready=False;result="HOLD no native receipt";timeout=time.monotonic()+350
try:
 while proc.poll() is None and time.monotonic()<timeout:
  if mem()<1536:result="HOLD memory guard ordered save";break
  try:line=q.get(timeout=.5)
  except queue.Empty:continue
  if not ready and "Done (" in line:send("stealth254qa");ready=True
  if "STEALTH254_ASSERT " in line:print(line.strip(),flush=True)
  if "STEALTH254_PASS " in line or "STEALTH254_HOLD " in line:result=line.strip();break
finally:
 if proc.poll() is None:
  send("save-all flush");send("stop")
  try:proc.wait(timeout=110)
  except subprocess.TimeoutExpired:raise SystemExit(f"HOLD native save pending on PID {proc.pid}; do not force kill")
print("STEALTH254_EXIT",proc.returncode,result,flush=True)
raise SystemExit(0 if proc.returncode==0 and "STEALTH254_PASS " in result else 2)

