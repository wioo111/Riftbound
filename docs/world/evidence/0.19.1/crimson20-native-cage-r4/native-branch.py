"""One fresh private generation arm. The ticket is temporary and is never an observed traversal."""
import pathlib,sys,socket,json,hashlib,subprocess,re,time,queue,threading
D=pathlib.Path(__file__).resolve().parent
assert len(sys.argv)==3 and sys.argv[2] in ('root-exclusive','root-alone-3670016')
r=D/'stages'/sys.argv[1]
assert sys.argv[1] in ('A-intact','B-mined')
info=json.loads((r/'input.json').read_bytes()); fname=r/'mods/Riftstrata.jar'
assert set(p.name for p in (r/'mods').iterdir())=={fname.name,'Observer.jar'}
assert hashlib.sha256((r/'mods/Observer.jar').read_bytes()).hexdigest()==info['observer']
assert hashlib.sha256(fname.read_bytes()).hexdigest()==info['jar']
assert not (r/'native.log').exists()
if (r/info['settings']['level-name']).exists():
 assert info['startup_only_source_sealed'] and not info['fresh']
 world=r/info['settings']['level-name']
 def all_sha(t):
  return {p.relative_to(t).as_posix():hashlib.sha256(p.read_bytes()).hexdigest() for p in t.rglob('*') if p.is_file() and p.name!='session.lock'}
 assert all_sha(world)==info['manifest']==all_sha(pathlib.Path(info['startup_only_source_sealed']))
else:assert info['fresh']
w=pathlib.Path.cwd()
assert (w/'qa-common').is_dir()
mem=lambda:int(re.search(r'^MemAvailable:\s+(\d+)',pathlib.Path('/proc/meminfo').read_text(),re.M)[1])
def sample():
 a=mem();time.sleep(1);return a,mem()
minimum=3670016 if sys.argv[2]=='root-alone-3670016' else 4400000
mm=sample()
if min(mm)<minimum:
 print('WAIT once:',mm,flush=True);time.sleep(35);minimum=3670016 if sys.argv[2]=='root-alone-3670016' else 4400000
mm=sample()
if min(mm)<minimum:raise SystemExit(f'GUARD HOLD {mm}; not started')
print('ARMED',info,mm,flush=True)
with socket.socket() as s:s.bind(('127.0.0.1',int(info['settings']['server-port'])))
cx,cz=info['root']
coords=f'{(cx-1)*16} {(cz-1)*16} {(cx+2)*16-1} {(cz+2)*16-1}'
args=[str(w/'qa-common/jdk/jdk-17.0.21.1+2/bin/java'),'-Xmx1150m','-XX:ActiveProcessorCount=1','-Driftstrata.qa.crimsonbranch20=true','-Driftstrata.qa.crimsonbranch20.cleared='+str(sys.argv[1]=='B-mined').lower(),'@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
q=queue.Queue(); p=subprocess.Popen(args,cwd=r,text=True,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,bufsize=1)
def rd():
 for l in p.stdout:q.put(l)
 q.put(None)
threading.Thread(target=rd,daemon=True).start()
def send(cmd):
 print(cmd,flush=True);p.stdin.write(cmd+'\n');p.stdin.flush()
start=time.monotonic(); state='boot'; done_at=deadline=start+460; off_at=None; stopping=None
ready=added=removed=clear=eof=forced=walk=False; dims=set()
def stop():
 global stopping
 if stopping is None:
  if ready and p.poll() is None:send('save-all flush')
  if p.poll() is None:send('stop')
  stopping=time.monotonic()
with (r/'native.log').open('x') as log:
 while True:
  t=time.monotonic()
  try:l=q.get(timeout=.4)
  except queue.Empty:l=''
  if l is None:eof=True;break
  if l:
   log.write(l);log.flush()
   if state=='boot' and re.search(r'\bDone \([\d.]+s\)!',l):
    ready=True
    if stopping is None:send('crimsonbranch20');state='walk';done_at=t
   if 'CRIMSON20_' in l:
    print(l.strip(),flush=True)
    if 'CRIMSON20_PASS' in l:walk=True;stop()
    elif 'CRIMSON20_HOLD' in l:stop()
   if state=='add' and re.search(r'Marked 9 chunks',l):
    added=True;state='grow';done_at=t
   if state=='remove' and (re.search(r'(?:Removed|Unmarked|No longer marked) 9 chunks',l) or 'no longer force loaded' in l.casefold()):
    removed=True;send('forceload query');state='query';off_at=t
   if state in ('query','remove') and ('no force loaded chunks' in l.casefold() or 'no force-loaded chunks' in l.casefold()):
    clear=True;stop()
   m=re.search(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",l)
   if m:dims.add(m[1])
  if stopping is None and state=='grow' and t-done_at>28:
   send('forceload remove '+coords);state='remove';off_at=t;send('forceload query')
  if stopping is None and (t>deadline or mem()<1572864):
   if added and state not in ('remove','query'):
    send('forceload remove '+coords);send('forceload query');state='remove';off_at=t
   elif off_at is None or t-off_at>5:stop()
  if stopping is None and off_at is not None and t-off_at>8:stop()
  if stopping is not None and t-stopping>90 and p.poll() is None:
   if not forced:p.terminate();forced=True
   elif t-stopping>105:p.kill()
rc=p.wait();sha=hashlib.sha256((r/'native.log').read_bytes()).hexdigest()
result=dict(**info,ready=ready,added=added,removed=removed,query_clear=clear,exit=rc,eof=eof,forced=forced,four_saves=sorted(dims),raw_sha=sha,walk=walk,elapsed=time.monotonic()-start,source_unchanged=info['fresh'] or all_sha(pathlib.Path(info['startup_only_source_sealed']))==info['manifest'])
(r/'terminal.json').write_text(json.dumps(result,indent=2)+'\n');print(json.dumps(result),flush=True)
raise SystemExit(0 if rc==0 and ready and eof and len(dims)==4 and walk and not forced else 2)
