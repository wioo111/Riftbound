"""Independent native peaceful active-night continuation cold disk check."""
from pathlib import Path
import sys,json,hashlib,gzip,fcntl,re
sys.path.insert(0,'qa-repo/tools/fixtures/far_rift_life')
from collect_saved_population import nbt_lite
D=Path(__file__).parent;R=D/'peaceful';W=R/'ColdConflictNativeSynthetic'
source=Path('qa-events-20261223/r2-7504-native/controlled/acquire-B-short-day10/ColdConflictNativeSynthetic')
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def tree(p):return {str(f.relative_to(p)):sha(f) for f in p.rglob('*') if f.is_file() and f.name!='session.lock'}
def nb(p):return nbt_lite(gzip.decompress(p.read_bytes()))
with (W/'session.lock').open('rb') as lock:
 fcntl.lockf(lock,fcntl.LOCK_SH|fcntl.LOCK_NB)
 t=json.loads((R/'terminal.json').read_bytes());assert t['passed'] and t['exit']==0 and t['eof'] and t['dimensions']==4 and tree(W)==t['world_after'] and sha(R/'native.log')==t['raw_sha']
 orig=hashlib.sha256(json.dumps(tree(source),sort_keys=True,separators=(',',':')).encode()).hexdigest()
 assert orig=='91a000d6981f348b3dbcac22c1c8a66495ff06ef3d7b00e93aeea4e1fc50fdc3'
 l=nb(W/'level.dat')['Data'];b=nb(W/'data/riftstrata_blood_night.dat')['data'];a=nb(W/'playerdata/f9b9d491-4e60-423c-9611-000000000159.dat')
 assert l['Difficulty']==0 and l['GameRules']['doMobSpawning']=='true' and l['GameRules']['doDaylightCycle']=='true' and l['DayTime']-l['Time']==251300 and l['DayTime']>=253721 and l['DayTime']%24000<17500
 assert b['Next']==11 and b['Manual']==1 and b['Expires']==2 and b['BloodClockOffset']==251300 and a['ForgeData']['RiftstrataBloodNightSeen']==5 and a['ForgeData']['RiftstrataBloodNightSeenDay']==10
 assert a['Health']>=16 and a['Dimension']=='minecraft:overworld' and a['playerGameType']==0 and a['Inventory']==[{'Slot':a['SelectedItemSlot'],'id':'minecraft:clock','Count':1}]
 for dim in ('','DIM-1','DIM1','dimensions/riftstrata/far_rift'):
  q=W/dim/'data/chunks.dat';assert not q.exists() or not nb(q)['data'].get('Forced',[])
 proof={'sourceTree':orig,'rawSha':t['raw_sha'],'world':{k:l[k] for k in ('Time','DayTime','Difficulty')},'scheduler':b,'player':{k:a[k] for k in ('UUID','Dimension','Pos','Health','Inventory','ForgeData')},'forced':[]}
 (R/'independent-cold.json').write_text(json.dumps(proof,indent=2)+'\n');print(json.dumps(proof,indent=2))
