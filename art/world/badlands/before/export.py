"""Local development world source. Only issue placement commands in an empty test dimension.
The public tick hook is deliberately absent. Explicit start in an overworld flat test world
arms encounters. All positions in the world generator are X,Z,Y. NBT and commands use X,Y,Z.
"""
from world import *
import gzip,pathlib
from struct import pack
DEST=pathlib.Path('devpack')
NS='badlands_test'
MODULE=DEST/'data'/NS
FUN=MODULE/'functions'
STRUCT=MODULE/'structures'
OFF=64
def frame_text(s):
 raw=s.encode('utf-8')
 return pack('>H',len(raw))+raw
def tag(t,n,val):return bytes([t])+frame_text(n)+val
def i32(n,val):return tag(3,n,pack('>i',val))
def u8(n,val):return tag(1,n,pack('>b',val))
def string(n,s):return tag(8,n,frame_text(s))
def lst(n,t,arr):return tag(9,n,pack('>bi',t,len(arr))+b''.join(arr))
def triple(n,seq):return tag(9,n,pack('>bi3i',3,3,*seq))
def entry(s):
 name,_,ps=s.partition(':')
 r=string('Name','minecraft:'+name)
 if ps:r+=tag(10,'Properties',b''.join(string(*p.split('=')) for p in ps.split(','))+b'\x00')
 return r+b'\x00'
def tile(q):
 payload=string('id','minecraft:chest')
 if q in tables:payload+=string('LootTable',tables[q])
 else:payload+=lst('Items',10,[u8('Slot',i)+string('id','minecraft:'+n)+u8('Count',c)+b'\x00' for i,(n,c) in enumerate(loot[q])])
 return tag(10,'nbt',payload+b'\x00')
def function(name,lines):
 file=FUN/(name+'.mcfunction');file.parent.mkdir(parents=True,exist_ok=True)
 file.write_text('\n'.join(lines)+'\n',encoding='utf8')
def bookmarks():
 # Manual in-world spectator comparison. Never switch game modes or move a survival player.
 for row in pathlib.Path('localcams').read_text().splitlines():
  name,*coords=row.split()
  x,z,y,tx,tz,ty,fov,dusk=map(float,coords)
  yaw=math.degrees(math.atan2(x-tx,tz-z))
  pitch=math.degrees(math.atan2(y-ty,hypot(tx-x,tz-z)))
  function('inspect/'+name,[f'execute if data storage {NS}:test complete as @s[gamemode=spectator] at @s if dimension minecraft:overworld run tp @s {x:.2f} {y+OFF-1.62:.2f} {z:.2f} {yaw:.3f} {pitch:.3f}'])
def export():
 STRUCT.mkdir(parents=True,exist_ok=True)
 (DEST/'pack.mcmeta').write_text(json.dumps(dict(pack=dict(pack_format=15,description='Local 1.20.1 development scene • empty flat world only')),ensure_ascii=False),encoding='utf8')
 # Pre-sort support blocks from low to high, then small parts, then containers.
 late=np.array([int(any(k in n for k in ('lantern','bell','ladder','rail','carpet','plate','_door','tripwire','lever','_bed','torch','pot','dead_bush','cactus','anvil')))+2*int(n.startswith('chest:')) for n in pal])
 pos=[triple('pos',(x,y,z)) for y in range(32) for z in range(32) for x in range(32)]
 build=[];cnt=0;total=0
 for y in range(0,H,32):
  for z in range(0,D,32):
   for x in range(0,W,32):
    a=V[x:x+32,z:z+32,y:y+32].transpose(2,1,0).flatten()
    keys=np.flatnonzero(a)
    if not len(keys):continue
    stateids,ids=np.unique(a[keys],return_inverse=True)
    st=[i32('state',j) for j in range(len(stateids))]
    states=lst('palette',10,[entry(pal[k]) for k in stateids])
    chunks=[]
    members=late[a[keys]]
    for idx in np.argsort(members,kind='stable'):
     k=int(keys[idx]);data=pos[k]+st[ids[idx]]
     if members[idx]>=2:data+=tile((x+k%32,z+(k//32)%32,y+k//1024))
     chunks.append(data+b'\0')
    raw=(b'\x0a\0\0'+i32('DataVersion',3465)+triple('size',(32,min(32,H-y),32))+states+
       lst('blocks',10,chunks)+lst('entities',10,[])+b'\0')
    name=f'c{x//32}_{z//32}_{y//32}'
    (STRUCT/(name+'.nbt')).write_bytes(gzip.compress(raw,3,mtime=0))
    cnt+=1;total+=len(keys)
    build.append(f'place template {NS}:{name} {x} {OFF+y} {z}')
 # Keep each placement step small. No load or tick tags or world access at export time.
 for j,line in enumerate(build):
  tail=[f'schedule function {NS}:stage/p{j+1} 3t replace'] if j+1<len(build) else [f'data modify storage {NS}:test complete set value 1b']
  function('stage/p'+str(j),[f'execute store success storage {NS}:test placed byte 1 run '+line]+[f'execute if data storage {NS}:test {{placed:1b}} run '+cmd for cmd in tail])
 bookmarks()
 function('build',[f'function {NS}:disable',f'data remove storage {NS}:test complete',f'data modify storage {NS}:test passed set value {{}}',f'function {NS}:stage/p0'])
 function('load_area',['forceload add 0 0 223 223'])
 function('release_area',['forceload remove 0 0 223 223'])
 function('entry',[f'execute if data storage {NS}:test complete run tp @s 91.5 {OFF+35} 198.5 180 0'])
 function('enable',[f'execute if data storage {NS}:test complete run data modify storage {NS}:test active set value 1b',f'function {NS}:watch'])
 function('disable',[f'data remove storage {NS}:test active',f'schedule clear {NS}:watch'])
 watch=[];store=NS+':test'
 for k,(box,spawns) in zones.items():
  x,z,y,xx,zz,yy=box
  guard=f'execute if data storage {store} active unless data storage {store} passed.{k} in minecraft:overworld if entity @a[gamemode=survival,x={x},y={OFF+y},z={z},dx={xx-x},dy={yy-y},dz={zz-z}]'
  if k=='alarm':guard+=f' if block 109 {OFF+35} 121 minecraft:tripwire_hook[powered=true]'
  watch.append(guard+f' run function {NS}:event/'+k)
  cmds=[f'data modify storage {store} passed.{k} set value 1b']
  for kind,X,Z,Y in spawns:
   cmds.append(f'summon riftstrata:{kind} {X+.5} {Y+OFF} {Z+.5} {{PersistenceRequired:1b,Tags:["badlands_local","badlands_{k}"]}}')
  function('event/'+k,cmds)
 function('watch',watch+[f'execute if data storage {store} active run schedule function {NS}:watch 2t replace'])
 print('templates',cnt,'blocks',total,'chests',len(loot),'tables',len(tables),'encounters',len(zones),'spawn sites',len(mobs))
if __name__=='__main__':export()
