import hashlib,json,pathlib,re,shutil,subprocess,threading,time,sys
b=pathlib.Path(__file__).parent.resolve(); shared=b.parent.parent/'qa-common'; repo=b.parent.parent/'qa-repo'
j=next((shared/'jdk').glob('*/bin/java')); jar=repo/'artifacts/riftstrata-0.19.1-complete.jar'; observer=b/'NEVER-SHIP-BannerClosure-v2.jar'
sha=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
assert sha(jar)=='a0eb564ab5e5f2636f559e4c88e92bb7cf9761ab69c702d05767c543a42cf2e4'
d=b/'run-banner';d.mkdir(exist_ok=False);(d/'mods').mkdir();shutil.copy2(jar,d/'mods'/jar.name);shutil.copy2(observer,d/'mods'/observer.name);coll=b.parent/'collections'/'NEVER-SHIP-CollectionsClosure.jar';shutil.copy2(coll,d/'mods'/coll.name)
(d/'libraries').symlink_to((shared/'forge-server/libraries').resolve(),target_is_directory=True)
(d/'eula.txt').write_text('eula=true\n')
(d/'server.properties').write_text('server-ip=127.0.0.1\nserver-port=26589\nonline-mode=false\nlevel-name=CloseBannerSynthetic\nlevel-type=minecraft:flat\nlevel-seed=2892029\nview-distance=3\nsimulation-distance=3\nmax-tick-time=180000\nspawn-protection=0\ngenerate-structures=false\n')
ids=[]
def trial(cold):
    available=int(next(x.split()[1] for x in pathlib.Path('/proc/meminfo').read_text().splitlines() if x.startswith('MemAvailable:')))
    if available<3145728:raise RuntimeError('prelaunch memory guard '+str(available//1024))
    label='cold' if cold else 'warm';lines=[];cv=threading.Condition();logp=d/f'{label}.log';out=[]
    with logp.open('w',buffering=1) as f:
        p=subprocess.Popen([str(j),'-Xms256m','-Xmx1250m','-XX:ActiveProcessorCount=1','-Driftstrata.crafts9.bossqa=true','-Driftstrata.crafts9.qa=true','@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui'],cwd=d,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,stdin=subprocess.PIPE,text=True)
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
          if cold:
            cmd('execute positioned 0 306 0 run banner289cold')
            result=wait(r'AssertionError|BANNER289_COLD_PASS',180)
            print(result.strip(),flush=True);out.append(result.strip())
          else:
            cmd('forceload add -16 -16 31 31')
            cmd('execute positioned 0 306 0 run riftcrafts9probe')
            result=wait(r'CRAFTS9_NATIVE_(PASS|FAIL)',180)
            print(result.strip(),flush=True);out.append(result.strip())
            cmd('execute positioned 0 300 0 run collections289alltime')
            result=wait(r'COLL289_ALL_DURATIONS_PASS|COLL289_DURATION_FAIL',240)
            print(result.strip(),flush=True);out.append(result.strip())
            cmd('forceload remove -16 -16 31 31')
            cmd('execute positioned 0 306 0 run banner289repeat')
            result=wait(r'AssertionError|BANNER289_REPEAT',180)
            print(result.strip(),flush=True);out.append(result.strip())
            cmd('save-all flush');wait(r'Saved the game',100)
            cmd('execute positioned 0 306 0 run banner289all')
            result=wait(r'BANNER289_FAIL|BANNER289_ALL_FIRST_PASS',900)
            print(result.strip(),flush=True);out.append(result.strip())
          cmd('save-all flush');wait(r'Saved the game',100)
        except BaseException as x:print('HOLD',repr(x),flush=True)
        finally:
          if p.poll() is None:cmd('stop')
          try:p.wait(timeout=120)
          except subprocess.TimeoutExpired:p.terminate();p.wait(timeout=20)
          t.join(4)
    return {'mode':label,'result':out,'exit':p.returncode,'log_sha':sha(logp)}
res={'package':sha(jar),'observer':sha(observer),'warm':trial(False)}
if any('BANNER289_ALL_FIRST_PASS'in x for x in res['warm']['result']):res['cold']=trial(True)
(d/'receipt.json').write_text(json.dumps(res,indent=2));print(json.dumps(res,indent=2),flush=True)
