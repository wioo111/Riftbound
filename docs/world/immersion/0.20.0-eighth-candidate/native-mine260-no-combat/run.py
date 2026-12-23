from pathlib import Path
import subprocess,shutil,hashlib,datetime,sys,time,threading,os,io,gzip,struct,uuid,re
root=Path(__file__).resolve().parent
workspace=Path('${QA_WORKSPACE}')
shared=workspace/'qa-common'
def disk_mib():
    return min(shutil.disk_usage(q).free for q in (root,workspace))//(1024*1024)
def free_mem_kib():
    return int(next(x.split()[1] for x in Path('/proc/meminfo').read_text().splitlines() if x.startswith('MemAvailable:')))
def java_processes():
    out=[]
    for q in Path('/proc').glob('[0-9]*/comm'):
        try:
            if q.read_text().strip() in ('java','javaw','javac'):out.append(q.parent.name)
        except (FileNotFoundError,ProcessLookupError,PermissionError):pass
    return out
def start_gate():
    for _ in range(2):
        disk=disk_mib();mem=free_mem_kib();java=java_processes()
        print("GATE diskMiB",disk,"memKiB",mem,"java",java,flush=True)
        assert disk>=170 and mem>=3670016 and not java
        time.sleep(1)
prod=Path(sys.argv[1]).resolve()
assert len(os.environ['BELL_QA_SHA'])==64
assert hashlib.sha256(prod.read_bytes()).hexdigest()==os.environ['BELL_QA_SHA']
fixture=Path(sys.argv[3]).resolve() if len(sys.argv)>3 else root/'NEVER-SHIP-wild275.jar'
assert hashlib.sha256(fixture.read_bytes()).hexdigest()==os.environ['QA_FIXTURE_SHA']
start_gate()
folder=root/('runtime-'+datetime.datetime.now().strftime('%Y%m%d-%H%M%S'));folder.mkdir();(folder/'mods').mkdir()
for f in (prod,fixture):shutil.copy2(f,folder/'mods'/f.name)
(folder/'libraries').symlink_to(shared/'forge-server/libraries',target_is_directory=True)
(folder/'eula.txt').write_text('eula=true\n')
(folder/'server.properties').write_text(('level-name=Wild275Synthetic\nlevel-seed=2029\nlevel-type=minecraft:normal\nserver-ip=127.0.0.1\nserver-port=25785\nonline-mode=false\nview-distance=4\nsimulation-distance=4\ndifficulty=normal\nspawn-protection=0\nmax-players=2\nallow-flight=true\nnetwork-compression-threshold=-1\nmax-tick-time=-1\nbroadcast-console-to-ops=false\n').replace('server-port=25785','server-port='+os.getenv('WILD_QA_PORT','25785')).replace('level-seed=2029','level-seed='+os.getenv('WILD_QA_SEED','2029')))
assert len(sys.argv)==5, "exact candidate, window, fixture, original donor required"
mode=os.environ["WILD_QA_SUITE"]
assert mode=="mineB"
assert int(os.environ["WILD_QA_SEED"])==948123
assert not os.getenv("WILD_QA_FAR_RIFT_SOURCE") and not os.getenv("WILD_QA_INITIAL_PLAYER_POS"), "no unrelated save mutations"
saved=Path(sys.argv[4]).resolve(strict=True)
assert saved.name=="Wild275Synthetic"
def tree():
    files=[q for q in sorted(saved.rglob("*")) if q.is_file() and q.name!="session.lock"]
    return len(files),hashlib.sha256("".join(hashlib.sha256(q.read_bytes()).hexdigest()+"  "+q.relative_to(saved).as_posix()+"\n" for q in files).encode()).hexdigest()
before=tree()
receipt=saved.parent/"native.log"
warm=receipt.read_text()
assert "Stopping server" in warm and "All dimensions are saved" in warm
expected_inventory=None
if mode.endswith(":cold"):
    site=mode.split(":")[0]
    who=str(uuid.UUID(bytes=hashlib.md5(("Loot260-"+site).encode()).digest(),version=3))
    p=saved/"playerdata"/(who+".dat");assert p.is_file()
    real=[l for l in warm.splitlines() if "ACTUAL_SITE_LOOT260 END reason=nativeReturn success" in l]
    assert len(real)==1 and "mode="+("mineA:fresh" if site=="mineA" else "mineB")+" " in real[0]
    source=(root.parent/"native-cave-route-readback.py").read_text();ns={"io":io,"struct":struct};exec(source[source.index("def nbt"):source.index("@lru_cache")],ns)
    player=ns["nbt"](gzip.decompress(p.read_bytes()))
    slots=sorted((int(i["Slot"]),i["id"].split(":",1)[1],int(i["Count"])) for i in player["Inventory"] if 0<=int(i["Slot"])<36)
    expected_inventory="["+", ".join(str(n)+" "+name for _,name,n in slots)+"]"
    assert expected_inventory==re.search(r" inventory=(\[.*?\])$",real[0]).group(1)
    assert player.get("playerGameType")==0
    print("ACTUAL_WARM_END_COLD_SOURCE_INVENTORY",who,expected_inventory,hashlib.sha256(p.read_bytes()).hexdigest(),flush=True)
