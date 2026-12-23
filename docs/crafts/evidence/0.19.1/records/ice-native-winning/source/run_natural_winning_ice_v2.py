from pathlib import Path
import hashlib,json,re,sys,threading,time,shutil,subprocess
b=Path(__file__).resolve().parent;shared=b.parent.parent/'qa-common';repo=b.parent.parent/'qa-repo'
jar=repo/'artifacts/riftstrata-0.19.1-complete.jar';obs=b/'NEVER-SHIP-BrushClosure-v2.jar';j=next((shared/'jdk').glob('*/bin/java'))
sha=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
assert sha(jar)=='a0eb564ab5e5f2636f559e4c88e92bb7cf9761ab69c702d05767c543a42cf2e4'
seed=int(sys.argv[1]);d=b/f'run-natural-winning-ice-v2-{seed}';d.mkdir(exist_ok=False);(d/'mods').mkdir()
shutil.copy2(jar,d/'mods'/jar.name);shutil.copy2(obs,d/'mods'/obs.name)
pulseObs=b.parent/'pulse'/'NEVER-SHIP-PulseClosure.jar'
if False and seed==12001:shutil.copy2(pulseObs,d/'mods'/pulseObs.name)
ecoObs=b.parent/'ecology'/'NEVER-SHIP-EcologyClosure.jar'
if False and seed==12001:shutil.copy2(ecoObs,d/'mods'/ecoObs.name)
recordObs=b.parent/'records'/'NEVER-SHIP-RecordClosure-v3.jar'
shutil.copy2(recordObs,d/'mods'/recordObs.name)
(d/'libraries').symlink_to((shared/'forge-server/libraries').resolve(),target_is_directory=True)
(d/'eula.txt').write_text('eula=true\n');(d/'server.properties').write_text('server-ip=127.0.0.1\nserver-port=26586\nonline-mode=false\nlevel-name=CloseBrushSynthetic\nlevel-type=minecraft:normal\nview-distance=3\nsimulation-distance=3\nmax-tick-time=180000\nlevel-seed='+str(seed)+'\n')
sites={
12001:[('ancient',(15,90,3061),(0,191),'normal')],
2029:[('village',(750,143,241),(48,16),'full'),('village',(754,143,250),(48,16),'partial')],
-50119:[('ice',(5435,94,3644),(340,227),'full')],
735:[],
948123:[('mine',(-1076,-12,-4008),(-68,-251),'normal'),('wreck',(-2328,38,-415),(-146,-26),'normal')]
}[seed]
if seed==12001:
  shutil.copytree(b/'run-brush-12001'/'CloseBrushSynthetic',d/'CloseBrushSynthetic',ignore=shutil.ignore_patterns('session.lock'))
