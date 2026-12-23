"""Static authored-pose containment, not transitions, rendered animation or gameplay proof."""
from pathlib import Path
import json,subprocess
root=Path(__file__).resolve().parents[1]
assets='src/main/resources/assets/riftstrata/'
baseline='db7fe7bea28f3ccd403c1b5a2ddb69a3ae6d91f52d4a8adbe1d535ef5a99c5fa'
historic_paths=subprocess.check_output(['git','ls-tree','-r','--name-only',baseline,'--','src/main/resources/assets'],cwd=root).decode().splitlines()
def old(p):
 matches=[path for path in historic_paths if path.endswith('/'+p)]
 assert len(matches)==1, (p,matches)
 return subprocess.check_output(['git','show',f'{baseline}:{matches[0]}'],cwd=root)
def now(p):return (root/(assets+p)).read_bytes()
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
print('PASS original guard protrusion; every new hold frame tucks both ends; original walk, idle, model, UV and PNG bytes retained')
