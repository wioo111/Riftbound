"""Observed-screen only: wait for native health HUD and visible close red-robed villager in crosshair; then actual use key."""
from pathlib import Path
import sys,subprocess,time
from PIL import Image
g=Path(sys.argv[1]).resolve();count=int(sys.argv[2]);log=g/'instance/logs/latest.log';deadline=time.monotonic()+240
def call(*args):
 return subprocess.run([sys.executable,'-B',str(g/'native_input.py'),*args],check=True,capture_output=True,text=True)
while time.monotonic()<deadline:
 if sum('RiftstrataQA' in l and 'logged in with entity' in l for l in log.read_text(errors='replace').splitlines())>=count:break
 time.sleep(.4)
else:raise SystemExit('join not seen')
for i in range(30):
 name=f'route271-fourth-aim-{i:02d}';call('shot '+name)
 im=Image.open(g/'screenshots'/(name+'.png')).convert('RGB')
 hud=sum(r>160 and gg<70 and b<70 for r,gg,b in im.crop((457,518,620,540)).getdata())
 tan=sum(95<r<205 and 65<gg<170 and 45<b<140 and r>gg*1.18 and gg>b*1.02 for r,gg,b in im.crop((605,320,675,400)).getdata())
 robe=sum(r>95 and r>gg*1.7 and r>b*1.25 and gg<90 for r,gg,b in im.crop((565,405,715,500)).getdata())
 print(name,hud,tan,robe,flush=True)
 if hud>150 and tan>800 and robe>1000:
  print('visible centered villager; native use',flush=True)
  print(call('key r 1.0','wait .7','shot route271-fourth-use-result').stdout,flush=True)
  break
 time.sleep(.1)
else:print(call('key Escape','wait .5','shot route271-fourth-no-centered-villager').stdout)
