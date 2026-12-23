from pathlib import Path
import hashlib,json,sys,shutil,zipfile
w=Path.cwd(); d=Path(__file__).resolve().parent
port=int(sys.argv[1]); obs=Path(sys.argv[2]).resolve(strict=True); assert 1024<=port<=65535
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
stock=(w/'qa-integrated-20261223/offline-f9425a10-full/riftstrata-0.19.1-candidate-complete.jar').resolve(strict=True)
assert sha(stock)=='7f941ac9f1a79910f5a7f04822ba8858ac601f226b0353c4cf74e17bd60aaa28'
with zipfile.ZipFile(obs) as z:
 assert z.testzip() is None and 'privateqa/loot260/FourCache260.class' in z.namelist()
 assert all(not k.endswith('.class') or k.startswith('privateqa/loot260/FourCache260') for k in z.namelist())
 assert b'fourcache260qa' in z.read('META-INF/mods.toml')
r=d/'loot-native-7f94-altar2029';r.mkdir();(r/'mods').mkdir();(r/'config').mkdir()
(r/'libraries').symlink_to((w/'qa-common/forge-server/libraries').resolve(strict=True),target_is_directory=True)
shutil.copyfile(stock,r/'mods/Riftstrata.jar');shutil.copyfile(obs,r/'mods/Observer.jar')
props={'server-ip':'127.0.0.1','server-port':str(port),'online-mode':'true','enable-rcon':'false','enable-query':'false','level-name':'Altar260Synthetic','level-seed':'2029','difficulty':'normal','view-distance':'3','simulation-distance':'3'}
(r/'server.properties').write_text(''.join(f'{k}={v}\n' for k,v in props.items()))
(r/'eula.txt').write_bytes((w/'qa-railcurrent/run/eula.txt').read_bytes()); (r/'config/fml.toml').write_text('versionCheck=false\n')

assert not (r/props['level-name']).exists()
with zipfile.ZipFile(stock) as z:
 import gzip
 for i in (0,1):
  assert gzip.decompress(z.read(f'data/riftstrata/structures/ancient/expansion_corrupt_altar_{i}.nbt')).count(b'riftstrata:chests/wilderness/altar')==1
 table=json.loads(z.read('data/riftstrata/loot_tables/chests/wilderness/altar.json'))
 assert table['pools'][0]['entries']==[{'type':'minecraft:loot_table','name':'minecraft:chests/ruined_portal'}]
(r/'input.json').write_text(json.dumps(dict(arm=r.name,seed=2029,root=[65,609],jar=sha(stock),observer=sha(obs),settings=props,manifest={},fresh=True,startup_only_source_sealed=None),indent=2)+'\n')
print(r,sha(stock),sha(obs))
