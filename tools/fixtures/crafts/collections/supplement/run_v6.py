import hashlib,json,pathlib,re,shutil,subprocess,sys,threading,time,os
base=pathlib.Path(__file__).resolve().parent
lib=base.parent/'qa-common'/'forge-server'/'libraries'
jdk=next((base.parent/'qa-common'/'jdk').glob('*/bin/java'))
jar=base/'riftstrata-0.19.0-complete.jar'
obs=base/'PRIVATE-Disc289ObserverV4.jar'
assert hashlib.sha256(jar.read_bytes()).hexdigest()=='5b38677fc0136855b24b3bb5d07fd33a27d91c6813d1d28c88a4709f2fc71ae6'
seed=int(sys.argv[1]) if len(sys.argv)>1 else 2029
rounds=int(sys.argv[2]) if len(sys.argv)>2 else 5
dest=base/f'run-v6-{seed}'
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
known={2029:{'record_last_bell':(768,256),'record_purple_earth':(1328,-1888)},12001:{'record_sunken_ship':(352,-544)},-50119:{'record_snowline':(5440,3632)},2066779:{'record_snowline':(-14048,11664)},120793123:{'record_snowline':(-36768,13744)},948123:{'record_sunken_ship':(-2336,-416)}}.get(seed,{})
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
        for round in range(rounds):
            if len(found)==len(sites):break
            print('ROUND',round,'found',sorted(found),flush=True)
            for disc,dim,struct in sites:
                if disc in found:continue
                try:
                    if round==0 and disc in known and seed!=2066779:x,z=known[disc]
                    else:
                        for _ in range(12):
                            if queue[disc] or position_offsets[disc]>=16641:break
                            start=len(lines)
                            ax,az={2066779:(-21,17),-50119:(8,5),120793123:(-23,23)}.get(seed,(0,0))
                            response=cmd(f'execute in {dim} run riftcraftsicecrossseek {seed} {ax} {az} {position_offsets[disc]}',r'DISC289_CROSS_DONE',timeout=120)
                            position_offsets[disc]=int(re.search(r'next=(\d+)',response).group(1))
                            for row in lines[start:]:
                                m=re.search(r'DISC289_CROSS_CANDIDATE seed='+str(seed)+r'.* x=(-?\d+) z=(-?\d+)',row)
                                if m:queue[disc].append(tuple(map(int,m.groups())))
                        if not queue[disc]:
                            print("CANDIDATES_UNPROVEN",disc,position_offsets[disc],flush=True);continue
                        x,z=queue[disc].pop(0)
                        print('BOUNDED_CANDIDATE',disc,x,z,flush=True)
                    if (dim,struct,x>>4,z>>4) in visited:continue
                    visited.add((dim,struct,x>>4,z>>4));x=(x>>4)*16;z=(z>>4)*16
                    region=f'{x-32} {z-32} {x+47} {z+47}'
                    prefix=f'execute in {dim} run '
                    cmd(prefix+'forceload add '+region,r'Marked .*chunks?.*force|No chunks were marked')
                    leases.append((dim,region))
                    # wait for native chunk population; do not use /place or alter blocks.
                    a=int(re.search(r'The time is (\d+)',cmd(prefix+'time query gametime',r'The time is \d+')).group(1))
                    for _ in range(50):
                        first=len(lines)
                        cmd(f'execute in {dim} positioned {x} 100 {z} run riftcraftsdiscscan 2',r'DISC289_DONE',timeout=100)
                        sample=lines[first:]
                        for row in sample:
                            m=re.search(r'DISC289_OPENED (\S+).*transfer=true',row)
                            if m:found.add(m.group(1));results.append(row.strip());print('POSITIVE',row.strip(),flush=True)
                        a2=int(re.search(r'The time is (\d+)',cmd(prefix+'time query gametime',r'The time is \d+')).group(1))
                        all_loaded=any(re.search(r'DISC289_SCAN .* loaded=25 ',row) for row in sample)
                        scanned=any('DISC289_OPENED' in row for row in sample)
                        if scanned or all_loaded and a2-a>=80:break
                        if a2-a>=260:break
                        time.sleep(2)
                    cmd('save-all flush',r'Saved the game',timeout=100)
                    cmd(prefix+'forceload remove '+region,r'Unmarked .*chunks?|No chunks were marked',timeout=100)
                    leases.remove((dim,region))
                except Exception as error:
                    print('SITE_HOLD',disc,str(error),flush=True)
                    if p.poll() is not None:raise
    except BaseException as ex:
        print('RUN_HOLD',repr(ex),flush=True)
    finally:
        if p.poll() is None:
            for d,r in leases:cmd(f'execute in {d} run forceload remove {r}')
            cmd('stop')
        try:p.wait(timeout=150)
        except subprocess.TimeoutExpired:p.terminate();p.wait(timeout=20)
        worker.join(5)
res={'seed':seed,'package':hashlib.sha256(jar.read_bytes()).hexdigest(),'observer':hashlib.sha256(obs.read_bytes()).hexdigest(),'found':sorted(found),'visited':len(visited),'verified_native_positive':results,'exit':p.returncode,'log':hashlib.sha256((dest/'console.log').read_bytes()).hexdigest(),'human_gui':False}
(dest/'receipt.json').write_text(json.dumps(res,indent=2))
print(json.dumps(res,indent=2),flush=True)
