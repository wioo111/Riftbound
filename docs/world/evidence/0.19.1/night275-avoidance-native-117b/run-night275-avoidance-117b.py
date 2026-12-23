#!/usr/bin/env python3
"""Exact original natural site source verification and one independent low-memory native QA server."""
from pathlib import Path
import os,sys,hashlib,shutil,time,datetime,subprocess,threading,io,struct,gzip,zlib,functools,argparse,json,math
a=argparse.ArgumentParser();a.add_argument('--port',type=int,default=25731);a.add_argument('--verify-only',action='store_true');args=a.parse_args()
root=Path(__file__).resolve().parent;workspace=root.parent.parent
prod=workspace/'qa-integrated-20261223/offline-0f85153e-full/riftstrata-0.19.1-candidate-complete.jar'
psha='117b5eeb34689d492e7f57b8396a5c366e93b054daf5484b5d23a917dc12f372'
sha=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
assert sha(prod)==psha
fixture=root/'NEVER-SHIP-night275-avoidance-117b.jar'
donor=root.parent/'hag-transparent-window/runtime-20261222-230611/Wild275Synthetic'
expected=(25,'1aff27e1a611406c48a6f45409d99d318e835e234cc2a47ebea2a18860d80fa8')
raw=donor.parent/'native.log';rsha='d1d2cf68b8237da598ad449462a6e0161b8f467ce191b2daeb1aa864fd567673';seed=2029;dim=donor
assert sha(raw)==rsha and 'All dimensions are saved' in raw.read_text() and 'Stopping server' in raw.read_text()
def tree():
    files=[q for q in sorted(donor.rglob('*')) if q.is_file() and q.name!='session.lock']
    return len(files),hashlib.sha256(''.join(sha(q)+'  '+q.relative_to(donor).as_posix()+'\n' for q in files).encode()).hexdigest()
assert tree()==expected
source=(root.parent/'native-cave-route-readback.py').read_text();ns={'io':io,'struct':struct,'gzip':gzip,'zlib':zlib,'lru_cache':functools.lru_cache,'LEVEL':dim}
exec(source[source.index('def nbt'):source.index('# Geometry proof')],ns)
assert ns['nbt'](gzip.decompress((donor/'level.dat').read_bytes()))['Data']['WorldGenSettings']['seed']==seed
print('CONTROLLED_SYNTHETIC_SKY_ARENA_ONLY separate_world_copy=True no_natural_spawn_claim=True',flush=True)
print('ORIGINAL_DONOR_PRE_TREE',expected,flush=True)
if args.verify_only:print('VERIFY_ONLY_NO_GAME',flush=True);sys.exit(0)
assert sha(fixture)==os.environ['WILD_QA_FIXTURE_SHA']
def mem():return int(next(l.split()[1] for l in Path('/proc/meminfo').read_text().splitlines() if l.startswith('MemAvailable:')))
m1=mem();time.sleep(2);m2=mem();print('GATE',m1,m2,flush=True)
if min(m1,m2)<3670016:print('NO_START_GATE',flush=True);sys.exit(2)
folder=root/('runtime-'+datetime.datetime.now().strftime('%Y%m%d-%H%M%S'));folder.mkdir();(folder/'mods').mkdir()
for f in (prod,fixture):shutil.copy2(f,folder/'mods'/f.name)
shared=workspace/'qa-common';(folder/'libraries').symlink_to(shared/'forge-server/libraries',target_is_directory=True)
(folder/'eula.txt').write_text('eula=true\n')
(folder/'server.properties').write_text(f'level-name=Wild275Synthetic\nlevel-seed={seed}\nlevel-type=minecraft:normal\nserver-ip=127.0.0.1\nserver-port={args.port}\nonline-mode=false\nview-distance=4\nsimulation-distance=4\ndifficulty=normal\nspawn-protection=0\nmax-players=2\nallow-flight=true\nnetwork-compression-threshold=-1\nmax-tick-time=-1\nbroadcast-console-to-ops=false\n')
shutil.copytree(donor,folder/'Wild275Synthetic',ignore=shutil.ignore_patterns('session.lock'))
java=next((shared/'jdk').glob('jdk-17*/bin/java'));cmd=[str(java),'-Xms256m','-Xmx1150m','-XX:ActiveProcessorCount=1','-Driftwild275qa=true','@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
print('FOLDER',folder,flush=True);print('PRODUCT_SHA',sha(prod),flush=True);print('PRIVATE_FIXTURE_SHA',sha(fixture),flush=True);print('RUN',cmd,flush=True)
with (folder/'native.log').open('w',encoding='utf-8') as output:
    p=subprocess.Popen(cmd,cwd=folder,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,stdin=subprocess.PIPE,text=True,encoding='utf-8',errors='replace',bufsize=1)
    def graceful_stop():
        while p.poll() is None:
            if (folder/'abort.flag').exists() or mem()<1536*1024:
                try:p.stdin.write('stop\n');p.stdin.flush();print('GRACEFUL_STOP_REQUESTED',flush=True)
                except (BrokenPipeError,OSError):pass
                return
            time.sleep(1)
    threading.Thread(target=graceful_stop,daemon=True).start()
    for line in p.stdout:
        output.write(line);output.flush()
        if 'WILD275_NATIVE' in line or 'ERROR' in line or 'Done (' in line or 'Stopping server' in line or 'Saving' in line:print(line.rstrip(),flush=True)
        if 'COMPLETE_FOR_STOP' in line and p.poll() is None:
            p.stdin.write('stop\n');p.stdin.flush()
    rc=p.wait();print('EXIT',rc,flush=True)
print('LOG_SHA',sha(folder/'native.log'),flush=True)
assert tree()==expected
print('ORIGINAL_DONOR_POST_TREE_UNCHANGED',expected,flush=True)
sys.exit(rc)
