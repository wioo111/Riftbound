"""Private fresh-seed Forge generation A/B; no structure placement, one process."""
import subprocess,sys,time,threading,json,hashlib,re,os,shutil,gzip
from pathlib import Path
d=Path(__file__).resolve().parent; common=d.parent/'qa-common'
arm=sys.argv[1];assert arm in ('A','B')
case=d/('native-'+arm)
jar=Path(sys.argv[2]).resolve();assert hashlib.sha256(jar.read_bytes()).hexdigest()==sys.argv[3]
def mem():return int(re.search(r'MemAvailable:\s+(\d+)',Path('/proc/meminfo').read_text())[1])
assert mem()>3670016
case.mkdir()
mother=Path("/tmp/rift-crystal-witness-61223/fan/natural-scout-stale-light-b1/FanWorld")
assert json.loads((mother.parent/"receipt.json").read_text())["exit"]==0
shutil.copytree(mother,case/"FrameVillageSynthetic",ignore=shutil.ignore_patterns("session.lock"))
(case/'libraries').symlink_to(common/'forge-server/libraries')
(case/'mods').mkdir();(case/'mods'/'Riftstrata.jar').symlink_to(jar)
(case/'config').mkdir();(case/'config/fml.toml').write_text('versionCheck=false\n')
(case/'eula.txt').write_text('eula=true\n');(case/'server.properties').write_text('server-ip=127.0.0.1\nserver-port=25479\nlevel-name=FrameVillageSynthetic\nlevel-seed=2029\nonline-mode=false\nview-distance=3\nsimulation-distance=3\nmax-tick-time=180000\n')
jdk=next((common/'jdk').glob('*/bin/java'))
raw=case/'raw.log';lines=[];failure=None;active=False
with raw.open('w',buffering=1) as f:
 p=subprocess.Popen([str(jdk),'-XX:-UsePerfData','-Xms256m','-Xmx1200m','-XX:ActiveProcessorCount=1','@libraries/net/minecraftforge/forge/1.20.1-47.3.0/unix_args.txt','nogui'],cwd=case,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,stdin=subprocess.PIPE,text=True)
 def read():
  for l in p.stdout:f.write(l);lines.append(l)
 t=threading.Thread(target=read,daemon=True);t.start()
 def send(c):f.write('QA> '+c+'\n');p.stdin.write(c+'\n');p.stdin.flush()
 def wait(cond,seconds):
  until=time.monotonic()+seconds
  while time.monotonic()<until and p.poll() is None:
   if mem()<1572864:raise RuntimeError('memory guard')
   if cond():return
   time.sleep(.4)
  raise RuntimeError('deadline or JVM exit')
 try:
  wait(lambda:any('Done (' in x for x in lines),420)
  send('forceload add 176 -1920 223 -1857');active=True
  wait(lambda:any('Marked [' in x for x in lines),30)
  wanted={(x,z) for x in range(11,14) for z in range(-120,-116)}
  ready=set();until=time.monotonic()+180
  while ready!=wanted:
   if time.monotonic()>until or mem()<1572864:raise RuntimeError('FULL visibility wait')
   for x,z in sorted(wanted-ready):
    send(f'execute if loaded {x*16+8} 102 {z*16+8} run say FRAME_READY_{x}_{z}')
   time.sleep(3)
   for line in lines:
    if line.startswith('QA>'):continue
    m=re.search(r'FRAME_READY_(-?\d+)_(-?\d+)',line)
    if m:ready.add(tuple(map(int,m.groups())))
  # Let the natural fluids settle briefly, while no players inhabit this disposable world.
  time.sleep(6)
  send('save-all flush');wait(lambda:any('Saved the game' in x for x in lines),60)
 except (RuntimeError,OSError,AssertionError) as e:failure=repr(e)
 finally:
  if p.poll() is None:
   if active:
    send('forceload remove 176 -1920 223 -1857')
    try:wait(lambda:any('Unmarked' in x and 'minecraft:overworld' in x for x in lines),30)
    except RuntimeError as e:failure=repr(e)
   send('stop')
  try:p.wait(timeout=120)
  except subprocess.TimeoutExpired:
   p.terminate();failure='owned JVM forced stop';p.wait(timeout=20)
  t.join(10)
