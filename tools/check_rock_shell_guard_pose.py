"""Static authored-pose containment, not transitions, rendered animation or gameplay proof."""
from pathlib import Path
import argparse,itertools,json,math,subprocess
parser=argparse.ArgumentParser(description=__doc__)
parser.add_argument('--repository',type=Path,default=Path(__file__).resolve().parents[1])
root=parser.parse_args().repository.resolve()
assets='src/main/resources/assets/riftstrata/'
baseline='db7fe7bea28f3ccd403c1b5a2ddb69a3ae6d91f52d4a8adbe1d535ef5a99c5fa'
historic_paths=subprocess.check_output(['git','ls-tree','-r','--name-only',baseline,'--','src/main/resources/assets'],cwd=root).decode().splitlines()
def old(p):
 matches=[path for path in historic_paths if path.endswith('/'+p)]
 assert len(matches)==1, (p,matches)
 return subprocess.check_output(['git','show',f'{baseline}:{matches[0]}'],cwd=root)
# The pre-immersion repair changed only the guard; verify its original claim
# against the actual archived repaired commit, not the later rebuilt rig.
repaired='2838598595f8411eeafcfdcc2bd13e248c939f149c58365eff25b28281bd521c'
def now(p):
 return subprocess.check_output(['git','show',f'{repaired}:src/main/resources/assets/riftbound/{p}'],cwd=root)
for p in ('geo/rock_shell.geo.json','textures/entity/rock_shell.png','textures/entity/rock_shell_glowmask.png'):
 assert old(p)==now(p)
p='animations/rock_shell.animation.json'
a=json.loads(old(p))['animations'];b=json.loads(now(p))['animations']
assert all(a[k]==b[k] for k in ('idle','walk'))
ga=a['guard']['bones'];gb=b['guard']['bones']
assert set(ga)==set(gb) and {k for k in ga if ga[k]!=gb[k]}=={'beak','tail'}
assert a['guard']['animation_length']==b['guard']['animation_length']==.6 and b['guard']['loop']
g={c['name']:c for c in json.loads(now('geo/rock_shell.geo.json'))['minecraft:geometry'][0]['bones']}
assert 'root' not in ga and 'root' not in gb
assert all(g[name]['parent']=='root' and set(gb[name])=={'position'}
           for name in ('carapace','beak','tail'))
def bounds(bone, track, key, box=None):
 cubes=g[bone]['cubes'] if box is None else [box]
 assert all('rotation' not in c for c in cubes)
 delta=track[bone]['position'][key]
 return tuple((min(c['origin'][axis]+delta[axis] for c in cubes),
               max(c['origin'][axis]+c['size'][axis]+delta[axis] for c in cubes)) for axis in range(3))

main_shell=g['carapace']['cubes'][0]
for name in ('beak','tail'):
 keys=gb[name]['position']
 assert keys.keys()==ga[name]['position'].keys()==gb['carapace']['position'].keys()
 for key in keys:
  shell=bounds('carapace',gb,key,main_shell)
  original=bounds(name,ga,key)
  held=bounds(name,gb,key)
  assert shell==((-6,6),(1,7),(-8,8))
  assert original[2][0]<shell[2][0] or original[2][1]>shell[2][1]
  for axis,((mn,mx),(lo,hi)) in enumerate(zip(held,shell)):
   margin=.5 if axis==2 else 0
   assert lo+margin<=mn<=mx<=hi-margin
 print(name,'old/new guard XYZ edges:',bounds(name,ga,'0.0'),bounds(name,gb,'0.0'))
print('PASS archived pre-immersion original guard protrusion, exact repair, old model/UV/PNG and idle/walk retained')

# #305 intentionally replaced the geometry, so use its actual multilayer shell
# rather than the old single-box dimensions. Prove continuous held containment:
# all relevant translations are constant throughout the loop, and each cuboid
# (split at the main roof if needed) has all eight vertices in one convex plate.
def active(p):return json.loads((root/(assets+p)).read_bytes())
g={p['name']:p for p in active('geo/rock_shell.geo.json')['minecraft:geometry'][0]['bones']}
an=active('animations/rock_shell.animation.json')['animations']
guard=an['guard']
assert guard['loop'] and guard['animation_length']==.6
assert 'root' not in guard['bones']
bones=('carapace','beak','tail','left_front','left_back','right_front','right_back')
assert all(g[n]['parent']=='root' and set(guard['bones'][n])=={'position'} for n in bones)
pos={}
for n in bones:
 track=guard['bones'][n]['position']
 assert min(map(float,track))==0 and max(map(float,track))==.6
 assert len({tuple(v) for v in track.values()})==1,n
 pos[n]=next(iter(track.values()))
 assert an['tuck']['bones'][n]['position']['0.4']==pos[n]
 assert an['rise']['bones'][n]['position']['0.0']==pos[n]
 assert an['tuck']['bones'][n]['position']['0.0']==[0,0,0]
 assert an['rise']['bones'][n]['position']['0.6']==[0,0,0]
assert an['tuck']['animation_length']==.4 and not an['tuck']['loop']
assert an['rise']['animation_length']==.6 and not an['rise']['loop']

shell=g['carapace']['cubes'];base=shell[0]
assert 'rotation' not in base
roof=base['origin'][1]+base['size'][1]
def inside(point,cube,order):
 pivot=cube.get('pivot',[0,0,0])
 q=[point[i]-pivot[i] for i in range(3)]
 for axis in order:
  angle=-math.radians(cube.get('rotation',[0,0,0])[axis])
  x,y=(axis+1)%3,(axis+2)%3
  q[x],q[y]=(math.cos(angle)*q[x]-math.sin(angle)*q[y],
             math.sin(angle)*q[x]+math.cos(angle)*q[y])
 return all(cube['origin'][i]-1e-8<=q[i]+pivot[i]<=cube['origin'][i]+cube['size'][i]+1e-8 for i in range(3))
for n in ('beak','tail'):
 protrudes=False; covered=0
 for c in g[n]['cubes']:
  assert 'rotation' not in c
  lo=[c['origin'][i]+pos[n][i]-pos['carapace'][i] for i in range(3)]
  hi=[lo[i]+c['size'][i] for i in range(3)]
  # Retain the original front/back half-unit clearance requirement.
  assert base['origin'][2]+.5<=lo[2]<=hi[2]<=base['origin'][2]+base['size'][2]-.5
  protrudes|=c['origin'][2]<base['origin'][2] or c['origin'][2]+c['size'][2]>base['origin'][2]+base['size'][2]
  below=(lo,[hi[0],min(hi[1],roof),hi[2]])
  above=([lo[0],max(lo[1],roof),lo[2]],hi)
  for low,high in (below,above):
   if low[1]>high[1]:continue
   corners=list(itertools.product(*zip(low,high)))
   # Both Euler conventions are tested, so the proof does not rely on choosing
   # an advantageous rotation order for the candidate upper plate.
   assert any(all(inside(p,plate,order) for p in corners for order in ((0,1,2),(2,1,0))) for plate in shell),(n,low,high)
   covered+=1
 assert protrudes,n
 print(n,'exact convex covered sub-boxes',covered)
source=(root/'src/main/java/dev/riftstrata/world/riftlife/RockShell.java').read_text()
assert 'guardTicks = 35' in source and 'recovery=75' in source and 'amount * .55F' in source
assert 'phaseAge>=8' in source and 'phaseAge>=12' in source
assert 'combat && guardTicks > 0' in source
print('PASS rebuilt extended head and tail both fully contained in actual layered rock at every held frame; exact tuck/rise continuity, original combat timing/mitigation constants retained; no gameplay or rendering claim')
