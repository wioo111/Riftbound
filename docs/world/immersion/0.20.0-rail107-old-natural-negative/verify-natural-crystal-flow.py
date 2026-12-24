"""Independent read-only exact old-native -> current native crystal replacement explanation; no world writes or JVM."""
from pathlib import Path
from zipfile import ZipFile
from collections import deque
import sys,json,hashlib,gzip,uuid
W=Path('/workspace/scratch/8b668d397669');D=Path(__file__).resolve().parent
sys.path.insert(0,str(W/'qa-repo/tools/fixtures/far_rift_life'))
from collect_saved_population import read_chunk,palette,nbt_lite
H=lambda f:hashlib.sha256(f.read_bytes()).hexdigest()
old=D/'old';cur=D/'current';ws=[old/'RailOld107Synthetic',cur/'RailOld107Synthetic']
for d,w,raw in zip((old,cur),ws,('8e32cd760630664775a2f3f0fd21a0005adcb022c64d4411bdce6a1f671f1b49','b363fd2f3ea5fbbbc9184f51cdda976108f0faabd31c6f703af8ab07795c5379')):
 rec=json.loads((d/'terminal.json').read_text())
 assert rec['raw_sha']==H(d/'native.log')==raw and rec['exit']==0 and rec['eof']
 assert rec['world_after']=={f.relative_to(w).as_posix():H(f) for f in sorted(w.rglob('*')) if f.is_file() and f.name!='session.lock'}
assert H(cur/'offline-conversion.json')=='c8222f65014f9359d6daf6e07104a65563cf9a8569c603568154f562756d9c31'
assert json.loads((cur/'offline-conversion.json').read_text())['registry']['preserved_mod_block_count']==99
cache=[{},{}];section=[{},{}]
def block(i,p):
 x,y,z=p;k=x>>4,z>>4
 if k not in cache[i]:cache[i][k]=read_chunk(ws[i]/'region',*k)
 c=cache[i][k]
 assert c and c['Status']=='minecraft:full'
 t=k,y>>4
 if t not in section[i]:section[i][t]=next((a for a in c['sections'] if a['Y']==y//16),None)
 s=section[i][t]
 return palette(s['block_states'],(y%16)*256+(z%16)*16+x%16,4) if s is not None else {'Name':'minecraft:air'}
target=(17,-34,132);source=(23,-26,136);support=(17,-35,132)
assert block(0,target)=={'Name':'riftbound:life_crystal_block'} and block(1,target)=={'Name':'minecraft:water','Properties':{'level':'8'}}
assert block(0,support)==block(1,support)=={'Name':'minecraft:deepslate','Properties':{'axis':'y'}}
assert block(0,source)==block(1,source)=={'Name':'minecraft:water','Properties':{'level':'8'}}
q=deque([source]);parent={source:None}
# Inverse trace toward true known target; do not roam new chunks.
while q:
 p=q.popleft()
 if p==target:break
 for dx,dy,dz in ((1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1)):
  a=(p[0]+dx,p[1]+dy,p[2]+dz)
  if a in parent or not(16<=a[0]<=24 and -34<=a[1]<=-26 and 131<=a[2]<=137):continue
  if block(1,a)['Name']=='minecraft:water':parent[a]=p;q.append(a)
assert target in parent
path=[];p=target
while p is not None:path.append(dict(pos=p,old=block(0,p),current=block(1,p)));p=parent[p]
path.reverse()
assert any(v['old']['Name']=='minecraft:air' and v['current']['Name']=='minecraft:water' for v in path)
prior=cache[0][(1,8)];after=cache[1][(1,8)]
pending=[t for t in prior['fluid_ticks'] if (t['x'],t['y'],t['z'])==source]
assert len(pending)==1 and pending[0]['i']=='minecraft:flowing_water'
assert after['LastUpdate']-prior['LastUpdate']==213 and not any((t['x'],t['y'],t['z'])==source for t in after['fluid_ticks'])
def nearby(i,ns):
 out=[]
 for cx in range(0,3):
  for cz in range(7,10):
   c=read_chunk(ws[i]/'entities',cx,cz)
   if not c:continue
   for e in c.get('Entities',[]):
    if e.get('id')!='minecraft:item' or e.get('Item',{}).get('id')!=ns+':life_crystal':continue
    p=e['Pos']
    if abs(p[0]-17)<2 and abs(p[1]+34)<2 and abs(p[2]-132)<2:
     out.append({k:e[k] for k in ('UUID','Pos','Item','Age','PickupDelay') if k in e})
 return out
a,b=nearby(0,'riftbound'),nearby(1,'riftstrata')
assert not a and len(b)==1 and b[0]['Item']=={'id':'riftstrata:life_crystal','Count':1}
assert b[0]['UUID']==[-1989508799,-2107161200,-1551524404,1158715210] and b[0]['Age']==124
b[0]['UUID_text']=str(uuid.UUID(bytes=b''.join((v&0xffffffff).to_bytes(4,'big') for v in b[0]['UUID'])))
print(json.dumps(dict(result='NATIVE_FLUID_REPLACEMENT_AND_RESOURCE_DROP_CONFIRMED',target=target,support_same=block(0,support),prior_last_update=prior['LastUpdate'],current_last_update=after['LastUpdate'],old_pending_tick=pending,real_connected_flow_path=path,old_nearby_life_crystal_items=a,current_native_life_crystal_items=b),indent=2))
