from pathlib import Path
import hashlib,json,re,sys,threading,time,shutil,subprocess
b=Path(__file__).resolve().parent;shared=b.parent.parent/'qa-common';repo=b.parent.parent/'qa-repo'
jar=repo/'artifacts/riftstrata-0.19.1-complete.jar';obs=b/'NEVER-SHIP-BrushClosure-v3.jar';j=next((shared/'jdk').glob('*/bin/java'))
sha=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
assert sha(jar)=='a0eb564ab5e5f2636f559e4c88e92bb7cf9761ab69c702d05767c543a42cf2e4'
seed=int(sys.argv[1]);d=b/f'run-mine-and-break-cold-{seed}';d.mkdir(exist_ok=False);(d/'mods').mkdir()
shutil.copy2(jar,d/'mods'/jar.name);shutil.copy2(obs,d/'mods'/obs.name)
pulseObs=b.parent/'pulse'/'NEVER-SHIP-PulseClosure.jar'
if False and seed==12001:shutil.copy2(pulseObs,d/'mods'/pulseObs.name)
ecoObs=b.parent/'ecology'/'NEVER-SHIP-EcologyClosure.jar'
if False and seed==12001:shutil.copy2(ecoObs,d/'mods'/ecoObs.name)
recordObs=b.parent/'records'/'NEVER-SHIP-RecordClosure.jar'
if False and seed==12001:shutil.copy2(recordObs,d/'mods'/recordObs.name)
(d/'libraries').symlink_to((shared/'forge-server/libraries').resolve(),target_is_directory=True)
(d/'eula.txt').write_text('eula=true\n');(d/'server.properties').write_text('server-ip=127.0.0.1\nserver-port=26586\nonline-mode=false\nlevel-name=CloseBrushSynthetic\nlevel-type=minecraft:normal\nview-distance=3\nsimulation-distance=3\nmax-tick-time=180000\nlevel-seed='+str(seed)+'\n')
sites={
12001:[('ancient',(15,90,3061),(0,191),'normal')],
2029:[('village',(750,143,241),(48,16),'full'),('village',(754,143,250),(48,16),'partial')],
-50119:[('ice',(5435,94,3644),(340,227),'full')],
948123:[('mine',(-1076,-12,-4008),(-68,-251),'full'),('wreck',(-2328,38,-415),(-146,-26),'break')]
}[seed]
assert seed==948123
shutil.copytree(b/'run-mine-and-break-948123'/'CloseBrushSynthetic',d/'CloseBrushSynthetic',ignore=shutil.ignore_patterns('session.lock'))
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
        if False and seed==12001 and label=='warm':
          result=cmd('pulseclosure',r'PULSE285_PASS|PULSE285_FAIL',300)
          print(result.strip(),flush=True);res.append(result.strip());cmd('save-all flush',r'Saved the game',100)
          result=cmd('ecologycontrolled',r'ECO281_CONTROLLED_PASS|ECO281_FAIL',120)
          print(result.strip(),flush=True);res.append(result.strip())
        for site,(x,y,z),(cx,cz),mode in items:
          area=f'{cx*16-32} {cz*16-32} {cx*16+47} {cz*16+47}';cmd('forceload add '+area,r'Marked .*chunks?.*force|No chunks were marked');leases.append(area)
          if label=='cold':
            for _ in range(65):
              expected='minecraft:water' if site=='wreck' else 'minecraft:gravel'
              response=cmd(f'execute if block {x} {y} {z} {expected}',r'Test passed|Test failed|position is not loaded|That position is not loaded|Block position is not loaded',15)
              if 'Test passed' in response:break
              time.sleep(2)
            else:raise RuntimeError('naturally processed/destroyed block not retained after cold startup')
            cmd(f'data get block {x} {y} {z}',r'not a block entity|does not have a block entity|not a block entity',15)
            res.append('BRUSH288_BREAK_COLD_PASS '+site+' actual location '+expected+' no block entity after cold restart')
            print(res[-1],flush=True)
            cmd('save-all flush',r'Saved the game',100);cmd('forceload remove '+area,r'Unmarked .*chunks?|No chunks were marked',100);leases.remove(area);continue
          block='minecraft:suspicious_sand' if site=='wreck' else 'minecraft:suspicious_gravel'
          for _ in range(65):
            response=cmd(f'execute if block {x} {y} {z} {block}',r'Test passed|Test failed|position is not loaded|That position is not loaded|Block position is not loaded',15)
            if 'Test passed' in response:break
            time.sleep(2)
          else:raise RuntimeError('target not generated')
          # Native structureStart plus target block must now be available.
          response=cmd(f'brushclosure {site} {x} {y} {z} {mode}',r'BRUSH288_NATIVE_PASS|BRUSH288_PARTIAL_PASS|BRUSH288_BREAK_PASS|BRUSH288_FAIL',180)
          print(response.strip(),flush=True);res.append(response.strip())
          if False and seed==12001 and label=='warm':
            reqs=['copper_sentinel','ruin_scavenger'] if site=='ancient' else ['wreck_hermit']
            for typ in reqs:
              result=cmd(f'execute positioned {x} {y} {z} run ecologynear {typ}',r'ECO281_NATIVE_NEAR_PASS|ECO281_NATIVE_NEAR_HOLD|ECO281_FAIL',120)
              print(result.strip(),flush=True);res.append(result.strip())
            if site=='wreck':
              result=cmd(f'execute positioned {x} {y} {z} run ecologynatural abyss_stalker',r'ECO281_NATURAL_PASS|ECO281_NATURAL_HOLD|ECO281_FAIL',240)
              print(result.strip(),flush=True);res.append(result.strip())
          cmd('save-all flush',r'Saved the game',100);cmd('forceload remove '+area,r'Unmarked .*chunks?|No chunks were marked',100);leases.remove(area)
        if False and seed==12001 and label=='warm':
          for typ in ['star_deer','rock_shell','void_eel']:
            result=cmd(f'execute in riftstrata:far_rift positioned 0 80 0 run ecologynatural {typ}',r'ECO281_NATURAL_PASS|ECO281_NATURAL_HOLD|ECO281_FAIL',240)
            print(result.strip(),flush=True);res.append(result.strip())
        if False and seed==12001 and label=='warm':
          # First reproduce known original non-winning loot seeds; then screen fresh worlds.
          for ws,ax,az in [(-50119,8,5),(2066779,-21,17),(12001,0,0),(735,0,0),(948123,0,0),(316723,0,0),(123456789,0,0)]:
            cursor=0;limit=1 if ws in (-50119,2066779) else 16641;hits=[];cold=winning=0
            while cursor<limit:
              idx=len(lines)
              response=cmd(f'execute in minecraft:overworld run riftcraftsicecrossseek {ws} {ax} {az} {cursor}',r'DISC289_CROSS_DONE',120)
              m=re.search(r'next=(\d+) cold=(\d+) predictedWinning=(\d+) positive=(\d+)',response)
              if not m:raise RuntimeError('unexpected record candidate response '+response)
              nxt,cl,wi,_=map(int,m.groups());cold+=cl;winning+=wi
              for row in lines[idx:]:
                if 'DISC289_PREDICT_CONTROL' in row:print(row.strip(),flush=True);res.append(row.strip())
                if 'DISC289_CROSS_CANDIDATE' in row:print('PREVIEW ONLY',row.strip(),flush=True);hits.append(row.strip());res.append(row.strip())
              if nxt<=cursor:break
              cursor=nxt
              if hits:break
            print('RECORD_SCREEN',ws,cursor,cold,winning,len(hits),flush=True)
            if not hits:continue
            if ws!=seed:break # need actual fresh corresponding world; do not count preflight as natural
            for hit in hits:
              m=re.search(r' x=(-?\d+) z=(-?\d+).*predictedSeed=(-?\d+)',hit);x,z,lootseed=map(int,m.groups())
              area=f'{x-32} {z-32} {x+47} {z+47}';cmd('forceload add '+area,r'Marked .*chunks?.*force|No chunks were marked');leases.append(area)
              for _ in range(35):
                first=len(lines);cmd(f'execute positioned {x} 100 {z} run riftcraftsdiscscan 2',r'DISC289_DONE',120)
                opened=[row.strip() for row in lines[first:] if 'DISC289_OPENED record_snowline ' in row]
                if opened:
                  for row in opened:print('ACTUAL NATURAL',row,flush=True);res.append(row)
                  break
                time.sleep(2)
              cmd('save-all flush',r'Saved the game',100);cmd('forceload remove '+area,r'Unmarked .*chunks?|No chunks were marked',100);leases.remove(area)
              if any('DISC289_OPENED record_snowline ' in row and 'transfer=true' in row for row in res):break
            if any('DISC289_OPENED record_snowline ' in row and 'transfer=true' in row for row in res):break
      except BaseException as ex:print('HOLD',repr(ex),flush=True)
      finally:
        if p.poll() is None:
          for area in leases:cmd('forceload remove '+area)
          cmd('stop')
        try:p.wait(timeout=120)
        except subprocess.TimeoutExpired:p.terminate();p.wait(timeout=20)
        t.join(5)
    return {'label':label,'records':res,'exit':p.returncode,'log_sha':sha(lp)}
out={'package':sha(jar),'observer':sha(obs),'seed':seed,'warm_log_sha':sha(b/'run-mine-and-break-948123'/'warm.log'),'cold':trial('cold',sites)}
(d/'receipt.json').write_text(json.dumps(out,indent=2));print(json.dumps(out,indent=2),flush=True)
