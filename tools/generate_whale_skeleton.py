"""Deterministic source for two original-style whale ribs and a spine with no floor."""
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
def outline(fractured=False):
 rows={(4,1,10):'barrel',(6,1,8):'sea_lantern'}
 for z in (7,10):
  for x in (5,11):
   for y in (1,2,3):rows[x,y,z]='bone_block:y'
  for x in range(5,12):rows[x,4,z]='bone_block:x'
 for z in range(6,13):rows[8,5,z]='bone_block:z'
 if fractured:
  # The near rib is split at its crown; both grounded shoulders remain.
  # The remaining spine still rests on the intact far rib.
  for x in (7,8,9):del rows[x,4,7]
  for z in (6,7,8):del rows[8,5,z]
 return rows
def emit(fractured=False):
 rows=outline(fractured)
 states=sorted(set(rows.values()))
 blocks=[]
 for pos,key in sorted(rows.items()):
  node={'pos':(9,(3,pos)),'state':(3,states.index(key))}
  if key=='barrel':node['nbt']=(10,{'id':(8,'minecraft:barrel'),'LootTable':(8,'riftstrata:chests/wilderness/whale')})
  blocks.append(node)
 palette=[]
 for key in states:
  state={'Name':(8,'minecraft:'+key.split(':')[0])}
  if key.startswith('bone_block:'):state['Properties']=(10,{'axis':(8,key[-1])})
  if key=='barrel':state['Properties']=(10,{'facing':(8,'up'),'open':(8,'false')})
  palette.append(state)
 raw=b'\x0a\0\0'+payload(10,{'DataVersion':(3,3465),'size':(9,(3,[17,14,19])),'entities':(9,(10,[])),
   'palette':(9,(10,palette)),'blocks':(9,(10,blocks))})
 out=io.BytesIO()
 with gzip.GzipFile(fileobj=out,mode='wb',mtime=0,filename='') as gz:gz.write(raw)
 return out.getvalue()
if __name__=='__main__':
 if len(sys.argv)!=2 or sys.argv[1] not in ('--check','--write'):raise SystemExit('choose --check or --write')
 folder=Path(__file__).resolve().parent.parent/'src/main/resources/data/riftstrata/structures/far_rift/sites'
 for suffix,variant in (('compact',False),('fractured',True)):
  target=folder/f'whale_skeleton_{suffix}.nbt'
  b=emit(variant)
  if sys.argv[1]=='--write':
   target.parent.mkdir(parents=True,exist_ok=True);target.write_bytes(b)
  elif target.read_bytes()!=b:raise SystemExit(f'template differs: {target.name}')
