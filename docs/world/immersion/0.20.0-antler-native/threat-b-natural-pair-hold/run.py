#!/usr/bin/env python3
from pathlib import Path
import os,sys,hashlib,shutil,time,datetime,subprocess,threading,argparse,json
p=argparse.ArgumentParser();p.add_argument('product');p.add_argument('product_sha');p.add_argument('fixture_sha');p.add_argument('--port',type=int,default=25731);p.add_argument('--verify-only',action='store_true');p.add_argument('--runtime-root',type=Path);p.add_argument('--donor',type=Path,required=True);p.add_argument('--donor-count',type=int,required=True);p.add_argument('--donor-tree',required=True);p.add_argument('--donor-raw',required=True);args=p.parse_args()
root=Path(__file__).resolve().parent;workspace=root.parent
prod=Path(args.product).resolve(strict=True);fixture=root/'NEVER-SHIP-antlerthreatb302304.jar'
sha=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
assert args.product_sha!='92311d0e4df2789490bb6a5f923a47fcd4be5b76a74ff9208737fc4c444bc15a' and sha(prod)==args.product_sha  # exact B hash supplied after verified build
assert sha(fixture)==args.fixture_sha
donor=args.donor.resolve(strict=True)
assert donor==workspace/'qa-immersion-independent-review/deer302-native/fresh-a4ddaa1f/Deer302FreshSynthetic'
expected=(args.donor_count,args.donor_tree)
assert expected==(49,'a78537b770822a38a9e458f471e46398bcc4aead4539df6651e7e8a923deaac2')
assert args.donor_raw=='cc24e5fa3982d07e75f238bf3ac1104da8a5795f5065ae4a93ed9873c19057b4' and sha(donor.parent/'raw.log')==args.donor_raw
seed=12001
def tree():
 files=[q for q in sorted(donor.rglob('*')) if q.is_file() and q.name!='session.lock']
 return len(files),hashlib.sha256(''.join(sha(q)+'  '+q.relative_to(donor).as_posix()+'\n' for q in files).encode()).hexdigest()
assert tree()==expected
print('ORIGINAL_DONOR_TREE',donor,expected,flush=True)
if args.verify_only:print('VERIFY_ONLY_NO_GAME');sys.exit(0)
runtime_root=(args.runtime_root.resolve() if args.runtime_root else root)
assert runtime_root==root or (runtime_root.is_relative_to(Path('/tmp')) and runtime_root!=Path('/tmp')),'private /tmp subdirectory only'
if args.runtime_root:runtime_root.mkdir(parents=True,exist_ok=True)
assert shutil.disk_usage(runtime_root).free>=170*1024*1024
assert shutil.disk_usage(workspace).free>=170*1024*1024
def mem():return int(next(l.split()[1] for l in Path('/proc/meminfo').read_text().splitlines() if l.startswith('MemAvailable:')))
m1=mem();time.sleep(2);m2=mem();print('GATE',m1,m2,flush=True)
if min(m1,m2)<3670016:print('NO_START_GATE',flush=True);sys.exit(2)
stamp=datetime.datetime.now().strftime('%Y%m%d-%H%M%S')
folder=runtime_root/('runtime-'+stamp);folder.mkdir();(folder/'mods').mkdir()
archive=root/('raw-runtime-'+stamp);archive.mkdir()
print('PERSISTENT_RAW_LOG',archive/'native.log',flush=True)
for f in (prod,fixture):
    target=folder/'mods'/f.name
    if f.stat().st_dev==folder.stat().st_dev:os.link(f,target)
    else:os.symlink(f,target)
    assert sha(target)==sha(f)
shared=workspace/'qa-common';(folder/'libraries').symlink_to(shared/'forge-server/libraries',target_is_directory=True)
(folder/'eula.txt').write_text('eula=true\n')
(folder/'server.properties').write_text(f'level-name=AntlerThreatB302Synthetic\nlevel-seed={seed}\nlevel-type=minecraft:normal\nserver-ip=127.0.0.1\nserver-port={args.port}\nonline-mode=false\nview-distance=4\nsimulation-distance=4\ndifficulty=peaceful\nspawn-protection=0\nmax-players=2\nallow-flight=true\nnetwork-compression-threshold=-1\nmax-tick-time=-1\nbroadcast-console-to-ops=false\n')
shutil.copytree(donor,folder/'AntlerThreatB302Synthetic',ignore=shutil.ignore_patterns('session.lock'))
java=next((shared/'jdk').glob('jdk-17*/bin/java'));cmd=[str(java),'-Xms256m','-Xmx1150m','-XX:ActiveProcessorCount=1','-Dqa.antlerthreatb302304=true','@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
print('FOLDER',folder,flush=True);print('PRODUCT_SHA',sha(prod),flush=True);print('PRIVATE_FIXTURE_SHA',sha(fixture),flush=True);print('RUN',cmd,flush=True)
with (folder/'native.log').open('w',encoding='utf-8') as output, (archive/'native.log').open('w',encoding='utf-8') as persistent:
    p=subprocess.Popen(cmd,cwd=folder,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,stdin=subprocess.PIPE,text=True,encoding='utf-8',errors='replace',bufsize=1)
    def graceful_stop():
        while p.poll() is None:
            if (folder/'abort.flag').exists() or mem()<1536*1024 or shutil.disk_usage(workspace).free<100*1024*1024 or shutil.disk_usage(runtime_root).free<100*1024*1024:
                try:p.stdin.write('stop\n');p.stdin.flush();print('GRACEFUL_STOP_REQUESTED',flush=True)
                except (BrokenPipeError,OSError):pass
                return
            time.sleep(1)
    threading.Thread(target=graceful_stop,daemon=True).start()
    for line in p.stdout:
        output.write(line);output.flush();persistent.write(line);persistent.flush()
        if 'ANTLERTHREATB302304_' in line or 'ERROR' in line or 'Done (' in line or 'Stopping server' in line or 'Saving' in line:print(line.rstrip(),flush=True)
        if 'COMPLETE_FOR_STOP' in line and p.poll() is None:
            p.stdin.write('stop\n');p.stdin.flush()
    rc=p.wait();print('EXIT',rc,flush=True)
assert sha(folder/'native.log')==sha(archive/'native.log')
print('LOG_SHA',sha(folder/'native.log'),flush=True)
(archive/'terminal.json').write_text(json.dumps({'runtime':str(folder),'exit':rc,'rawSHA':sha(folder/'native.log'),'productionSHA':sha(prod),'fixtureSHA':sha(fixture),'originalMotherTree':expected,'originalMotherUnchanged':tree()==expected},indent=2)+'\n')
assert tree()==expected
print('ORIGINAL_DONOR_POST_TREE_UNCHANGED',expected,flush=True)
sys.exit(rc)
