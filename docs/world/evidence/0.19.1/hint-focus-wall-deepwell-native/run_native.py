from pathlib import Path
from datetime import datetime,timezone
from hashlib import sha256
import argparse,json,queue,shutil,subprocess,threading,time
p=argparse.ArgumentParser()
p.add_argument("--jar",required=True,type=Path)
p.add_argument("--sha256",required=True)
p.add_argument("--slot-allocated",action="store_true")
a=p.parse_args()
if not a.slot_allocated:p.error("obtain the root's exclusive server slot first")
r=Path(__file__).resolve().parent
workspace=r.parents[4]
if (workspace/"qa-relic256-fix/HOLD_NEXT").exists():raise SystemExit("root's game slot unavailable")
prod=a.jar.resolve(strict=True)
match=a.sha256
watch=r/"NEVER-SHIP-FocusWallDeepWellObserver.jar"
assert sha256(prod.read_bytes()).hexdigest()==match
assert sha256(watch.read_bytes()).hexdigest()=="d448fb708010bb57afd9fe2433dc8fe4335acd750d7a8bd46321aeb1550ff824"
def mem():
 return int(next(x.split()[1] for x in Path("/proc/meminfo").read_text().splitlines() if x.startswith("MemAvailable:")))//1024
if mem()<3584:raise SystemExit("HOLD: below 3584 MiB start gate")
tmp=r/"runs"/(datetime.now(timezone.utc).strftime("%Y%m%d-%H%M%S-%f")+"-focuswall-deepwell")
tmp.mkdir(parents=True)
world=tmp/"FocusWallSynthetic"
src=(workspace/"qa-wildweapon258-rest/run/WildRestSynthetic").resolve(strict=True)
shutil.copytree(src,world,ignore=shutil.ignore_patterns("playerdata","stats","advancements","session.lock"))
(tmp/"libraries").symlink_to(workspace/"qa-common/forge-server/libraries",target_is_directory=True)
(tmp/"eula.txt").write_text("eula=true\n")
(tmp/"server.properties").write_text("online-mode=false\nserver-ip=127.0.0.1\nserver-port=0\nlevel-name=FocusWallSynthetic\nview-distance=5\nsimulation-distance=5\ngamemode=survival\ndifficulty=normal\nspawn-protection=0\n")
mods=tmp/"mods";mods.mkdir();shutil.copyfile(prod,mods/"riftstrata-qa.jar");shutil.copyfile(watch,mods/watch.name)
java=next((workspace/"qa-common/jdk").glob("*/bin/java"))
cmd=[str(java),"-Xms256m","-Xmx1100m","-XX:ActiveProcessorCount=1","-Driftstrata.qa.focuswall=true","@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt","nogui"]
if mem()<3584:raise SystemExit("HOLD: below 3584 MiB on second start gate")
print("FOCUSWALL_LAUNCH",tmp,src,match,mem(),flush=True)
proc=subprocess.Popen(cmd,cwd=tmp,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,bufsize=1)
q=queue.Queue()
def logs():
 with (tmp/"native-console.log").open("w") as f:
  for line in proc.stdout:f.write(line);f.flush();q.put(line)
reader=threading.Thread(target=logs,daemon=True);reader.start()
def send(s):
 proc.stdin.write(s+"\n");proc.stdin.flush()
ready=False;result="HOLD no native receipt";timeout=time.monotonic()+210
try:
 while proc.poll() is None and time.monotonic()<timeout:
  if mem()<1536:result="HOLD memory guard ordered save";break
  if (r/"HOLD_NOW").exists():result="HOLD root requested normal save";break
  try:line=q.get(timeout=.5)
  except queue.Empty:continue
  if not ready and "Done (" in line:send("focuswallnativeqa");ready=True
  if "FOCUSWALL_CASE " in line:print(line.strip(),flush=True)
  if "FOCUSWALL_PASS " in line or "FOCUSWALL_HOLD " in line:result=line.strip();break
  if ready and "An unexpected error occurred trying to execute that command" in line:
   result="HOLD native fixture command rejected; ordered normal save";break
finally:
 if proc.poll() is None:
  send("save-all flush");send("stop")
  try:proc.wait(timeout=120)
  except subprocess.TimeoutExpired:raise SystemExit(f"HOLD native save pending on PID {proc.pid}; do not force kill")
reader.join(timeout=8)
print("FOCUSWALL_EXIT",proc.returncode,result,flush=True)
raise SystemExit(0 if proc.returncode==0 and "FOCUSWALL_PASS " in result else 2)

