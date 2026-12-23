from zipfile import ZipFile
from pathlib import Path
import json,sys,re,hashlib
sys.path.insert(0,'qa-repo/tools/fixtures/far_rift_life')
from collect_saved_population import read_chunk
P=Path('/tmp/rift-watchtower-final-build/PRIVATE-IMMERSION-b7952dce-complete.jar');V=Path('qa-common/forge-server/libraries/net/minecraft/server/1.20.1-20230612.114412/server-1.20.1-20230612.114412-extra.jar');L=Path('/tmp/rift19-watchtower-probe/raised-12001.log')
for f,h in ((P,'bd5be8d14dc42110fe46610b27e9539c35746700405dd173495325a5c5a530d8'),(V,'16c690f52a92ef272f3e3a5a841cbb24dadff19da5a895885b9520c5a108be38'),(L,'35636edecf93b430320a5c3553124bff73aad00c07fbb280b6ebbbb28cb47a74')):
 with f.open('rb') as q: assert hashlib.file_digest(q,'sha256').hexdigest()==h
z=ZipFile(P);v=ZipFile(V)
def cfg(ns,key):
 f=f'data/{ns}/worldgen/structure_set/{key}.json';raw=(z if ns=='riftstrata' else v).read(f);print('INPUT',f,hashlib.sha256(raw).hexdigest());return json.loads(raw)['placement']
m=[('riftstrata','ancient_waystations',5),('riftstrata','abandoned_farm',1),('riftstrata','shallow_supply',1),('riftstrata','far_rift_gate',1),('riftstrata','long_night_villages',4),('riftstrata','shallow_library',2),('minecraft','villages',3),('minecraft','pillager_outposts',2)]
settings=[(ns,k,d,cfg(ns,k))for ns,k,d in m];w=cfg('riftstrata','ancient_watchtowers');mask=(1<<48)-1
class R:
 def __init__(self,s):self.s=(s^0x5deece66d)&mask
 def next(self,b):self.s=(self.s*0x5deece66d+11)&mask;return self.s>>(48-b)
 def ni(self,n):
  if n&(n-1)==0:return (n*self.next(31))>>31
  while True:
   a=self.next(31);b=a%n
   if a-b+n-1<2**31:return b
def candidate(seed,gx,gz,p):
 s=p['spacing'];t=p['separation'];r=R(seed+gx*341873128712+gz*132897987541+p['salt'])
 def n():return (r.ni(s-t)+r.ni(s-t))//2 if p.get('spread_type')=='triangular' else r.ni(s-t)
 return gx*s+n(),gz*s+n()
sites=[tuple(map(int,q))for q in re.findall(r'chunk=(-?\d+),(-?\d+) PASS',L.read_text())];assert len(sites)==9
donor=Path('qa-wildlife-20261223/runtime-20261222-184606/Wild275Synthetic')
for x,z0 in sites:
 assert candidate(12001,x//w['spacing'],z0//w['spacing'],w)==(x,z0)
 blocks=[]
 for ns,k,d,p in settings:
  s=p['spacing']
  for gx in range((x-d)//s,(x+d)//s+1):
   for gz in range((z0-d)//s,(z0+d)//s+1):
    q=candidate(12001,gx,gz,p)
    if abs(q[0]-x)<=d and abs(q[1]-z0)<=d:blocks.append((k,q,d))
 present=[(a,b)for a in range(x-2,x+3)for b in range(z0-2,z0+3)if read_chunk(donor/'region',a,b) is not None]
 print((x,z0),blocks,'existing',len(present))
