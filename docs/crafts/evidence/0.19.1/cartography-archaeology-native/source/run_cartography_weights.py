import hashlib,json,pathlib,re,shutil,subprocess,threading,time,sys,os
b=pathlib.Path(__file__).parent.resolve(); shared=b.parent.parent/'qa-common'; repo=b.parent.parent/'qa-repo'
j=next((shared/'jdk').glob('*/bin/java')); jar=pathlib.Path(os.environ.get('CART_QA_JAR',str(repo/'artifacts/riftstrata-0.19.1-complete.jar'))).resolve(); observer=b/'NEVER-SHIP-CartographyClosure-v4.jar'
sha=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
assert sha(jar)==os.environ.get('CART_QA_SHA','a0eb564ab5e5f2636f559e4c88e92bb7cf9761ab69c702d05767c543a42cf2e4')
rechart=os.environ.get('CART_QA_RECHART')=='1'
d=b/('run-cartography-rechart' if rechart else 'run-weights-and-map');d.mkdir(exist_ok=False);(d/'mods').mkdir();shutil.copy2(jar,d/'mods'/jar.name);shutil.copy2(observer,d/'mods'/observer.name)
(d/'libraries').symlink_to((shared/'forge-server/libraries').resolve(),target_is_directory=True)
(d/'eula.txt').write_text('eula=true\n')
(d/'server.properties').write_text('server-ip=127.0.0.1\nserver-port=26588\nonline-mode=false\nlevel-name=CloseCartographySynthetic\nlevel-type=minecraft:flat\nlevel-seed=2882029\nview-distance=3\nsimulation-distance=3\nmax-tick-time=180000\nspawn-protection=0\ngenerate-structures=false\n')
subprocess.run([sys.executable,str(b/'seed_directory.py'),str(d/'CloseCartographySynthetic'),'--village-chart'],check=True)
ids=[]
def trial(cold):
    available=int(next(x.split()[1] for x in pathlib.Path('/proc/meminfo').read_text().splitlines() if x.startswith('MemAvailable:')))
    if available<3145728:raise RuntimeError('prelaunch memory guard '+str(available//1024))
    label='cold' if cold else 'warm';lines=[];cv=threading.Condition();logp=d/f'{label}.log';out=[]
    with logp.open('w',buffering=1) as f:
        p=subprocess.Popen([str(j),'-Xms256m','-Xmx1250m','-XX:ActiveProcessorCount=1','-Driftstrata.qa288=true','-Driftstrata.qa288.rechart='+str(rechart).lower(),'-Driftstrata.qa288.villageChart=true','@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui'],cwd=d,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,stdin=subprocess.PIPE,text=True)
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
          if not cold:
            cmd('crafts288weights')
            weights=wait(r'AssertionError|ARCH288_WEIGHTS_DONE',180)
            print(weights.strip(),flush=True);out.append(weights.strip())
            if 'ARCH288_WEIGHTS_DONE' not in weights:raise RuntimeError('native weights failed')
          cmd('execute positioned 0 306 0 run crafts288cold '+str(ids[0])+' '+str(ids[1]) if cold else 'execute positioned 0 306 0 run crafts288qa')
          result=wait(r'AssertionError|CRAFTS288 COLD_DONE' if cold else r'AssertionError|CRAFTS288 DONE',180)
          print(result.strip(),flush=True);out.append(result.strip())
          if not cold and rechart:
            row=wait(r"CRAFTS288 RECHART_IDS",30);ids.extend(int(x) for x in re.search(r"original=(\d+) replacement=(\d+)",row).groups())
          cmd('save-all flush');wait(r'Saved the game',100)
        except BaseException as x:print('HOLD',repr(x),flush=True)
        finally:
          if p.poll() is None:cmd('stop')
          try:p.wait(timeout=120)
          except subprocess.TimeoutExpired:p.terminate();p.wait(timeout=20)
          t.join(4)
    return {'mode':label,'result':out,'exit':p.returncode,'log_sha':sha(logp)}
res={'package':sha(jar),'observer':sha(observer),'warm':trial(False)}
if rechart and any('CRAFTS288 DONE'in x for x in res['warm']['result']):res['cold']=trial(True)
(d/'receipt.json').write_text(json.dumps(res,indent=2));print(json.dumps(res,indent=2),flush=True)
