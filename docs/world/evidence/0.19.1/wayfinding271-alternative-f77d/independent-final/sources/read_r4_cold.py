"""Cold native A/B check, no game. Run only after that arm's complete EOF and JVM exit0."""
import gzip,json,re,sys,hashlib
from pathlib import Path
f=Path(__file__).resolve().parent;arm=sys.argv[1]
assert arm in ('A','B')
rootrun=Path(sys.argv[2]).resolve()
run=json.loads((rootrun/'receipt.json').read_text())
assert run['exit']==0 and run['eof'] and run['no_forceload'] and len(run['dimensions'])==4
ws=f.parents[2]; level=rootrun/'Alternate271Synthetic'
sys.argv=['parser',str(level)]
exec((ws/'qa-wildlife-20261223/read_all_wildlife_nbt.py').read_text().split('ids={')[0])
def read(p):return nbt(gzip.decompress(p.read_bytes()))
def pos(a):
 def s(v,b):return v-(1<<b) if v&(1<<(b-1)) else v
 return [s((a>>38)&((1<<26)-1),26),s(a&4095,12),s((a>>12)&((1<<26)-1),26)]
def block(x,y,z):
 c=chunk('region',x>>4,z>>4)
 assert c['Status']=='minecraft:full'
 st=next(r['block_states'] for r in c['sections'] if r['Y']==y>>4)
 p=st['palette']; i=(y&15)*256+(z&15)*16+(x&15);bits=max(4,(len(p)-1).bit_length()); n=64//bits
 return p[0 if len(p)==1 else (st['data'][i//n]>>((i%n)*bits))&((1<<bits)-1)]['Name']
d=read(level/'data/riftstrata_wayfinding_directory.dat')['data']
inv=read(level/'playerdata/1fbe64d2-a544-4800-a361-8851953171cc.dat')['Inventory']
anchors={tuple(pos(e['Anchor'])):e for e in d['Entries'] if e['Target']=='riftstrata:corruption_ravine'}
old=[1321,64,-1878]; near=[137,98,-262]; far=[128,98,-252]
assert anchors[tuple(near)]['Ruined'] and not anchors[tuple(far)]['Ruined']
assert block(near[0],near[1]-1,near[2])=='minecraft:air'
assert [block(far[0],far[1]-i,far[2]) for i in (1,2,3)]==['minecraft:ladder']*3
assert all(block(far[0],far[1]+i,far[2])=='minecraft:air' for i in (0,1))
assert any(pos(e['Anchor'])==old for e in d['Demolitions'])
original=next(e for e in inv if e['Slot']==0)
assert original['tag']['map']==2 and pos(original['tag']['RiftstrataWayfinding']['anchor'])==old
mode=run['mode']; map_positive=any('actual anchor=' in l for l in run['experiments'])
new=None; scaled_old=None
if mode=='menu' and map_positive:
    inventory_map=next(e for e in inv if e['Slot']==3)
    tag=inventory_map['tag']; new=tag['map']
    [[scaled_old,mapping]]=[(int(k),v) for k,v in d['Recharts'].items() if v['tag']==tag]
    assert new not in (2,scaled_old)
    assert read(level/f'data/map_{scaled_old}.dat')['data']['scale']==3
    assert pos(tag['RiftstrataWayfinding']['anchor'])==far and tag['RiftstrataWayfinding']['dimension']=='minecraft:overworld'
    m=read(level/f'data/map_{new}.dat')['data']; assert m['dimension']=='minecraft:overworld'
print(json.dumps(dict(arm=arm,mode=mode,opening=run['jar_sha'],known_far_anchor=far,old_map=2,scaled_old=scaled_old,
    cold_replacement=new,near_ladder_gone=True,far_native_ladders=3,far_clearance=2,no_force=True,normal_eof=True,
    saved_directory_sha=hashlib.sha256((level/'data/riftstrata_wayfinding_directory.dat').read_bytes()).hexdigest()),indent=2))
