#!/usr/bin/env python3
"""Private native observer owner. Never accelerates server time after arm setup."""
import argparse,json,os,queue,re,shutil,socket,subprocess,threading,time
from pathlib import Path
from hashlib import file_digest
def sha(path):
    with path.open('rb') as f:return file_digest(f,'sha256').hexdigest()
ARMS={arm:('cold','ColdConflictNativeSynthetic','conflictnativeqa','CONFLICT',25959+i) for i,arm in enumerate(('acquire-A','acquire-B','transition-A','transition-B'))}
p=argparse.ArgumentParser();p.add_argument('action',choices=['stage','run']);p.add_argument('arm',choices=ARMS);p.add_argument('workspace',type=Path);p.add_argument('run',type=Path);p.add_argument('--production',type=Path,required=True);p.add_argument('--production-sha',required=True);p.add_argument('--slot',default='');p.add_argument('--scheduled-day',type=int,choices=(1,10),default=1);a=p.parse_args()
sub,world,cmd,key,port=ARMS[a.arm]; base=a.workspace/'qa-events-20261223'/sub/'run'; r=a.run.resolve()
private=Path(__file__).resolve().parent
observer=private/'build-fresh-observer/ColdConflictNative-PRIVATE.jar'
donor=private.parent/'transition-A-day1/ColdConflictNativeSynthetic'
terminal=json.loads((donor.parent/'terminal.json').read_text())
assert terminal['exit']==0 and terminal['eof'] and terminal['verdict']=='NO_SAMPLE'
assert (donor/'playerdata/f9b9d491-4e60-423c-9611-000000000159.dat').is_file()
assert not (donor/'data/riftstrata_world_events.dat').exists()
assert a.scheduled_day==10 and a.arm=='acquire-B'
assert sha(a.production)==a.production_sha
assert sha(observer)=='494fe4be74d092a13c3374804e338d865ca206e889ef04a0d447d1995aedbb7a'
def manifest(path):
    out={}
    for f in sorted(path.rglob('*')):
        assert not f.is_symlink(),f
        if f.is_file() and f.name!='session.lock':out[f.relative_to(path).as_posix()]=sha(f)
    return out
if a.action=='stage':
    original=manifest(donor)
    r.mkdir()
    shutil.copytree(donor,r/world,ignore=shutil.ignore_patterns('session.lock'))
    assert original==manifest(r/world)==manifest(donor)
    (r/'mods').mkdir();shutil.copy2(a.production,r/'mods/Riftstrata.jar');shutil.copy2(observer,r/'mods/Observer.jar')
    (r/'libraries').symlink_to(base/'libraries',target_is_directory=True)
    shutil.copy2(base/'eula.txt',r/'eula.txt')
    props=dict(line.split('=',1) for line in (base/'server.properties').read_text().splitlines() if '=' in line and not line.startswith('#'))
    props.update({'level-name':world,'server-ip':'127.0.0.1','server-port':str(port),'online-mode':'true','enable-rcon':'false','enable-query':'false'})
    (r/'server.properties').write_text(''.join(f'{k}={v}\n' for k,v in props.items()))
    receipt={'arm':a.arm,'scheduled_day':a.scheduled_day,'production':a.production_sha,'observer':sha(observer),'original':original,'port':port,'scope':'Natural cold saved A terrain/rain; private single draw input only; tested native checks, production scheduler, native continuous clock, actual overlays; no owner injection'}
    (r/'input.json').write_text(json.dumps(receipt,indent=2)+'\n');print(r,len(original),receipt['observer']);raise SystemExit
assert a.slot=='root-exclusive' and not (r/'native.log').exists()
receipt=json.loads((r/'input.json').read_bytes());assert receipt['arm']==a.arm and receipt['scheduled_day']==a.scheduled_day and receipt['production']==a.production_sha and receipt['original']==manifest(r/world)==manifest(donor)
assert sorted(f.name for f in (r/'mods').iterdir())==['Observer.jar','Riftstrata.jar']
assert sha(r/'mods/Riftstrata.jar')==a.production_sha and sha(r/'mods/Observer.jar')==receipt['observer']==sha(observer)
mem=lambda:int(re.search(r'^MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text(),re.M).group(1))
first=mem(); time.sleep(2); second=mem()
assert min(first,second)>=4400000, (first,second)
with socket.socket() as gate:gate.bind(('127.0.0.1',port))
print(f"R2_NATIVE_LAUNCH {r} memory={first},{second} port={port}",flush=True)
java=a.workspace/'qa-common/jdk/jdk-17.0.21.1+2/bin/java'
q=queue.Queue(); proc=subprocess.Popen([str(java),'-Xms256m','-Xmx1150m','-XX:ActiveProcessorCount=1','-Driftstrata.qa.worldevents=true','-Driftstrata.qa.controlledColdRoll=true','-Driftstrata.qa.conflict='+a.arm,'-Driftstrata.qa.conflict.scheduledDay='+str(a.scheduled_day),'@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui'],cwd=r,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,bufsize=1)
def drain():
    for line in proc.stdout:q.put(line)
    q.put(None)
th=threading.Thread(target=drain,daemon=True);th.start()
sent=False;stop=None;eof=False;verdict='HOLD';forced=False; marks=[];dims=set();started=time.monotonic()
def send(line):proc.stdin.write(line+'\n');proc.stdin.flush()
def shut():
    global stop
    if stop is None:
        if proc.poll() is None:send('save-all flush');send('stop')
        stop=time.monotonic()
with (r/'native.log').open('x') as raw:
    while True:
        try:line=q.get(timeout=.35)
        except queue.Empty:line=''
        if line is None:eof=True;break
        if line:
            raw.write(line);raw.flush()
            if 'Done (' in line and not sent:send(cmd);sent=True
            m=re.search(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",line)
            if m:dims.add(m[1])
            if f'{key}_NATIVE_' in line:
                marks.append(line.strip());print(line.strip(),flush=True)
                if f'{key}_NATIVE_PASS' in line:verdict='PASS';shut()
                if f'{key}_NATIVE_NO_SAMPLE' in line:verdict='NO_SAMPLE';shut()
                if f'{key}_NATIVE_HOLD' in line:
                    if ('native event sample timeout' in line or 'single-window timeout' in line) and not any(f'{key}_NATIVE_WARN' in x for x in marks):verdict='NO_SAMPLE'
                    shut()
            if 'Unknown or incomplete command' in line or 'Exception executing command' in line:shut()
        if stop is None and (time.monotonic()-started>1600 or mem()<1572864 or (r/'request-stop').exists()):shut()
        if stop is not None and time.monotonic()-stop>135 and proc.poll() is None:
            print(f'HOLD normal save still running JVM {proc.pid}; do not release slot',flush=True)
            raise SystemExit(2)
code=proc.wait();th.join(4)
terminal=dict(verdict=verdict,exit=code,eof=eof,forced=forced,dimensions=sorted(dims),marker=marks,jar=a.production_sha,observer=receipt['observer'],raw_sha=sha(r/'native.log'),donor_unchanged=manifest(donor)==receipt['original'])
if code or not eof or forced or len(dims)!=4 or not terminal['donor_unchanged']:terminal['verdict']='HOLD'
(r/'terminal.json').write_text(json.dumps(terminal,indent=2)+'\n')
print(json.dumps(terminal))
raise SystemExit(0 if terminal['verdict']=='PASS' else 2)
