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
(folder/'server.properties').write_text(('level-name=LostChart271Synthetic\nlevel-seed=2029\nlevel-type=minecraft:normal\nserver-ip=127.0.0.1\nserver-port=25785\nonline-mode=false\nview-distance=4\nsimulation-distance=4\ndifficulty=normal\nspawn-protection=0\nmax-players=2\nallow-flight=true\nnetwork-compression-threshold=-1\nmax-tick-time=-1\nbroadcast-console-to-ops=false\n').replace('server-port=25785','server-port='+os.getenv('HELD_QA_PORT','25785')).replace('level-seed=2029','level-seed='+os.getenv('HELD_QA_SEED','2029')))
assert len(sys.argv)==5, "exact candidate, window, fixture, original donor required"
assert int(os.environ.get("HELD_QA_SEED","2029"))==2029
saved=Path(sys.argv[4]).resolve(strict=True)
def tree():
    files=[q for q in sorted(saved.rglob("*")) if q.is_file() and q.name!="session.lock"]
    return len(files),hashlib.sha256("".join(hashlib.sha256(q.read_bytes()).hexdigest()+"  "+q.relative_to(saved).as_posix()+"\n" for q in files).encode()).hexdigest()
assert saved==(workspace/"qa-route271-gui/lost-village-specific-candidate/native-fixture/run-12042-lost-B/LostChart271Synthetic").resolve()
before=tree();assert before==(68,"f8ccd752a90a1bdc55c5375bd2770bcacb99b7c7034b30b9c123bd2f4b027272")
assert "All dimensions are saved" in (saved.parent/"terminal.raw.log").read_text()
expected_inventory=None
print("ORIGINAL_DONOR_PRE_TREE",before,flush=True)
shutil.copytree(saved,folder/'LostChart271Synthetic',ignore=shutil.ignore_patterns('session.lock'))
print("WORLD_SOURCE",saved,flush=True)

# Parent allocates the exclusive native slot; guard independently before launching.
start_gate()
java=next((shared/'jdk').glob('jdk-17*/bin/java'))
args=[str(java),'-Xms256m','-Xmx1150m','-XX:ActiveProcessorCount=1','-Dheldchart273.activate=true','@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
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
        if 'HELD_CHART273' in line or 'ERROR' in line or 'Done (' in line or 'Preparing spawn area' in line or 'Stopping server' in line or 'Saving' in line:print(line.rstrip(),flush=True)
        if 'COMPLETE_FOR_STOP' in line and p.poll() is None:
            p.stdin.write('stop\n');p.stdin.flush()
    rc=p.wait();print('EXIT',rc,flush=True)
print('LOG_SHA',hashlib.sha256((folder/'native.log').read_bytes()).hexdigest(),flush=True)
assert tree()==before, 'original donor changed'
print('ORIGINAL_DONOR_POST_TREE_UNCHANGED',before,flush=True)
raw=(folder/'native.log').read_text()
end=[x for x in raw.splitlines() if 'HELD_CHART273 END ' in x]
assert rc==0 and len(end)==1 and 'reason=PASS' in end[0] and 'outside=true' in end[0] and 'All dimensions are saved' in raw
print("HELD_CHART273_WARM_PASS; separate cold verify",flush=True)
sys.exit(rc)
