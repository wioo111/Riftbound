"""Actual current natural village controlled source transaction and cold revisit.
Never choose a seed/loot roll or edit the donor. Use only F-assigned validation lane.
"""
import argparse,gzip,json,os,queue,re,shutil,socket,subprocess,sys,threading,time,zipfile
from pathlib import Path
from run import SOURCE,PINS,DIMS,sha,put,gate,mem,available
from plan_village import stopped,manifest,identity,check_sources,pos,ACTOR,ID,read_chunk,nbt_lite
D=Path(__file__).resolve().parent
def build(a,o,r,mapped,prod):
 cp=(a.official/'compile-classpath.txt').read_text().strip().split(os.pathsep)
 assert all(Path(f).resolve(strict=True).is_relative_to(a.workspace)for f in cp)
 assert [dict(name=Path(f).name,sha256=sha(Path(f)))for f in cp]==r['actualCompileClasspath']
 for k,v in PINS.items():assert sha(a.renamer/k)==v
 classes=o/'classes';classes.mkdir();raw=o/'mapped-observer.jar';ob=o/'observer.jar'
 with (o/'compile.log').open('x')as f:
  subprocess.run([str(a.java.parent/'javac'),'-J-Xmx256m','-J-XX:ActiveProcessorCount=1','-proc:none','--release','17','-cp',os.pathsep.join([str(mapped)]+cp),'-d',str(classes),str(D/'VillageNatural.java')],stdout=f,stderr=subprocess.STDOUT,check=True)
  with zipfile.ZipFile(raw,'x',compression=zipfile.ZIP_DEFLATED)as z:
   z.write(D/'village-mods.toml','META-INF/mods.toml')
   for p in classes.rglob('*.class'):z.write(p,p.relative_to(classes))
  libs=[n for p in [str(mapped)]+cp for n in ('--lib',p)]
  subprocess.run([str(a.java),'-Xmx320m','-XX:ActiveProcessorCount=1','-jar',str(a.renamer/'renamer-2.0.4-all.jar'),'--input',str(raw),'--output',str(ob),'--names',str(a.renamer/'mappings.tsrg'),*libs,'--disable-abstract-param'],stdout=f,stderr=subprocess.STDOUT,check=True)
 with zipfile.ZipFile(ob)as z:assert z.testzip()is None and 'privateqa/craftreeval/VillageNatural.class'in z.namelist()
 with zipfile.ZipFile(prod)as z:assert z.testzip()is None and not any(n.startswith('privateqa/')for n in z.namelist())
 return ob
def parse(log,cold,plan):
 saves=re.findall(r"Saving chunks for level 'ServerLevel\[([^\]]+)\]'/(\S+)",log);dims={d for _,d in saves};names={n for n,_ in saves};assert len(names)==1 and names<={plan['levelName'],'CraftVillageNatural'},names
 holds=[x for x in log.splitlines()if 'CRAFT_VILLAGE HOLD 'in x or re.search(r'failed to (transform|apply)|VerifyError|coremod.*error',x,re.I)]
 phase='COLD'if cold else 'WARM'
 complete=re.findall(r'CRAFT_VILLAGE '+phase+r'_COMPLETE actualSourceCases=3 recordActuallyObtained=(true|false) naturalTraversal=false$',log,re.M)
 if cold:
  brushes=re.findall(r'CRAFT_VILLAGE BRUSH_COLD_PASS scene=([01]) noRepeat=true inventoryExact=true$',log,re.M)
  cache=re.findall(r'CRAFT_VILLAGE CRYPT_COLD_PASS empty=true inventoryExact=true$',log,re.M)
 else:
  brushes=re.findall(r'CRAFT_VILLAGE BRUSH_PASS scene=([01]) inventoryActual=true item=(.+) nativeWear=1$',log,re.M)
  cache=re.findall(r'CRAFT_VILLAGE CRYPT_PASS transferred=true recordActuallyObtained=(true|false) distinct=(\d+)$',log,re.M)
  unpack=re.findall(r'CRAFT_VILLAGE UNPACK scene=([01]) item=(.+)$',log,re.M)
  assert len(brushes)==2 and list(sorted(brushes))==list(sorted(unpack)),'native unpack/pickup exact item mismatch'
  brushes=[x[0]for x in brushes]
  assert len(cache)==1 and int(cache[0][1])>0 and complete==[cache[0][0]]
 admits=re.findall(r'CRAFT_VILLAGE ADMISSION scene=([012]) stand=(-?\d+) target=(-?\d+) cold=(true|false)$',log,re.M)
 def pack(q):
  x,y,z=q;v=((x&((1<<26)-1))<<38)|((z&((1<<26)-1))<<12)|(y&4095);return v-(1<<64)if v>=1<<63 else v
 assert admits==[(str(v['scene']),str(pack(v['stand'])),str(pack(v['target'])),str(cold).lower())for v in plan['sites']],admits
 return dict(passed=len(complete)==len(cache)==1 and brushes==['0','1']and not holds and dims==DIMS and 'All dimensions are saved'in log,actualRecord=complete==['true'],brushes=brushes,admissions=admits,holds=holds,savedDimensions=sorted(dims))
