import sys,math,collections,gzip,json
from pathlib import Path
sys.path.insert(0,'qa-repo/tools/fixtures/far_rift_life')
from collect_saved_population import read_chunk,Terrain,nbt_lite
a=Path('/tmp/rift61-grove-native-second/native-12001-grove2/Natural61Private');b=Path('/tmp/rift61-grove-route/native-12001-walk1/Natural61Private')
ts={(i,j):[Terrain(read_chunk(q/'region',i,j)) for q in (a,b)] for i in range(-231,-228) for j in range(-99,-96)}
d=[]
for x in range(-3686,-3669):
 for z in range(-1566,-1548):
  for y in range(63,77):
   p,q=ts[x//16,z//16];u,v=p.block(x,y,z),q.block(x,y,z)
   if u!=v:d.append(((x,y,z),u,v))
print('typed',len(d),collections.Counter((u,v) for _,u,v in d));print('typed_details',json.dumps(d))
for arm in (a,b):
 n=nbt_lite(gzip.decompress((arm/'level.dat').read_bytes()))['Data'];print('time',str(arm),n.get('DayTime'),n.get('Difficulty'))
 for i in range(-231,-228):
  for j in range(-99,-96):
   n=read_chunk(arm/'entities',i,j)
   if not n:continue
   for e in n.get('Entities',[]):
    pos=e.get('Pos',[]);dist=math.dist(pos,[-3677.59,68,-1556.5])
    if dist<18:print(e['id'],pos,round(dist,2),e.get('Item'),e.get('Health'),e.get('HurtTime'),e.get('UUID'))
p=nbt_lite(gzip.decompress((b/'playerdata/61000000-0000-4000-8000-000000006199.dat').read_bytes()));print('ACTOR', {k:p.get(k) for k in ['Pos','Health','HurtTime','Fire','Inventory']})
