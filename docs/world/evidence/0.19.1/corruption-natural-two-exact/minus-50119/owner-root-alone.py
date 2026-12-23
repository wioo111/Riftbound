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
    r.mkdir();(r/'mods').mkdir()
    shutil.copyfile(prod,r/'mods/Riftstrata.jar');shutil.copyfile(Q,r/'mods/Observer.jar')
    (r/'libraries').symlink_to((base/'libraries').resolve(),target_is_directory=True)
    shutil.copyfile(base/'eula.txt',r/'eula.txt')
    props=dict(x.split('=',1) for x in (base/'server.properties').read_text().splitlines() if '=' in x and not x.startswith('#'))
    props.update({'server-ip':'127.0.0.1','server-port':str({12001:25952,-50119:25953}[a.seed]),'online-mode':'true','enable-rcon':'false','enable-query':'false','level-name':world.name,'level-seed':str(a.seed),'difficulty':'normal'})
    (r/'config').mkdir();(r/'config/fml.toml').write_text('versionCheck=false\n')
    (r/'server.properties').write_text(''.join(f'{k}={v}\n' for k,v in props.items()))
    assert a.warm is not None
    source=a.warm.resolve();assert source==W/({12001:'qa-surface61-1229/native-A/Surface61Synthetic',-50119:'qa-wildlife-20261223/runtime-20261222-165133/Wild275Synthetic'}[a.seed])
    assert sha(source/'level.dat')=={12001:'9550b70b5dc82c6cf0e241d7c59024ee6848cd889331d7661b0e9254e6f481a4',-50119:'3c1b88839ec6bbc7c94727fb38bbf03cff2b96cd69929a27addc00dbb5a0275c'}[a.seed]
    # The world source comes from a closed run with one documented synthetic QA actor.
    import gzip,runpy,sys
    old_args=sys.argv[:]
    sys.argv[1:]=[str(source)]
    nbt_source=W/'close-crafts/rechart-natural/read_map_persistence.py'
    probe={}
    exec(nbt_source.read_text().split("d=root/'data")[0],probe)
    sys.argv[:]=old_args
    d=probe["NBT"](gzip.decompress((source/'level.dat').read_bytes())).root()['Data']
    assert d['WorldGenSettings']['seed']==a.seed
    old_chunks=source/'data/chunks.dat'
    assert not old_chunks.exists() or not probe['NBT'](gzip.decompress(old_chunks.read_bytes())).root()['data'].get('Forced',[])
    known=list((source/'playerdata').glob('*.dat'))
    assert len(known)==1 and known[0].stem!='35000000-0000-4000-8000-000000000037'
    assert known[0].stem=='6b458fee-ded2-4a59-80be-c3617df4e275'
    assert sha(known[0])=={12001:'dc60fbfa0108dfa2dba97e968782c5783dffb5f7bb93c00f033f039b39069e1e',-50119:'2087808cff875efd28108ad9ac08644f5d6fbd1b30a547e25e19c2afb6c117f4'}[a.seed]
    if a.seed==12001:
        old_close=json.loads((source.parent/'receipt.json').read_bytes())
        assert old_close['eof'] and old_close['exit']==0 and len(old_close['dims'])==4
        assert sha(source.parent/'raw.log')==old_close['raw']
        credited=W/'qa-wildlife-20261223/runtime-20261222-170530'
        assert (credited/'Wild275Synthetic/playerdata'/known[0].name).is_file()
        assert 'HermitObserver[embedded] logged in' in (credited/'native.log').read_text()
    else:
        assert 'Wild275Observer[embedded] logged in' in (source.parent/'native.log').read_text()
    cx,cz={12001:(-14,17),-50119:(-26,-28)}[a.seed]
    anchor=probe['load']('region',cx,cz)
    assert anchor['Status']=='minecraft:full' and anchor['structures']['starts']['riftstrata:corruption_rift']['Children']
    uuid=None;manifest=sig(source)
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
if min(samples)<minimum:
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
        if stop is None and (time.monotonic()-started>420 or mem()<1572864):shut()
        if stop is not None and time.monotonic()-stop>120 and not forced and proc.poll() is None:forced=True;proc.terminate()
        if stop is not None and time.monotonic()-stop>140 and forced and proc.poll() is None:proc.kill()
code=proc.wait();th.join(4)
untouched=not source or sig(source)==receipt['manifest']
passed=bool(passed and not code and eof and not forced and len(dims)==4 and untouched)
t=dict(passed=passed,arm=a.arm,prod=prod_sha,observer=receipt['observer'],cart_uuid=cart_uuid,exit=code,eof=eof,forced=forced,dimensions=sorted(dims),marks=marks,source_untouched=untouched,raw_sha=sha(r/'native.log'))
(r/'terminal.json').write_text(json.dumps(t,indent=2)+'\n');print(json.dumps(t));raise SystemExit(0 if passed else 2)
