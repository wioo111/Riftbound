"""Verify only an exact finished arm; no Minecraft launch or edits."""
import gzip,json,re,sys,hashlib
from pathlib import Path
f=Path(__file__).resolve().parent;arm=sys.argv[1];assert arm in ('A','B')
run=f/('run-native-'+arm)
if len(sys.argv)>2:run=Path(sys.argv[2]).resolve()
r=json.loads((run/'receipt.json').read_text())
token='A_REPRODUCED' if arm=='A' else 'B_PASS'
assert r['arm']==arm and r['eof'] and r['exit']==0 and r['no_forceload'] and len(r['dimensions'])==4
assert any(token in line for line in r['experiments'])
ws=f.parents[2];world=run/'N3Stale271Synthetic';sys.argv=['parser',str(world)]
exec((ws/'qa-wildlife-20261223/read_all_wildlife_nbt.py').read_text().split('ids={')[0])
def common(anchor):
    def s(v,b):return v-(1<<b) if v&(1<<(b-1)) else v
    return (s((anchor>>38)&((1<<26)-1),26),s(anchor&4095,12),s((anchor>>12)&((1<<26)-1),26))
def read(p):return nbt(gzip.decompress(p.read_bytes()))
def block(x,y,z):
    c=chunk('region',x>>4,z>>4);assert c['Status']=='minecraft:full'
    st=next(s['block_states'] for s in c['sections'] if s['Y']==y>>4);p=st['palette']
    idx=(y&15)*256+(z&15)*16+(x&15);bits=max(4,(len(p)-1).bit_length()); n=64//bits
    return p[0 if len(p)==1 else (st['data'][idx//n]>>(idx%n*bits))&((1<<bits)-1)]['Name']
near=(137,98,-262);far=(128,98,-252);support=(137,97,-263)
assert block(*support)=='minecraft:air' and block(near[0],near[1]-1,near[2])=='minecraft:air'
assert block(near[0],near[1]+1,near[2])=='minecraft:air' # temporary blocker genuinely cleared
assert all(block(far[0],far[1]+dy,far[2])==('minecraft:ladder' if dy<0 else 'minecraft:air') for dy in range(-3,2))
directory=read(world/'data/riftstrata_wayfinding_directory.dat')['data']
anchors={common(e['Anchor']):e for e in directory['Entries'] if e['Target']=='riftstrata:corruption_ravine'}
assert not anchors[far]['Ruined'] and bool(anchors[near]['Ruined'])==(arm=='B')
assert (near in {common(e['Anchor']) for e in directory['Demolitions']})==(arm=='B')
actor=read(world/'playerdata/66e0cf94-7d87-4684-a87e-ebc920bb3271.dat')
count=next(x['Count'] for x in actor['Inventory'] if x['Slot']==0 and x['id']=='riftstrata:worm_food')
assert count==2
actions=[l for l in r['experiments'] if 'SUPPORT_UPDATE actionbar' in l or 'TEMPORARY_HEAD cue' in l]
assert len(actions)==2
print(json.dumps(dict(arm=arm,sourceJar=r['jar_sha'],exploded=False,actualNeighbourSupportRemoved=support,nearTopLadderGone=True,
    temporaryHeadCleared=True,farLaddersAndClearance=True,nearRetired=bool(anchors[near]['Ruined']),availableFarAnchor=far,
    actualActionBar=actions,wormFoodCount=count,normal_eof=True,zero_force=True,four_dimensions=True,
    directory_sha=hashlib.sha256((world/'data/riftstrata_wayfinding_directory.dat').read_bytes()).hexdigest()),indent=2))
