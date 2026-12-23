from pathlib import Path
import struct,zlib,gzip,io,json
root=Path('close-crafts/brush/run-brush-12001/CloseBrushSynthetic')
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
root=Path('close-crafts/brush/run-natural-winning-ice-735/CloseBrushSynthetic/region')
for p in root.glob('r.-24*.4*.mca'):
 data=p.read_bytes()
 for k in range(1024):
  off=int.from_bytes(data[k*4:k*4+3],'big')*4096
  if not off:continue
  n=int.from_bytes(data[off:off+4],'big');t=data[off+4];body=data[off+5:off+4+n]
  if t==2:body=zlib.decompress(body)
  elif t==1:body=gzip.decompress(body)
  chunk=NBT(body).root()
  xx,zz=chunk.get('xPos'),chunk.get('zPos')
  if (xx,zz)==(-7838,1357):print('START_CHUNK',xx,zz,chunk.get('Status'),chunk.get('structures',{}).get('starts',{}).get('riftstrata:shallow_ice_temple'))
  for tile in chunk.get('block_entities',[]):
   if 'ice_temple_record' in tile.get('LootTable',''):print('ACTUAL_ORIGINAL_BOX',tile)
  for key,st in chunk.get('structures',{}).get('starts',{}).items():
   if 'ice_temple' in key and st.get('id')!='INVALID':print('ACTUAL_NATIVE_START',xx,zz,chunk.get('Status'),st)
