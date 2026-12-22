"""Natural follow-up. Exactly one isolated server; never use /place or edit terrain."""
import hashlib,json,pathlib,re,shutil,subprocess,sys,threading,time
from natural_sites import audit,SITES

jar_raw, expected, libs_raw, java_raw, target_raw,seed_raw=sys.argv[1:]
jar,libs,java,dest=map(pathlib.Path,(jar_raw,libs_raw,java_raw,target_raw))
seed=int(seed_raw)
assert hashlib.sha256(jar.read_bytes()).hexdigest()==expected
assert dest.name.startswith("crafts288-natural-") and not dest.exists()
dest.mkdir()
dest=dest.resolve()
(dest/"mods").mkdir()
shutil.copy2(jar,dest/"mods"/jar.name)
(dest/"libraries").symlink_to(libs.resolve(),target_is_directory=True)
(dest/"eula.txt").write_text("eula=true\n")
(dest/"server.properties").write_text(
    "server-ip=127.0.0.1\nserver-port=25618\nonline-mode=false\nlevel-name=Natural288"
    +f"\nlevel-seed={seed}\nlevel-type=minecraft:normal\nview-distance=3\n"
    +"simulation-distance=3\nmax-tick-time=180000\n")
with (dest/"console.log").open("w",buffering=1) as log:
    p=subprocess.Popen([str(java.resolve()),"-Xms350m","-Xmx1700m","-XX:ActiveProcessorCount=2",
                        "@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt","nogui"],
                        cwd=dest,stdout=subprocess.PIPE,stdin=subprocess.PIPE,stderr=subprocess.STDOUT,text=True)
    lines=[]; wake=threading.Condition(); leases=[]
    def read():
        for ln in p.stdout:
            log.write(ln)
            with wake: lines.append(ln);wake.notify_all()
        with wake: wake.notify_all()
    reader=threading.Thread(target=read,daemon=True);reader.start()
    def wait(pattern,start=0,timeout=240):
        rx=re.compile(pattern); deadline=time.monotonic()+timeout
        with wake:
            while time.monotonic()<deadline and p.poll() is None:
                val=next((ln for ln in lines[start:] if rx.search(ln)),None)
                if val:return val
                wake.wait(1)
        raise RuntimeError(pattern)
    def send(text,pattern=None,timeout=180):
        start=len(lines)
        log.write("QA> "+text+"\n")
        p.stdin.write(text+"\n");p.stdin.flush()
        if pattern:return wait(pattern,start,timeout)
    try:
        print(wait(r"Done \(.+\)! For help"),flush=True)
        for x,z,*_ in SITES[seed]:
            region=f"{x-32} {z-32} {x+47} {z+47}"
            send("forceload add "+region,r"Marked .* chunks? .*force")
            leases.append(region)
            send("save-all flush",r"Saved the game")
            first=int(re.search(r"The time is (\d+)",send("time query gametime",r"The time is \d+")).group(1))
            while True:
                end=int(re.search(r"The time is (\d+)",send("time query gametime",r"The time is \d+")).group(1))
                if end-first>=100:break
                time.sleep(2)
            send("save-all flush",r"Saved the game")
            print(seed,x,z,"saved natural sample after",end-first,"ticks",flush=True)
            send("forceload remove "+region,r"Unmarked .* chunks?")
            leases.remove(region)
    finally:
        if p.poll() is None:
            for region in leases: send("forceload remove "+region)
            send("stop")
        try:p.wait(timeout=120)
        except subprocess.TimeoutExpired: p.terminate();p.wait(timeout=20)
        reader.join(5)
res=audit(dest/"Natural288",seed)
res.update(exit=p.returncode,jar=expected,log=hashlib.sha256((dest/"console.log").read_bytes()).hexdigest())
(dest/"receipt.json").write_text(json.dumps(res,indent=2)+"\n")
print(json.dumps(res,indent=2))
raise SystemExit(0 if res["pass"] and not p.returncode else 1)
