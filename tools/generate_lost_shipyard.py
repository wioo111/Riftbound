"""Deterministic source for a small original-style dry dock gantry with no new floor."""
import gzip,struct,io,sys
from exploration_reward_loot import new_table, serialize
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
def outline(ruptured=False):
 rows={(4,1,10):'barrel:supply',(11,1,6):'barrel:treasure',(6,1,8):'sea_lantern'}
 for z in (7,11):
  for x in (5,11):
   for y in (1,2,3,4):rows[x,y,z]='stripped_spruce_log:y'
  for x in range(5,12):rows[x,5,z]='stripped_spruce_log:x'
  rows[8,4,z]='chain:y'
 for z in (8,9,10):rows[8,5,z]='stripped_spruce_log:z'
 for x in (6,10):
  for z in (9,10):rows[x,1,z]='spruce_planks'
 if ruptured:
  # One complete crane remains on the south gantry. The north bay is an
  # open working court between two shorter stumps, with no unsupported lumber.
  for x in range(5,12):del rows[x,5,7]
  for x in (5,11):del rows[x,4,7]
  for z in (8,9,10):del rows[8,5,z]
  del rows[8,4,7]
 return rows
def emit(ruptured=False):
 rows=outline(ruptured)
 state_key=lambda key: "barrel:state" if key.startswith("barrel:") else key
 states=sorted({state_key(key) for key in rows.values()})
 blocks=[]
 for pos,key in sorted(rows.items()):
  node={'pos':(9,(3,pos)),'state':(3,states.index(state_key(key)))}
  if key.startswith('barrel:'):
   node['nbt']=(10,{'id':(8,'minecraft:barrel'),'LootTable':(8,'riftstrata:chests/wilderness/shipyard_'+key.split(':')[1])})
  blocks.append(node)
 palette=[]
 for key in states:
  state={'Name':(8,'minecraft:'+key.split(':')[0])}
  if key.startswith(('stripped_spruce_log:','chain:')):state['Properties']=(10,{'axis':(8,key[-1])})
  if key.startswith('chain:'):state['Properties'][1]['waterlogged']=(8,'false')
  if key.startswith('barrel:'):state['Properties']=(10,{'facing':(8,'up'),'open':(8,'false')})
  palette.append(state)
 raw=b'\x0a\0\0'+payload(10,{'DataVersion':(3,3465),'size':(9,(3,[17,14,19])),'entities':(9,(10,[])),
   'palette':(9,(10,palette)),'blocks':(9,(10,blocks))})
 out=io.BytesIO()
 with gzip.GzipFile(fileobj=out,mode='wb',mtime=0,filename='') as gz:gz.write(raw)
 return out.getvalue()
if __name__=='__main__':
 if len(sys.argv)!=2 or sys.argv[1] not in ('--check','--write'):raise SystemExit('choose --check or --write')
 folder=Path(__file__).resolve().parent.parent/'src/main/resources/data/riftstrata/structures/far_rift/sites'
 for suffix,variant in (('compact',False),('ruptured',True)):
  target=folder/f'lost_shipyard_{suffix}.nbt'
  b=emit(variant)
  if sys.argv[1]=='--write':
   target.parent.mkdir(parents=True,exist_ok=True);target.write_bytes(b)
  elif target.read_bytes()!=b:raise SystemExit(f'template differs: {target.name}')

 for suffix in ("supply","treasure"):
  key="wilderness/shipyard_"+suffix
  target=folder.parents[2]/"loot_tables/chests"/(key+".json")
  data=serialize(new_table(key))
  if sys.argv[1]=="--write":
   target.parent.mkdir(parents=True,exist_ok=True);target.write_bytes(data)
  elif target.read_bytes()!=data:raise SystemExit(f"loot differs: {target.name}")