def run_server(a,o,plan,cold):
 tag=plan['instance'];x,y,z=pos(tag['VillageOrigin']);phase='cold'if cold else'warm'
 props={'rx':tag['VillageRootX'],'rz':tag['VillageRootZ'],'x':x,'y':y,'z':z,'version':tag['VillageVersion'],'turn':tag['VillageTurn'],'approach':tag['VillageApproachMode'],'end':tag['VillageApproachEnd'],'endx':tag['VillageApproachEndX'],'enabled':'true','cold':str(cold).lower()}
 extra=[f'-Dqa.craftv.{k}={v}'for k,v in props.items()]
 assert available(a.workspace)
 q=queue.Queue();start=time.monotonic();stop=None;complete=False;holds=[];eof=False;log=o/(phase+'.log')
 child=subprocess.Popen([str(a.java),'-Xms192m','-Xmx1280m','-XX:ActiveProcessorCount=2',*extra,'@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui'],cwd=o,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True)
 put(o/(phase+'-owned-java.json'),dict(pid=child.pid,source=SOURCE,phase=phase))
 def read():
  for line in child.stdout:q.put(line)
  q.put(None)
 threading.Thread(target=read,daemon=True).start()
 def request():
  if child.poll()is None:
   try:child.stdin.write('save-all flush\nstop\n');child.stdin.flush()
   except BrokenPipeError:pass
 try:
  with log.open('x')as f:
   while True:
    now=time.monotonic()
    if stop is None and (complete or holds or not available(a.workspace)or now-start>540):
     if not (complete or holds):holds.append('deadline or resource guard')
     request();stop=now
    if stop is not None and now-stop>90 and child.poll()is None:
     holds.append('normal exit timeout');child.terminate();break
    try:line=q.get(timeout=.3)
    except queue.Empty:continue
    if line is None:eof=True;break
    f.write(line);f.flush()
    if 'CRAFT_VILLAGE '+phase.upper()+'_COMPLETE 'in line:complete=True
    if 'CRAFT_VILLAGE HOLD 'in line:holds.append(line.strip())
 except BaseException:
  request()
  try:child.wait(timeout=40)
  except subprocess.TimeoutExpired:child.terminate()
  raise
 try:rc=child.wait(timeout=20)
 except subprocess.TimeoutExpired:child.terminate();rc=child.wait(timeout=20);holds.append('forced exit')
 try:e=parse(log.read_text(errors='replace'),cold,plan)
 except Exception as ex:e=dict(passed=False,parseError=str(ex))
 return dict(phase=phase,passed=e['passed']and eof and rc==0 and not holds,exitCode=rc,eof=eof,rawSHA=sha(log),evidence=e,holds=holds)
def saved(world,plan,expected):
 with stopped(world):
  root=tuple(plan['root']);c=read_chunk(world/'region',*root);tag=identity(root,c['structures']['starts'][ID]);assert tag==plan['instance']
  sources=check_sources(world,root,tag,spent=True)
  actor=nbt_lite(gzip.decompress((world/'playerdata'/f'{ACTOR}.dat').read_bytes()))
  expected_tag=nbt_lite(gzip.decompress(expected.read_bytes()))
  assert actor['Inventory']==expected_tag['Inventory'],'saved actual player inventory differs from native completion'
  level=nbt_lite(gzip.decompress((world/'level.dat').read_bytes()))['Data'];assert level['WorldGenSettings']['seed']==plan['seed']and level['WorldGenSettings']['generate_features']
  forces={}
  for dimension,folder in [('minecraft:overworld',world),('minecraft:the_nether',world/'DIM-1'),('minecraft:the_end',world/'DIM1'),('riftstrata:far_rift',world/'dimensions/riftstrata/far_rift')]:
   assert folder.is_dir();f=folder/'data/forcedchunks.dat';forces[dimension]=len(nbt_lite(gzip.decompress(f.read_bytes()))['data']['Forced'])if f.exists()else 0
  assert not any(forces.values())
  return dict(sources=sources,actualSavedPlayerInventory=True,actualInventoryEvidenceSHA=sha(expected),forcedChunks=forces,actualRecord=bool(expected_tag.get('record')))
