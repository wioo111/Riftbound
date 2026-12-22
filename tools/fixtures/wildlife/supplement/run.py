from pathlib import Path
import subprocess,shutil,hashlib,datetime,sys,time,threading
root=Path(__file__).resolve().parent;shared=root.parent/'qa-common';prod=root.parent/'qa-hotfix-build1/riftstrata-0.19.1-review-complete.jar'; fixture=root/'NEVER-SHIP-wild275.jar'; folder=root/('runtime-'+datetime.datetime.now().strftime('%Y%m%d-%H%M%S'));folder.mkdir();(folder/'mods').mkdir()
assert hashlib.sha256(prod.read_bytes()).hexdigest()=='a0eb564ab5e5f2636f559e4c88e92bb7cf9761ab69c702d05767c543a42cf2e4'
for f in (prod,fixture): shutil.copy2(f,folder/'mods'/f.name)
(folder/'libraries').symlink_to(shared/'forge-server/libraries',target_is_directory=True)
(folder/'eula.txt').write_text('eula=true\n')
(folder/'server.properties').write_text('level-name=Wild275Synthetic\nlevel-seed=2029\nlevel-type=minecraft:normal\nserver-ip=127.0.0.1\nserver-port=25785\nonline-mode=false\nview-distance=5\nsimulation-distance=5\ndifficulty=normal\nspawn-protection=0\nmax-players=2\nallow-flight=true\nnetwork-compression-threshold=-1\nmax-tick-time=-1\nbroadcast-console-to-ops=false\n')
if len(sys.argv)>2 and sys.argv[2]=='reuse-v2':
    prior=root/'runtime-20261222-135609/Wild275Synthetic'
    assert 'Saving chunks for level' in (prior.parent/'native.log').read_text()
    shutil.copytree(prior,folder/'Wild275Synthetic',ignore=shutil.ignore_patterns('session.lock'))
    print('WORLD_SOURCE controlled prior isolated synthetic seed2029 world copy; no user saves; full prior stop receipt',prior,flush=True)
args=[str(shared/'jdk/jdk-17.0.21.1+2/bin/java'),'-Xms384m','-Xmx1650m','-XX:ActiveProcessorCount=2','-Driftwild275qa=true','-Driftwild275qa.window='+str(sys.argv[1] if len(sys.argv)>1 else 1400),'@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
print('FOLDER',folder,flush=True); print('PRODUCT_SHA',hashlib.sha256(prod.read_bytes()).hexdigest(),flush=True); print('PRIVATE_FIXTURE_SHA',hashlib.sha256(fixture.read_bytes()).hexdigest(),flush=True);print('RUN',args,flush=True)
with (folder/'native.log').open('w',encoding='utf-8') as output:
    p=subprocess.Popen(args,cwd=folder,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,stdin=subprocess.PIPE,text=True,encoding='utf-8',errors='replace',bufsize=1)
    print('PID',p.pid,flush=True)
    stopped=False
    def graceful_stop():
        nonlocal_unused=False
        while p.poll() is None:
            if (folder/'abort.flag').exists():
                try:p.stdin.write('stop\n');p.stdin.flush();print('GRACEFUL_STOP_REQUESTED',flush=True)
                except (BrokenPipeError,OSError):pass
                return
            time.sleep(1)
    threading.Thread(target=graceful_stop,daemon=True).start()
    for line in p.stdout:
        output.write(line);output.flush()
        if 'WILD275_NATIVE' in line or 'ERROR' in line or 'Done (' in line or 'Preparing spawn area' in line or 'Stopping server' in line or 'Saving' in line: print(line.rstrip(),flush=True)
        if 'WILD275_NATIVE COMPLETE_FOR_STOP' in line and p.poll() is None:
            p.stdin.write('stop\n');p.stdin.flush()
    rc=p.wait();print('EXIT',rc,flush=True)
print('LOG_SHA',hashlib.sha256((folder/'native.log').read_bytes()).hexdigest(),flush=True)
