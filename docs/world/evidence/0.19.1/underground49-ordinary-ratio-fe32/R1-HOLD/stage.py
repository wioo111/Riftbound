from pathlib import Path
import hashlib,json,sys,shutil,zipfile
w=Path.cwd(); d=Path(__file__).resolve().parent
port=int(sys.argv[1]); obs=Path(sys.argv[2]).resolve(strict=True); assert 1024<=port<=65535
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
stock=(w/'qa-integrated-20261223/offline-0f85153e-full/riftstrata-0.19.1-candidate-complete.jar').resolve(strict=True)
assert sha(stock)=='117b5eeb34689d492e7f57b8396a5c366e93b054daf5484b5d23a917dc12f372'
with zipfile.ZipFile(obs) as z:
 assert z.testzip() is None and 'privateqa/loot260/FourCache260.class' in z.namelist()
 assert all(not k.endswith('.class') or k.startswith('privateqa/loot260/FourCache260') for k in z.namelist())
 assert b'fourcache260qa' in z.read('META-INF/mods.toml')
r=d/'corrupt49-ratio';r.mkdir();(r/'mods').mkdir();(r/'config').mkdir()
(r/'libraries').symlink_to((w/'qa-common/forge-server/libraries').resolve(strict=True),target_is_directory=True)
shutil.copyfile(stock,r/'mods/Riftstrata.jar');shutil.copyfile(obs,r/'mods/Observer.jar')
props={'server-ip':'127.0.0.1','server-port':str(port),'online-mode':'true','enable-rcon':'false','enable-query':'false','level-name':'Corrupt49RatioSynthetic','level-seed':'948123','difficulty':'normal','view-distance':'3','simulation-distance':'3'}
(r/'server.properties').write_text(''.join(f'{k}={v}\n' for k,v in props.items()))
(r/'eula.txt').write_bytes((w/'qa-railcurrent/run/eula.txt').read_bytes()); (r/'config/fml.toml').write_text('versionCheck=false\n')

assert not (r/props['level-name']).exists()
src=w/'/tmp/rift35-corruption/resume/final-settle/native/CorruptionSeal35Synthetic'
manifest=lambda p:{f.relative_to(p).as_posix():sha(f) for f in p.rglob('*') if f.is_file() and f.name!='session.lock'}
assert manifest(src)==json.loads((d/'donor.json').read_text())
shutil.copytree(src,r/props['level-name'],ignore=shutil.ignore_patterns('session.lock'))
assert manifest(src)==manifest(r/props['level-name'])
(r/'input.json').write_text(json.dumps(dict(arm=r.name,seed=948123,root=[-19,-30],jar=sha(stock),observer=sha(obs),settings=props,manifest=manifest(src),fresh=False,startup_only_source_sealed=str(src)),indent=2)+'\n')
print(r,sha(stock),sha(obs))
