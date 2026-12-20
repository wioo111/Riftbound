"""Compare authoring clips near attack contact, not replicated client timing."""
import argparse,hashlib,json,subprocess
from pathlib import Path
r=Path(__file__).resolve().parents[1]
a='src/main/resources/assets/riftstrata/'
f=a+'animations/court_guard.animation.json'
args=argparse.ArgumentParser(description=__doc__)
args.add_argument('--baseline-directory',type=Path,help='Optional archived exact #74 baseline files')
baseline=args.parse_args().baseline_directory
PARENT='db7fe7bea28f3ccd403c1b5a2ddb69a3ae6d91f52d4a8adbe1d535ef5a99c5fa'
def before(path):
 if baseline is not None:return (baseline/path).read_bytes()
 return subprocess.check_output(['git','show',PARENT+':'+path],cwd=r)
b=before(f)
assert hashlib.sha256(b'blob '+str(len(b)).encode()+b'\0'+b).hexdigest()=='8c9bfb8608cb64ef074b102a9c5f573fd92ce24123525e58aa27052ea75d0c75'
old=json.loads(b)['animations']
new=json.loads((r/f).read_bytes())['animations']
assert set(old)==set(new) and all(old[k]==new[k] for k in old if k!='lift')
assert new['lift']['animation_length']==1.1 and new['slam']['animation_length']==1.6
def at(track,t):
 pairs=sorted((float(k),v) for k,v in track.items())
 for a,b in zip(pairs,pairs[1:]):
  if a[0]<=t<=b[0]+1e-9:
   return [x+(y-x)*(t-a[0])/(b[0]-a[0]) for x,y in zip(a[1],b[1])]
 raise AssertionError(t)
for bone in ('right_arm','maul','core'):
 o=old['lift']['bones'][bone]['rotation'];n=new['lift']['bones'][bone]['rotation'];impact=old['slam']['bones'][bone]['rotation']['0.0']
 assert o['1.1']!=impact and n['1.1']==impact
 for k in range(401):
  t=k/400
  assert all(abs(x-y)<1e-9 for x,y in zip(at(o,t),at(n,t)))
 print(bone, 'prior gap', [y-x for x,y in zip(o['1.1'],impact)], 'new gap', [0,0,0])
for p in (a+'geo/court_guard.geo.json',a+'textures/entity/court_guard.png',a+'textures/entity/court_guard_glowmask.png','src/main/java/dev/riftstrata/world/riftlife/CourtGuard.java'):
 assert (r/p).read_bytes()==before(p)
print('PASS exact local neutral→telegraph pose through 20t, contact equality between lift 22t and recovery 0t; assets and server code untouched outside lift')
print(hashlib.sha256((r/f).read_bytes()).hexdigest())
