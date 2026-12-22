"""Run private Forge server-only QA against an explicitly verified complete JAR."""
import hashlib
import json
import os
import pathlib
import shutil
import subprocess
import sys
import threading

candidate, expected, observer, runtime, java, dest = map(pathlib.Path,sys.argv[1:])
def sha(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()
assert sha(candidate)==str(expected)
assert dest.name.startswith("crafts288-") and not dest.exists()
dest.mkdir()
(dest/"mods").mkdir()
for p in (candidate,observer):
    shutil.copy2(p,dest/"mods"/p.name)
(dest/"libraries").symlink_to(runtime.resolve(),target_is_directory=True)
(dest/"eula.txt").write_text("eula=true\n")
world=dest/"Crafts288Synthetic"
(dest/"server.properties").write_text(
    "server-ip=127.0.0.1\nserver-port=25618\nonline-mode=false\nlevel-name="+world.name
    +"\nlevel-seed=2882029\nlevel-type=minecraft:flat\nspawn-protection=0\nview-distance=4\n"
    +"simulation-distance=4\nallow-nether=true\nmax-tick-time=120000\n")
witnessed=os.environ.get("QA288_VILLAGE_CHART")=="1"
subprocess.run([sys.executable,str(pathlib.Path(__file__).with_name("seed_directory.py")),str(world),
                *(["--village-chart"] if witnessed else [])],check=True)
rows=[]; ready=threading.Event(); done=threading.Event()
with (dest/"console.log").open("w",buffering=1) as log:
    p=subprocess.Popen([str(java.resolve()),"-Xms350m","-Xmx1650m","-XX:ActiveProcessorCount=2",
                           "-Driftstrata.qa288=true","-Driftstrata.qa288.rechart=true",
                           *([ "-Driftstrata.qa288.villageChart=true" ] if witnessed else []),
                           "@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt","nogui"],
                       cwd=dest,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True)
    def read():
        for line in p.stdout:
            log.write(line)
            if any(token in line for token in ("CRAFTS288 ","Done (","ERROR","Exception","Stopping server")):
                print(line,end="",flush=True)
            if "Done (" in line: ready.set()
            if "CRAFTS288 " in line: rows.append(line.strip())
            if "CRAFTS288 DONE" in line or "AssertionError" in line: done.set()
        ready.set(); done.set()
    worker=threading.Thread(target=read,daemon=True);worker.start()
    def send(s):
        if p.poll() is None:
            p.stdin.write(s+"\n");p.stdin.flush()
    try:
        if ready.wait(210) and p.poll() is None:
            send("execute positioned 0 306 0 run crafts288qa")
            done.wait(90)
    finally:
        if p.poll() is None:
            send("save-all flush")
            send("stop")
        try:p.wait(timeout=100)
        except subprocess.TimeoutExpired:
            p.terminate(); p.wait(timeout=20)
        worker.join(timeout=3)
receipt={"exit":p.returncode,"checks":rows,"passed":bool(p.returncode==0 and any("CRAFTS288 DONE" in v for v in rows)),
         "sha256":{x.name:sha(x) for x in (candidate,observer,dest/"console.log")}}
(dest/"receipt.json").write_text(json.dumps(receipt,indent=2)+"\n")
print(receipt,flush=True)
if not receipt["passed"]: raise SystemExit(1)
