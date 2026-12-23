#!/usr/bin/env python3
"""Natural repaired conduit #67, warm then same-player cold. Staging never starts Minecraft."""
import argparse, hashlib, json, queue, re, shutil, socket, subprocess, threading, time
from pathlib import Path
def sha(p):
    with p.open('rb') as f:return hashlib.file_digest(f,'sha256').hexdigest()
def sig(dir):
    out={}
    for p in dir.rglob('*'):
        assert not p.is_symlink(),p
        if p.is_file() and p.name!='session.lock':out[p.relative_to(dir).as_posix()]=sha(p)
    return out
p=argparse.ArgumentParser();p.add_argument('action',choices=['stage','run']);p.add_argument('arm',choices=['A','B']);p.add_argument('run',type=Path);p.add_argument('--workspace',type=Path,default=Path.cwd());p.add_argument('--slot',choices=['root-exclusive','root-alone-3670016']);p.add_argument('--warm',type=Path);p.add_argument('--expiry',type=int,default=0);p.add_argument('--stock',type=Path,required=True);p.add_argument('--stock-sha',required=True);a=p.parse_args()
W=a.workspace.resolve();D=Path(__file__).resolve().parent;r=a.run.resolve(); world=r/'TidalFish67Synthetic';Q=D/'TidalFish67-PRIVATE.jar'
base=W/'qa-railcurrent/run'
prod=a.stock.resolve()
prod_sha=a.stock_sha
assert sha(prod)==prod_sha=='1e67b28c22f9554129829ce56aae5d5f78b19b84cac4c3242f64f03dd6a7b536'
assert sha(Q)==(D/'observer.sha256').read_text().strip() 
if a.action=='stage':
    r.mkdir();(r/'mods').mkdir()
    shutil.copyfile(prod,r/'mods/Riftstrata.jar');shutil.copyfile(Q,r/'mods/Observer.jar')
    (r/'libraries').symlink_to((base/'libraries').resolve(),target_is_directory=True)
    shutil.copyfile(base/'eula.txt',r/'eula.txt')
    props=dict(x.split('=',1) for x in (base/'server.properties').read_text().splitlines() if '=' in x and not x.startswith('#'))
    props.update({'server-ip':'127.0.0.1','server-port':str({'A':25969,'B':25971}[a.arm]),'online-mode':'true','enable-rcon':'false','enable-query':'false','level-name':world.name,'level-seed':'12001','difficulty':'normal'})
    (r/'config').mkdir();(r/'config/fml.toml').write_text('versionCheck=false\n')
    props.update({'view-distance':'3','simulation-distance':'3'})
    (r/'server.properties').write_text(''.join(f'{k}={v}\n' for k,v in props.items()))
    assert a.warm is not None
    source=a.warm.resolve()
    if a.arm=='A':
        assert not a.expiry and source==W/'qa-wildlife-20261223/runtime-20261222-155139/Wild275Synthetic'
    else:
        assert a.expiry>0 and source==Path('/tmp/rift67-fish/r5-0a8/native-A/TidalFish67Synthetic')
        warm=json.loads((source.parent/'terminal.json').read_bytes())
        assert warm['passed'] and warm['prod']=='0a8a6c0b003cc45023a2745eccf3b8085cfa247bab735d641da30bc3e1dcf729' and warm['ecology_expiry']==a.expiry
        assert warm['observer']=='d820701ff076ff57fd9d232c0181f95cf626a6955f8d583424f4e3a4f6ed93d3' and warm['raw_sha']==sha(source.parent/'native.log')
        assert warm['final_world']==sig(source)

    uuid=None;manifest=sig(source)
    shutil.copytree(source,world,ignore=shutil.ignore_patterns('session.lock'))
    assert sig(source)==sig(world)==manifest
    (r/'input.json').write_text(json.dumps(dict(arm=a.arm,prod=prod_sha,observer=sha(Q),archive=str(source) if source else None,manifest=manifest,warm_cart=uuid,expiry=a.expiry),indent=2)+'\n')
    print('STAGED',a.arm,r);raise SystemExit
