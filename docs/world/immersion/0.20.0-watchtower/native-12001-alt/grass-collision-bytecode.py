from io import BytesIO
from zipfile import ZipFile
import hashlib
p='qa-common/compile/cp/0002-forge-1.20.1-47.3.0_mapped_official_1.20.1.jar'
with open(p,'rb') as f:assert hashlib.file_digest(f,'sha256').hexdigest()=='eb96cd01706be96697d7c6c76ab56bd015b219339a09ed291d0b9180a54ece55'
z=ZipFile(p)
def parse(name):
 raw=z.read(name+'.class');f=BytesIO(raw)
 def u(n):return int.from_bytes(f.read(n),'big')
 assert u(4)==0xcafebabe;f.read(4);size=u(2);cp=[None]*size;i=1
 while i<size:
  t=u(1)
  if t==1:cp[i]=(t,f.read(u(2)).decode('utf-8','replace'))
  elif t in (3,4):cp[i]=(t,f.read(4))
  elif t in (5,6):cp[i]=(t,f.read(8));i+=1
  elif t in (7,8,16,19,20):cp[i]=(t,u(2))
  elif t in (9,10,11,12,17,18):cp[i]=(t,u(2),u(2))
  elif t==15:cp[i]=(t,u(1),u(2))
  else:raise Exception(t)
  i+=1
 def utf(i):return cp[i][1]
 def ref(i):
  t,a,b=cp[i];nt=cp[b];return utf(cp[a][1])+'.'+utf(nt[1])+utf(nt[2])
 _,selfid,parentid=u(2),u(2),u(2);f.read(2*u(2))
 def member():
  f.read(2);n=utf(u(2));d=utf(u(2));a={}
  for _ in range(u(2)):
   k=utf(u(2));a[k]=f.read(u(4))
  code=a.get('Code');return n,d,code[8:8+int.from_bytes(code[4:8],'big')] if code else None
 for _ in range(u(2)):member()
 methods=[member() for _ in range(u(2))]
 return cp,ref,methods,utf(cp[parentid][1]),hashlib.sha256(raw).hexdigest()
base='net/minecraft/world/level/block/'
for item,parent in [('TallGrassBlock','BushBlock'),('BushBlock','Block'),('Block','state/BlockBehaviour')]:
 cp,ref,m,actual,h=parse(base+item);assert actual==base+parent and not any(n=='getCollisionShape' for n,d,c in m);print('INHERITS',item,actual,h,'no override')
cp,ref,m,parent,h=parse(base+'Blocks');c=next(c for n,d,c in m if n=='<clinit>');print('Blocks',h)
for off,op,key in [(4438,0xb8,'Properties.of('),(4447,0xb6,'Properties.replaceable('),(4450,0xb6,'Properties.noCollission('),(4477,0xb7,'TallGrassBlock.<init>('),(4480,0xb8,'Blocks.register('),(4483,0xb3,'Blocks.GRASSL')]:
 assert c[off]==op;actual=ref(int.from_bytes(c[off+1:off+3],'big'));assert key in actual;print('GRASS_REGISTER',off,actual)
cp,ref,m,parent,h=parse(base+'state/BlockBehaviour$Properties');c=next(c for n,d,c in m if n=='noCollission');print('Properties',h,c.hex());assert c.hex()=='2a03b5006e2a03b5008c2ab0';assert ref(int.from_bytes(c[3:5],'big')).endswith('.hasCollisionZ');print('NO_COLLISION sets hasCollision=false')
cp,ref,m,parent,h=parse(base+'state/BlockBehaviour');c=next(c for n,d,c in m if n=='getCollisionShape');print('BlockBehaviour',h,c.hex());assert c.hex()=='2ab4004799000c2b2c2db601b7a70006b801ceb0';assert ref(int.from_bytes(c[2:4],'big')).endswith('.hasCollisionZ');assert ref(int.from_bytes(c[17:19],'big')).startswith('net/minecraft/world/phys/shapes/Shapes.empty');print('FALSE branch returns Shapes.empty()')
cp,ref,m,parent,h=parse(base+'state/BlockBehaviour$BlockStateBase');c=next(c for n,d,c in m if n=='getCollisionShape' and 'CollisionContext' in d);print('BlockStateBase',h,c.hex());assert c.hex()=='2ab600ff2ab600712b2c2db601f0b0';assert 'Block.getCollisionShape' in ref(int.from_bytes(c[12:14],'big'))
print('PASS: exact mapped minecraft:grass collision is empty; static bytecode proof, not new player traversal')
