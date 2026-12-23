"""Exact current candidate; clone a natural observatory and add a single synthetic survival actor. No world generation or launch."""
from pathlib import Path
from contextlib import nullcontext
import gzip,struct,shutil,hashlib,json,fcntl
r=Path(__file__).resolve().parent.parent
gui=r/'qa-final-gui-prep';src=gui/'Full-next'
world=r/'qa-facility-rest66/run-observatory/FacilityRest66Synthetic'
out=gui/'Run-N4NaturalOutside-7f'
p=r/'qa-integrated-20261223/offline-f9425a10-full/riftstrata-0.19.1-candidate-complete.jar'
def h(f):return hashlib.sha256(f.read_bytes()).hexdigest()
def manifest(d):return {str(f.relative_to(d)):h(f) for f in sorted(d.rglob('*')) if f.is_file() and f.name!='session.lock'}
assert h(p)=='7f941ac9f1a79910f5a7f04822ba8858ac601f226b0353c4cf74e17bd60aaa28'
assert h(world/'level.dat')=='aba1ccb098288c6441658118733bd2d5952a9457d78bbadf338d72063e24452f'
raw=gzip.decompress((world/'level.dat').read_bytes())
def rd(fmt,pos):return struct.unpack_from('>'+fmt,raw,pos)[0]
def string(pos):n=rd('H',pos);return raw[pos+2:pos+2+n],pos+2+n
def walk(t,i):
 if 1<=t<=6:return i+(0,1,2,4,8,4,8)[t]
 if t in (7,11,12):return i+4+rd('i',i)*{7:1,11:4,12:8}[t]
 if t==8:return string(i)[1]
 if t==9:
  typ=raw[i];n=rd('i',i+1);i+=5
  for _ in range(n):i=walk(typ,i)
  return i
 if t==10:
  while raw[i]:i=walk(raw[i],string(i+1)[1])
  return i+1
 raise ValueError(t)
assert raw[0]==10
k=string(1)[1]
while raw[k]:
 t=raw[k];n,i=string(k+1);end=walk(t,i)
 if n==b'Data':
  assert t==10
  while raw[i]:
   name,j=string(i+1);assert name!=b'Player';i=walk(raw[i],j)
  assert i==end-1;break
 k=end
else:raise ValueError('No Data compound')
def s(v):v=v.encode();return struct.pack('>H',len(v))+v
def tag(t,n,v):return bytes([t])+s(n)+v
def num(t,n,v):return tag(t,n,struct.pack('>'+{1:'b',2:'h',3:'i',5:'f'}[t],v))
def vec(t,n,fmt,vals):return tag(9,n,struct.pack('>Bi',t,len(vals))+struct.pack('>'+fmt*len(vals),*vals))
def item(slot,id,count):return num(1,'Slot',slot)+tag(8,'id',s(id))+num(1,'Count',count)+b'\0'
px,py,pz=961.5,75.,-1859.5;yaw,pitch=180.,0.
# Only synthetic admission state; actual structure/candidate chunks are donor bytes.
player=vec(6,'Pos','d',[px,py,pz])+vec(5,'Rotation','f',[yaw,pitch])+vec(6,'Motion','d',[0,0,0])+tag(8,'Dimension',s('riftstrata:far_rift'))+num(3,'playerGameType',0)+num(2,'Air',300)+num(5,'Health',20)+num(3,'foodLevel',20)+num(5,'foodSaturationLevel',5)+num(1,'OnGround',1)+num(3,'SelectedItemSlot',0)+tag(9,'Inventory',struct.pack('>Bi',10,5)+item(0,'minecraft:spyglass',1)+item(100,'minecraft:iron_boots',1)+item(101,'minecraft:iron_leggings',1)+item(102,'minecraft:iron_chestplate',1)+item(103,'minecraft:iron_helmet',1))+b'\0'
rawnew=raw[:i]+tag(10,'Player',player)+raw[i:]
assert not out.exists()
with (world/'session.lock').open('rb') as lock:
 fcntl.lockf(lock,fcntl.LOCK_SH|fcntl.LOCK_NB)
 before=manifest(world)
 out.mkdir(); inst=out/'instance';inst.mkdir()
 for name in ('dummy.conf','client_driver.py','native_input.py','relative_mouse.py','clipboard-driver-supported'):shutil.copyfile(src/name,out/name)
 for name in ('config','defaultconfigs','resourcepacks'):shutil.copytree(src/'instance'/name,inst/name)
 lines=(src/'instance/options.txt').read_text().splitlines()
 settings={'fov':'0.0','showSubtitles':'true','renderDistance':'4','simulationDistance':'5','pauseOnLostFocus':'false','key_key.use':'key.keyboard.r','guiScale':'1'}
 (inst/'options.txt').write_text('\n'.join([q for q in lines if q.split(':',1)[0] not in settings]+[f'{k}:{v}' for k,v in settings.items()])+'\n')
 saved=inst/'saves/N4NaturalOutside';shutil.copytree(world,saved,ignore=shutil.ignore_patterns('session.lock'))
 (saved/'level.dat').write_bytes(gzip.compress(rawnew,mtime=0))
 after=manifest(saved)
 assert manifest(world)==before and set(before)==set(after) and [k for k in before if before[k]!=after[k]]==['level.dat']
for name in ('mods','tmp','logs','screenshots'):(inst/name).mkdir()
shutil.copyfile(p,inst/'mods'/p.name)
args=[arg.replace(str(src),str(out)) for arg in json.loads((src/'client-launch.json').read_text())]
if '--quickPlaySingleplayer' in args:args[args.index('--quickPlaySingleplayer')+1]='N4NaturalOutside'
else:args+=['--quickPlaySingleplayer','N4NaturalOutside']
assert args[args.index('--gameDir')+1]==str(inst) and args[args.index('--accessToken')+1]=='0'
# No test mod, only complete single JAR.
(out/'client-launch.json').write_text(json.dumps(args,indent=2)+'\n')
receipt=dict(candidate=h(p),source_level_sha=before['level.dat'],source_files=len(before),before=before,changed=['level.dat Data.Player synthetic-only'],prepared_level=h(saved/'level.dat'),natural_lens=[962,78,-1856],initial_pos=[px,py,pz],dimension='riftstrata:far_rift',yaw_pitch=[yaw,pitch],inventory='1 vanilla spyglass and ordinary iron armor, no special equipment',gui_started=False)
(out/'n4-prep.json').write_text(json.dumps(receipt,indent=2)+'\n')
print(out, 'source files',len(before),'only level player data changed',h(saved/'level.dat'))
