from pathlib import Path
import struct,gzip,zlib,io,sys,json,hashlib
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
  if t in (11,12):return [self.read('i' if t==11 else 'q') for _ in range(self.read('i'))]
  raise ValueError(t)
 def root(self):
  t=self.read('B');self.s();return self.payload(t)
root=Path(sys.argv[1]);sha=lambda p:hashlib.sha256(p.read_bytes()).hexdigest()
def load(area,cx,cz):
 p=root/area/f'r.{cx>>5}.{cz>>5}.mca';d=p.read_bytes();k=((cx&31)+(cz&31)*32);off=int.from_bytes(d[k*4:k*4+3],'big')*4096
 assert off
 n=int.from_bytes(d[off:off+4],'big');t=d[off+4];body=d[off+5:off+4+n];body=zlib.decompress(body) if t==2 else gzip.decompress(body) if t==1 else body
 return NBT(body).root()
def pos(n):
 def signed(v,b):return v-(1<<b) if v&(1<<(b-1)) else v
 return signed((n>>38)&((1<<26)-1),26),signed(n&4095,12),signed((n>>12)&((1<<26)-1),26)
d=root/'data/riftstrata_wayfinding_directory.dat';directory=NBT(gzip.decompress(d.read_bytes())).root()['data'];m={i:root/f'data/map_{i}.dat' for i in (2,3)}
summary={'directorySha':sha(d),'entries':[{**row,'DecodedAnchor':pos(row['Anchor'])} for row in directory['Entries']],'demolitions':[{**row,'DecodedAnchor':pos(row['Anchor'])} for row in directory['Demolitions']],'rechart2':directory['Recharts']['2'],'mapData':{str(i):{'sha':sha(p),'keys':list(NBT(gzip.decompress(p.read_bytes())).root()['data'].keys())} for i,p in m.items()},'structures':[],'playerMapInventory':[]}
for x,z in ((83,-118),(9,-17)):
 ch=load('region',x,z);structure=ch['structures']['starts']['riftstrata:corruption_rift'];summary['structures'].append({'chunk':[x,z],'status':ch['Status'],'id':structure['id'],'children':structure['Children']})
for p in (root/'playerdata').glob('*.dat'):
 if p.stem not in ('1fbe64d2-a544-4800-a361-8851953171cc','1fbe64d2-a544-4800-a361-8851953171cd'):continue
 inv=NBT(gzip.decompress(p.read_bytes())).root()['Inventory']
 summary['playerMapInventory'].append({'syntheticId':p.stem,'maps':[x for x in inv if x.get('id')=='minecraft:filled_map']})
assert all(r['status']=='minecraft:full' for r in summary['structures'])
assert (1321,64,-1878) in [pos(x['Anchor']) for x in directory['Demolitions']]
assert (137,98,-262) in [pos(x['Anchor']) for x in directory['Entries'] if not x['Ruined']]
assert directory['Recharts']['2']['tag']['map']==3
print(json.dumps(summary,indent=2))