receipt={'arm':arm,'exit':p.returncode,'eof':not t.is_alive(),'failure':failure,'candidate':hashlib.sha256(jar.read_bytes()).hexdigest(),'raw':hashlib.sha256(raw.read_bytes()).hexdigest(),'four_dims':len({m[1] for row in lines if (m:=re.search(r"Saving chunks for level '[^']*'/([a-z_]+:[a-z_]+)",row))})==4,'warning_same_coord':sum('[minecraft/HangingEntity]' in row and 'Hanging entity at invalid position: BlockPos{x=18, y=7, z=15}' in row for row in lines)}
(case/'receipt.json').write_text(json.dumps(receipt,indent=2));print(receipt)
assert receipt['exit']==0 and receipt['eof'] and not failure and receipt['four_dims']

sys.path.insert(0,str(d.parent/'qa-repo/tools/fixtures/far_rift_life'))
from collect_saved_population import read_chunk,Terrain,nbt_lite
root=case/'FrameVillageSynthetic'
assert nbt_lite(gzip.decompress((root/'level.dat').read_bytes()))['Data']['WorldGenSettings']['seed']==2029
p=root/'data/chunks.dat';assert not p.exists() or not nbt_lite(gzip.decompress(p.read_bytes()))['data'].get('Forced',[])
K={(x,z) for x in range(11,14) for z in range(-120,-116)}
chunks={k:Terrain(read_chunk(root/'region',*k)) for k in K};assert all(t.full for t in chunks.values())
s=chunks[13,-119].raw['structures']['starts']['riftstrata:long_night/declining_village']
assert s['id']=='riftstrata:long_night/declining_village' and (s['ChunkX'],s['ChunkZ'])==(13,-119) and len(s['Children'])==1
p=s['Children'][0];assert (p['PosX'],p['PosY'],p['PosZ'],p['rotation'])==(208,94,-1904,'CLOCKWISE_90')
assert p['BB']==[185,94,-1904,208,111,-1871]
assert p['pool_element']['location']=='riftstrata:long_night/declining_village'
assert p['pool_element']['processors']==('minecraft:empty' if arm=='A' else 'riftstrata:long_night/frame_anchor')
events=[(k,e) for k in K for e in (read_chunk(root/'entities',*k) or {}).get('Entities',[]) if e.get('id')=='minecraft:item_frame' and e.get('TileY')==101 and abs(e.get('TileX',0)-193)<=2 and abs(e.get('TileZ',0)+1886)<=2]
assert len(events)==1,events
k,f=events[0];assert k==(12,-118)
assert [f.get(a) for a in ('TileX','TileY','TileZ')]==[193,101,-1886]
assert f.get('Pos')==[193.5,101.5,-1885.96875] and f.get('Facing')==3
assert not f.get('Item') and not f.get('Invisible') and not f.get('Fixed')
c=chunks[12,-118]; wall=c.block(193,101,-1887); anchor=c.block(193,101,-1886); front=c.block(193,101,-1885)
assert wall=='minecraft:oak_planks' and anchor==front=='minecraft:air'
art={a:f.get(a) for a in ('id','TileX','TileY','TileZ','Pos','Facing','Item','Invisible','Fixed')}
proof=dict(seed=2029,full=len(chunks),structure=s,art=art,backing=wall,forced=0,warning=receipt['warning_same_coord'])
(case/'cold.json').write_text(json.dumps(proof,indent=2,default=str));print(json.dumps(proof,indent=2,default=str))
if arm=='B':
 old=json.loads((d/'native-A/cold.json').read_text());assert old['art']==proof['art'] and old['backing']==proof['backing'] and old['warning']==1 and proof['warning']==0
