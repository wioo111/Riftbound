#!/usr/bin/env python3
"""Private two-seed exact corruption native gate; staging never starts Minecraft."""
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
p=argparse.ArgumentParser();p.add_argument('action',choices=['stage','run']);p.add_argument('arm',choices=['A','B']);p.add_argument('run',type=Path);p.add_argument('--workspace',type=Path,default=Path.cwd());p.add_argument('--slot');p.add_argument('--warm',type=Path);p.add_argument('--seed',type=int,choices=(12001,-50119),required=True);p.add_argument('--stock',type=Path,required=True);p.add_argument('--stock-sha',required=True);a=p.parse_args()
W=a.workspace.resolve();D=Path(__file__).resolve().parent;r=a.run.resolve(); world=r/'CorruptionTwo35Synthetic';Q=D/'CorruptionTwo35-PRIVATE.jar'
base=W/'qa-railcurrent/run'
prod=a.stock.resolve()
prod_sha=a.stock_sha
assert sha(prod)==prod_sha and len(prod_sha)==64
if a.action=='stage':
    assert shutil.disk_usage(W).free>=170*1024**2 and shutil.disk_usage(r.parent).free>=170*1024**2
    r.mkdir();(r/'mods').mkdir()
    (r/'mods/Riftstrata.jar').symlink_to(prod);shutil.copyfile(Q,r/'mods/Observer.jar')
    (r/'libraries').symlink_to((base/'libraries').resolve(),target_is_directory=True)
    shutil.copyfile(base/'eula.txt',r/'eula.txt')
    props=dict(x.split('=',1) for x in (base/'server.properties').read_text().splitlines() if '=' in x and not x.startswith('#'))
    props.update({'server-ip':'127.0.0.1','server-port':str({12001:25952,-50119:25953}[a.seed]),'online-mode':'true','enable-rcon':'false','enable-query':'false','level-name':world.name,'level-seed':str(a.seed),'difficulty':'normal'})
    (r/'config').mkdir();(r/'config/fml.toml').write_text('versionCheck=false\n')
    (r/'server.properties').write_text(''.join(f'{k}={v}\n' for k,v in props.items()))
    assert a.warm is not None
    source=a.warm.resolve();assert source==Path('/tmp/rift35-remaining/exact-58ef/native-minus/CorruptionTwo35Synthetic') and a.seed==-50119
    import gzip,sys
    sys.path.insert(0,str(W/'qa-repo/tools/fixtures/far_rift_life'))
    from collect_saved_population import nbt_lite, Terrain, read_chunk, palette
    def nbt(p):return nbt_lite(gzip.decompress(p.read_bytes()))
    manifest=sig(source);assert len(manifest)==52 and hashlib.sha256(json.dumps(manifest,sort_keys=True,separators=(',',':')).encode()).hexdigest()=='f486518ab7061cc2e8a19fffa9550e61049f1b459ef9db80e9b46af0dd481a5f'
    assert nbt(source/'level.dat')['Data']['WorldGenSettings']['seed']==-50119
    assert not (source/'data/chunks.dat').exists() or not nbt(source/'data/chunks.dat')['data'].get('Forced',[])
    q=source/'playerdata/35000000-0000-4000-8000-000000000037.dat';assert sha(q)=='c303b5e4f8892e62a58f1c5262adc0b9c81caf1898c60f10712ee64f84db694b'
    ledger=nbt(source/'data/riftstrata_corruption_seal.dat')['data'];assert ledger['Active']==[-972644116,706890636,-2040606415,-2075977111] and ledger['Manual']==1
    uuid='c606a0ec-2a22-4b8c-865e-d13184431a69'
    shutil.copytree(source,world,ignore=shutil.ignore_patterns('session.lock'))
    assert sig(source)==sig(world)==manifest
    (r/'input.json').write_text(json.dumps(dict(arm=a.arm,prod=prod_sha,observer=sha(Q),archive=str(source) if source else None,manifest=manifest,warm_cart=uuid,seed=a.seed),indent=2)+'\n')
    print('STAGED',a.arm,r);raise SystemExit
assert a.slot in ('root-exclusive','root-alone-3670016') and not (r/'native.log').exists()
receipt=json.loads((r/'input.json').read_bytes());assert receipt['arm']==a.arm and receipt['prod']==prod_sha and receipt['seed']==a.seed
assert sorted(f.name for f in (r/'mods').iterdir())==['Observer.jar','Riftstrata.jar']
assert sha(r/'mods/Riftstrata.jar')==prod_sha and sha(r/'mods/Observer.jar')==receipt['observer']==sha(Q)
source=Path(receipt['archive']) if receipt['archive'] else None
assert (sig(world)==sig(source)==receipt['manifest']) if source else not world.exists()
mem=lambda:int(re.search(r'^MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text(),re.M).group(1))
samples=(mem(),(time.sleep(1),mem())[1])
minimum=3670016 if a.slot=='root-alone-3670016' else 4400000
if min(samples)<minimum or shutil.disk_usage(W).free<170*1024**2 or shutil.disk_usage(r.parent).free<170*1024**2:
    print('GUARD HOLD',samples,'not started',flush=True)
    raise SystemExit(3)
print('ARMED exact',a.seed,prod_sha,samples,'required',minimum,flush=True)
java=W/'qa-common/jdk/jdk-17.0.21.1+2/bin/java'
q=queue.Queue();proc=subprocess.Popen([str(java),'-Xmx1150m','-XX:ActiveProcessorCount=1','-Driftstrata.qa.corruptiontwo35=true','@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui'],cwd=r,text=True,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,bufsize=1)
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
            if ('Done (' in l or 'Successfully initialized permission handler' in l) and not sent:send('corruptiontwo35');sent=True
            match=re.search(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",l)
            if match:dims.add(match[1])
            if 'CORRUPTIONTWO35_' in l:marks.append(l.strip());print(l.strip(),flush=True)
            if 'CORRUPTIONTWO35_HOLD' in l or 'Unknown or incomplete command' in l:shut()
            if 'CORRUPTIONTWO35_PASS' in l:passed=True;shut()
        if stop is None and (time.monotonic()-started>420 or mem()<1572864 or shutil.disk_usage(W).free<100*1024**2 or shutil.disk_usage(r.parent).free<100*1024**2):shut()
        if stop is not None and time.monotonic()-stop>120 and not forced and proc.poll() is None:forced=True;proc.terminate()
        if stop is not None and time.monotonic()-stop>140 and forced and proc.poll() is None:proc.kill()
code=proc.wait();th.join(4)
untouched=not source or sig(source)==receipt['manifest']
passed=bool(passed and not code and eof and not forced and len(dims)==4 and untouched)
t=dict(passed=passed,arm=a.arm,prod=prod_sha,observer=receipt['observer'],cart_uuid=cart_uuid,exit=code,eof=eof,forced=forced,dimensions=sorted(dims),marks=marks,source_untouched=untouched,raw_sha=sha(r/'native.log'))
(r/'terminal.json').write_text(json.dumps(t,indent=2)+'\n');print(json.dumps(t));raise SystemExit(0 if passed else 2)
