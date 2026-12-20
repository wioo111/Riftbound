"""Deterministic source for one inactive Works elevator structure template."""
import gzip,struct,io,sys
from pathlib import Path
p=lambda fmt,*v:struct.pack('>'+fmt,*v)
def s(v):
 b=v.encode();return p('H',len(b))+b
def payload(kind,v):
 if kind==3:return p('i',v)
 if kind==8:return s(v)
 if kind==9:
  t,vs=v;return p('Bi',t,len(vs))+b''.join(payload(t,a) for a in vs)
 if kind==10:return b''.join(p('B',t)+s(k)+payload(t,a) for k,(t,a) in v.items())+b'\0'
 raise ValueError(kind)
def layout():
 # Complete authored collision volume within the existing 9x7x11 Works child envelope.
 # Physics relies on maintained oak doors, an intact base, and existing source-water cells.
 w={}
 for x in range(9):
  for y in range(7):
   for z in range(11):
    w[x,y,z]=('minecraft:stone_bricks' if y==0 or x in (0,8) or z in (0,10) else 'minecraft:air',{},None)
 def put(x,y,z,key,props=None,tag=None):w[x,y,z]=('minecraft:'+key,props or {},tag)
 for x in range(2,7):
  for z in range(7,9):put(x,1,z,'stone_bricks')
 # Dry ladder bay retrieves all floors; backing is inner sidewall x8.
 for y in range(1,7):put(7,y,4,'ladder',{'facing':'west','waterlogged':'false'})
 for x in range(3,8):
  for z in (2,3,4):
   if (x,z)!=(7,4):put(x,4,z,'stone_bricks')
 # Guard the upper perimeter while preserving a contiguous route door→floor→ladder.
 for x in range(3,8):put(x,5,1,'stone_brick_wall')
 for z in (2,3,4):put(2,5,z,'stone_brick_wall')
 put(3,5,5,'stone_brick_wall')
 for x in (5,6):put(x,5,5,'stone_brick_wall')
 put(7,5,5,'stone_brick_wall')
 # 1×4 source column with solid structural walls; the two nominal ends have vanilla doors.
 for y in range(1,5):
  for x,z in ((3,5),(5,5),(4,4),(4,6)):put(x,y,z,'stone_bricks')
 for x,z in ((3,5),(5,5),(4,6)):put(x,5,z,'stone_bricks')
 # Stable footing remains below the replaceable placeholder, keeping wet repair local.
 put(4,1,5,'chiseled_stone_bricks')
 for y in range(2,6):put(4,y,5,'water',{'level':'0'})
 # Head above the water surface is free, and each door spans 2 blocks.
 for z,bottom in ((6,2),(4,5)):
  for y,half in ((bottom,'lower'),(bottom+1,'upper')):
   put(4,y,z,'oak_door',{'facing':'north','half':half,'hinge':'left','open':'false','powered':'false'})
 # Visual marker and plain vanilla sign; player supplies their own Soul Sand.
 put(2,2,7,'stone_bricks')
 put(2,2,8,'oak_wall_sign',{'facing':'south','waterlogged':'false'},{
   'id':(8,'minecraft:sign'),
   'front_text':(10,{'messages':(9,(8,['{"text":"古代升降井"}','{"text":"井底换成灵魂沙"}',
       '{"text":"Lift: soul sand"}','{"text":"under the water"}'])),'color':(8,'black')}),
 })
 put(3,1,8,'sea_lantern')
 put(4,4,2,'sea_lantern')
 for y in (1,2):put(4,y,10,'air')
 put(4,1,10,'jigsaw',{'orientation':'south_up'},{'id':(8,'minecraft:jigsaw'),'joint':(8,'aligned'),
    'name':(8,'riftbound:ancient/entry'),'target':(8,'riftbound:ancient/entry'),'pool':(8,'minecraft:empty'),'final_state':(8,'minecraft:air')})
 return w
def emit():
 rows=layout()
 states=sorted({(name,tuple(sorted(props.items()))) for name,props,_ in rows.values()})
 blocks=[]
 for pos,(name,properties,tag) in sorted(rows.items()):
  node={'pos':(9,(3,pos)),'state':(3,states.index((name,tuple(sorted(properties.items())))))}
  if tag:node['nbt']=(10,tag)
  blocks.append(node)
 palette=[]
 for name,props in states:
  state={'Name':(8,name)}
  if props:state['Properties']=(10,{k:(8,v) for k,v in props})
  palette.append(state)
 raw=b'\x0a\0\0'+payload(10,{'DataVersion':(3,3465),'size':(9,(3,[9,7,11])),'entities':(9,(10,[])),
   'palette':(9,(10,palette)),'blocks':(9,(10,blocks))})
 out=io.BytesIO()
 with gzip.GzipFile(fileobj=out,mode='wb',mtime=0,filename='') as gz:gz.write(raw)
 return out.getvalue()
if __name__=='__main__':
 if len(sys.argv)!=2 or sys.argv[1] not in ('--check','--write'):raise SystemExit('choose --check or --write')
 target=Path(__file__).resolve().parent.parent/'src/main/resources/data/riftbound/structures/ancient/facility_elevator_works.nbt'
 b=emit()
 if sys.argv[1]=='--write':
  target.parent.mkdir(parents=True,exist_ok=True);target.write_bytes(b)
 elif target.read_bytes()!=b:raise SystemExit('template differs')
