from pathlib import Path
import subprocess,sys,threading,queue,time
here=Path(__file__).resolve().parent
java=here.parent.parent/'qa-common/jdk/jdk-17.0.21.1+2/bin/java'
p=subprocess.Popen([str(java),'-Xms384m','-Xmx1150m','-XX:ActiveProcessorCount=1','-Driftwild275qa=true','@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui'],cwd=here/'run',stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,bufsize=1)
q=queue.Queue()
def read():
 for l in p.stdout:q.put(l)
 q.put(None)
threading.Thread(target=read,daemon=True).start()
ok=False;sent=False;stopping=False;stop_started=None;start=time.monotonic()
with (here/'native.log').open('w') as f:
 while True:
  try:l=q.get(timeout=1)
  except queue.Empty:l=''
  if l is None:break
  if l:
   f.write(l);f.flush()
   if 'Done (' in l and not sent:sent=True
   if 'PALACE_NATIVE_' in l:
    print(l.strip(),flush=True)
    if 'reason=palaceRoundTripNoPotion' in l:ok=True
   if 'COMPLETE_FOR_STOP' in l and not stopping:p.stdin.write('save-all flush\nstop\n');p.stdin.flush();stopping=True
   if ('PALACE_NATIVE_HOLD' in l or 'Unknown or incomplete command' in l or 'An unexpected error occurred trying to execute that command' in l or 'Exception executing command' in l) and not stopping:p.stdin.write('stop\n');p.stdin.flush();stopping=True
  if time.monotonic()-start>900 and not stopping:
   p.stdin.write('stop\n');p.stdin.flush();stopping=True
  if not stopping and (here/'request-graceful-stop').exists():
   print('PRIVATE_QA_REQUESTED_GRACEFUL_STOP',flush=True);p.stdin.write('save-all flush\nstop\n');p.stdin.flush();stopping=True
  if stopping and stop_started is None:stop_started=time.monotonic()
  if stop_started is not None and time.monotonic()-stop_started>180:p.terminate()
  if not stopping:
   available=next(int(row.split()[1]) for row in Path('/proc/meminfo').read_text().splitlines() if row.startswith('MemAvailable:'))
   if available<1500000:
    print('STORM_NATIVE_MEMORY_HOLD',available,flush=True);p.stdin.write('stop\n');p.stdin.flush();stopping=True
code=p.wait();print('PALACE_EVENT_NATIVE',ok,code);sys.exit(0 if ok and code==0 else 1)
