#!/usr/bin/env python3
"""Exact original natural site source verification and one independent low-memory native QA server."""
from pathlib import Path
import os,sys,hashlib,shutil,time,datetime,subprocess,threading,io,struct,gzip,zlib,functools,argparse,json,math
a=argparse.ArgumentParser();a.add_argument('--port',type=int,default=25731);a.add_argument('--window',type=int,default=3000);a.add_argument('--verify-only',action='store_true');args=a.parse_args()
root=Path(__file__).resolve().parent;workspace=root.parent.parent
prod=workspace/'qa-integrated-20261223/offline-f9425a10-full/riftstrata-0.19.1-candidate-complete.jar'
psha='7f941ac9f1a79910f5a7f04822ba8858ac601f226b0353c4cf74e17bd60aaa28'
sha=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
assert sha(prod)==psha
fixture=root/'v3-long-src/NEVER-SHIP-pure-forest-long-7f.jar'
donor=workspace/'qa-landform61-guard-worker/B-12001-glade-seep-r2/Landform61Synthetic'
expected=(119,'7159439725fec7f52d4661cdba834a4c152919dd23326fb3623c23d7605fdbfb')
raw=donor.parent/'raw.log';rsha='0cb1810ccebac3116108deb0ba18a76a3b1a8b0d5b4f9edb26f04fe1e2798ac6';seed=12001;dim=donor
routeDoc=root/'forest-long-route-v2.json'
assert sha(routeDoc)=='b26ff9535d43c190f3f11d13dc071595c6d5f8abb7a57e64ec61a9f67c28e4fa'
route=json.loads(routeDoc.read_text())['results'][1]['path']
sites=[('forest',tuple(route[0]))]
assert len(route)==198 and route[0]==[-3728,76,-1697] and route[-1]==[-3642,72,-1808]
assert sum(a[1]<b[1] for a,b in zip(route,route[1:]))==0 and sum(a[1]>b[1] for a,b in zip(route,route[1:]))==4
assert math.hypot(route[-1][0]-route[0][0],route[-1][2]-route[0][2])>=140
assert sha(raw)==rsha and 'All dimensions are saved' in raw.read_text() and 'Stopping server' in raw.read_text()
def tree():
    files=[q for q in sorted(donor.rglob('*')) if q.is_file() and q.name!='session.lock']
    return len(files),hashlib.sha256(''.join(sha(q)+'  '+q.relative_to(donor).as_posix()+'\n' for q in files).encode()).hexdigest()
assert tree()==expected
source=(root.parent/'native-cave-route-readback.py').read_text();ns={'io':io,'struct':struct,'gzip':gzip,'zlib':zlib,'lru_cache':functools.lru_cache,'LEVEL':dim}
exec(source[source.index('def nbt'):source.index('# Geometry proof')],ns)
assert ns['nbt'](gzip.decompress((donor/'level.dat').read_bytes()))['Data']['WorldGenSettings']['seed']==seed
free={'minecraft:air','minecraft:cave_air','minecraft:void_air','minecraft:grass','minecraft:tall_grass','minecraft:fern','minecraft:large_fern'}
solid={'minecraft:grass_block','minecraft:dirt','minecraft:coarse_dirt','minecraft:rooted_dirt','minecraft:podzol','minecraft:stone','minecraft:cobblestone','minecraft:andesite','minecraft:granite','minecraft:diorite','minecraft:gravel','minecraft:sand','minecraft:clay','minecraft:mud','minecraft:moss_block','minecraft:oak_planks','minecraft:spruce_planks'}
for x,y,z in route:
 c=ns['chunk']('region',x>>4,z>>4);assert c['Status']=='minecraft:full'
 assert ns['state'](x,y,z) in free and ns['state'](x,y+1,z) in free and ns['state'](x,y-1,z) in solid
 sec=next(v['biomes'] for v in c['sections'] if v['Y']==y>>4);pal=sec['palette'];bits=max(1,(len(pal)-1).bit_length());i=((y&15)//4)*16+((z&15)//4)*4+(x&15)//4
 b=pal[0] if len(pal)==1 else pal[(sec['data'][i//(64//bits)]>>((i%(64//bits))*bits))&((1<<bits)-1)]
 assert b=='minecraft:dark_forest'
assert ns['state'](*route[0])=='minecraft:air' and ns['state'](route[0][0],route[0][1]+1,route[0][2])=='minecraft:air'
print('ACTUAL_ORIGINAL_FULL_DARK_FOREST_PATH',len(route),route[0],route[-1],'net',math.hypot(route[-1][0]-route[0][0],route[-1][2]-route[0][2]),'down4-up0',flush=True)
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
java=next((shared/'jdk').glob('jdk-17*/bin/java'));cmd=[str(java),'-Xms256m','-Xmx1150m','-XX:ActiveProcessorCount=1','-Driftwild275qa=true','-Driftwild275qa.window='+str(args.window),'-Driftwild275qa.sites='+';'.join(g+','+','.join(map(str,p)) for g,p in sites),'-Driftwild275qa.route='+';'.join(','.join(map(str,p)) for p in route),'@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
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
