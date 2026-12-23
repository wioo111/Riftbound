#!/usr/bin/env python3
"""Launch test-only actual Forge server, isolated copied R12 world. Only after root allocates slot."""
from pathlib import Path
import subprocess, time, os, sys, threading, queue
root=Path(__file__).resolve().parent
run=root/os.environ.get('QA_RUN_DIR','run')
assert (run/'WildCrossSynthetic/level.dat').is_file()
java=root.parent/'qa-common/jdk/jdk-17.0.21.1+2/bin/java'
cmd=[str(java),'-Xms256m','-Xmx1150m','-XX:ActiveProcessorCount=1','-Dqa.volley.fixed='+os.environ.get('QA_VOLLEY_FIXED','false'),
     '@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui']
p=subprocess.Popen(cmd,cwd=run,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,bufsize=1)
q=queue.Queue()
def pump():
 with open(root/os.environ.get('QA_LOG','server-console.log'),'w',encoding='utf-8') as out:
  for line in p.stdout:
   out.write(line);out.flush();q.put(line)
threading.Thread(target=pump,daemon=True).start()
def send(c):
 p.stdin.write(c+'\n');p.stdin.flush()
phase=0; deadline=time.monotonic()+400;result='HOLD no start'
try:
 while p.poll() is None and time.monotonic()<deadline:
  try:l=q.get(timeout=.5)
  except queue.Empty:
   available=int(next(x.split()[1] for x in Path('/proc/meminfo').read_text().splitlines() if x.startswith('MemAvailable:')))//1024
   if available<1536:
    result='HOLD host available below 1536 MiB; requested normal save';break
   continue
  if phase==0 and 'Done (' in l:
   send('forceload add -16 -16 16 16');phase=1
  elif phase==1 and ('force load' in l.lower() or 'forceload' in l.lower()) and 'chunk' in l.lower():
   # Wait for all copied real chunks to be FULL and POIs naturally registered.
   time.sleep(25)
   send('execute positioned 0 -50 0 run wildcrossqa');phase=2
  if 'WILDCROSS_PASS total=' in l or 'WILDCROSS_HOLD ' in l:
   result=l.strip();print(result,flush=True);break
finally:
 if p.poll() is None:
  send('forceload remove all');send('save-all flush');send('stop')
  try:p.wait(timeout=45)
  except subprocess.TimeoutExpired:p.terminate();p.wait(timeout=15)
print('EXIT',p.returncode,result)
