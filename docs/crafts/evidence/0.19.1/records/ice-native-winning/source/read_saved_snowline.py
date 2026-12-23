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
root=Path('close-crafts/brush/run-natural-winning-ice-v2-735/CloseBrushSynthetic/playerdata')
for p in root.glob('*.dat'):
 raw=gzip.decompress(p.read_bytes());o=NBT(raw).root()
 for item in o.get('Inventory',[]):
  if item.get('id')=='riftstrata:record_snowline':print(json.dumps({'file':p.name,'player_uuid':o.get('UUID'),'playerGameType':o.get('playerGameType'),'dimension':o.get('Dimension'),'position':o.get('Pos'),'record':item},ensure_ascii=False))
