"""Deterministic source for one compact, naturally seated observatory root."""
import gzip,struct,io,sys
from pathlib import Path
p=lambda fmt,*v:struct.pack('>'+fmt,*v)
def s(v):
 b=v.encode();return p('H',len(b))+b
def payload(kind,v):
 if kind==1:return p('b',v)
 if kind==3:return p('i',v)
 if kind==8:return s(v)
 if kind==9:
  t,vs=v;return p('Bi',t,len(vs))+b''.join(payload(t,a) for a in vs)
 if kind==10:return b''.join(p('B',t)+s(k)+payload(t,a) for k,(t,a) in v.items())+b'\0'
 raise ValueError(kind)
EXTRA={(6,1,8):'sea_lantern',(6,1,6):'amethyst_block',(10,1,6):'amethyst_block',
 (8,1,6):'polished_basalt',(8,2,6):'copper_block',(8,3,6):'copper_block',(8,4,6):'tinted_glass',
 (4,1,12):'barrel',(9,1,6):'lodestone'}
SCREENS={
 (6,2,6):'copper_block',(10,2,6):'copper_block',
 **{(x,3,6):'polished_deepslate' for x in (5,6,7,9,10)}
}
def emit(screened=False):
 rows={(x,0,z):'polished_deepslate' for x in range(4,11) for z in range(6,13)}|EXTRA
 if screened:rows|=SCREENS
 states=sorted(set(rows.values()))
 blocks=[]
 for pos,key in sorted(rows.items()):
  node={'pos':(9,(3,pos)),'state':(3,states.index(key))}
  if key=='barrel':node['nbt']=(10,{'id':(8,'minecraft:barrel'),
       'LootTable':(8,'riftstrata:chests/wilderness/star_compact')})
  blocks.append(node)
 palette=[]
 for key in states:
  state={'Name':(8,'minecraft:'+key)}
  if key=='polished_basalt':state['Properties']=(10,{'axis':(8,'y')})
  if key=='barrel':state['Properties']=(10,{'facing':(8,'east'),'open':(8,'false')})
  palette.append(state)
 raw=b'\x0a\0\0'+payload(10,{'DataVersion':(3,3465),'size':(9,(3,[17,14,19])),'entities':(9,(10,[])),
   'palette':(9,(10,palette)),'blocks':(9,(10,blocks))})
 out=io.BytesIO()
 with gzip.GzipFile(fileobj=out,mode='wb',mtime=0,filename='') as gz:gz.write(raw)
 return out.getvalue()
if __name__=='__main__':
 if len(sys.argv)!=2 or sys.argv[1] not in ('--check','--write'):raise SystemExit('choose --check or --write')
 folder=Path(__file__).resolve().parent.parent/'src/main/resources/data/riftstrata/structures/far_rift/sites'
 for suffix,variant in (('compact',False),('screened',True)):
  target=folder/f'starlit_observatory_{suffix}.nbt'
  b=emit(variant)
  if sys.argv[1]=='--write':
   target.parent.mkdir(parents=True,exist_ok=True);target.write_bytes(b)
  elif target.read_bytes()!=b:raise SystemExit(f'template differs: {target.name}')
