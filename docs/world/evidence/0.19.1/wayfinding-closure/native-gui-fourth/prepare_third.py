"""Offline copy only: preserve donor chunks/entities/maps and pre-seed a survival test player's starting state."""
from pathlib import Path
import argparse,gzip,struct,shutil,hashlib,uuid,json,math
p=argparse.ArgumentParser();p.add_argument('destination',type=Path);a=p.parse_args()
src=Path('/tmp/rift271-boss-worker/native-2/Route271').resolve(strict=True); dst=a.destination.resolve()
assert not dst.exists() and dst.name=='Route271-R8-GUI-ThirdFresh' and dst!=src
raw=gzip.decompress((src/'level.dat').read_bytes())
def read(fmt,pos):return struct.unpack_from('>'+fmt,raw,pos)[0]
def string(pos):n=read('H',pos);return raw[pos+2:pos+2+n],pos+2+n
def walk(t,i):
 if 1<=t<=6:return i+(0,1,2,4,8,4,8)[t]
 if t in (7,11,12):return i+4+read('i',i)*{7:1,11:4,12:8}[t]
 if t==8:return string(i)[1]
 if t==9:
  typ=raw[i];n=read('i',i+1);i+=5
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
   name,j=string(i+1);assert name!=b'Player'
   i=walk(raw[i],j)
  assert i==end-1;break
 k=end
else:raise ValueError('No Data compound')
def s(v):v=v.encode();return struct.pack('>H',len(v))+v
def tag(t,n,v):return bytes([t])+s(n)+v
def num(t,n,v):return tag(t,n,struct.pack('>'+{1:'b',2:'h',3:'i',5:'f'}[t],v))
def vec(t,n,fmt,vals):return tag(9,n,struct.pack('>Bi',t,len(vals))+struct.pack('>'+fmt*len(vals),*vals))
def item(slot,id,count):return num(1,'Slot',slot)+tag(8,'id',s(id))+num(1,'Count',count)+b'\0'
# Read unmodified donor's raw saved chunk/region NBT and verify exact resident and dry clear staging floor.
import sys
sys.argv=[__file__,str(src)]
loader=Path(__file__).resolve().parents[1]/'qa-wildlife-20261223/read_all_wildlife_nbt.py'
reader={}
exec(loader.read_text().split('ids={')[0],reader)
entities=reader['chunk']('entities',81,-116)['Entities']
def entity_uuid(e):
 return uuid.UUID(bytes=b''.join(v.to_bytes(4,'big',signed=True) for v in e['UUID']))
npc,=[e for e in entities if e.get('id')=='minecraft:villager' and entity_uuid(e)==uuid.UUID('7b38fd77-eac8-408a-a3e1-806ea083e837')]
assert npc['VillagerData']['profession']=='minecraft:cartographer' and npc['VillagerData']['level']==2 and npc['Age']==0
original_offers=npc['Offers']['Recipes']
assert len(original_offers)==2 and all(e['uses']==0 and 'RiftstrataWayfinding' not in e.get('sell',{}).get('tag',{}) for e in original_offers)
def block(x,y,z):
 c=reader['chunk']('region',x>>4,z>>4);assert c['Status']=='minecraft:full'
 st=next(s['block_states'] for s in c['sections'] if s['Y']==y>>4); pal=st['palette']
 j=(y&15)*256+(z&15)*16+(x&15); bits=max(4,(len(pal)-1).bit_length()); w=64//bits
 return pal[0 if len(pal)==1 else (st['data'][j//w]>>((j%w)*bits))&((1<<bits)-1)]['Name']
# The chosen half-cell is within one dry grass-block column and on the forward side of the saved NPC.
px,py,pz=1308.30,68.0,-1845.5
floor_column=[block(1308,y,-1846) for y in (67,68,69)]
assert floor_column==['minecraft:grass_block','minecraft:air','minecraft:air']
nx,ny,nz=npc['Pos'];dx,dz=nx-px,nz-pz
distance=math.hypot(dx,dz);assert 1<=distance<=2
yaw=math.degrees(math.atan2(-dx,dz))
# Eye aim: vanilla adult and standing player are both about 1.62 m above their equal foot level.
pitch=-math.degrees(math.atan2((ny+1.62)-(py+1.62),distance))
# Test staging only. No route coordinates passed to operator.
player=vec(6,'Pos','d',[px,py,pz])+vec(5,'Rotation','f',[yaw,pitch])+vec(6,'Motion','d',[0,0,0])+tag(8,'Dimension',s('minecraft:overworld'))+num(3,'playerGameType',0)+num(2,'Air',300)+num(5,'Health',20)+num(3,'foodLevel',20)+num(5,'foodSaturationLevel',5)+num(1,'OnGround',1)+num(3,'SelectedItemSlot',0)+tag(9,'Inventory',struct.pack('>Bi',10,2)+item(1,'minecraft:emerald',12)+item(2,'minecraft:compass',1))+b'\0'
out=raw[:i]+tag(10,'Player',player)+raw[i:]
shutil.copytree(src,dst,ignore=shutil.ignore_patterns('session.lock'))
(dst/'level.dat').write_bytes(gzip.compress(out,mtime=0))
sha=lambda f:hashlib.sha256(f.read_bytes()).hexdigest()
before={str(f.relative_to(src)):sha(f) for f in src.rglob('*') if f.is_file() and f.name!='session.lock'}
after={str(f.relative_to(dst)):sha(f) for f in dst.rglob('*') if f.is_file()}
assert set(before)==set(after) and sorted(x for x in before if before[x]!=after[x])==['level.dat']
print(json.dumps({'source':str(src),'destination':str(dst),'files':len(before),'only_changed':['level.dat'],'source_level_sha256':before['level.dat'],'prepared_level_sha256':after['level.dat'],'seed':2029,'level_change':'add Data.Player only','merchant_and_terrain':'copied, no changes','cold_start':'unverified until GUI','distance_blocks':distance,'staging_floor_column':floor_column,'saved_cartographer_uuid':str(entity_uuid(npc)),'saved_cartographer_offers_unused':len(original_offers),'yaw_pitch':[yaw,pitch]},indent=2))
