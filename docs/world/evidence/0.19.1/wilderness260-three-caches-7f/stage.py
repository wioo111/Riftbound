from pathlib import Path
import hashlib,json,sys,shutil,zipfile
w=Path.cwd(); d=Path(__file__).resolve().parent
port=int(sys.argv[1]); obs=Path(sys.argv[2]).resolve(strict=True); assert 1024<=port<=65535
raw=json.loads((d/'seed-minus50119-routes.json').read_text())
src=(w/raw['donor']).resolve(strict=True)
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def manifest(p):
 assert not any(f.is_symlink() for f in p.rglob('*'))
 return {f.relative_to(p).as_posix():sha(f) for f in p.rglob('*') if f.is_file() and f.name!='session.lock'}
assert manifest(src)==raw['manifest']
stock=(w/'qa-integrated-20261223/offline-f9425a10-full/riftstrata-0.19.1-candidate-complete.jar').resolve(strict=True)
assert sha(stock)=='7f941ac9f1a79910f5a7f04822ba8858ac601f226b0353c4cf74e17bd60aaa28'
with zipfile.ZipFile(obs) as z:
 assert z.testzip() is None and 'privateqa/loot260/FourCache260.class' in z.namelist()
 assert all(not k.endswith('.class') or k.startswith('privateqa/loot260/FourCache260') for k in z.namelist())
 assert b'fourcache260qa' in z.read('META-INF/mods.toml')
r=d/'loot-native-7f94-minus50119';r.mkdir();(r/'mods').mkdir();(r/'config').mkdir()
(r/'libraries').symlink_to((w/'qa-common/forge-server/libraries').resolve(strict=True),target_is_directory=True)
shutil.copyfile(stock,r/'mods/Riftstrata.jar');shutil.copyfile(obs,r/'mods/Observer.jar')
props={'server-ip':'127.0.0.1','server-port':str(port),'online-mode':'true','enable-rcon':'false','enable-query':'false','level-name':'ThreeCache260Synthetic','level-seed':'-50119','difficulty':'normal','view-distance':'3','simulation-distance':'3'}
(r/'server.properties').write_text(''.join(f'{k}={v}\n' for k,v in props.items()))
(r/'eula.txt').write_bytes((w/'qa-railcurrent/run/eula.txt').read_bytes()); (r/'config/fml.toml').write_text('versionCheck=false\n')
shutil.copytree(src,r/props['level-name'],ignore=shutil.ignore_patterns('session.lock'))
assert manifest(r/props['level-name'])==manifest(src)==raw['manifest']
(r/'input.json').write_text(json.dumps(dict(arm='loot-native-7f94-minus50119',seed=-50119,root=[-22,100],jar=sha(stock),observer=sha(obs),settings=props,manifest=raw['manifest'],fresh=False,startup_only_source_sealed=str(src)),indent=2)+'\n')
print(r,sha(stock),sha(obs),len(raw['manifest']))
