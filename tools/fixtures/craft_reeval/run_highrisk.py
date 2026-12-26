"""One bounded controlled JVM for actual I06–15 and I37–38, not a natural weather claim."""
from pathlib import Path
import argparse,gzip,hashlib,json,os,queue,re,shutil,socket,subprocess,sys,threading,time,zipfile
from run import SOURCE,PINS,DIMS,sha,put,gate,mem,available
from prepare_highrisk import outputs,PIN
D=Path(__file__).resolve().parent
NAME='CraftHighRiskSynthetic';SEED=2862842026
REPAIRS=('rimeblade','prism_lance','amethyst_staff','starlight_staff','nightwatch_crossbow','pale_hunter_bow')
STORM=('REAL_LIGHTNING_AND_REPAIR_PASS','COMPASS_FRAME_PASS','SCHEDULED_PULSE_AND_DISSIPATION_PASS','COMPLETE')
META='''modLoader="javafml"
loaderVersion="[47,)"
license="All Rights Reserved"
[[mods]]
modId="riftcraftssixqa"
version="1"
displayName="Private repair reevaluation"
[[mods]]
modId="private_crafts_storm_observer"
version="1"
displayName="Private storm reevaluation"
[[dependencies.riftcraftssixqa]]
modId="riftstrata"
mandatory=true
versionRange="[0,)"
ordering="AFTER"
side="BOTH"
[[dependencies.private_crafts_storm_observer]]
modId="riftstrata"
mandatory=true
versionRange="[0,)"
ordering="AFTER"
side="BOTH"
'''
def parse(log):
 holds=[x for x in log.splitlines()if 'CRAFT6_NATIVE_HOLD 'in x or 'CRAFTS04_NATIVE_FAIL 'in x or re.search(r'failed to (transform|apply)|VerifyError|coremod.*error',x,re.I)]
 rows=re.findall(r'CRAFT6_NATIVE_ASSERT (\d+) (.+)$',log,re.M)
 assert [int(n)for n,_ in rows]==list(range(1,len(rows)+1))
 labels=[s for _,s in rows];total=re.findall(r'CRAFT6_NATIVE_PASS total=(\d+)$',log,re.M)
 assert total==[str(len(rows))]
 for weapon in REPAIRS:
  for pre in ('native anvil preview durability ratio and level cost ','actual acquired repaired item ','native anvil only consumes one reagent + actual level cost ','full anvil item cannot consume materials '):assert labels.count(pre+weapon)==1,(weapon,pre)
 for n in range(76,88):
  for pre in ('native preview identity/name/damage/Mending ','native manual/shift smith consumes one each ','wrong solvent insertion refused ','native grind preview preserves original ','native grind take no repeat or refund, preserve Mending '):assert labels.count(pre+str(n))==1,(n,pre)
 events=re.findall(r'CRAFTS04_NATIVE_(REAL_LIGHTNING_AND_REPAIR_PASS|COMPASS_FRAME_PASS|SCHEDULED_PULSE_AND_DISSIPATION_PASS|COMPLETE)$',log,re.M)
 assert events==list(STORM)and log.index('CRAFT6_NATIVE_PASS total=')<log.index('CRAFTS04_NATIVE_REAL_LIGHTNING_AND_REPAIR_PASS')
 dims=set(re.findall(r"Saving chunks for level 'ServerLevel\[CraftHighRiskSynthetic\]'/(\S+)",log))
 return dict(passed=not holds and dims==DIMS and 'All dimensions are saved'in log,repairRows=len(rows),all6actualRepairItems=True,all12actualMarksAndSolvents=True,stormStages=events,savedDimensions=sorted(dims),holds=holds)
def cold(world):
 sys.path.insert(0,str(D.parents[1]/'world'));from check_abyss import nbt_lite
 level=nbt_lite(gzip.decompress((world/'level.dat').read_bytes()))['Data'];o=level['WorldGenSettings']
 assert level['LevelName']==NAME and o['seed']==SEED and not o['generate_features']
 forces={}
 for dimension,folder in [('minecraft:overworld',world),('minecraft:the_nether',world/'DIM-1'),('minecraft:the_end',world/'DIM1'),('riftstrata:far_rift',world/'dimensions/riftstrata/far_rift')]:
  assert folder.is_dir();f=folder/'data/forcedchunks.dat';forces[dimension]=len(nbt_lite(gzip.decompress(f.read_bytes()))['data']['Forced'])if f.exists()else 0
 assert not any(forces.values());return dict(name=NAME,seed=SEED,generateStructures=False,forcedChunks=forces)
