from pathlib import Path
from datetime import datetime,timezone
from hashlib import sha256
import argparse,json,queue,shutil,subprocess,threading,time
p=argparse.ArgumentParser()
p.add_argument("arm",choices=["base","fixed"])
p.add_argument("phase",choices=["warm","cold"])
p.add_argument("--production",type=Path,required=True);p.add_argument("--sha",required=True)
p.add_argument("--observer",type=Path,required=True);p.add_argument("--observer-sha",required=True)
p.add_argument("--existing",type=Path)
p.add_argument("--slot-allocated",action="store_true")
p.add_argument("--gate-version",choices=["4400000-kib"],required=True)
a=p.parse_args()
if not a.slot_allocated:p.error("obtain the root's exclusive server slot first")
r=Path(__file__).resolve().parent; cloud=r.parent.parent
prod=a.production.resolve(strict=True); obs=a.observer.resolve(strict=True)
def h(p):return sha256(p.read_bytes()).hexdigest()
assert h(prod)==a.sha and h(obs)==a.observer_sha
def mem_kib():return int(next(x.split()[1] for x in Path("/proc/meminfo").read_text().splitlines() if x.startswith("MemAvailable:")))
def mem():return mem_kib()//1024
MIN_START_KIB=4400000
if mem_kib()<MIN_START_KIB:raise SystemExit(f"HOLD below 4,400,000 KiB at first gate: {mem_kib()} KiB")
manifest={"native_production_SHA256":a.sha,"observer_SHA256":a.observer_sha,"arm":a.arm,"seed":2029,"natural_chunk":[48,16]}
world_name="Ambience279LifecycleSynthetic"
if a.phase=="warm":
 if a.existing is not None:p.error("warm requires a fresh private world")
 tmp=r/"runs"/(datetime.now(timezone.utc).strftime("%Y%m%d-%H%M%S-%f")+"-"+a.arm);tmp.mkdir(parents=True)
 donor=cloud/"close-crafts/brush/run-brush-v4-cold-2029/CloseBrushSynthetic"
 shutil.copytree(donor,tmp/world_name,ignore=shutil.ignore_patterns("playerdata","stats","advancements","session.lock"))
 (tmp/"libraries").symlink_to(cloud/"qa-common/forge-server/libraries",target_is_directory=True)
 (tmp/"eula.txt").write_text("eula=true\n")
 (tmp/"server.properties").write_text(f"online-mode=false\nserver-ip=127.0.0.1\nserver-port=0\nlevel-name={world_name}\nview-distance=4\nsimulation-distance=4\ngamemode=survival\ndifficulty=normal\nspawn-protection=0\n")
 mods=tmp/"mods";mods.mkdir();shutil.copyfile(prod,mods/"riftstrata-qa.jar");shutil.copyfile(obs,mods/"private-ambience-observer.jar")
 (tmp/"manifest.json").write_text(json.dumps(manifest,indent=2)+"\n")
else:
 if a.existing is None:p.error("cold requires path to prior isolated warm")
 tmp=a.existing.resolve(strict=True); assert tmp.parent==r/"runs"
 assert json.loads((tmp/"manifest.json").read_text())==manifest
 assert (tmp/"warm-clean.json").is_file()
 assert (tmp/world_name/"playerdata"/"4a4a8ace-81e8-45a2-8342-034daee6b279.dat").is_file()
 assert h(tmp/"mods/riftstrata-qa.jar")==a.sha and h(tmp/"mods/private-ambience-observer.jar")==a.observer_sha
java=next((cloud/"qa-common/jdk").glob("*/bin/java"))
log=tmp/(a.phase+"-native-console.log");assert not log.exists(),str(log)
class_log=tmp/(a.phase+"-classload.log");assert not class_log.exists()
cmd=[str(java),"-Xms256m","-Xmx1100m","-XX:ActiveProcessorCount=1",f"-Xlog:class+load=info:file={class_log.name}","-Driftstrata.qa.ambience=true",
 f"-Driftstrata.qa.ambience.fixed={str(a.arm=='fixed').lower()}",f"-Driftstrata.qa.ambience.cold={str(a.phase=='cold').lower()}",
 "@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt","nogui"]
before=mem_kib(); time.sleep(2); after=mem_kib()
if min(before,after)<MIN_START_KIB:raise SystemExit(f"HOLD below 4,400,000 KiB at immediate dual gate: {before}, {after} KiB")
print("AMBIENCE_LIFECYCLE_LAUNCH",tmp,a.arm,a.phase,a.sha,mem(),flush=True)
proc=subprocess.Popen(cmd,cwd=tmp,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,bufsize=1)
q=queue.Queue()
def export():
 with log.open("x") as f:
  for line in proc.stdout:f.write(line);f.flush();q.put(line)
reader=threading.Thread(target=export,daemon=True);reader.start()
def send(line):proc.stdin.write(line+"\n");proc.stdin.flush()
ready=False;result="HOLD no native receipt";timeout=time.monotonic()+330
try:
 while proc.poll() is None and time.monotonic()<timeout:
  if mem()<1536:result="HOLD memory guard ordered save";break
  try:line=q.get(timeout=.3)
  except queue.Empty:continue
  if not ready and "Done (" in line:send("ambiencenativeqa");ready=True
  if "AMBIENCE_LIFECYCLE_CASE " in line:print(line.strip(),flush=True)
  if "AMBIENCE_LIFECYCLE_PASS " in line or "AMBIENCE_LIFECYCLE_HOLD " in line:result=line.strip();break
finally:
 if proc.poll() is None:
  send("save-all flush");send("stop")
  try:proc.wait(timeout=110)
  except subprocess.TimeoutExpired:raise SystemExit(f"HOLD save pending PID {proc.pid}; do not kill")
reader.join(6)
raw=log.read_text()
classes=class_log.read_text(errors="replace") if class_log.exists() else ""
loaded_common="dev.riftstrata.encounter.BloodNightAmbience source:" in classes
loaded_client="dev.riftstrata.client.BloodNightSky" in classes
print("AMBIENCE_LIFECYCLE_CLASSLOAD",loaded_common,loaded_client,flush=True)
ok=(not reader.is_alive() and proc.returncode==0 and "AMBIENCE_LIFECYCLE_PASS " in result
    and "All dimensions are saved" in raw and "AMBIENCE_LIFECYCLE_HOLD " not in raw
    and loaded_common and not loaded_client)
if ok:(tmp/(a.phase+"-clean.json")).write_text(json.dumps({"EOF":not reader.is_alive(),"exit":0,"log_SHA256":h(log),"classlog_SHA256":h(class_log),"server_common_loaded":loaded_common,"client_renderer_loaded":loaded_client,"result":result},indent=2)+"\n")
print("AMBIENCE_LIFECYCLE_EXIT",proc.returncode,not reader.is_alive(),ok,result,flush=True)
raise SystemExit(0 if ok else 2)
