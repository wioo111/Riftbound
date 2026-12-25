"""Cold boot ONE private, loopback-only standalone Forge with only the tested complete.jar."""
import argparse,json,os,queue,re,shutil,socket,subprocess,threading,time
from pathlib import Path
from restore_toolchain import WORK,digest
def main():
    parser=argparse.ArgumentParser();parser.add_argument('--sole-server-slot',required=True);parser.add_argument('--closed-synthetic-donor',type=Path);parser.add_argument('--donor-sha');a=parser.parse_args()
    assert bool(a.closed_synthetic_donor)==bool(a.donor_sha)
    sha=a.sole_server_slot
    if not re.fullmatch('[0-9a-f]{64}|[0-9a-f]{40}',sha):raise ValueError('need full commit')
    if subprocess.run(['pgrep','-x','java'],stdout=subprocess.DEVNULL).returncode!=1:raise ValueError('exclusive slot required')
    bundle=WORK/('actual-'+sha[:12]);r=json.loads((bundle/'official-receipt.json').read_text());jar=bundle/'private-complete.jar'
    assert r['sourceCommit']==sha and r['production']==digest(jar) and r['ship']is False
    runtime=WORK/'forge-runtime';native=json.loads((WORK/'server-runtime-receipt.json').read_text())
    assert native['version']=='1.20.1-47.3.0'and len(native['entries'])==66
    assert all(digest(runtime/k)==v['sha256']for k,v in native['entries'].items())
    java=Path(json.loads((WORK/'jdk-receipt.json').read_text())['java_home'])/'bin/java';assert digest(java)==r['java']
    mem=lambda:int(re.search(r'^MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text(),re.M)[1])
    assert mem()>3*1024**2 and shutil.disk_usage(WORK).free>5*1024**3
    run=bundle/('native-onejar-firstboot'if not a.donor_sha else 'native-onejar-oldsave-'+a.donor_sha[:12]);run.mkdir()
    donorRecord=None;previous=None
    if a.donor_sha:
        from saved_upgrade import records,checked_clone
        donor=a.closed_synthetic_donor.resolve(strict=True);assert donor.is_relative_to(WORK)
        donorRecord=checked_clone(donor,a.donor_sha,run/'OneJarSynthetic');assert donorRecord['package']!=r['production']and donorRecord['sourceCommit']!=sha
        previous=records(run/'OneJarSynthetic')
    (run/'mods').mkdir();(run/'mods/riftstrata-complete.jar').symlink_to(jar);(run/'libraries').symlink_to(runtime/'libraries')
    (run/'config').mkdir();(run/'config/fml.toml').write_text('versionCheck=false\n');(run/'eula.txt').write_text('eula=true\n')
    with socket.socket()as so:so.bind(('127.0.0.1',0));port=so.getsockname()[1]
    (run/'server.properties').write_text(f'server-ip=127.0.0.1\nserver-port={port}\nonline-mode=false\nlevel-name=OneJarSynthetic\nlevel-seed=7105814753089342048\nview-distance=3\nsimulation-distance=3\nmax-tick-time=240000\n')
    args=[str(java),'-Xms192m','-Xmx1280m','-XX:ActiveProcessorCount=2','@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
    proc=subprocess.Popen(args,cwd=run,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True)
    begin=time.monotonic();q=queue.Queue()
    def reader():
        for line in proc.stdout:q.put(line)
        q.put(None)
    threading.Thread(target=reader,daemon=True).start();ready=False;stop=None;reason=None;errors=[];high=0;dps=False;clean=False;dims=set()
    raw=run/'native.log'
    try:
        with raw.open('x')as f:
            while True:
                now=time.monotonic()
                try:
                    st=(Path('/proc')/str(proc.pid)/'status').read_text();m=re.search(r'^VmHWM:\s+(\d+) kB',st,re.M)
                    if m:high=max(high,int(m[1]))
                except FileNotFoundError:pass
                if stop is None and (now-begin>420 or mem()<1400*1024 or shutil.disk_usage(WORK).free<5*1024**3):
                    reason='timeout or memory guard';stop=now
                    if proc.poll()is None:proc.stdin.write('stop\n');proc.stdin.flush()
                if stop is not None and now-stop>110 and proc.poll()is None:proc.terminate();reason='failed to stop cleanly';break
                try:line=q.get(timeout=.35)
                except queue.Empty:continue
                if line is None:break
                f.write(line);f.flush()
                if '/ERROR]'in line or '/FATAL]'in line or re.search(r'failed to (transform|apply)|coremod.*error|VerifyError',line,re.I):errors.append(line.strip())
                if 'Done ('in line and 'For help' in line and stop is None:
                    ready=True;reason='ready';stop=now;proc.stdin.write('datapack list enabled\nsave-all flush\nstop\n');proc.stdin.flush()
                if 'enabled' in line and 'mod:riftstrata' in line:dps=True
                if 'All dimensions are saved' in line:clean=True
                m=re.search(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",line)
                if m:dims.add(m[1])
    finally:
        try:rc=proc.wait(timeout=25)
        except subprocess.TimeoutExpired:proc.kill();rc=proc.wait(timeout=10);reason='own child hung';clean=False
    saved=(run/'OneJarSynthetic/level.dat').is_file();passed=ready and dps and rc==0 and clean and saved and dims=={'minecraft:overworld','minecraft:the_nether','minecraft:the_end','riftstrata:far_rift'} and reason=='ready'
    rec={'sourceCommit':sha,'package':r['production'],'receipt':digest(bundle/'official-receipt.json'),'serverRuntimeReceipt':digest(WORK/'server-runtime-receipt.json'),'observerInstalled':False,'realDedicated':True,'ready':ready,'datapackEnabled':dps,'cleanSave':clean,'levelDat':saved,'dimensions':sorted(dims),'errorLines':errors,'exitCode':rc,'stopReason':reason,'elapsedSeconds':round(time.monotonic()-begin,3),'sampledVmHwmKiB':high,'log':digest(raw),'bootSaveOnly':passed,'noRuntimeErrorVerdict':passed and not errors,'note':'Native synthetic new world, startup/save only. No route/client/survival claim. Inspect every error separately.'}
    if a.donor_sha:
        assert digest(donor)==a.donor_sha
        after=records(run/'OneJarSynthetic') if passed else {}
        diff=[k for k,v in previous.items() if after.get(k)!=v]; rec['syntheticUpgrade']={'donorArchive':a.donor_sha,'donorPackage':donorRecord['package'],'donorSource':donorRecord['sourceCommit'],'originalPreserved':True,'oldFull':len(previous),'newFull':len(after),'oldGeometryOrStructureDifferences':diff,'fullyIdenticalOldSectionsAndStructureTags':passed and not diff}
        rec['note']='Native separately stored clone of older synthetic save, not new-world or user-world acceptance. Strict comparison of complete previous FULL block palettes, packed states, structure starts and references. No claim about inventories, survivors or omitted subsystems.'
    (run/'boot-receipt.json').write_text(json.dumps(rec,indent=2)+'\n');print(json.dumps(rec,ensure_ascii=False));return 0 if passed and (not a.donor_sha or rec['syntheticUpgrade']['fullyIdenticalOldSectionsAndStructureTags']) else 2
if __name__=='__main__':raise SystemExit(main())
