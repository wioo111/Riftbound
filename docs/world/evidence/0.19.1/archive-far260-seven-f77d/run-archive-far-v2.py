#!/usr/bin/env python3
"""Exact original natural site source verification and one independent low-memory native QA server."""
from pathlib import Path
import os,sys,hashlib,shutil,time,datetime,subprocess,threading,io,struct,gzip,zlib,functools,argparse
a=argparse.ArgumentParser();a.add_argument('--mode',choices=['archive-first','archive-second','far-loot-three'],required=True);a.add_argument('--port',type=int,default=25731);a.add_argument('--verify-only',action='store_true');args=a.parse_args()
root=Path(__file__).resolve().parent;workspace=root.parent.parent
prod=workspace/'qa-integrated-20261223/offline-22f100b8-full/riftstrata-0.19.1-candidate-complete.jar'
psha='f77dca6f67d957d7c19041aa9b93053542ec7b6813b2ca32041a52e36b4425e9'
sha=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
assert sha(prod)==psha
if args.mode.startswith('archive'):
    fixture=root/'archive-routes-src/NEVER-SHIP-archive-loot260.jar'
    donor=root.parent/'runtime-20261222-154934/Wild275Synthetic'
    expected=(98,'0bb61fdec017e3a2ee7a36b87543eb52753310212d5da2a1afc5fad4729529f6')
    raw=donor.parent/'native.log';rsha='cb6241262f36e72ca4537ccb8e905d1efe7bc53264fddce725db250f1232909f';seed=2029;dim=donor
    chosen=[('library',(-1726,57,-1068),-336178953724604972,(-108,-68),'shallow_library'),('iron_cells',(1074,73,2491),146369938439606846,(67,154),'expansion_prison')] if args.mode=='archive-first' else [('library',(-3156,65,-1328),2856605304502864688,(-197,-82),'shallow_library'),('iron_cells',(-7405,77,-9835),1481762711330404172,(-464,-614),'expansion_prison')]
else:
    fixture=root/'farrift-loot-routes-src/NEVER-SHIP-far-loot260.jar'
    donor=workspace/'qa-farrift68-native/variants-r1/FarRift68Synthetic'
    expected=(43,'c8a2a93b86585314926078eed938e18c3ad96467da199fc2192855f1a70fa169')
    raw=donor.parent/'raw.log';rsha='a587a704bbda6dd7856f4e2336345958dc12f57d655dbac6b043117f67b72df7';seed=12001;dim=donor/'dimensions/riftstrata/far_rift'
    chosen=[('court',(1117,74,1796),-8072710565805676465,(69,111),'far_rift/sites/collapsed_palace'),('star_compact',(2084,83,-2700),-3664967654727286563,(129,-169),'far_rift/sites/starlit_observatory'),('whale',(-228,79,3298),-1526180441905080434,(-15,205),'far_rift/sites/whale_skeleton')]
assert sha(raw)==rsha and 'All dimensions are saved' in raw.read_text() and 'Stopping server' in raw.read_text()
def tree():
    files=[q for q in sorted(donor.rglob('*')) if q.is_file() and q.name!='session.lock']
    return len(files),hashlib.sha256(''.join(sha(q)+'  '+q.relative_to(donor).as_posix()+'\n' for q in files).encode()).hexdigest()
assert tree()==expected
source=(root.parent/'native-cave-route-readback.py').read_text();ns={'io':io,'struct':struct,'gzip':gzip,'zlib':zlib,'lru_cache':functools.lru_cache,'LEVEL':dim}
exec(source[source.index('def nbt'):source.index('# Geometry proof')],ns)
assert ns['nbt'](gzip.decompress((donor/'level.dat').read_bytes()))['Data']['WorldGenSettings']['seed']==seed
for name,(x,y,z),lootSeed,rootC,key in chosen:
    c=ns['chunk']('region',x>>4,z>>4);box=next(b for b in c['block_entities'] if(b['x'],b['y'],b['z'])==(x,y,z))
    st=ns['chunk']('region',*rootC)
    assert c['Status']=='minecraft:full' and box['LootTable']=='riftstrata:chests/wilderness/'+name and box['LootTableSeed']==lootSeed and 'Items' not in box
    assert st['Status']=='minecraft:full' and st['structures']['starts']['riftstrata:'+key]['id']=='riftstrata:'+key
    print('ACTUAL_ORIGINAL_FULL_UNOPENED',name,(x,y,z),lootSeed,'nativeStructureRoot',rootC,flush=True)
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
java=next((shared/'jdk').glob('jdk-17*/bin/java'));cmd=[str(java),'-Xms256m','-Xmx1150m','-XX:ActiveProcessorCount=1','-Driftwild275qa=true','-Driftwild275qa.suite='+args.mode,'@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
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
