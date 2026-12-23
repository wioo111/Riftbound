#!/usr/bin/env python3
"""Exact original natural site source verification and one independent low-memory native QA server."""
from pathlib import Path
import os,sys,hashlib,shutil,time,datetime,subprocess,threading,io,struct,gzip,zlib,functools,argparse,json,math
a=argparse.ArgumentParser();a.add_argument('--mode',choices=['ordinary12001','chain948123'],required=True);a.add_argument('--port',type=int,default=25731);a.add_argument('--window',type=int,default=3000);a.add_argument('--verify-only',action='store_true');args=a.parse_args()
root=Path(__file__).resolve().parent;workspace=root.parent.parent
prod=workspace/'qa-integrated-20261223/offline-62407f22-full/riftstrata-0.19.1-candidate-complete.jar'
psha='b24535f0ca65caaec3efab5f711bb0225237595ded2ab26d9a2513d015d012b0'
sha=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
assert sha(prod)==psha
fixture=root/'v6-seeded-native-src/NEVER-SHIP-drowner-v6-b245.jar'
idx=root/'index-new-shore-v5.json';routeDoc=root/'new-swamp-path-v1.json'
assert sha(idx)=='ad1b532401f91ecfb788dfbbeef80205e37c8e19f5a07d25421279ef85c39624' and sha(routeDoc)=='4fa1a4cfa27879ddcfb0ee45988064527ff6f8acc7ea1443f140877b6a1a4e3a'
direct=args.mode=='chain948123'
if direct:
    donor=workspace/'qa-route271-gui/CrimsonB-849647-948123/Route271'
    expected=(297,'22388b3e7aed9a5e1bb21e2f8a8c33cec548a26124d7889b75d8062bf9b7fd50')
    raw=donor.parent/'terminal.raw.log';rsha='22feb4a9da9c28dfad384c43b464074451726eda04ed1fa9f634540301e2c4e3';seed=948123
    anchor=[-322,67,1394];route=[anchor]
    rows=next(x for x in json.loads(idx.read_text()) if x['seed']==948123)['accepted'];chain=[a[:3] for a in rows if 26**2<=sum((a[j]-anchor[j])**2 for j in range(3))<=100**2];assert len(chain)==179 and len(set(map(tuple,chain)))==179
else:
    donor=workspace/'qa-route271-gui/lost-village-specific-candidate/native-fixture/run-12042-cursed-A/LostChart271Synthetic'
    expected=(103,'bef3629c0d008be1d18b45b7a8d468ee131fa7404fbf1854c65b3766d2677591')
    raw=donor.parent/'terminal.raw.log';rsha='184f0fbe84ea91ab319a446c1c75d9c261f8e5a4ac801c15551334487dc45feb';seed=12001
    route=json.loads(routeDoc.read_text())['results'][0]['path'];anchor=route[0];chain=[]
    assert len(route)==108 and route[0]==[-530,67,1754] and route[-1]==[-540,63,1839]
    assert sum(a[1]<b[1] for a,b in zip(route,route[1:]))==0 and sum(a[1]>b[1] for a,b in zip(route,route[1:]))==4
dim=donor;sites=[('shore',tuple(anchor))]
assert sha(raw)==rsha and 'All dimensions are saved' in raw.read_text() and 'Stopping server' in raw.read_text()
def tree():
    files=[q for q in sorted(donor.rglob('*')) if q.is_file() and q.name!='session.lock']
    return len(files),hashlib.sha256(''.join(sha(q)+'  '+q.relative_to(donor).as_posix()+'\n' for q in files).encode()).hexdigest()
assert tree()==expected
source=(root.parent/'native-cave-route-readback.py').read_text();ns={'io':io,'struct':struct,'gzip':gzip,'zlib':zlib,'lru_cache':functools.lru_cache,'LEVEL':dim}
exec(source[source.index('def nbt'):source.index('# Geometry proof')],ns)
assert ns['nbt'](gzip.decompress((donor/'level.dat').read_bytes()))['Data']['WorldGenSettings']['seed']==seed
free={'minecraft:air','minecraft:cave_air','minecraft:void_air','minecraft:grass','minecraft:tall_grass','minecraft:fern','minecraft:large_fern'}
solid={'minecraft:grass_block','minecraft:dirt','minecraft:coarse_dirt','minecraft:rooted_dirt','minecraft:podzol','minecraft:stone','minecraft:cobblestone','minecraft:andesite','minecraft:granite','minecraft:diorite','minecraft:gravel','minecraft:sand','minecraft:clay','minecraft:mud','minecraft:moss_block','minecraft:oak_planks','minecraft:spruce_planks','minecraft:red_sand','minecraft:terracotta','minecraft:packed_mud','minecraft:snow_block','minecraft:deepslate','minecraft:sandstone','minecraft:red_sandstone','minecraft:calcite','minecraft:tuff'}
for x,y,z in route+chain:
 c=ns['chunk']('region',x>>4,z>>4);assert c['Status']=='minecraft:full'
 assert ns['state'](x,y,z) in free and ns['state'](x,y+1,z) in free and ns['state'](x,y-1,z) in solid
assert ns['state'](*anchor)=='minecraft:air' and ns['state'](anchor[0],anchor[1]+1,anchor[2])=='minecraft:air'
print('ACTUAL_ORIGINAL_FULL_SHORE_ROUTE',len(route),route[0],route[-1],'horizontalNet',math.hypot(route[-1][0]-route[0][0],route[-1][2]-route[0][2]),'uniqueDirectedNativePositions',len(chain),'directMode',direct,flush=True)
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
java=next((shared/'jdk').glob('jdk-17*/bin/java'));cmd=[str(java),'-Xms256m','-Xmx1150m','-XX:ActiveProcessorCount=1','-Driftwild275qa=true','-Driftwild275qa.window='+str(args.window),'-Driftwild275qa.directChain='+str(direct).lower(),'-Driftwild275qa.chain='+';'.join(','.join(map(str,p)) for p in chain),'-Driftwild275qa.sites='+';'.join(g+','+','.join(map(str,p)) for g,p in sites),'-Driftwild275qa.route='+';'.join(','.join(map(str,p)) for p in route),'@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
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
