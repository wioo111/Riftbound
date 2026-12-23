from pathlib import Path
from collections import Counter
import gzip,json,hashlib,sys,re
D=Path(__file__).resolve().parent
r=D/'loot-native-7f94-minus50119'; w=r/'ThreeCache260Synthetic'
t=json.loads((r/'terminal.json').read_text()); m=json.loads((D/'seed-minus50119-routes.json').read_text())
sha=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
assert t['walk'] and t['exit']==0 and t['eof'] and not t['forced'] and t['source_unchanged'] and len(t['four_saves'])==4
assert t['jar']=='7f941ac9f1a79910f5a7f04822ba8858ac601f226b0353c4cf74e17bd60aaa28'
assert sha(r/'native.log')==t['raw_sha']
sys.argv[1:]=[str(w)]
exec('\n'.join(Path('close-crafts/rechart-natural/read_map_persistence.py').read_text().splitlines()[:29]),g:={})
nb=lambda p:g['NBT'](gzip.decompress(p.read_bytes())).root()
assert not (w/'data/chunks.dat').exists() or not nb(w/'data/chunks.dat')['data'].get('Forced',[])
source=Path(t['startup_only_source_sealed'])
assert {p.relative_to(source).as_posix():sha(p) for p in source.rglob('*') if p.is_file() and p.name!='session.lock'}==m['manifest']==t['manifest']
lines=(r/'native.log').read_text().splitlines()
rolled={}
for name in ('tower','chapel','grave'):
 a=m['sites'][name]
 x,y,z=a['barrel']; c=g['load']('region',x>>4,z>>4);assert c['Status']=='minecraft:full'
 q=[v for v in c['block_entities'] if (v['x'],v['y'],v['z'])==(x,y,z)]
 assert len(q)==1 and q[0]['id']=='minecraft:barrel' and not q[0].get('Items') and 'LootTable' not in q[0]
 line,=[l for l in lines if l.startswith('FOURCACHE260_LOOT '+name+' ')]
 assert ' originalOpenOnce=true' in line
 assert any(x.startswith('FOURCACHE260_REOPEN_EMPTY '+name+' ') for x in lines)
 total=Counter()
 for qty,item in re.findall(r'Count:(\d+)b,id:"([^"]+)"',line):
  total[item]+=int(qty)
 rolled[name]={'at':[x,y,z],'full_empty_no_loot_table':True,'actual_native_rolls':dict(total),'target_found': ' found=true' in line}
who='26000000-0000-4000-8000-000000050119'; p=w/'playerdata'/f'{who}.dat'; n=nb(p)
final,=[l for l in lines if l.startswith('FOURCACHE260_PASS ')]
wanted=Counter()
for v in rolled.values():wanted.update({k:x for k,x in v['actual_native_rolls'].items() if k.startswith('riftstrata:')})
cold=Counter()
for item in n['Inventory']:
 if item['id'].startswith('riftstrata:'):cold[item['id']]+=item['Count']
assert cold==wanted and n['Pos']==[-369.5,77.0,1606.5] and n['Health']>=9
assert not any(l.startswith('FOURCACHE260_LOOT hunter ') for l in lines)
print(json.dumps(dict(seed=-50119,jar=t['jar'],observer=t['observer'],same_original_files=len(m['manifest']),raw=t['raw_sha'],native_actor=who,actor_sha=sha(p),position=n['Pos'],health=n['Health'],inventory=n['Inventory'],caches=rolled,four_saves=t['four_saves'],forced=[],native_pass=final),indent=2))
