#!/usr/bin/env python3
"""CragFace49 private controlled A/B. Staging does not start Minecraft."""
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
p=argparse.ArgumentParser();p.add_argument('action',choices=['stage','run']);p.add_argument('arm',choices=['A','B']);p.add_argument('run',type=Path);p.add_argument('--workspace',type=Path,default=Path.cwd());p.add_argument('--slot');p.add_argument('--warm',type=Path);p.add_argument('--stock',type=Path,required=True);p.add_argument('--stock-sha',required=True);a=p.parse_args()
W=a.workspace.resolve();D=Path(__file__).resolve().parent;r=a.run.resolve(); world=r/'CorruptionSeal35Synthetic';Q=D/'CorruptionSeal35-PRIVATE.jar'
base=W/'qa-railcurrent/run'
prod=a.stock.resolve()
prod_sha=a.stock_sha
assert sha(prod)==prod_sha and len(prod_sha)==64
if a.action=='stage':
    r.mkdir();(r/'mods').mkdir()
    shutil.copyfile(prod,r/'mods/Riftstrata.jar');shutil.copyfile(Q,r/'mods/Observer.jar')
    (r/'libraries').symlink_to((base/'libraries').resolve(),target_is_directory=True)
    shutil.copyfile(base/'eula.txt',r/'eula.txt')
    props=dict(x.split('=',1) for x in (base/'server.properties').read_text().splitlines() if '=' in x and not x.startswith('#'))
    props.update({'server-ip':'127.0.0.1','server-port':'25931','online-mode':'true','enable-rcon':'false','enable-query':'false','level-name':world.name,'level-seed':'948123','difficulty':'normal'})
    (r/'config').mkdir();(r/'config/fml.toml').write_text('versionCheck=false\n')
    (r/'server.properties').write_text(''.join(f'{k}={v}\n' for k,v in props.items()))
    assert a.warm is not None
    source=a.warm.resolve();assert source==D.parent/'native-a895/CorruptionSeal35Synthetic'
    assert sha(source.parent/'native.log')=='35260551d435092c0f7621f24204379780146871d1aa9d66b61a42ea7f69ad84'
    t=json.loads((source.parent/'terminal.json').read_bytes());assert t['exit']==0 and t['eof'] and not t['forced'] and len(t['dimensions'])==4
    assert sha(source/'playerdata/35000000-0000-4000-8000-000000000036.dat')=='20919c4c45976af332aaa6ec287d0ff2303ee952cef7dfb3bf86c123063e79d8'
    uuid=None;manifest=sig(source)
    shutil.copytree(source,world,ignore=shutil.ignore_patterns('session.lock'))
    assert sig(source)==sig(world)==manifest
    (r/'input.json').write_text(json.dumps(dict(arm=a.arm,prod=prod_sha,observer=sha(Q),archive=str(source) if source else None,manifest=manifest,warm_cart=uuid),indent=2)+'\n')
    print('STAGED',a.arm,r);raise SystemExit
assert a.slot=='root-exclusive' and not (r/'native.log').exists()
receipt=json.loads((r/'input.json').read_bytes());assert receipt['arm']==a.arm and receipt['prod']==prod_sha
assert sorted(f.name for f in (r/'mods').iterdir())==['Observer.jar','Riftstrata.jar']
assert sha(r/'mods/Riftstrata.jar')==prod_sha and sha(r/'mods/Observer.jar')==receipt['observer']==sha(Q)
source=Path(receipt['archive']) if receipt['archive'] else None
assert (sig(world)==sig(source)==receipt['manifest']) if source else not world.exists()
mem=lambda:int(re.search(r'^MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text(),re.M).group(1))
assert mem()>=3670016;time.sleep(1);assert mem()>=3670016
java=W/'qa-common/jdk/jdk-17.0.21.1+2/bin/java'
q=queue.Queue();proc=subprocess.Popen([str(java),'-Xmx1150m','-XX:ActiveProcessorCount=1','-Driftstrata.qa.corruptionseal35=true','@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui'],cwd=r,text=True,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,bufsize=1)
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
            if ('Done (' in l or 'Successfully initialized permission handler' in l) and not sent:send('corruptionseal35');sent=True
            match=re.search(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",l)
            if match:dims.add(match[1])
            if 'CORRUPTIONSEAL35_' in l:marks.append(l.strip());print(l.strip(),flush=True)
            if 'CORRUPTIONSEAL35_HOLD' in l or 'Unknown or incomplete command' in l:shut()
            if 'CORRUPTIONSEAL35_PASS' in l:passed=True;shut()
        if stop is None and (time.monotonic()-started>420 or mem()<1572864):shut()
        if stop is not None and time.monotonic()-stop>120 and not forced and proc.poll() is None:forced=True;proc.terminate()
        if stop is not None and time.monotonic()-stop>140 and forced and proc.poll() is None:proc.kill()
code=proc.wait();th.join(4)
untouched=not source or sig(source)==receipt['manifest']
passed=bool(passed and not code and eof and not forced and len(dims)==4 and untouched)
t=dict(passed=passed,arm=a.arm,prod=prod_sha,observer=receipt['observer'],cart_uuid=cart_uuid,exit=code,eof=eof,forced=forced,dimensions=sorted(dims),marks=marks,source_untouched=untouched,raw_sha=sha(r/'native.log'))
(r/'terminal.json').write_text(json.dumps(t,indent=2)+'\n');print(json.dumps(t));raise SystemExit(0 if passed else 2)
