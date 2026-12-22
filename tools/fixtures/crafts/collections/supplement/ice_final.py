import hashlib,json,pathlib,re,shutil,subprocess,sys,threading,time,os
base=pathlib.Path(__file__).resolve().parent
lib=base.parent/'qa-common'/'forge-server'/'libraries'
jdk=next((base.parent/'qa-common'/'jdk').glob('*/bin/java'))
jar=base/'riftstrata-0.19.0-complete.jar'
obs=base/'PRIVATE-Disc289ObserverV5.jar'
assert hashlib.sha256(jar.read_bytes()).hexdigest()=='5b38677fc0136855b24b3bb5d07fd33a27d91c6813d1d28c88a4709f2fc71ae6'
seed=int(sys.argv[1]) if len(sys.argv)>1 else 2029
rounds=int(sys.argv[2]) if len(sys.argv)>2 else 5
dest=base/'run-v5-ice-final'
dest.mkdir(exist_ok=False)
(dest/'mods').mkdir()
if (base/f'run-v3-{seed}'/'Disc289Synthetic').exists():
    shutil.copytree(base/f'run-v3-{seed}'/'Disc289Synthetic',dest/'Disc289Synthetic')
shutil.copy2(jar,dest/'mods'/jar.name);shutil.copy2(obs,dest/'mods'/obs.name)
(dest/'libraries').symlink_to(lib.resolve(),target_is_directory=True)
(dest/'eula.txt').write_text('eula=true\n')
(dest/'server.properties').write_text('server-ip=127.0.0.1\nserver-port=25633\nonline-mode=false\nlevel-name=Disc289Synthetic\nlevel-type=minecraft:normal\nview-distance=3\nsimulation-distance=3\nmax-tick-time=180000\nlevel-seed='+str(seed)+'\n')
sites=[
 ('record_snowline','minecraft:overworld','shallow_ice_temple'),

 ]
known={2029:{'record_last_bell':(768,256),'record_purple_earth':(1328,-1888)},12001:{'record_sunken_ship':(352,-544)},-50119:{'record_snowline':(5440,3632)},2066779:{'record_snowline':(-14048,11664)},948123:{'record_sunken_ship':(-2336,-416)}}.get(seed,{})
origins=[(0,0),(1600,0),(-1600,0),(0,1600),(0,-1600),(2000,2000),(-2000,-2000),(2000,-2000),(-2000,2000),(4000,0),(-4000,0),(0,4000),(0,-4000)]
found=set(); visited=set(); leases=[]; results=[]; position_offsets={disc:(968 if seed==2066779 else 0) for disc,_,_ in sites}; queue={disc:[] for disc,_,_ in sites}
with (dest/'console.log').open('w',buffering=1) as log:
    p=subprocess.Popen([str(jdk),'-Xms280m','-Xmx1550m','-XX:ActiveProcessorCount=2','-Driftstrata.disc.qa=true',
                        '@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui'],cwd=dest,
                        stdout=subprocess.PIPE,stdin=subprocess.PIPE,stderr=subprocess.STDOUT,text=True)
    lines=[]; cv=threading.Condition()
    def read():
        for ln in p.stdout:
            log.write(ln)
            with cv:lines.append(ln);cv.notify_all()
        with cv:cv.notify_all()
    worker=threading.Thread(target=read,daemon=True);worker.start()
    def wait(pat,start=0,timeout=240):
        rx=re.compile(pat);deadline=time.monotonic()+timeout
        with cv:
            while time.monotonic()<deadline and p.poll() is None:
                hit=next((ln for ln in lines[start:] if rx.search(ln)),None)
                if hit:return hit
                cv.wait(1)
        raise RuntimeError('wait '+pat+' rc='+str(p.poll()))
    def cmd(s,pat=None,timeout=180):
        start=len(lines);log.write('QA> '+s+'\n')
        p.stdin.write(s+'\n');p.stdin.flush()
        if pat:return wait(pat,start,timeout)
    try:
        print(wait(r'Done \(.+\)! For help',timeout=600).strip(),flush=True)
        begin=len(lines)
        cmd('execute in minecraft:overworld positioned 0 300 0 run riftcraftsicelootcontrolled',r'DISC289_CONTROLLED_DONE',timeout=120)
        for line in lines[begin:]:
            if 'DISC289_CONTROLLED_' in line:print(line.strip(),flush=True);results.append(line.strip())
        cmd('save-all flush',r'Saved the game',timeout=120)
        for testseed,ax,az in [(120793123,-23,23),(2029,0,0)]:
            # Control: known original native ice candidate in first seed. Do not reopen it.
            startpos=0
            if testseed==2066779: maxpos=1
            else: maxpos=16641
            cold_count=0; hits=[]
            while startpos<maxpos:
                start=len(lines)
                response=cmd(f'execute in minecraft:overworld run riftcraftsicecrossseek {testseed} {ax} {az} {startpos}',r'DISC289_CROSS_DONE',timeout=120)
                row=re.search(r'next=(\d+) cold=(\d+) positive=(\d+)',response)
                nxt,num,_=map(int,row.groups())
                cold_count+=num
                for line in lines[start:]:
                    if 'DISC289_CROSS_CANDIDATE' in line:
                        hits.append(line.strip());results.append(line.strip());print('PREFLIGHT',line.strip(),flush=True)
                if nxt<=startpos:break
                startpos=nxt
                if len(hits)>=12:break
            print('SCREEN_DONE',testseed,startpos,cold_count,len(hits),flush=True)
            if testseed!=2066779 and hits: break
    except BaseException as ex:
        print('RUN_HOLD',repr(ex),flush=True)
    finally:
        if p.poll() is None:
            for d,r in leases:cmd(f'execute in {d} run forceload remove {r}')
            cmd('stop')
        try:p.wait(timeout=150)
        except subprocess.TimeoutExpired:p.terminate();p.wait(timeout=20)
        worker.join(5)
res={'seed':seed,'package':hashlib.sha256(jar.read_bytes()).hexdigest(),'observer':hashlib.sha256(obs.read_bytes()).hexdigest(),'found':sorted(found),'visited':len(visited),'controlled_and_preflight_results':results,'exit':p.returncode,'log':hashlib.sha256((dest/'console.log').read_bytes()).hexdigest(),'human_gui':False}
(dest/'receipt.json').write_text(json.dumps(res,indent=2))
print(json.dumps(res,indent=2),flush=True)
