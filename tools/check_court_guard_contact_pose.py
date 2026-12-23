"""Compare authoring clips near attack contact, not replicated client timing."""
import argparse,hashlib,json,subprocess
from pathlib import Path
r=Path(__file__).resolve().parents[1]
a='src/main/resources/assets/riftstrata/'
f=a+'animations/court_guard.animation.json'
args=argparse.ArgumentParser(description=__doc__)
args.add_argument('--baseline-directory',type=Path,help='Optional archived exact #74 baseline files')
args.add_argument('--repository',type=Path,default=r)
options=args.parse_args()
baseline=options.baseline_directory
r=options.repository.resolve()
PARENT='db7fe7bea28f3ccd403c1b5a2ddb69a3ae6d91f52d4a8adbe1d535ef5a99c5fa'
REPAIRED='2838598595f8411eeafcfdcc2bd13e248c939f149c58365eff25b28281bd521c'
def legacy(path):
 return path.replace('/assets/riftstrata/','/assets/riftbound/').replace('/java/dev/riftstrata/','/java/dev/riftbound/')
def before(path):
 if baseline is not None:
  candidates=[baseline/p for p in set((path,legacy(path))) if (baseline/p).is_file()]
  assert len(candidates)==1,(path,candidates)
  return candidates[0].read_bytes()
 return subprocess.check_output(['git','show',PARENT+':'+legacy(path)],cwd=r)
def repaired(path):
 return subprocess.check_output(['git','show',REPAIRED+':'+legacy(path)],cwd=r)
b=before(f)
assert hashlib.sha256(b'blob '+str(len(b)).encode()+b'\0'+b).hexdigest()=='8c9bfb8608cb64ef074b102a9c5f573fd92ce24123525e58aa27052ea75d0c75'
old=json.loads(b)['animations']
new=json.loads(repaired(f))['animations']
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
 assert repaired(p)==before(p)
print('PASS archived original #74 exact local neutral→telegraph pose through 20t, lift 22t→recovery 0t, non-lift assets and server bytes unchanged')

# #309 is an explicitly rebuilt articulated rig. Preserve the original
# semantic contact invariant, but cover EVERY articulated joint in the new
# attack, including the new forearm and shield; no hidden independent jump.
new=json.loads((r/f).read_bytes())['animations']
g=json.loads((r/(a+'geo/court_guard.geo.json')).read_bytes())['minecraft:geometry'][0]['bones']
names={x['name'] for x in g}
lift,slam=new['lift'],new['slam']
assert not lift['loop'] and not slam['loop']
assert lift['animation_length']==1.1 and slam['animation_length']==1.6
assert lift['bones'].keys()==slam['bones'].keys() and {'right_arm','right_forearm','maul','core','shield'}<=lift['bones'].keys()
for name,channels in lift['bones'].items():
 assert name in names and channels.keys()==slam['bones'][name].keys()
 for channel,track in channels.items():
  recovery=slam['bones'][name][channel]
  assert min(map(float,track))==0 and max(map(float,track))==1.1
  assert min(map(float,recovery))==0 and max(map(float,recovery))==1.6
  assert '1.0' in track # explicit 20t held windup, then real last-two-tick swing
  assert track['1.1']==recovery['0.0'],(name,channel)
  assert track['0.0']==recovery['1.6'],(name,channel)
# Keep the original contact values on their shared semantic joints. The new
# forearm hierarchy means historical all-tick angle equality is no longer the
# correct pose contract, but both rigs must show a high raised striking arm
# and move to the original contact angle only across the final two ticks.
for name in ('right_arm','maul','core'):
 assert slam['bones'][name]['rotation']['0.0']==old['slam']['bones'][name]['rotation']['0.0']
arm=lift['bones']['right_arm']['rotation']
assert arm['0.0']==[0,0,0] and arm['0.35'][0]<=-50 and arm['1.0'][0]<=-90
assert arm['1.1'][0]-arm['1.0'][0]>=130 and arm['1.1'][0]-arm['1.0'][0]<180
for t in (1.025,1.05,1.075):
 point=at(arm,t)
 assert arm['1.0'][0]<point[0]<arm['1.1'][0]
source=(r/'src/main/java/dev/riftstrata/world/riftlife/CourtGuard.java').read_text()
for literal in ('WINDUP = 22, RECOVERY = 32','if (--windup == 0)','doHurtTarget(committed)','distanceToSqr(committed) <= 7.29','CONE = .64','hasLineOfSight(player)','Attributes.ATTACK_DAMAGE, 8','recovery = RECOVERY'):
 assert literal in source,literal
print('PASS rebuilt guard all attack channels continuous at 22t contact, 32t recovery and original shared contact angles; high telegraph and final-two-tick swing; native combat constants retained. Not actual client timing.')
print(hashlib.sha256((r/f).read_bytes()).hexdigest())
