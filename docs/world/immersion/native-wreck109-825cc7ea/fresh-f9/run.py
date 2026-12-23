#!/usr/bin/env python3
from pathlib import Path
import os,sys,hashlib,shutil,time,datetime,subprocess,threading,argparse
a=argparse.ArgumentParser();a.add_argument('--port',type=int,default=25731);args=a.parse_args()
root=Path(__file__).resolve().parent;workspace=root.parent
prod=workspace/'immersion-spec-20261224/qa-f9eb2816/PRIVATE-IMMERSION-f9eb2816-complete.jar'
fixture=root/'NEVER-SHIP-wreck109.jar'
sha=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
assert sha(prod)=='95825dc82de1642070fe1474433d2c1b7974b1457ba761d9ca359f115d3d2d46'
assert sha(fixture)=='13aa3bb875deed8e9d73f4d26293a930831f648efff6bc853eb24cddfa1ddac8'
assert 'WRECK_LEAD_PASS seed=12001 chunk=-77,-97' in (root/'detached-actual.log').read_text()
assert shutil.disk_usage(workspace).free>220*1024*1024
seed=12001
def mem():return int(next(l.split()[1] for l in Path('/proc/meminfo').read_text().splitlines() if l.startswith('MemAvailable:')))
m1=mem();time.sleep(2);m2=mem();print('GATE',m1,m2,flush=True)
if min(m1,m2)<3670016:print('NO_START_GATE',flush=True);sys.exit(2)
folder=root/('runtime-'+datetime.datetime.now().strftime('%Y%m%d-%H%M%S'));folder.mkdir();(folder/'mods').mkdir()
for f in (prod,fixture):os.link(f,folder/'mods'/f.name)
shared=workspace/'qa-common';(folder/'libraries').symlink_to(shared/'forge-server/libraries',target_is_directory=True)
(folder/'eula.txt').write_text('eula=true\n')
(folder/'server.properties').write_text(f'level-name=Wild275Synthetic\nlevel-seed={seed}\nlevel-type=minecraft:normal\nserver-ip=127.0.0.1\nserver-port={args.port}\nonline-mode=false\nview-distance=4\nsimulation-distance=4\ndifficulty=normal\nspawn-protection=0\nmax-players=2\nallow-flight=true\nnetwork-compression-threshold=-1\nmax-tick-time=-1\nbroadcast-console-to-ops=false\n')
java=next((shared/'jdk').glob('jdk-17*/bin/java'));cmd=[str(java),'-Xms256m','-Xmx1150m','-XX:ActiveProcessorCount=1','-Driftwild275qa=true','-Dwreck.seed=12001','-Dwreck.cx=-77','-Dwreck.cz=-97','@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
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
sys.exit(rc)
