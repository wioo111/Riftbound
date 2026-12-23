from pathlib import Path
import hashlib,shutil,json,gzip,sys,struct,uuid,re
seed=int(sys.argv[1]);base=Path(sys.argv[2]).resolve();rawsha=sys.argv[3];assert base.parent==Path.cwd() and base.name.startswith(f'runtime-{seed}-');world=base/'Wild275Synthetic';out=Path('evidence-'+str(seed)+'-2d1551f1');assert not out.exists();sha=lambda p:hashlib.sha256(p.read_bytes()).hexdigest();raw=(base/'native.log').read_text();assert sha(base/'native.log')==rawsha and 'All dimensions are saved' in raw and 'COMPLETE_FOR_STOP' in raw
marks=[l for l in raw.splitlines() if 'ABYSS50_RELOAD' in l];result=next(l for l in marks if ' RESULT ' in l);ids=set(re.findall(r'INITIAL sameDisk uuid=([0-9a-f-]+)',raw));expected=len(ids)
playerid='26000000-0000-4000-8000-000000005050';sys.argv=[sys.argv[0],str(world)];ns={};exec(Path('../qa-wildlife-20261223/read_all_wildlife_nbt.py').read_text().split('\nids=')[0],ns);nbt=ns['nbt'];chunk=ns['chunk'];players=nbt(gzip.decompress((world/f'playerdata/{playerid}.dat').read_bytes()));found=[]
for file in sorted((world/'entities').glob('r.*.mca')):
 _,rx,rz,_=file.name.split('.');rx=int(rx);rz=int(rz)
 with file.open('rb') as f: table=f.read(4096)
 for i in range(1024):
  if not int.from_bytes(table[i*4:i*4+3],'big'):continue
  cx=(rx<<5)+(i&31);cz=(rz<<5)+(i>>5);data=chunk('entities',cx,cz)
  for e in (data or {}).get('Entities',[]):
   if 'UUID' not in e:continue
   u=str(uuid.UUID(bytes=struct.pack('>iiii',*e['UUID'])))
   if u in ids:found.append({'uuid':u,'id':e['id'],'pos':e.get('Pos'),'health':e.get('Health'),'persist':e.get('PersistenceRequired')})
files=[p for p in sorted(world.rglob('*')) if p.is_file() and p.name!='session.lock'];manifest=[{'path':p.relative_to(world).as_posix(),'sha256':sha(p),'bytes':p.stat().st_size} for p in files]
donor=Path('../qa-wildlife-20261223/runtime-20261222-'+('164833' if seed==948123 else '165133')+'/Wild275Synthetic');df=[p for p in sorted(donor.rglob('*')) if p.is_file() and p.name!='session.lock'];dt=hashlib.sha256(''.join(sha(p)+'  '+p.relative_to(donor).as_posix()+'\n' for p in df).encode()).hexdigest();assert dt==('77f883cd6743d54e8d6c035cab32cb9cfe99ac94f1964ee469eb801889b7ab2a' if seed==948123 else '1487d3c263f24b6ba84c165252deccc496f3f75d7011567c0c8fbf66ab14f25d')
if 'RESULT PASS' in result:
 for uid in re.findall(r'RELOADED uuid=([0-9a-f-]+)',raw):assert uid in {x['uuid'] for x in found}
 for uid in re.findall(r'NATIVE_DESPAWN uuid=([0-9a-f-]+)',raw):assert uid not in {x['uuid'] for x in found}
out.mkdir();copy=['WaterCold.java','build.sh','run.py','compile.log','remap.log','NEVER-SHIP-abyss50-reload.jar','archive.py'];
for f in copy:shutil.copy2(f,out/f)
shutil.copy2(base/'native.log',out/'actual.raw.log');receipt={'seed':seed,'exactProdSHA':'6a4d6180292e2488b880e57905faf63200a3ce0f9a9d5fdfb120fae257e64c66','observerSHA':sha(Path('NEVER-SHIP-abyss50-reload.jar')),'rawSHA':rawsha,'exit':0,'savedFourDimensions':True,'actualResult':result,'actualMarks':marks,'originalDonorPath':str(donor),'originalDonorTreeBeforeAfter':dt,'actualPlayerCold':{k:players.get(k) for k in ['Pos','Health','Air','UUID','playerGameType','Dimension','foodLevel']},'originalUUIDsCold':found,'recordedMissingInitialUUIDs':sorted(ids-{x['uuid'] for x in found}),'boundary':'Old authentic natural-chain sharks/jellies and structure hermits, in-game actual cold load, disclosed survival-player relocation for controlled chunk unload/reload only, zero forced tickets. Native DISCARDED is ordinary nonpersistent despawn, never falsely called reloaded. Actual independent cold Anvil reread after EOF, not another client session. Only this completed private copy reclaimed.','privateCopyTree':hashlib.sha256(''.join(e['sha256']+'  '+e['path']+'\n' for e in manifest).encode()).hexdigest(),'privateCopyManifest':manifest,'evidenceSHAs':{f:sha(out/f) for f in copy+['actual.raw.log']}}
(out/'receipt.json').write_text(json.dumps(receipt,indent=2)+'\n');print('RECEIPT',sha(out/'receipt.json'),'PLAYER',receipt['actualPlayerCold'],'SAVED',found,'MISSING',receipt['recordedMissingInitialUUIDs']);assert sha(out/'actual.raw.log')==rawsha and world.parent==base;shutil.rmtree(world);print('RECLAIMED ONLY',world)
