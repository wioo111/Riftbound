import pathlib,sys,hashlib,shutil,json,gzip
d=pathlib.Path(__file__).resolve().parent
w=pathlib.Path.cwd()
build=json.loads((d/'build/receipt.json').read_bytes())
cand=d/'build/CrimsonCue20-B-PRIVATE.jar'
qa=d/'build/Observer.jar'
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
def manifest(source):
 assert not any(p.is_symlink() for p in source.rglob('*'))
 return {p.relative_to(source).as_posix():sha(p) for p in source.rglob('*') if p.is_file() and p.name!='session.lock'}
assert sha(cand)==build['b'] and sha(qa)==build['observer']
decoder=(w/'close-crafts/rechart-natural/read_map_persistence.py').read_text().split("d=root/'data")[0]
for arm,source,want,port in (
 ('A-old-full',w/'qa-surface61-1229/native-A/Surface61Synthetic','9550b70b5dc82c6cf0e241d7c59024ee6848cd889331d7661b0e9254e6f481a4',25956),
 ('B-new-mouth',pathlib.Path('/tmp/rift35-crimson-mouth/exact-a895/stages/B-12001-R2-warm/CrimsonMouth35Synthetic'),'f2edbcaea4f32d4b7321cf8f30433a6b4e143736a7eee0da7f7a594c4027a8ca',25957)):
 assert sha(source/'level.dat')==want
 assert [x.stem for x in (source/'playerdata').glob('*.dat')]==['6b458fee-ded2-4a59-80be-c3617df4e275']
 d0={};sys.argv[1:]=[str(source)];exec(decoder,d0)
 nbt=d0['NBT']; chunks=source/'data/chunks.dat'
 assert not chunks.exists() or not nbt(gzip.decompress(chunks.read_bytes())).root()['data'].get('Forced',[])
 c=d0['load']('region',-32,3)
 assert c['Status']=='minecraft:full'
 p=c['structures']['starts']['riftstrata:crimson_nest']['Children']
 assert p[0]['rotation']=='CLOCKWISE_180' and p[0]['pool_element']['location']=='riftstrata:world/corruption/nest_deep_1'
 assert len(p)==(1 if arm=='A-old-full' else 2)
 m=manifest(source);r=d/'stages'/arm;r.mkdir(parents=True);(r/'mods').mkdir();(r/'config').mkdir()
 libs=pathlib.Path('/tmp/rift35-crimson-mouth/exact-a895/stages/B-12001-R2-warm/libraries')
 (r/'libraries').symlink_to(libs.resolve(),target_is_directory=True)
 shutil.copyfile(w/'qa-railcurrent/run/eula.txt',r/'eula.txt')
 shutil.copyfile(cand,r/'mods/Riftstrata.jar');shutil.copyfile(qa,r/'mods/Observer.jar')
 settings={'server-ip':'127.0.0.1','server-port':str(port),'online-mode':'true','enable-rcon':'false','enable-query':'false','level-name':'CrimsonCue20Synthetic','level-seed':'12001','difficulty':'normal','view-distance':'3','simulation-distance':'3'}
 (r/'server.properties').write_text(''.join(f'{k}={v}\n' for k,v in settings.items()));(r/'config/fml.toml').write_text('versionCheck=false\n')
 copy=r/settings['level-name'];shutil.copytree(source,copy,ignore=shutil.ignore_patterns('session.lock'))
 assert manifest(copy)==manifest(source)==m
 info=dict(arm=arm,seed=12001,jar=sha(cand),observer=sha(qa),fresh=False,startup_only_source_sealed=str(source),settings=settings,manifest=m,expected_original_children=len(p))
 (r/'input.json').write_text(json.dumps(info,indent=2)+'\n')
 print(r,len(m),flush=True)
