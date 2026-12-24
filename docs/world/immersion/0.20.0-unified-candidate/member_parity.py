"""Fail-closed exact non-directory member parity with actual independently tested overlays."""
import argparse,hashlib,json
from pathlib import Path
from zipfile import ZipFile
BASE=Path('/tmp/rift-final-c5499ad7-build/riftstrata-0.20.0-complete.jar')
BASE_SHA='15cf3586b0dfc9939f95ceeb41491368af39c9286107a6282290501cd55f541c'
FIRST=Path('/tmp/rift271-firsttrail-veto/PRIVATE-271-B-complete.jar')
FIRST_SHA='775c2508dcc27d019680bc04596f13844e4095b2c127826d4ba0c3363d6eef58'
F='dev/riftstrata/world/longnight/'
H='dev/riftstrata/world/landforms/'
FIRST_EXPECTED={F+'FirstTrail.class',F+'FirstTrail$SiteClue.class'}
HYDRO_CHANGED={H+'HydrothermalSeep.class',H+'HydrothermalSeep$1.class'}
HYDRO_ADDED={H+'CappedThermalVentPlan'+suffix+'.class' for suffix in ('','$Bed','$Cell','$Material','$Test')}
def read(p,sha):
 assert hashlib.sha256(p.read_bytes()).hexdigest()==sha,(p,'SHA')
 with ZipFile(p) as z:
  assert z.testzip() is None and len(z.namelist())==len(set(z.namelist())),p
  return {n:hashlib.sha256(z.read(n)).hexdigest() for n in z.namelist() if not n.endswith('/')}
def delta(a,b):
 removed=a.keys()-b.keys();added=b.keys()-a.keys();changed={n for n in a.keys()&b.keys() if a[n]!=b[n]}
 return removed,added,changed
p=argparse.ArgumentParser()
p.add_argument('final',type=Path);p.add_argument('final_sha')
p.add_argument('hydro',type=Path);p.add_argument('hydro_sha')
a=p.parse_args()
base=read(BASE,BASE_SHA);first=read(FIRST,FIRST_SHA);hydro=read(a.hydro,a.hydro_sha);final=read(a.final,a.final_sha)
r,added,c=delta(base,first)
assert not r and not added and c==FIRST_EXPECTED,(r,added,c)
r,added,c=delta(base,hydro)
assert not r and added==HYDRO_ADDED and (c==HYDRO_CHANGED or c==HYDRO_CHANGED|FIRST_EXPECTED),(r,added,c)
assert all(hydro[n]==first[n] for n in FIRST_EXPECTED if n in c),'combined hydro overlay contains different FirstTrail bytes'
expected=base|{n:first[n] for n in FIRST_EXPECTED}|{n:hydro[n] for n in HYDRO_CHANGED|HYDRO_ADDED}
r,added,c=delta(expected,final)
assert not r and not added and not c,{'missing':sorted(r),'extra':sorted(added),'different':sorted(c)}
print(json.dumps(dict(passed=True,baseline_sha=BASE_SHA,firsttrail_sha=FIRST_SHA,hydro_sha=a.hydro_sha,final_sha=a.final_sha,final_members=len(final),changed_members=sorted(FIRST_EXPECTED|HYDRO_CHANGED),new_members=sorted(HYDRO_ADDED),all_expected_bytes_equal=True),indent=2))
