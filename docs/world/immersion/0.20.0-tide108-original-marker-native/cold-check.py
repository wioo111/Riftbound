import sys,json,gzip,hashlib
from pathlib import Path
sys.path.insert(0,'/workspace/scratch/8b668d397669/qa-repo/tools/fixtures/far_rift_life')
from collect_saved_population import read_chunk,palette,nbt_lite
root=Path(sys.argv[1]);a=Path('/tmp/rift67-fish/r5-0a8/native-A/TidalFish67Synthetic');b=root/'TidalFish67Synthetic';H=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
r=json.loads((root/'marker.receipt.json').read_text());assert r['clean'] and r['no_force'] and r['exit']==0 and 'TIDE108_NATIVE RESULT PASS' in r['result'];assert H(root/'marker.raw.log')==r['raw_sha']
def tree(p):
 files=[q for q in sorted(p.rglob('*')) if q.is_file() and q.name!='session.lock'];return {q.relative_to(p).as_posix():H(q) for q in files}
warm=json.loads((a.parent/'terminal.json').read_text());assert tree(a)==warm['final_world'] and H(a.parent/'native.log')==warm['raw_sha']
def typed(w,x,y,z):
 c=read_chunk(w/'region',x//16,z//16);assert c and c['Status'].endswith('full');s=next(s for s in c['sections'] if s['Y']==y//16);return palette(s['block_states'],(y%16)*256+(z%16)*16+x%16,4)
coords={'marker':(370,28,-546),'gap':(370,28,-542),'core':(370,28,-544),'base':(370,27,-542)}
rows={k:{'before':typed(a,*c),'after':typed(b,*c)} for k,c in coords.items()}
assert rows['marker']['before']['Name']=='minecraft:prismarine' and rows['marker']['after']['Name']!='minecraft:prismarine'
for k in ('gap','core','base'):assert rows[k]['before']==rows[k]['after'],k
assert rows['gap']['after']['Name']=='minecraft:prismarine' and rows['core']['after']['Name']=='minecraft:conduit'
def read(p):return nbt_lite(gzip.decompress(p.read_bytes()))
prior=read(a/'data/riftstrata_tidal_echo.dat')['data']['Cores'];after=read(b/'data/riftstrata_tidal_echo.dat')['data']['Cores'];assert any(q['Pos']==101979701248028 and q['Gap']==101979701256220 and q['Expiry']==2680 for q in prior) and all(q['Pos']!=101979701248028 or q['Gap']!=101979701256220 for q in after)
for d in (a,b):
 t=d/'data/chunks.dat'
 if t.exists():assert not read(t)['data'].get('Forced',[])
uid='67000000-0000-4000-8000-000000000067';p=read(b/'playerdata'/f'{uid}.dat');assert p['Health']==20 and p['playerGameType']==0 and sum((x-y)**2 for x,y in zip(p['Pos'],[370.5,27,-544.5]))<.04 and p['Air']>0
assert any(i['id']=='minecraft:glass_bottle' and i['Count']==1 for i in p['Inventory'])
print(json.dumps({'raw':r['raw_sha'],'actualMarkerStates':rows,'ledgerBefore':prior,'ledgerAfter':after,'sameActor':uid,'pos':p['Pos'],'health':p['Health'],'air':p['Air'],'inventory':p['Inventory'],'donorManifestExact':True,'no_force':True,'note':'actual vanilla active state at production poll is warm-only; cold state verifies original marker and repair separation, not BE activity without native time'},indent=2))
