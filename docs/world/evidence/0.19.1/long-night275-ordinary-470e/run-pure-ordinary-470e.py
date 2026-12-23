#!/usr/bin/env python3
"""Exact original natural site source verification and one independent low-memory native QA server."""
from pathlib import Path
import os,sys,hashlib,shutil,time,datetime,subprocess,threading,io,struct,gzip,zlib,functools,argparse
a=argparse.ArgumentParser();a.add_argument('--mode',choices=['forest735','village948123','shore2029'],required=True);a.add_argument('--port',type=int,default=25731);a.add_argument('--window',type=int,default=3000);a.add_argument('--verify-only',action='store_true');args=a.parse_args()
root=Path(__file__).resolve().parent;workspace=root.parent.parent
prod=workspace/'qa-integrated-20261223/offline-46b0d0dc-full/riftstrata-0.19.1-candidate-complete.jar'
psha='470e92b6d3022f26f5fa2434c75452a47016d095d2f8474b7505ac6e282c7be5'
sha=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
assert sha(prod)==psha
fixture=root/'v2-src/NEVER-SHIP-pure-ordinary275-470e.jar'
if args.mode=='forest735':
    donor=root.parent/'wild257-multiseed/runtime-20261222-211239/Wild275Synthetic'
    expected=(38,'f7974cc120f16e7253344a670a9890b5ed29974de0c2dfa8d3354a9279b20757')
    raw=donor.parent/'native.log';rsha='5b3e144650233240f39393aff88795d2d7535b582d4298f5d38b739fa3f9c3c9';seed=735
    sites=[('forest',(-126,86,-190))]
elif args.mode=='village948123':
    donor=root.parent/'runtime-20261222-161532/Wild275Synthetic'
    expected=(262,'86c16306e36817e116d3b6827d894896dab1b6f0a23b8250a8df3841d374d3fe')
    raw=donor.parent/'native.log';rsha='60de34dc2efbff194d1fefa94a100b2c9726ee87178a346009f13ae780b90762';seed=948123
    sites=[('village',(66,107,98))]
else:
    donor=workspace/'qa-route271-gui/R7-natural-work-2029/Village278Synthetic'
    expected=(107,'5dd368a2a23678008d928adc1fa3b39744f6662b7328782e19d7aeb04484006a')
    raw=donor.parent/'terminal.raw.log';rsha='bab3b3e192f5c918e2b0c97c6c3a018c4291986494ff321909dbf7b201530963';seed=2029
    sites=[('shore',(-1630,67,-1086)),('shore',(-7422,72,-9758))]
dim=donor
assert sha(raw)==rsha and 'All dimensions are saved' in raw.read_text() and 'Stopping server' in raw.read_text()
def tree():
    files=[q for q in sorted(donor.rglob('*')) if q.is_file() and q.name!='session.lock']
    return len(files),hashlib.sha256(''.join(sha(q)+'  '+q.relative_to(donor).as_posix()+'\n' for q in files).encode()).hexdigest()
assert tree()==expected
source=(root.parent/'native-cave-route-readback.py').read_text();ns={'io':io,'struct':struct,'gzip':gzip,'zlib':zlib,'lru_cache':functools.lru_cache,'LEVEL':dim}
exec(source[source.index('def nbt'):source.index('# Geometry proof')],ns)
assert ns['nbt'](gzip.decompress((donor/'level.dat').read_bytes()))['Data']['WorldGenSettings']['seed']==seed
for group,(x,y,z) in sites:
    c=ns['chunk']('region',x>>4,z>>4)
    assert c['Status']=='minecraft:full'
    assert ns['state'](x,y,z)=='minecraft:air' and ns['state'](x,y+1,z)=='minecraft:air'
    print('ACTUAL_ORIGINAL_FULL_STAND',group,(x,y,z),'support',ns['state'](x,y-1,z),flush=True)
    if seed==2029:
      assert all((x-vx)**2+(z-vz)**2>=260**2 for vx,vz in [(1322,-1828),(-1390,814),(578,-1732),(1350,-1824),(2108,-2948),(-3216,1836),(2574,1458),(-2690,-3894),(3376,-504),(582,-1758),(226,-1986),(-288,200),(82,-2496),(-1612,384)])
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
java=next((shared/'jdk').glob('jdk-17*/bin/java'));cmd=[str(java),'-Xms256m','-Xmx1150m','-XX:ActiveProcessorCount=1','-Driftwild275qa=true','-Driftwild275qa.window='+str(args.window),'-Driftwild275qa.sites='+';'.join(g+','+','.join(map(str,p)) for g,p in sites),'@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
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