else:
    assert saved== (workspace/"qa-wildlife-20261223/runtime-20261222-161532/Wild275Synthetic").resolve()
    assert before==(262,"86c16306e36817e116d3b6827d894896dab1b6f0a23b8250a8df3841d374d3fe"),"exact original natural mother required"
print("ORIGINAL_DONOR_PRE_TREE",before,flush=True)
shutil.copytree(saved,folder/'Wild275Synthetic',ignore=shutil.ignore_patterns('session.lock'))
print("WORLD_SOURCE",saved,flush=True)

# Parent allocates the exclusive native slot; guard independently before launching.
start_gate()
java=next((shared/'jdk').glob('jdk-17*/bin/java'))
args=[str(java),'-Xms256m','-Xmx1150m','-XX:ActiveProcessorCount=1','-Driftwild275qa=true','-Driftwild275qa.suite='+os.environ.get('WILD_QA_SUITE',''),'-Driftwild275qa.window='+str(sys.argv[2] if len(sys.argv)>2 else 2400),'@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
if expected_inventory is not None:args.insert(-2,'-Driftwild275qa.expectedInventory='+expected_inventory)
print('FOLDER',folder,flush=True);print('PRODUCT_SHA',hashlib.sha256(prod.read_bytes()).hexdigest(),flush=True);print('PRIVATE_FIXTURE_SHA',hashlib.sha256(fixture.read_bytes()).hexdigest(),flush=True);print('RUN',args,flush=True)
with (folder/'native.log').open('w',encoding='utf-8') as output:
    p=subprocess.Popen(args,cwd=folder,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,stdin=subprocess.PIPE,text=True,encoding='utf-8',errors='replace',bufsize=1)
    print('PID',p.pid,flush=True)
    def graceful_stop():
        while p.poll() is None:
            available=int(next(x.split()[1] for x in Path('/proc/meminfo').read_text().splitlines() if x.startswith('MemAvailable:')))//1024
            disk=disk_mib()
            if (folder/'abort.flag').exists() or available<1536 or disk<100:
                if available<1536 or disk<100:print('RESOURCE_GRACEFUL_STOP availableMiB',available,'diskMiB',disk,flush=True)
                try:p.stdin.write('stop\n');p.stdin.flush();print('GRACEFUL_STOP_REQUESTED',flush=True)
                except (BrokenPipeError,OSError):pass
                return
            time.sleep(1)
    threading.Thread(target=graceful_stop,daemon=True).start()
    for line in p.stdout:
        output.write(line);output.flush()
        if 'WILD275_NATIVE' in line or 'ERROR' in line or 'Done (' in line or 'Preparing spawn area' in line or 'Stopping server' in line or 'Saving' in line:print(line.rstrip(),flush=True)
        if 'COMPLETE_FOR_STOP' in line and p.poll() is None:
            p.stdin.write('stop\n');p.stdin.flush()
    rc=p.wait();print('EXIT',rc,flush=True)
print('LOG_SHA',hashlib.sha256((folder/'native.log').read_bytes()).hexdigest(),flush=True)
assert tree()==before, 'original donor changed'
print('ORIGINAL_DONOR_POST_TREE_UNCHANGED',before,flush=True)
raw=(folder/'native.log').read_text()
end=[x for x in raw.splitlines() if 'ACTUAL_SITE_LOOT260 END ' in x]
assert rc==0 and len(end)==1 and 'reason=nativeReturn success' in end[0] and 'desiredRelic=true' in end[0] and 'defenseHits=0 incomingHurt=0 shieldBlocks=0' in end[0] and 'All dimensions are saved' in raw
print("MINE260_NO_COMBAT_WARM_PASS; independent NBT cold check required",flush=True)
sys.exit(rc)
