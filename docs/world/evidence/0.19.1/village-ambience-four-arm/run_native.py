from pathlib import Path
from datetime import datetime,timezone
from hashlib import sha256
import argparse,json,queue,shutil,subprocess,threading,time
p=argparse.ArgumentParser()
p.add_argument("arm",choices=["base","fixed"])
p.add_argument("--site",choices=["lost_village","cursed_village"],default="lost_village")
p.add_argument("--donor",type=Path)
p.add_argument("--chunk",nargs=2,type=int)
p.add_argument("--slot-allocated",action="store_true")
a=p.parse_args()
if not a.slot_allocated:p.error("obtain the root's exclusive server slot first")
r=Path(__file__).resolve().parent
if (r.parent/"qa-relic256-fix/HOLD_NEXT").exists():raise SystemExit("root's game slot unavailable")
receipt=json.loads((r/"release-private-receipt.json").read_text())
base=r.parent/"qa-observatory-copy-fit-now/PRIVATE-observatory-fit-complete.jar"
fixed=r/"PRIVATE-Ambience279-complete.jar";watch=r/"native/split/NEVER-SHIP-Ambience279Observer.jar"
prod={"base":base,"fixed":fixed}[a.arm]
match=receipt["base_sha256" if a.arm=="base" else "candidate_sha256"]
assert sha256(prod.read_bytes()).hexdigest()==match
assert sha256(watch.read_bytes()).hexdigest()==receipt["observer_sha256"]
def mem():
 return int(next(x.split()[1] for x in Path("/proc/meminfo").read_text().splitlines() if x.startswith("MemAvailable:")))//1024
if mem()<3584:raise SystemExit("HOLD: below 3584 MiB start gate")
tmp=r/"runs"/(datetime.now(timezone.utc).strftime("%Y%m%d-%H%M%S-%f")+"-"+a.arm)
tmp.mkdir(parents=True)
world=tmp/"Ambience279Synthetic"
if a.site=="cursed_village" and (a.donor is None or a.chunk is None): p.error("provide verified cursed village donor and exact native start chunk")
src=(a.donor or (r.parent/"close-crafts/brush/run-brush-v4-cold-2029/CloseBrushSynthetic")).resolve(strict=True)
cx,cz=a.chunk or (48,16)
shutil.copytree(src,world,ignore=shutil.ignore_patterns("playerdata","stats","advancements","session.lock"))
(tmp/"libraries").symlink_to(r.parent/"qa-common/forge-server/libraries",target_is_directory=True)
(tmp/"eula.txt").write_text("eula=true\n")
(tmp/"server.properties").write_text("online-mode=false\nserver-ip=127.0.0.1\nserver-port=0\nlevel-name=Ambience279Synthetic\nview-distance=5\nsimulation-distance=5\ngamemode=survival\ndifficulty=normal\nspawn-protection=0\n")
mods=tmp/"mods";mods.mkdir();shutil.copyfile(prod,mods/"riftstrata-qa.jar");shutil.copyfile(watch,mods/watch.name)
java=next((r.parent/"qa-common/jdk").glob("*/bin/java"))
cmd=[str(java),"-Xms256m","-Xmx1100m","-XX:ActiveProcessorCount=1","-Driftstrata.qa.ambience=true",f"-Driftstrata.qa.ambience.fixed={str(a.arm=='fixed').lower()}",f"-Driftstrata.qa.ambience.site={a.site}",f"-Driftstrata.qa.ambience.chunkX={cx}",f"-Driftstrata.qa.ambience.chunkZ={cz}","@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt","nogui"]
if mem()<3584:raise SystemExit("HOLD: below 3584 MiB on second start gate")
print("AMBIENCE279_LAUNCH",tmp,a.arm,a.site,src,cx,cz,match,mem(),flush=True)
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
  if not ready and "Done (" in line:send("ambiencenativeqa");ready=True
  if "AMBIENCE_NATIVE_CASE " in line:print(line.strip(),flush=True)
  if "AMBIENCE_NATIVE_PASS " in line or "AMBIENCE_NATIVE_HOLD " in line:result=line.strip();break
finally:
 if proc.poll() is None:
  send("save-all flush");send("stop")
  try:proc.wait(timeout=110)
  except subprocess.TimeoutExpired:raise SystemExit(f"HOLD native save pending on PID {proc.pid}; do not force kill")
print("AMBIENCE279_EXIT",proc.returncode,result,flush=True)
raise SystemExit(0 if proc.returncode==0 and "AMBIENCE_NATIVE_PASS " in result else 2)

