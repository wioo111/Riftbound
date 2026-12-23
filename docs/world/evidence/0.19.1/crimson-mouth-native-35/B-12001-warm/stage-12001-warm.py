from pathlib import Path
import sys,hashlib,json,gzip,shutil
d=Path(__file__).resolve().parent
source=Path('qa-wildlife-20261223/runtime-20261222-170530/Wild275Synthetic').resolve()
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
log=(source.parent/'native.log').read_text()
assert 'HermitObserver[embedded] logged in' in log and 'All dimensions are saved' in log
assert len(list((source/'playerdata').glob('*.dat')))==1
assert sha(source/'level.dat')=='cd350f0a7865dd9561c0f08909dd4d0bc66ad6bb5025014578882a1d1da306d5'
sys.argv[1:]=[str(source)]
exec(Path('close-crafts/rechart-natural/read_map_persistence.py').read_text().split("d=root/'data")[0])
assert NBT(gzip.decompress((source/'level.dat').read_bytes())).root()['Data']['WorldGenSettings']['seed']==12001
f=source/'data/chunks.dat'
assert not f.exists() or not NBT(gzip.decompress(f.read_bytes())).root()['data'].get('Forced',[])
for x in range(-36,-27):
 for z in range(-1,8):
  f=source/'region'/f'r.{x>>5}.{z>>5}.mca'
  if f.exists():
   with f.open('rb') as stream:
    stream.seek(4*((x&31)+32*(z&31)))
    assert stream.read(3)==b'\0'*3,(x,z)
def manifest(t):
 for p in t.rglob('*'):assert not p.is_symlink()
 return {p.relative_to(t).as_posix():sha(p) for p in t.rglob('*') if p.is_file() and p.name!='session.lock'}
m=manifest(source)
a=d/'stages/B-12001';r=d/'stages/B-12001-warm'
assert not (a/'native.log').exists() and not r.exists()
old=json.loads((a/'input.json').read_bytes())
assert sha(a/'mods/Riftstrata.jar')==old['jar']=='4c915771b22febfd9cce514f9e4bc3f5feb450c487e38895aba3e424b98ac0af'
r.mkdir();(r/'libraries').symlink_to((a/'libraries').resolve(),target_is_directory=True)
for item in ('mods','config'):shutil.copytree(a/item,r/item)
shutil.copyfile(a/'eula.txt',r/'eula.txt')
props=dict(old['settings'],**{'server-port':'25949'})
(r/'server.properties').write_text(''.join(f'{k}={v}\n' for k,v in props.items()))
copy=r/props['level-name'];shutil.copytree(source,copy,ignore=shutil.ignore_patterns('session.lock'))
assert manifest(copy)==manifest(source)==m
old.update(fresh=False,settings=props,startup_only_source_sealed=str(source),manifest=m,target_window_empty_81=True,source_observer_only=True)
(r/'input.json').write_text(json.dumps(old,indent=2)+'\n')
print(r,'source files',len(m),'target region records',0)
