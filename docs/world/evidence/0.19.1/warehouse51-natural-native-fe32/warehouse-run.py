#!/usr/bin/env python3
"""Warehouse51 private A/B warm and cold runner. Staging does not start Minecraft."""
import argparse, hashlib, json, queue, re, shutil, subprocess, threading, time
from pathlib import Path
def sha(p):
    with p.open('rb') as f:return hashlib.file_digest(f,'sha256').hexdigest()
def sig(dir):
    out={}
    for p in dir.rglob('*'):
        assert not p.is_symlink(),p
        if p.is_file() and p.name!='session.lock':out[p.relative_to(dir).as_posix()]=sha(p)
    return out
p=argparse.ArgumentParser();p.add_argument('action',choices=['stage','run']);p.add_argument('arm',choices=['B','cold']);p.add_argument('run',type=Path);p.add_argument('--workspace',type=Path,default=Path.cwd());p.add_argument('--slot');p.add_argument('--warm',type=Path);a=p.parse_args()
W=a.workspace.resolve();D=Path(__file__).resolve().parent;r=a.run.resolve(); world=r/'Warehouse51Synthetic';Q=D/'Warehouse51-PRIVATE.jar'
base=W/'qa-wildlife-20261223/runtime-20261222-155139'
prod=W/'qa-integrated-20261223/offline-6b91e41d-full/riftstrata-0.19.1-candidate-complete.jar'
prod_sha='fe32c660456681f7a7caaaa6a1324a0e20caf1e23f4adb8b7aa72ea62b387a46'
assert sha(prod)==prod_sha
if a.action=='stage':
    r.mkdir();(r/'mods').mkdir()
    shutil.copyfile(prod,r/'mods/Riftstrata.jar');shutil.copyfile(Q,r/'mods/Observer.jar')
    (r/'libraries').symlink_to((base/'libraries').resolve(),target_is_directory=True)
    shutil.copyfile(base/'eula.txt',r/'eula.txt')
    props=dict(x.split('=',1) for x in (base/'server.properties').read_text().splitlines() if '=' in x and not x.startswith('#'))
    props.update({'server-ip':'127.0.0.1','server-port':str({'A':25893,'B':25894,'cold':25895}[a.arm]),'online-mode':'true','enable-rcon':'false','enable-query':'false','level-name':world.name,'level-seed':'12001','difficulty':'normal'})
    (r/'server.properties').write_text(''.join(f'{k}={v}\n' for k,v in props.items()))
    source=None;uuid=None
    if a.arm in ('B','cold'):
        if a.arm=='B':source=base/'Wild275Synthetic'
        else:
            assert a.warm
            t=json.loads((a.warm/'terminal.json').read_bytes());assert t['passed'] and t['arm']=='B' and t['prod']==prod_sha
            uuid=t['cart_uuid'];assert uuid
            source=a.warm/world.name
        manifest=sig(source);shutil.copytree(source,world,ignore=shutil.ignore_patterns('session.lock'));assert sig(source)==sig(world)==manifest
    else:manifest=None
    (r/'input.json').write_text(json.dumps(dict(arm=a.arm,prod=prod_sha,observer=sha(Q),archive=str(source) if source else None,manifest=manifest,warm_cart=uuid),indent=2)+'\n')
    print('STAGED',a.arm,r);raise SystemExit
assert a.slot=='root-exclusive' and not (r/'native.log').exists()
assert subprocess.run(['pgrep','-x','java'],stdout=subprocess.DEVNULL).returncode==1
receipt=json.loads((r/'input.json').read_bytes());assert receipt['arm']==a.arm and receipt['prod']==prod_sha
assert sorted(f.name for f in (r/'mods').iterdir())==['Observer.jar','Riftstrata.jar']
assert sha(r/'mods/Riftstrata.jar')==prod_sha and sha(r/'mods/Observer.jar')==receipt['observer']==sha(Q)
source=Path(receipt['archive']) if receipt['archive'] else None
assert (sig(world)==sig(source)==receipt['manifest']) if source else not world.exists()
mem=lambda:int(re.search(r'^MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text(),re.M).group(1))
assert mem()>=3670016;time.sleep(1);assert mem()>=3670016
java=W/'qa-common/jdk/jdk-17.0.21.1+2/bin/java'
q=queue.Queue();proc=subprocess.Popen([str(java),'-Xmx1150m','-XX:ActiveProcessorCount=1','-Driftstrata.qa.warehouse51=true',f'-Driftstrata.qa.warehouse51.patched={str(a.arm!="A").lower()}','@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui'],cwd=r,text=True,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,bufsize=1)
def read():
    for line in proc.stdout:q.put(line)
    q.put(None)
th=threading.Thread(target=read);th.start()
stop=None;forced=False;eof=False;passed=False;sent=False;engaged=False;dims=set();marks=[];cart_uuid=None;started=time.monotonic()
def send(c):proc.stdin.write(c+'\n');proc.stdin.flush()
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
            if 'Done (' in l and not sent:send('warehouse51cold' if a.arm=='cold' else 'warehouse51scout');sent=True
            if 'WAREHOUSE51_SCOUT_READY' in l and not engaged:send('warehouse51arm');engaged=True
            match=re.search(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",l)
            if match:dims.add(match[1])
            if 'WAREHOUSE51_' in l:marks.append(l.strip());print(l.strip(),flush=True)
            if 'WAREHOUSE51_HOLD' in l or 'Unknown or incomplete command' in l:shut()
            expect={'A':'WAREHOUSE51_PASS A','B':'WAREHOUSE51_PASS B warm','cold':'WAREHOUSE51_PASS B cold'}[a.arm]
            if expect in l:
                u=re.search(r'uuid=([a-f0-9-]{36})',l)
                if u:cart_uuid=u[1]
                passed=a.arm=='A' or (cart_uuid is not None and (a.arm!='cold' or cart_uuid==receipt['warm_cart']))
                shut()
        if stop is None and (time.monotonic()-started>420 or mem()<1500000):shut()
        if stop is not None and time.monotonic()-stop>120 and not forced and proc.poll() is None:forced=True;proc.terminate()
        if stop is not None and time.monotonic()-stop>140 and forced and proc.poll() is None:proc.kill()
code=proc.wait();th.join(4)
untouched=not source or sig(source)==receipt['manifest']
passed=bool(passed and not code and eof and not forced and len(dims)==4 and untouched)
t=dict(passed=passed,arm=a.arm,prod=prod_sha,observer=receipt['observer'],cart_uuid=cart_uuid,exit=code,eof=eof,forced=forced,dimensions=sorted(dims),marks=marks,source_untouched=untouched,raw_sha=sha(r/'native.log'))
(r/'terminal.json').write_text(json.dumps(t,indent=2)+'\n');print(json.dumps(t));raise SystemExit(0 if passed else 2)
