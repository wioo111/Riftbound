"""Verify persistence of the production directory witness after Forge stopped."""
import gzip,sys,json
from pathlib import Path
sys.path.insert(0,'/workspace/scratch/8b668d397669/qa-repo/tools/fixtures/far_rift_life')
from collect_saved_population import nbt_lite
base=Path(sys.argv[1]); expectation=sys.argv[2]=='B'
p=base/'data'/'riftstrata_wayfinding_directory.dat'
if p.exists(): data=nbt_lite(gzip.decompress(p.read_bytes()))['data']
else:data={}
matches=[e for e in data.get('Entries',[]) if e['Target']=='riftstrata:crystal_cavern']
if expectation:
 assert len(matches)==1,matches
 row=matches[0]
 x,y,z={12001:(-92,-28,247),2029:(148,-32,135)}[int(sys.argv[3])]
 packed=(x&0x3ffffff)<<38 | (z&0x3ffffff)<<12 | (y&0xfff)
 if packed>=2**63: packed-=2**64
 assert row['Anchor']==packed and row['Evidence']=='verified_crystal_mouth' and not row.get('Ruined'),row
else:assert not matches,matches
ticket=base/'data'/'chunks.dat'
assert not ticket.exists() or not nbt_lite(gzip.decompress(ticket.read_bytes()))['data'].get('Forced',[])
print(json.dumps({'expectation':expectation,'cold_directory_matches':matches,'forced_chunks':0},indent=2))
