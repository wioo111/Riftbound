#!/usr/bin/env python3
from pathlib import Path
import os,sys,hashlib,shutil,time,datetime,subprocess,threading,argparse,json
p=argparse.ArgumentParser();p.add_argument('product');p.add_argument('product_sha');p.add_argument('fixture_sha');p.add_argument('--port',type=int,default=25731);p.add_argument('--verify-only',action='store_true');p.add_argument('--runtime-root',type=Path);p.add_argument('--donor',type=Path,required=True);p.add_argument('--donor-count',type=int,required=True);p.add_argument('--donor-tree',required=True);p.add_argument('--donor-raw',required=True);p.add_argument('--only',help='exact prior detached positive as seed,x,z');args=p.parse_args()
root=Path(__file__).resolve().parent;workspace=root.parent.parent
prod=Path(args.product).resolve(strict=True);fixture=root/'NEVER-SHIP-night293294295.jar'
sha=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
assert sha(prod)==args.product_sha=="aa6027f02ded6747c8abbca3eb2629328d28776936425d07690ba65c8c299542" # exact current product supplied by Integration
assert sha(fixture)==args.fixture_sha
donor=args.donor.resolve(strict=True)
plan=json.loads((root/'selection-plan.json').read_text())
assert sha(root/'selection-plan.tsv')==plan['plan_sha']=='8ce2fcceddae8a711fa3115265200954c5043e841896c2feb65c848b327154a2'
matches=[(int(k),v) for k,v in plan['donors'].items() if donor==Path(v['path'])]
assert len(matches)==1
seed,v=matches[0];expected=(args.donor_count,args.donor_tree)
assert expected==(v['count'],v['tree']) and args.donor_raw==v['raw'] and sha(Path(v['log']))==v['raw']
if args.only:
 target=tuple(map(int,args.only.split(',')))
 assert len(target)==3 and target[0]==seed
 assert any(tuple(map(int,l.split('\t')[:3]))==target for l in (root/'selection-plan.tsv').read_text().splitlines())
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
(folder/'server.properties').write_text(f'level-name=Night293294295Synthetic\nlevel-seed={seed}\nlevel-type=minecraft:normal\nserver-ip=127.0.0.1\nserver-port={args.port}\nonline-mode=false\nview-distance=4\nsimulation-distance=4\ndifficulty=normal\nspawn-protection=0\nmax-players=2\nallow-flight=true\nnetwork-compression-threshold=-1\nmax-tick-time=-1\nbroadcast-console-to-ops=false\n')
shutil.copytree(donor,folder/'Night293294295Synthetic',ignore=shutil.ignore_patterns('session.lock'))
java=next((shared/'jdk').glob('jdk-17*/bin/java'));cmd=[str(java),'-Xms256m','-Xmx1150m','-XX:ActiveProcessorCount=1','-Dqa.night293294295=true','-Dqa.nook.plan='+str(root/'selection-plan.tsv'),'-Dqa.nook.only='+(args.only or ''),'@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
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
        if 'NIGHT293294295_' in line or 'ERROR' in line or 'Done (' in line or 'Stopping server' in line or 'Saving' in line:print(line.rstrip(),flush=True)
        if 'COMPLETE_FOR_STOP' in line and p.poll() is None:
            p.stdin.write('stop\n');p.stdin.flush()
    rc=p.wait();print('EXIT',rc,flush=True)
assert sha(folder/'native.log')==sha(archive/'native.log')
print('LOG_SHA',sha(folder/'native.log'),flush=True)
(archive/'terminal.json').write_text(json.dumps({'runtime':str(folder),'exit':rc,'rawSHA':sha(folder/'native.log'),'productionSHA':sha(prod),'fixtureSHA':sha(fixture),'originalMotherTree':expected,'originalMotherUnchanged':tree()==expected},indent=2)+'\n')
assert tree()==expected
print('ORIGINAL_DONOR_POST_TREE_UNCHANGED',expected,flush=True)
sys.exit(rc)
