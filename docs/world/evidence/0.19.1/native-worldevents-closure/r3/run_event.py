from pathlib import Path
import subprocess,sys,threading,queue,time
here=Path(__file__).resolve().parent
java=here.parent.parent/'qa-common/jdk/jdk-17.0.21.1+2/bin/java'
p=subprocess.Popen([str(java),'-Xms384m','-Xmx1150m','-XX:ActiveProcessorCount=1','-Driftstrata.qa.worldevents=true','@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui'],cwd=here/'run',stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,bufsize=1)
q=queue.Queue()
def read():
 for l in p.stdout:q.put(l)
 q.put(None)
threading.Thread(target=read,daemon=True).start()
ok=False;sent=False;stopping=False;start=time.monotonic()
with (here/'native.log').open('w') as f:
 while True:
  try:l=q.get(timeout=1)
  except queue.Empty:l=''
  if l is None:break
  if l:
   f.write(l);f.flush()
   if 'Done (' in l and not sent:p.stdin.write('starfallnativeqa\n');p.stdin.flush();sent=True
   if 'STAR_NATIVE_' in l:print(l.strip(),flush=True)
   if 'STAR_NATIVE_PASS' in l and not stopping:ok=True;p.stdin.write('save-all flush\nstop\n');p.stdin.flush();stopping=True
   if ('STAR_NATIVE_HOLD' in l or 'Unknown or incomplete command' in l) and not stopping:p.stdin.write('stop\n');p.stdin.flush();stopping=True
  if time.monotonic()-start>900 and not stopping:
   p.stdin.write('stop\n');p.stdin.flush();stopping=True
  if time.monotonic()-start>960:p.terminate()
  if not stopping:
   available=next(int(row.split()[1]) for row in Path('/proc/meminfo').read_text().splitlines() if row.startswith('MemAvailable:'))
   if available<1500000:
    print('STAR_NATIVE_MEMORY_HOLD',available,flush=True);p.stdin.write('stop\n');p.stdin.flush();stopping=True
code=p.wait();print('STAR_EVENT_NATIVE',ok,code);sys.exit(0 if ok and code==0 else 1)
