"""Clones only our own exact same-B clean boot snapshot, without deleting/touching region records."""
import pathlib,sys,shutil,json,hashlib,gzip
d=pathlib.Path(__file__).resolve().parent;old=d/'stages/B-12001-R2-warm'
terminal=json.loads((old/'terminal.json').read_bytes())
assert terminal['exit']==0 and terminal['eof'] and not terminal['forced'] and terminal['query_clear']  and len(terminal['four_saves'])==4
world=old/terminal['settings']['level-name']
# The only existing player record is the source's documented synthetic HermitObserver.
player_files=list((world/'playerdata').glob('*.dat'))
assert len(player_files)==1
prior=pathlib.Path(terminal['startup_only_source_sealed'])/'playerdata'/player_files[0].name
assert prior.is_file() and prior.read_bytes()==player_files[0].read_bytes()
assert 'HermitObserver[embedded] logged in' in (prior.parent.parent.parent/'native.log').read_text()
assert player_files[0].stem!='35000000-0000-4000-8000-000000012001' 
def manifest(t):
    for f in t.rglob('*'):assert not f.is_symlink(),f
    return {p.relative_to(t).as_posix():hashlib.sha256(p.read_bytes()).hexdigest() for p in t.rglob('*') if p.is_file() and p.name!='session.lock'}
sys.argv[1:]=[str(world)]
exec(pathlib.Path('close-crafts/rechart-natural/read_map_persistence.py').read_text().split("d=root/'data")[0])
cx,cz=terminal['root'];found=[]
assert (cx,cz)==(-32,3) and terminal['seed']==12001
old_chunks=world/'data/chunks.dat'
tickets=NBT(gzip.decompress(old_chunks.read_bytes())).root()['data'].get('Forced',[])
assert not tickets,tickets
native=load('region',cx,cz)
assert native['Status']=='minecraft:full'
assert any(p['pool_element']['location']=='riftstrata:world/corruption/mouth_6' and p['BB']==[-527,75,43,-525,83,45] for p in native['structures']['starts']['riftstrata:crimson_nest']['Children'])
assert NBT(gzip.decompress((world/'level.dat').read_bytes())).root()['Data']['WorldGenSettings']['seed']==12001
m=manifest(world)
stage=d/'stages/B-12001-R2-walk'; assert not stage.exists()
stage.mkdir()
for item in ('mods','config'):shutil.copytree(old/item,stage/item)
observer=d/'walk-12001-r2/walk-build/Observer.jar';shutil.copyfile(observer,stage/'mods/Observer.jar')
(stage/'libraries').symlink_to((old/'libraries').resolve(),target_is_directory=True)
shutil.copyfile(old/'eula.txt',stage/'eula.txt')
props=dict(terminal['settings'],**{'server-port':'25951'})
(stage/'server.properties').write_text(''.join(f'{k}={v}\n' for k,v in props.items()))
copy=stage/world.name
shutil.copytree(world,copy,ignore=shutil.ignore_patterns('session.lock'))
assert manifest(copy)==manifest(world)==m
source={k:terminal[k] for k in ('arm','jar','seed','root','settings','sidecars')}
source.update(fresh=False,settings=props,startup_only_source_sealed=str(world),manifest=m,expected_ticket_count=0,observer=hashlib.sha256(observer.read_bytes()).hexdigest())
(stage/'input.json').write_text(json.dumps(source,indent=2)+'\n')
print(stage,len(m),found)