def main():
 p=argparse.ArgumentParser(description=__doc__);g=p.add_mutually_exclusive_group(required=True);g.add_argument('--validation-lane',action='store_true');g.add_argument('--confirmed-sole-java-slot',action='store_true')
 for k in ('workspace','qa-checkout','official','forge','java','renamer','out','plan','native-receipt'):p.add_argument('--'+k,type=Path,required=True)
 for k in ('receipt-sha','plan-sha','native-receipt-sha'):p.add_argument('--'+k,required=True)
 p.add_argument('--port',type=int,required=True);a=p.parse_args()
 assert sys.platform.startswith('linux')
 a.workspace=a.workspace.resolve(strict=True);qa=a.qa_checkout.resolve(strict=True);assert qa==a.workspace/'worktrees/qa';allocation=gate(qa,a.confirmed_sole_java_slot)
 for k in ('official','forge','java','renamer','plan','native_receipt'):
  q=getattr(a,k).resolve(strict=True);assert q.is_relative_to(a.workspace);setattr(a,k,q)
 o=a.out.resolve();assert o.is_relative_to(a.workspace)and o!=a.workspace and not o.exists()
 plan=json.loads(a.plan.read_text());assert sha(a.plan)==a.plan_sha and plan['source']==SOURCE
 native=json.loads(a.native_receipt.read_text());assert sha(a.native_receipt)==a.native_receipt_sha==plan['nativeReceipt']and native['passed']and native['clean']and native['worldFiles']==plan['tree']and tuple(native['root'])==tuple(plan['root'])
 assert sha(a.native_receipt.parent/'native.log')==native['rawSHA']and native['bind']['source']==SOURCE and native['bind']['production']==plan['production']
 donor=Path(plan['donor']).resolve(strict=True);assert donor.is_relative_to(a.workspace)and not o.is_relative_to(donor)
 rec=a.official/'official-receipt.json';r=json.loads(rec.read_text());mapped=a.official/'mapped.jar';prod=a.official/'private-complete.jar'
 assert sha(rec)==a.receipt_sha and r['sourceCommit']==SOURCE and r['version']=='0.21.0'and r['ship']is False
 assert sha(mapped)==r['mapped']and sha(prod)==r['production']==plan['production']and sha(a.java)==r['java']
 runtime=qa/'.local/recovery-toolchain/server-runtime-receipt.json';rr=json.loads(runtime.read_text());assert rr['version']=='1.20.1-47.3.0'and len(rr['entries'])==66 and all(sha(a.forge/k)==v['sha256']for k,v in rr['entries'].items())
 eula=a.forge/'eula.txt';assert re.search(r'(?im)^eula\s*=\s*true\s*$',eula.read_text())
 with socket.socket()as s:s.bind(('127.0.0.1',a.port))
 with stopped(donor):
  assert manifest(donor)==plan['tree']and json.loads(json.dumps(check_sources(donor,tuple(plan['root']),plan['instance'])))==plan['sites']
  size=sum(f.stat().st_size for f in donor.rglob('*')if f.is_file())
  assert mem()>=int(3.5*1024**3)and shutil.disk_usage(a.workspace).free>size+5*1024**3+384*1024**2
  o.mkdir();world=o/'CraftVillageNatural';shutil.copytree(donor,world,ignore=shutil.ignore_patterns('session.lock'))
  assert manifest(world)==plan['tree']and manifest(donor)==plan['tree']
 ob=build(a,o,r,mapped,prod)
 (o/'mods').mkdir();(o/'mods/Complete.jar').symlink_to(prod);(o/'mods/observer.jar').symlink_to(ob);(o/'libraries').symlink_to(a.forge/'libraries');(o/'config').mkdir();(o/'config/fml.toml').write_text('versionCheck=false\n');(o/'eula.txt').write_text(eula.read_text())
 difficulty=nbt_lite(gzip.decompress((world/'level.dat').read_bytes()))['Data']['Difficulty'];assert 0<=difficulty<=3
 (o/'server.properties').write_text(f'level-name=CraftVillageNatural\nserver-ip=127.0.0.1\nserver-port={a.port}\nonline-mode=false\nview-distance=4\nsimulation-distance=4\nspawn-protection=0\ndifficulty={("peaceful","easy","normal","hard")[difficulty]}\nmax-tick-time=240000\nenable-status=false\n')
 inp=dict(source=SOURCE,production=r['production'],mapped=r['mapped'],official=a.receipt_sha,plan=a.plan_sha,nativeReceipt=a.native_receipt_sha,observer=sha(ob),javaSource=sha(D/'VillageNatural.java'),metadata=sha(D/'village-mods.toml'),runner=sha(Path(__file__)),allocation=allocation,scope='actual native village source separate controlled admissions; no unassisted traversal')
 put(o/'input.json',inp)
 # Vanilla named-level setting uses the existing world folder; previous donor internal LevelName is retained.
 # The observer verifies folder, never overwrites any source block directly.
 warm=run_server(a,o,plan,False);put(o/'warm-receipt.json',warm)
 if not warm['passed']:return 2
 expected=o/'craft-village-native-inventory.nbt';warm_saved=saved(world,plan,expected);put(o/'warm-saved.json',warm_saved)
 cold=run_server(a,o,plan,True);put(o/'cold-receipt.json',cold)
 if not cold['passed']:return 2
 cold_saved=saved(world,plan,expected)
 with stopped(donor):assert manifest(donor)==plan['tree']
 assert warm_saved==cold_saved and warm_saved['actualRecord']==warm['evidence']['actualRecord']==cold['evidence']['actualRecord']
 put(o/'receipt.json',dict(inp,passed=True,donorUnchanged=True,warm=warm,cold=cold,saved=cold_saved,recordI40ActualObtained=warm_saved['actualRecord'],recordI40Hold=not warm_saved['actualRecord']))
 print('CRAFT_VILLAGE_NATIVE_SOURCE_AND_COLD_PASS actual record obtained='+str(warm_saved['actualRecord']));return 0
if __name__=='__main__':raise SystemExit(main())
