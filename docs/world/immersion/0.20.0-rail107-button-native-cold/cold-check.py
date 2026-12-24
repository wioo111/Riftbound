from pathlib import Path
import sys,json,gzip,hashlib,fcntl
sys.path.insert(0,'qa-repo/tools/fixtures/far_rift_life')
from collect_saved_population import nbt_lite,read_chunk,palette
D=Path(__file__).parent;arm='cold';R=D/arm;w=R/'RailButton107Synthetic';donor=Path('close-crafts/brush/run-brush-12001/CloseBrushSynthetic')
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def tree(w):return {str(f.relative_to(w)):sha(f) for f in w.rglob('*') if f.is_file() and f.name!='session.lock'}
def nb(p):return nbt_lite(gzip.decompress(p.read_bytes()))
def block(w,q):
 x,y,z=q;c=read_chunk(w/'region',x>>4,z>>4);assert c['Status']=='minecraft:full';s=next(a for a in c['sections'] if a['Y']==y//16);return palette(s['block_states'],(y%16)*256+(z%16)*16+x%16,4)
with (w/'session.lock').open('rb') as lock:
 fcntl.lockf(lock,fcntl.LOCK_SH|fcntl.LOCK_NB)
 t=json.loads((R/'terminal.json').read_bytes());assert t['passed'] and t['exit']==0 and t['eof'] and t['dimensions']==4 and tree(w)==t['world_after'] and sha(R/'native.log')==t['raw_sha']
 h=hashlib.sha256(json.dumps(tree(donor),sort_keys=True,separators=(',',':')).encode()).hexdigest();assert h=='2ee4ebbbd9a3d2921c60122c6945b33219dd2a18520f7c5a3c4b13efface944d'
 rails={str(x):block(w,(x,90,3063)) for x in range(2,23)}
 for x in range(2,23):
  b=rails[str(x)];props=b['Properties'];assert props['shape']=='east_west' and props['waterlogged']=='false'
  assert b['Name']==('minecraft:powered_rail' if x in (2,6,17,22) else 'minecraft:rail')
  if x in (2,6,17,22):assert props['powered']==('true' if x in (6,17) else 'false')
 buttons={str(q):block(w,q) for q in ((2,90,3064),(22,90,3064),(4,90,3065))}
 assert all(b['Name']=='minecraft:stone_button' and b['Properties']['powered']=='false' for b in buttons.values())
 assert block(w,(11,90,3062))['Name']=='minecraft:redstone_torch' and block(w,(11,90,3062))['Properties']['lit']=='true'
 assert block(w,(11,91,3062))['Name']=='minecraft:redstone_lamp' and block(w,(11,91,3062))['Properties']['lit']=='true'
 a=nb(w/'playerdata/c1bb63c9-42eb-45cc-8a3e-41670aaea107.dat');assert a['Health']>=9 and a['Dimension']=='minecraft:overworld'
 assert any(i['id']=='minecraft:iron_pickaxe' and i.get('tag',{}).get('Damage',0)>0 for i in a['Inventory'])
 for dim in ('','DIM-1','DIM1','dimensions/riftstrata/far_rift'):
  q=w/dim/'data/chunks.dat';assert not q.exists() or not nb(q)['data'].get('Forced',[])
 prev=Path('/tmp/rift107-button-echo-r2/B'); prior=nb(prev/'RailButton107Synthetic/playerdata/c1bb63c9-42eb-45cc-8a3e-41670aaea107.dat'); warm=json.loads((prev/'terminal.json').read_text());assert tree(prev/'RailButton107Synthetic')==warm['world_after'] and sha(prev/'native.log')==warm['raw_sha']=='4ced63b150ac3ae36659d82e529ed6f7ef29f67fb2787358392f779f4fac1ec1'
 assert a['Inventory']==prior['Inventory'] and a['UUID']==prior['UUID'] and all(abs(x-y)<.06 for x,y in zip(a['Pos'],(3.5,90,3065.5)))
 proof={'sourceTree':h,'rawSha':t['raw_sha'],'arm':arm,'railStates':rails,'buttons':buttons,'player':{k:a[k] for k in ('UUID','Pos','Health','Inventory')},'forced':[]};(R/'independent-cold.json').write_text(json.dumps(proof,indent=2)+'\n');print(json.dumps(proof,indent=2))
