"""Private real-client frametime sample only; needs same scene and exact current native driver."""
from pathlib import Path
import argparse,hashlib,subprocess,sys,json,time,os
p=argparse.ArgumentParser();p.add_argument('day',type=int);p.add_argument('--arm',choices=('control','deep'),required=True);p.add_argument('--seconds',type=int,default=32);p.add_argument('--execute',action='store_true');a=p.parse_args()
d=Path(__file__).resolve().parent; script=d.parent/'final-279-65'/'analyze_frames.py';trace=d/'native-frame-dumps'/'frametime_(ms)'
assert 25<=a.seconds<=45 and d.name=='Run-Relic261-ambience68-map-2128'
# Only predetermined matching phase pairs; all same phase within each pair, monotonic across pairs.
valid={125:'control',133:'deep',153:'control',161:'deep',185:'control',193:'deep'}
assert valid[a.day]==a.arm
label=f'frame279-{a.arm}-{a.day}'
def cmd(s):return ['key slash','wait .45','paste '+s,'key Return','wait .7']
# Same camera previously set and independently F3 confirmed; actual warm-up before each window.
seq=cmd('weather clear 6000')+cmd(f'time set {a.day*24000+18000}')+['wait 9','shot '+label+'-pre-scene']
if not a.execute:
 print('\n'.join(seq));sys.exit()
assert (d/'GUI-SLOT-APPROVED').is_file()
jars=list((d/'instance/mods').glob('*.jar'));assert len(jars)==1 and hashlib.sha256(jars[0].read_bytes()).hexdigest()=='2128b533e91768918fa590d74ff2ec23d9f9769450291afa8d299ae7d4adf4bc'
o=dict(s.split(':',1) for s in (d/'instance/options.txt').read_text().splitlines() if ':' in s)
assert o['guiScale']=='1' and o['enableVsync']=='false' and int(o['maxFps'])>=60 and o['renderDistance']=='4'
assert int(next(x.split()[1] for x in Path('/proc/meminfo').read_text().splitlines() if x.startswith('MemAvailable:')))>=1572864
def driver(actions):
 r=subprocess.run([sys.executable,'-B',str(d/'native_input.py'),*actions],cwd=d,capture_output=True,text=True,timeout=95)
 print(r.stdout,end='');assert r.returncode==0 and ' ERROR ' not in r.stdout
driver(seq)
# Native F3 state is acquired outside sample interval; no render screenshots or game input during measurement.
def mark():return subprocess.check_output([sys.executable,'-B',str(script),'mark',str(trace)],text=True)
a0=d/(label+'-start.json');a1=d/(label+'-end.json')
a0.write_text(mark())
driver(['wait '+str(a.seconds)])
a1.write_text(mark())
r=subprocess.run([sys.executable,'-B',str(script),'mesa',str(trace),str(a0),str(a1),'--minimum','100'],capture_output=True,text=True)
(d/(label+'-stats.json')).write_text(r.stdout if r.returncode==0 else json.dumps({'status':'HOLD','error':r.stderr,'std':r.stdout},ensure_ascii=False,indent=2)+'\n')
print(r.stdout,r.stderr)
driver(['shot '+label+'-post-scene','key F3','wait .5','shot '+label+'-post-f3','key F3','wait .5'])
