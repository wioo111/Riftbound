from pathlib import Path
import sys,json,gzip,hashlib
sys.path.insert(0,str(Path.cwd()/'qa-repo/tools/fixtures/far_rift_life'))
from collect_saved_population import nbt_lite
D=Path(sys.argv[1]);uid='bdc15b0c-f947-3675-8118-4e2000a91d66'
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def actor(w):return nbt_lite(gzip.decompress((w/'playerdata'/f'{uid}.dat').read_bytes()))
def count(a,id):return sum(i['Count'] for i in a['Inventory'] if i['id']==id)
def tree(w):return {f.relative_to(w).as_posix():sha(f) for f in w.rglob('*') if f.is_file() and f.name!='session.lock'}
out={}
for arm in ['warm','cold']:
 r=D/arm;w=r/'Growth34Synthetic';rec=json.loads((r/'terminal.json').read_text())
 assert rec['passed'] and rec['exit']==0 and rec['eof'] and rec['dimensions']==4 and rec['source_untouched'] and not rec['forced'] and rec['world_after']==tree(w) and rec['raw_sha']==sha(r/'native.log')
 a=actor(w);g=a['ForgeCaps']['riftstrata:player_progression']
 assert (g['lifeCrystals'],g['manaCrystals'])==(10,9)
 assert count(a,'riftstrata:life_crystal')==count(a,'riftstrata:mana_crystal')==count(a,'riftstrata:starlight_staff')==1
 assert next(i['tag']['Damage'] for i in a['Inventory'] if i['id']=='riftstrata:starlight_staff')==16
 attr=next(i for i in a['Attributes'] if i['Name']=='minecraft:generic.max_health')
 mods=[m for m in attr['Modifiers'] if m['Name']=='Riftstrata life crystals']
 assert len(mods)==1 and mods[0]['Amount']==20
 if arm=='warm':assert g['currentMana']==8
 assert 'GROWTH34_END PASS_'+arm.upper() in (r/'native.log').read_text()
 out[arm]={'raw':rec['raw_sha'],'shaPlayer':sha(w/'playerdata'/f'{uid}.dat'),'growth':g,'health':a['Health'],'derivedModifier':mods[0],'crystalExtras':[1,1],'staffDamage':16}
print(json.dumps(out,indent=2))
