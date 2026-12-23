import sys, struct, io, gzip, zlib, uuid, json
from pathlib import Path
def nbt(data):
 s=io.BytesIO(data)
 def num(f):
  n=struct.calcsize('>'+f); return struct.unpack('>'+f,s.read(n))[0]
 def string():return s.read(num('H')).decode('utf8','replace')
 def tag(t):
  if t in range(1,7):return num(dict(zip(range(1,7),'bhiqfd'))[t])
  if t==7:return s.read(num('i'))
  if t==8:return string()
  if t==9:
   kind=num('B');return [tag(kind) for _ in range(num('i'))]
  if t==10:
   a={}
   while v:=num('B'):
    k=string();a[k]=tag(v)
   return a
  if t in (11,12):return [num('i' if t==11 else 'q') for _ in range(num('i'))]
  raise ValueError(t)
 root=num('B');string();return tag(root)
def scan(directory,target):
 found=[]
 for path in sorted(directory.glob('*.mca')):
  with path.open('rb') as f:
   hdr=f.read(4096)
   for i in range(1024):
    o=int.from_bytes(hdr[4*i:4*i+3],'big')
    if not o:continue
    f.seek(o*4096);length=int.from_bytes(f.read(4),'big');kind=f.read(1)[0];raw=f.read(length-1)
    assert kind in (1,2,3),(path,kind)
    root=nbt({1:gzip.decompress,2:zlib.decompress,3:lambda x:x}[kind](raw))
    for e in root.get('Entities',[]):
     if 'UUID' not in e:continue
     uid=str(uuid.UUID(bytes=struct.pack('>4i',*e['UUID'])))
     if uid==target:
      vals={k:e[k] for k in ('id','Health','Pos','Motion','Low','Managed','MatriarchOpen','MatriarchShellBroken','Retreat','CourtPhase','DeathTime') if k in e}
      vals.update(region=path.name,region_slot=i,uuid=uid);found.append(vals)
 return found
if __name__=='__main__':
 path,uid=sys.argv[1:]
 print(json.dumps(scan(Path(path),uid),indent=2))