assert a.slot is not None and not (r/'native.log').exists()
receipt=json.loads((r/'input.json').read_bytes());assert receipt['arm']==a.arm and receipt['prod']==prod_sha and receipt['expiry']==a.expiry
assert sorted(f.name for f in (r/'mods').iterdir())==['Observer.jar','Riftstrata.jar']
assert sha(r/'mods/Riftstrata.jar')==prod_sha and sha(r/'mods/Observer.jar')==receipt['observer']==sha(Q)
source=Path(receipt['archive']) if receipt['archive'] else None
assert (sig(world)==sig(source)==receipt['manifest']) if source else not world.exists()
mem=lambda:int(re.search(r'^MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text(),re.M).group(1))
min_mem=4400000 if a.slot=='root-exclusive' else 3670016
m1=mem();time.sleep(2);m2=mem()
assert min(m1,m2)>=min_mem,f'GUARD HOLD samples={m1},{m2} gate={min_mem} not started'
with socket.socket() as sock:sock.bind(('127.0.0.1',{'A':25969,'B':25971}[a.arm]))
print('ARMED',a.arm,m1,m2,flush=True)
java=W/'qa-common/jdk/jdk-17.0.21.1+2/bin/java'
q=queue.Queue();proc=subprocess.Popen([str(java),'-Xmx1150m','-XX:ActiveProcessorCount=1','-Driftstrata.qa.tidalfish67=true','-Driftstrata.qa.tidalfish67.diagnose=true','-Driftstrata.qa.tidalfish67.cold='+str(a.arm=='B').lower(),'-Driftstrata.qa.tidalfish67.expiry='+str(a.expiry),'@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui'],cwd=r,text=True,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,bufsize=1)
def read():
    for line in proc.stdout:q.put(line)
    q.put(None)
th=threading.Thread(target=read);th.start()
stop=None;forced=False;eof=False;passed=False;sent=False;engaged=False;dims=set();marks=[];cart_uuid=None;started=time.monotonic()
def send(c):
    try:proc.stdin.write(c+'\n');proc.stdin.flush()
    except BrokenPipeError:pass
def shut():
    global stop
    if stop is None:
        if proc.poll() is None:send('save-all flush');send('stop')
        stop=time.monotonic()
with (r/'native.log').open('x') as log:
    while True:
        try:l=q.get(timeout=.4)
        except queue.Empty:l=''
        if l is None:eof=True;break
        if l:
            log.write(l);log.flush()
            if ('Done (' in l) and not sent:send('tidalfish67');sent=True
            match=re.search(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",l)
            if match:dims.add(match[1])
            if 'TIDALFISH67_' in l:marks.append(l.strip());print(l.strip(),flush=True)
            if 'TIDALFISH67_HOLD' in l or 'Unknown or incomplete command' in l:shut()
            if 'TIDALFISH67_PASS' in l or (a.arm=='A' and 'TIDALFISH67_NO_FISH_SAMPLE WARM sealed' in l):passed=True;shut()
        if stop is None and (time.monotonic()-started>420 or mem()<1572864):shut()
        if stop is not None and time.monotonic()-stop>120 and not forced and proc.poll() is None:forced=True;proc.terminate()
        if stop is not None and time.monotonic()-stop>140 and forced and proc.poll() is None:proc.kill()
code=proc.wait();th.join(4)
untouched=not source or sig(source)==receipt['manifest']
passed=bool(passed and not code and eof and not forced and len(dims)==4 and untouched)
m=next((re.search(r'WARM sealed original expiry=(\d+)',m) for m in marks if 'WARM sealed original expiry=' in m),None)
t=dict(ecology_expiry=int(m[1]) if m else a.expiry,fish_positive=any('TIDALFISH67_PASS WARM' in m for m in marks),final_world=sig(world),passed=passed,arm=a.arm,prod=prod_sha,observer=receipt['observer'],cart_uuid=cart_uuid,exit=code,eof=eof,forced=forced,dimensions=sorted(dims),marks=marks,source_untouched=untouched,raw_sha=sha(r/'native.log'))
(r/'terminal.json').write_text(json.dumps(t,indent=2)+'\n');print(json.dumps(t));raise SystemExit(0 if passed else 2)
