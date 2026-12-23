import hashlib,json,pathlib,re,shutil,subprocess,threading,time,sys,os
b=pathlib.Path(__file__).parent.resolve(); shared=b.parent.parent/'qa-common'
j=next((shared/'jdk').glob('*/bin/java'))
jar=pathlib.Path('/tmp/rift271-boss-worker/rechart-proof/NEVER-SHIP-durable-demolition.jar'); observer=b/'NEVER-SHIP-NaturalMap-v2.jar'
sha=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
assert sha(jar)=='c83a3629cfd7661c6037e61f02a44cae4ff98006034dd99fc2558db15b001566'
d=b/'run-natural-map';d.mkdir(exist_ok=False);(d/'mods').mkdir();shutil.copy2(jar,d/'mods'/jar.name);shutil.copy2(observer,d/'mods'/observer.name)
(d/'libraries').symlink_to((shared/'forge-server/libraries').resolve(),target_is_directory=True)
(d/'eula.txt').write_text('eula=true\n')
(d/'server.properties').write_text('server-ip=127.0.0.1\nserver-port=26588\nonline-mode=false\nlevel-name=CloseNaturalMapSynthetic\nlevel-seed=2029\nlevel-type=minecraft:normal\nview-distance=3\nsimulation-distance=3\nmax-tick-time=180000\nspawn-protection=0\n')
shutil.copytree(pathlib.Path('/tmp/rift271-boss-worker/native-16-durable/Route271'),d/'CloseNaturalMapSynthetic',ignore=shutil.ignore_patterns('session.lock'))
def trial(cold):
    available=int(next(x.split()[1] for x in pathlib.Path('/proc/meminfo').read_text().splitlines() if x.startswith('MemAvailable:')))
    if available<3145728:raise RuntimeError('prelaunch memory guard '+str(available//1024))
    label='cold' if cold else 'warm';lines=[];cv=threading.Condition();logp=d/f'{label}.log';out=[]
    with logp.open('w',buffering=1) as f:
        p=subprocess.Popen([str(j),'-Xms256m','-Xmx1250m','-XX:ActiveProcessorCount=1','-Driftstrata.qa288=true','-Driftstrata.qa288.rechart=true','-Driftstrata.qa288.villageChart=true','@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui'],cwd=d,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,stdin=subprocess.PIPE,text=True)
        def reader():
          for s in p.stdout:
            f.write(s)
            with cv:lines.append(s);cv.notify_all()
          with cv:cv.notify_all()
        t=threading.Thread(target=reader,daemon=True);t.start()
        def wait(rx,limit):
          deadline=time.monotonic()+limit; rr=re.compile(rx)
          with cv:
            while time.monotonic()<deadline and p.poll() is None:
              avail=int(next(x.split()[1] for x in pathlib.Path('/proc/meminfo').read_text().splitlines() if x.startswith('MemAvailable:')))
              if avail<1572864:raise RuntimeError('memory guard '+str(avail//1024))
              a=next((x for x in lines if rr.search(x)),None)
              if a:return a
              cv.wait(1)
          raise RuntimeError(f'{label} wait {rx} exit={p.poll()}')
        def cmd(s):f.write('QA> '+s+'\n');p.stdin.write(s+'\n');p.stdin.flush()
        try:
          print(wait(r'Done \(.+\)! For help',480).strip(),flush=True)
          # Native saved Anvil preflight proved a separate actual StructureStart at chunk(9,-17).
          if '--known' in sys.argv:
            x,z,px,pz,py=144,-272,137,-262,98
            print('EXISTING_NATIVE_START chunk=9,-17 bbox=120,72,-272..144,99,-242',flush=True)
          else:
            cmd('nat288seek')
            candidate=wait(r'NAT288_CANDIDATE|NAT288_NO_CANDIDATE',120)
            print(candidate.strip(),flush=True);out.append(candidate.strip())
            x,z=map(int,re.search(r'x=(-?\d+) z=(-?\d+)',candidate).groups())
            px,pz=map(int,re.search(r'centerX=(-?\d+) centerZ=(-?\d+)',candidate).groups());py=64
          area=f'{x-32} {z-32} {x+47} {z+47}'
          cmd('forceload add '+area)
          cmd('forceload add 1280 -1920 1359 -1841')
          cmd('execute positioned '+str(px)+' '+str(py)+' '+str(pz)+' run nat288map '+str(px)+' '+str(py)+' '+str(pz))
          result=wait(r'NAT288_REAL_PASS|NAT288_FAIL',240)
          print(result.strip(),flush=True);out.append(result.strip())
          cmd('forceload remove '+area);cmd('forceload remove 1280 -1920 1359 -1841')
          cmd('save-all flush');wait(r'Saved the game',100)
        except BaseException as x:print('HOLD',repr(x),flush=True)
        finally:
          if p.poll() is None:cmd('stop')
          try:p.wait(timeout=240)
          except subprocess.TimeoutExpired:p.terminate();p.wait(timeout=20)
          t.join(4)
    return {'mode':label,'result':out,'exit':p.returncode,'log_sha':sha(logp)}
res={'package':sha(jar),'observer':sha(observer),'warm':trial(False)}

(d/'receipt.json').write_text(json.dumps(res,indent=2));print(json.dumps(res,indent=2),flush=True)
