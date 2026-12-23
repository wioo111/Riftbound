from pathlib import Path
from datetime import datetime,timezone
import json,re,sys,hashlib
d=Path(__file__).resolve().parent;r=d.parent
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def read(arm):
 q=r/'qa-final-gui-prep'/('Run-Brain253-'+arm+'-470e')
 raw=q/'client-console.log'
 p=json.loads((q/'brain-prep.json').read_text())
 rows=[l for l in raw.read_text().splitlines() if l.startswith('BRAIN253_VIEW ')]
 eligible=[l for l in rows if 'phase=3 root=false echo_mask=2 geom_mask=2 loaded_mask=7 blocked_mask=0 eligible_phase=true' in l and 'dist=true' in l]
 stamp=lambda l:datetime.fromisoformat(re.search(r'wall=(\S+)',l)[1])
 records=[]
 for hit in eligible:
  ed=next(l for l in rows[rows.index(hit)+1:] if 'phase=4 ' in l)
  t,until=stamp(hit),stamp(ed)
  shots=[]
  for f in sorted([*(q/'screenshots').glob('nativewindup-*.png'),*(q/'instance/screenshots').glob('*.png')]):
   ts=datetime.fromtimestamp(f.stat().st_mtime,timezone.utc)
   if t <= ts < until:shots.append({'image':str(f.relative_to(r)),'time':ts.isoformat(),'sha256':sha(f)})
  assert ('render=true' if arm=='B' else 'render=false') in hit
  records.append((hit,ed,shots))
 hit,ed,shots=next(x for x in records if x[2])
 blocked=[l for l in rows if 'phase=3 root=false echo_mask=0 geom_mask=2 loaded_mask=7 blocked_mask=2 eligible_phase=true render=false dist=true' in l]
 phases={int(re.search(r'phase=(\d+)',l)[1]) for l in rows}
 assert 2 in phases and 4 in phases and 5 in phases
 return {'prep':p,'raw':str(raw.relative_to(r)),'raw_sha256':sha(raw),'first':hit,'next':ed,'frames_within_phase_wall_bounds':shots,
    'blocked_matching_controls':blocked,'other_attempts':len(records)-1,'all_dimensions_saved': 'All dimensions are saved' in raw.read_text(),
    'other_phase_root_absent_kept_false':any('phase=2 root=false echo_mask=0' in l and 'render=false' in l for l in rows)}
a,b=read('A'),read('B')
for k in ('base_sha','observer_sha','donor_tree','options_sha'):assert a['prep'][k]==b['prep'][k]
params=lambda s:re.search(r'camera=.*',s)[0]
assert params(a['first'])==params(b['first']),'Actual camera/entity fixture differs'
print(json.dumps({'A':a,'B':b,'matched_measured_scene':True,'note':'Wall metadata chooses candidate frames. Visual inspection required.'},indent=2))
