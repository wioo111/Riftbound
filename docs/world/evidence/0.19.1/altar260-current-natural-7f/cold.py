import gzip,hashlib,json,re,sys
from pathlib import Path
D=Path(__file__).resolve().parent
r=D/'loot-native-7f94-altar2029'; w=r/'Altar260Synthetic'
t=json.loads((r/'terminal.json').read_bytes())
sha=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
assert t['fresh'] and t['walk'] and t['exit']==0 and t['eof'] and not t['forced'] and len(t['four_saves'])==4
assert not t['added'] and not t['removed'] and sha(r/'native.log')==t['raw_sha']
assert t['jar']==sha(r/'mods/Riftstrata.jar')=='7f941ac9f1a79910f5a7f04822ba8858ac601f226b0353c4cf74e17bd60aaa28'
sys.argv[1:]=[str(w)]
exec('\n'.join(Path('close-crafts/rechart-natural/read_map_persistence.py').read_text().splitlines()[:29]),g:={})
nb=lambda p:g['NBT'](gzip.decompress(p.read_bytes())).root()
assert nb(w/'level.dat')['Data']['WorldGenSettings']['seed']==2029
assert not (w/'data/chunks.dat').exists() or not nb(w/'data/chunks.dat')['data'].get('Forced',[])
root=g['load']('region',65,609)
assert root['Status']=='minecraft:full'
start=root['structures']['starts']['riftstrata:expansion_corrupt_altar']; assert start['id']=='riftstrata:expansion_corrupt_altar'
pieces=start['Children']
assert len(pieces)==1 and pieces[0]['rotation']=='NONE' and 'expansion_corrupt_altar_1' in str(pieces[0])
x,y,z=1038,57,9771
cell=g['load']('region',x>>4,z>>4); assert cell['Status']=='minecraft:full'
q,=[v for v in cell['block_entities'] if (v['x'],v['y'],v['z'])==(x,y,z)]
assert q['id']=='minecraft:barrel' and not q.get('Items') and 'LootTable' not in q
lines=(r/'native.log').read_text().splitlines()
roll,=[l for l in lines if l.startswith('FOURCACHE260_LOOT altar ')]
assert 'table=riftstrata:chests/wilderness/altar' in roll and 'originalOpenOnce=true' in roll
empty,=[l for l in lines if l.startswith('FOURCACHE260_REOPEN_EMPTY altar ')]
items=re.findall(r'Count:(\d+)b,id:"([^"]+)"',roll)
assert any(k.startswith('minecraft:') for _,k in items)
who='26000000-0000-4000-8000-000000002029'; p=w/'playerdata'/f'{who}.dat'; n=nb(p)
assert n['Pos']==[1039.5,57.,9772.5] and n['Health']>=9
for k in set(k for _,k in items)-{'minecraft:bread','minecraft:iron_sword','minecraft:shield'}:
 assert sum(s['Count'] for s in n['Inventory'] if s['id']==k)>=sum(int(i) for i,id_ in items if id_==k)
print(json.dumps(dict(actual_seed=2029,native_root=[65,609],piece=pieces[0],raw=t['raw_sha'],jar=t['jar'],actor_sha=sha(p),position=n['Pos'],health=n['Health'],native_roll=roll,empty_reopen=empty,cold_barrel=q,inventory=n['Inventory'],four_saves=t['four_saves'],forced=[]),indent=2))
