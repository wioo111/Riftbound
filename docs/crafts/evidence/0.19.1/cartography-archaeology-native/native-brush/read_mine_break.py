from pathlib import Path
import struct,zlib,gzip,io,json,sys
class NBT:
 def __init__(self,b):self.f=io.BytesIO(b)
 def read(self,fmt):return struct.unpack('>'+fmt,self.f.read(struct.calcsize('>'+fmt)))[0]
 def s(self):return self.f.read(self.read('H')).decode('utf-8','replace')
 def payload(self,t):
  if t in [1,2,3,4,5,6]:return self.read({1:'b',2:'h',3:'i',4:'q',5:'f',6:'d'}[t])
  if t==7:return self.f.read(self.read('i'))
  if t==8:return self.s()
  if t==9:
   u=self.read('B');return [self.payload(u) for _ in range(self.read('i'))]
  if t==10:
   a={}
   while (u:=self.read('B')):k=self.s();a[k]=self.payload(u)
   return a
  if t in [11,12]:return [self.read('i' if t==11 else 'q') for _ in range(self.read('i'))]
  raise ValueError(t)
 def root(self):
  t=self.read('B');_=self.s();return self.payload(t)
root=Path(sys.argv[1]) if len(sys.argv)>1 else Path('close-crafts/brush/run-mine-and-break-948123/CloseBrushSynthetic')
target=(-2328,38,-415)
def load(area,cx,cz):
 f=root/area/f'r.{cx>>5}.{cz>>5}.mca'
 if not f.exists():return None
 data=f.read_bytes(); k=(cx&31)+(cz&31)*32
 off=int.from_bytes(data[k*4:k*4+3],'big')*4096
 if not off:return None
 n=int.from_bytes(data[off:off+4],'big');t=data[off+4];body=data[off+5:off+4+n]
 if t==2:body=zlib.decompress(body)
 elif t==1:body=gzip.decompress(body)
 return NBT(body).root()
def state(x,y,z):
 ch=load('region',x>>4,z>>4)
 sec=next(s for s in ch['sections'] if s['Y']==y>>4)
 states=sec['block_states'];pal=states['palette']
 if len(pal)==1:return pal[0]
 bits=max(4,(len(pal)-1).bit_length());per=64//bits
 i=((y&15)<<8)|((z&15)<<4)|(x&15)
 return pal[((states['data'][i//per] & ((1<<64)-1))>>(i%per*bits))&((1<<bits)-1)]
c=load('region',target[0]>>4,target[2]>>4)
tiles=[t for t in c['block_entities'] if [t.get('x'),t.get('y'),t.get('z')]==list(target)]
drops=[]
for dx in range(-2,3):
 for dz in range(-2,3):
  chunk=load('entities',(target[0]>>4)+dx,(target[2]>>4)+dz)
  if not chunk:continue
  for e in chunk.get('Entities',[]):
   if e.get('id')=='minecraft:item' and e.get('Item',{}).get('id')=='minecraft:prismarine_crystals':drops.append({'pos':e.get('Pos'),'count':e['Item']['Count']})
players=[]
for p in (root/'playerdata').glob('*.dat'):
 d=NBT(gzip.decompress(p.read_bytes())).root()
 matches=[x for x in d.get('Inventory',[]) if x.get('id')=='minecraft:prismarine_crystals']
 if matches:players.extend(matches)
summary={'site':target,'status':c['Status'],'block_after':state(*target),'block_entity':tiles,'nearby_reward_entities_25_chunks':drops,'saved_player_inventory_reward':players}
print(json.dumps(summary,indent=2))
assert summary['block_after']['Name'] in ('minecraft:water','minecraft:air','minecraft:cave_air') and not tiles and not drops and not players