shutil.copytree(b/'run-natural-winning-ice-735'/'CloseBrushSynthetic',d/'CloseBrushSynthetic',ignore=shutil.ignore_patterns('session.lock'))
def trial(label,items):
    available=int(next(x.split()[1] for x in Path('/proc/meminfo').read_text().splitlines() if x.startswith('MemAvailable:')))
    if available<3145728:raise RuntimeError(f'prelaunch guard {available//1024}MiB')
    lp=d/f'{label}.log';res=[];leases=[];lines=[];cv=threading.Condition()
    with lp.open('w',buffering=1) as f:
      p=subprocess.Popen([str(j),'-Xms256m','-Xmx1250m','-XX:ActiveProcessorCount=1','-Driftstrata.brush.closure=true','-Driftstrata.pulse.closure=true','-Driftstrata.ecology.closure=true','-Driftstrata.disc.qa=true','@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui'],cwd=d,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True)
      def read():
        for row in p.stdout:
          f.write(row)
          with cv:lines.append(row);cv.notify_all()
        with cv:cv.notify_all()
      t=threading.Thread(target=read,daemon=True);t.start()
      def wait(rx,idx=0,seconds=120):
        end=time.monotonic()+seconds;pattern=re.compile(rx)
        with cv:
          while p.poll() is None and time.monotonic()<end:
            available=int(next(x.split()[1] for x in Path('/proc/meminfo').read_text().splitlines() if x.startswith('MemAvailable:')))
            if available<1572864:raise RuntimeError(f'memory guard: {available//1024}MiB')
            for row in lines[idx:]:
              if pattern.search(row):return row
            cv.wait(1)
        raise RuntimeError(f'{label} wait {rx} exit={p.poll()}')
      def cmd(s,rx=None,seconds=120):
        start=len(lines);f.write('QA> '+s+'\n');p.stdin.write(s+'\n');p.stdin.flush()
        if rx:return wait(rx,start,seconds)
      try:
        print(wait(r'Done \(.+\)! For help',0,480).strip(),flush=True)
        # Exact current-release Structure.generate positive candidate, discovered by native preflight in a distinct world. Generate untouched in actual seed735.
        assert seed==735
        x,z=-125408,21712;area=f'{x-32} {z-32} {x+47} {z+47}'
        cmd('forceload add '+area,r'Marked .*chunks?.*force|No chunks were marked');leases.append(area)
        for _ in range(60):
          r=cmd('execute if block -125395 135 21716 minecraft:barrel',r'Test passed|Test failed|position is not loaded|That position is not loaded|Block position is not loaded',20)
          if 'Test passed' in r:break
          time.sleep(2)
        else:raise RuntimeError('candidate untouched chest not generated')
        before=cmd('data get block -125395 135 21716',r'has the following block data',30)
        print(before.strip(),flush=True);res.append(before.strip())
        if label=='warm':
          assert '8155967325075832841' in before and 'ice_temple_record' in before
          first=len(lines)
          cmd(f'execute positioned {x} 100 {z} run riftcraftsdiscscan 2',r'DISC289_DONE',120)
          for row in lines[first:]:
            if 'DISC289_' in row:print(row.strip(),flush=True);res.append(row.strip())
          assert any('DISC289_OPENED record_snowline ' in row and 'transfer=true' in row for row in res),'actual original natural barrel did not yield record'
        after=cmd('data get block -125395 135 21716',r'has the following block data',30)
        print(after.strip(),flush=True);res.append(after.strip())
        assert 'LootTable' not in after and 'record_snowline' not in after
        if label=='cold':
          cmd(f'execute positioned {x} 100 {z} run riftcraftsdiscscan 2',r'DISC289_DONE finds=0',120)
          res.append("COLD: no original loot table, no record in natural barrel, scan finds=0")
        cmd('save-all flush',r'Saved the game',100);cmd('forceload remove '+area,r'Unmarked .*chunks?|No chunks were marked',100);leases.remove(area)
      except BaseException as ex:print('HOLD',repr(ex),flush=True)
      finally:
        if p.poll() is None:
          for area in leases:cmd('forceload remove '+area)
          cmd('stop')
        try:p.wait(timeout=120)
        except subprocess.TimeoutExpired:p.terminate();p.wait(timeout=20)
        t.join(5)
    return {'label':label,'records':res,'exit':p.returncode,'log_sha':sha(lp)}
out={'package':sha(jar),'observer':sha(obs),'seed':seed,'pulse_observer':sha(pulseObs) if seed==12001 else None,'eco_observer':sha(ecoObs) if seed==12001 else None,'warm':trial('warm',sites)}
(d/'receipt.json').write_text(json.dumps(out,indent=2));print(json.dumps(out,indent=2),flush=True)
if out['warm']['exit']==0 and any('DISC289_OPENED record_snowline ' in r and 'transfer=true' in r for r in out['warm']['records']):
  out['cold']=trial('cold',sites)
  (d/'receipt.json').write_text(json.dumps(out,indent=2));print(json.dumps(out,indent=2),flush=True)