def main():
 p=argparse.ArgumentParser(description=__doc__);g=p.add_mutually_exclusive_group(required=True);g.add_argument('--validation-lane',action='store_true');g.add_argument('--confirmed-sole-java-slot',action='store_true')
 for k in ('workspace','qa-checkout','repo','official','forge','java','renamer','out'):p.add_argument('--'+k,type=Path,required=True)
 p.add_argument('--receipt-sha',required=True);p.add_argument('--port',type=int,required=True);a=p.parse_args()
 w=a.workspace.resolve(strict=True);qa=a.qa_checkout.resolve(strict=True);assert qa==w/'worktrees/qa';allocation=gate(qa,a.confirmed_sole_java_slot)
 for k in ('repo','official','forge','java','renamer'):
  f=getattr(a,k).resolve(strict=True);assert f.is_relative_to(w);setattr(a,k,f)
 assert subprocess.check_output(['git','-C',str(a.repo),'rev-parse','HEAD']).decode().strip()==SOURCE
 o=a.out.resolve();assert o.is_relative_to(w)and o!=w and not o.exists()and mem()>=int(3.5*1024**3)and shutil.disk_usage(w).free>5*1024**3+384*1024**2
 rec=a.official/'official-receipt.json';r=json.loads(rec.read_text());mapped=a.official/'mapped.jar';prod=a.official/'private-complete.jar'
 assert sha(rec)==a.receipt_sha and r['sourceCommit']==SOURCE and r['version']=='0.21.0'and r['ship']is False and sha(mapped)==r['mapped']and sha(prod)==r['production']and sha(a.java)==r['java']
 cp=(a.official/'compile-classpath.txt').read_text().strip().split(os.pathsep);assert all(Path(f).resolve(strict=True).is_relative_to(w)for f in cp)
 assert [dict(name=Path(f).name,sha256=sha(Path(f)))for f in cp]==r['actualCompileClasspath']
 for k,v in PINS.items():assert sha(a.renamer/k)==v
 runtime=qa/'.local/recovery-toolchain/server-runtime-receipt.json';rr=json.loads(runtime.read_text());assert rr['version']=='1.20.1-47.3.0'and len(rr['entries'])==66 and all(sha(a.forge/k)==v['sha256']for k,v in rr['entries'].items())
 eula=a.forge/'eula.txt';args='libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt';assert re.search(r'(?im)^eula\s*=\s*true\s*$',eula.read_text())and (a.forge/args).is_file()
 with socket.socket()as s:s.bind(('127.0.0.1',a.port))
 with zipfile.ZipFile(prod)as z:assert z.testzip()is None and not any(n.startswith('privateqa/')for n in z.namelist())
 o.mkdir();src=o/'observer-input';src.mkdir();classes=o/'classes';classes.mkdir();raw=o/'mapped-observer.jar';ob=o/'observer.jar'
 generated=outputs(a.repo)
 for k,v in generated.items():(src/k).write_text(v)
 with (o/'compile.log').open('x')as f:
  subprocess.run([str(a.java.parent/'javac'),'-J-Xmx256m','-J-XX:ActiveProcessorCount=1','-proc:none','--release','17','-cp',os.pathsep.join([str(mapped)]+cp),'-d',str(classes),*[str(src/k)for k in generated]],stdout=f,stderr=subprocess.STDOUT,check=True)
  with zipfile.ZipFile(raw,'x',compression=zipfile.ZIP_DEFLATED)as z:
   z.writestr('META-INF/mods.toml',META)
   for f in classes.rglob('*.class'):z.write(f,f.relative_to(classes))
  libs=[n for f in [str(mapped)]+cp for n in ('--lib',f)]
  subprocess.run([str(a.java),'-Xmx320m','-XX:ActiveProcessorCount=1','-jar',str(a.renamer/'renamer-2.0.4-all.jar'),'--input',str(raw),'--output',str(ob),'--names',str(a.renamer/'mappings.tsrg'),*libs,'--disable-abstract-param'],stdout=f,stderr=subprocess.STDOUT,check=True)
 with zipfile.ZipFile(ob)as z:assert z.testzip()is None and {'privateqa/craftsix/CraftSixProbe.class','privateqa/storm/StormObserver.class'}<=set(z.namelist())
 inp=dict(source=SOURCE,official=a.receipt_sha,production=r['production'],mapped=r['mapped'],observer=sha(ob),historicalSource=PIN,actualSource={k:sha(src/k)for k in generated},adapter=sha(D/'prepare_highrisk.py'),runner=sha(Path(__file__)),metadata=hashlib.sha256(META.encode()).hexdigest(),allocation=allocation,seed=SEED,scope='controlled native menu repair and solvent marks + controlled real lightning/production local scheduled pulse; not natural discovery/weather/GUI')
 put(o/'input.json',inp)
 (o/'mods').mkdir();(o/'mods/Complete.jar').symlink_to(prod);(o/'mods/observer.jar').symlink_to(ob);(o/'libraries').symlink_to(a.forge/'libraries');(o/'config').mkdir();(o/'config/fml.toml').write_text('versionCheck=false\n');(o/'eula.txt').write_text(eula.read_text())
 (o/'server.properties').write_text(f'level-name={NAME}\nlevel-seed={SEED}\nlevel-type=minecraft:flat\ngenerate-structures=false\nserver-ip=127.0.0.1\nserver-port={a.port}\nonline-mode=false\nview-distance=4\nsimulation-distance=4\nspawn-protection=0\ndifficulty=normal\nmax-tick-time=240000\nenable-status=false\n')
 assert available(w)
 q=queue.Queue();begin=time.monotonic();stop=None;holds=[];eof=False;complete=False;command=False
 child=subprocess.Popen([str(a.java),'-Xms192m','-Xmx1280m','-XX:ActiveProcessorCount=2','-Driftstrata.crafts6.qa=true','@'+args,'nogui'],cwd=o,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True)
 put(o/'owned-java-child.json',dict(pid=child.pid,source=SOURCE));log=o/'native.log'
 def read():
  for line in child.stdout:q.put(line)
  q.put(None)
 threading.Thread(target=read,daemon=True).start()
 def send(s):
  if child.poll()is None:
   try:child.stdin.write(s);child.stdin.flush()
   except BrokenPipeError:pass
 try:
  with log.open('x')as f:
   while True:
    now=time.monotonic()
    if stop is None and (complete or holds or not available(w)or now-begin>480):
     if not (complete or holds):holds.append('resource or deadline guard')
     send('save-all flush\nstop\n');stop=now
    if stop is not None and now-stop>90 and child.poll()is None:holds.append('normal exit timeout');child.terminate();break
    try:line=q.get(timeout=.25)
    except queue.Empty:continue
    if line is None:eof=True;break
    f.write(line);f.flush()
    if 'Done ('in line and not command and stop is None:
     send('execute positioned 0 306 0 run riftcraft6probe\n');command=True
    if 'CRAFTS04_NATIVE_COMPLETE'in line:complete=True
    if 'CRAFT6_NATIVE_HOLD 'in line or 'CRAFTS04_NATIVE_FAIL 'in line:holds.append(line.strip())
 except BaseException:
  send('save-all flush\nstop\n')
  try:child.wait(timeout=40)
  except subprocess.TimeoutExpired:child.terminate()
  raise
 try:rc=child.wait(timeout=20)
 except subprocess.TimeoutExpired:child.terminate();rc=child.wait(timeout=20);holds.append('forced exit')
 try:evidence=parse(log.read_text(errors='replace'));saved=cold(o/NAME)
 except Exception as ex:evidence=dict(passed=False,parseOrColdError=str(ex));saved=None
 passed=evidence['passed']and saved is not None and eof and rc==0 and not holds and command
 put(o/'receipt.json',dict(inp,passed=passed,execution=evidence,saved=saved,exitCode=rc,eof=eof,holds=holds,rawSHA=sha(log)))
 print(json.dumps(dict(passed=passed,evidence=evidence)));return 0 if passed else 2
if __name__=='__main__':raise SystemExit(main())
