from pathlib import Path
import json,hashlib,shutil,sys,gzip
d=Path(__file__).resolve().parent;w=Path.cwd()
warm=Path('/tmp/rift35-crimson-mouth/exact-a895/stages/B-12001-R2-warm')
terminal=json.loads((warm/'terminal.json').read_bytes())
assert terminal['query_clear'] and terminal['exit']==0 and terminal['eof'] and not terminal['forced'] and len(terminal['four_saves'])==4
assert terminal['raw_sha']=='e2c859381a5241b7901d790148ff719c632c4af16549a1d880d0c4e724f20a60'
original=warm/'CrimsonMouth35Synthetic'
assert len(list((original/'playerdata').glob('*.dat')))==1
assert next((original/'playerdata').glob('*.dat')).stem=='6b458fee-ded2-4a59-80be-c3617df4e275'
sys.argv[1:]=[str(original)]
exec((w/'close-crafts/rechart-natural/read_map_persistence.py').read_text().split("d=root/'data")[0])
assert sha(original/'level.dat')=='f2edbcaea4f32d4b7321cf8f30433a6b4e143736a7eee0da7f7a594c4027a8ca'
assert not NBT(gzip.decompress((original/'data/chunks.dat').read_bytes())).root()['data'].get('Forced',[])
def manifest(t):
 for f in t.rglob('*'):assert not f.is_symlink()
 return {p.relative_to(t).as_posix():sha(p) for p in t.rglob('*') if p.is_file() and p.name!='session.lock'}
m=manifest(original)
P=w/'qa-integrated-20261223/offline-2767b1f8-full/riftstrata-0.19.1-candidate-complete.jar'
assert sha(P)=='12042c9763970c7010fe7d2fe923329f1ea45f0f7e8703c567d734a3ce7c749b'
obs=d/'walk-build/Observer.jar'; assert obs.is_file()
for arm,port in (('A-intact','25732'),('B-mined','25732')):
 r=d/'stages'/arm
 r.mkdir(parents=True);(r/'mods').mkdir();(r/'config').mkdir()
 (r/'libraries').symlink_to((warm/'libraries').resolve(),target_is_directory=True)
 shutil.copyfile(warm/'eula.txt',r/'eula.txt')
 shutil.copyfile(P,r/'mods/Riftstrata.jar');shutil.copyfile(obs,r/'mods/Observer.jar')
 props=dict(terminal['settings'],**{'server-port':port,'level-name':'CrimsonBranch20Synthetic'})
 cp=r/props['level-name'];shutil.copytree(original,cp,ignore=shutil.ignore_patterns('session.lock'))
 assert manifest(cp)==manifest(original)==m
 (r/'config/fml.toml').write_text('versionCheck=false\n')
 (r/'server.properties').write_text(''.join(f'{k}={v}\n' for k,v in props.items()))
 info={k:terminal[k] for k in ('seed','root')}
 info.update(arm=arm,jar=sha(P),observer=sha(obs),settings=props,manifest=m,fresh=False,startup_only_source_sealed=str(original))
 (r/'input.json').write_text(json.dumps(info,indent=2)+'\n');print(arm,port,sha(P),sha(obs),flush=True)
