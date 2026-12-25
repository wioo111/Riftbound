"""Actual original root NBT plus exact saved-profile/fresh vent transaction model; no native runtime."""
from pathlib import Path
from check_full_marine_assets import data
from abyss_districts import R
S='minecraft:soul_sand';U='minecraft:bubble_column';W='minecraft:water';UP=(U,(('drag','false'),));WATER=(W,());SOUL=(S,());DOWN=(U,(('drag','true'),))
for name in ('trench_living_route','thermal_living_route','trench_living_wreck_pocket_route'):
 rows,_=data(R/(name+'.nbt'));assert rows[(4,36,8)]==(SOUL,None)
 assert all(rows[(4,y,8)]==(UP,None) and rows[(4,y,9)]==(WATER,None) for y in range(37,48))
 assert rows[(4,48,8)]==rows[(4,48,9)]==(WATER,None)

def profile(role,top,tag):
 return tag is None or tag==('byte',1) and role=='ROOT' and 48<top<=383
assert profile('ROOT',48,None) and profile('ROOT',300,None) and profile('ROOT',49,('byte',1)) and profile('ROOT',383,('byte',1))
for r,t,value in [('BODY',60,('byte',1)),('ROOT',48,('byte',1)),('ROOT',49,('byte',0)),('ROOT',49,('int',1)),('ROOT',384,('byte',1))]:assert not profile(r,t,value)
# Model original exact state review, bounded single-column transition and failure rollback;
# actual Forge readback, natural fluid propagation and breathing remain independent native QA.
def transact(top,actual,wanted,old=False,blocked=(),fail=None):
 src=actual.copy();mask=wanted.copy()
 if old:return actual,wanted,True
 if not 48<top<=383 or actual.get(36)!=SOUL or wanted.get(36)!=SOUL:return src,mask,False
 if any(y in blocked or (wanted.get(y)!=UP or actual.get(y)!=UP if y<48 else wanted.get(y)!=WATER or actual.get(y) not in (WATER,UP)) for y in range(37,top+1)):return src,mask,False
 changed=[]
 for y in range(48,top+1):
  if actual[y]==UP:continue
  if y==fail:
   for q in reversed(changed):actual[q]=WATER
   return actual,wanted,False
  actual[y]=UP;changed.append(y)
 for y in range(48,top+1):wanted[y]=UP
 return actual,wanted,True
cases=0
for top in (49,68,304,383):
 wanted={36:SOUL,**{y:UP for y in range(37,48)},**{y:WATER for y in range(48,top+1)}}
 a,m,ok=transact(top,wanted.copy(),wanted.copy());assert ok and all(a[y]==m[y]==UP for y in range(37,top+1))
 a,m,ok=transact(top,wanted.copy(),wanted.copy(),old=True);assert ok and a==m==wanted
 for y in (36,40,48,top):
  b=wanted.copy();b[y]=DOWN;a,m,ok=transact(top,b.copy(),wanted.copy());assert not ok and a==b and m==wanted
  if y>36:a,m,ok=transact(top,wanted.copy(),wanted.copy(),blocked=(y,));assert not ok and a==m==wanted
 for fail in (48,top):
  a,m,ok=transact(top,wanted.copy(),wanted.copy(),fail=fail);assert not ok and a==m==wanted
 cases+=11
source=(Path(__file__).resolve().parents[2]/'src/main/java/dev/riftstrata/world/abyss/MarineAdaptivePiece.java').read_text()
for token in ('if(!extendedVent)return true','if(!inChunk(proto.getPos(),base))return true','protectedAt(protection,q)','proto.getBlockEntity(q)!=null','expected.put(local(4,y,8),up)','tag.getByte("MarineVent")==1','p.extendedVent()==extendedVent','rollbackVent(region,proto,changed,up,water)'):assert token in source,token
assert source.index('!beMatches(region,c)')<source.index('!establishExtendedVent(region,proto,writable,protection,expected)')<source.index('!MarineFreshSettlement.capture(region,proto,rootKey,expected)')
print('three real source ROOT NBT, old/malformed and boundary profiles, protected/failed local transaction models',cases,'continuous up-chain; native verification pending')
