#!/usr/bin/env python3
"""Source/model negative controls for exact completed-receipt hook.
Native Forge ASM and actual external writer/lighting remain separate tests.
"""
from pathlib import Path
import gzip
import numpy as np
R=Path(__file__).resolve().parents[1]
J=(R/'src/main/java/dev/riftstrata/world/lostvillage/LostVillageProductionLateFeature.java').read_text()
for token in ('target.getClass()!=ProtoChunk.class','target.isUpgrading()','target.isOldNoiseGeneration()',
              'target.getStatus().isOrAfter(ChunkStatus.FULL)','completed.get(key)','receipt.initial().chunk().equals(target.getPos())',
              'q.getY()>=low&&q.getY()<=high+3','receipt.routeCells().contains(pos)','pos.getY()<=bearing.high()','pos.getY()==bearing.low()&&!LostVillageProductionPiece.stable(proposed,pos)',
              'witness.get().fresh()','witness.get().lateVerified()','sameRefs(target,receipt.references())',
              'box.isInside(pos))return false','!before.hasBlockEntity()&&before.equals(proposed)','receipt.externalBlocked().incrementAndGet()==1','RIFTSTRATA_LOST_VILLAGE_EXTERNAL_GUARD_TOTAL',
              'if(stableY<=oldFoot)break;else continue','bearings.put(column(bottom),new Bearing(stableY,bottom.getY()-1))',
              'previous==null?e.getValue():Math.min(e.getValue(),previous.low())'):
    assert token in J,token
hook=J[J.index('public static boolean protectsExternalWrite'):J.index('private static List<BoundingBox> copy')]
assert not any(t in hook for t in ('getChunkNow','getChunk(','setBlock(','getBlockEntity(','setChanged('))
mask=np.frombuffer(gzip.decompress((R/'src/main/resources/data/riftstrata/lost_village_production/column-mask.bin.gz').read_bytes()),dtype='uint8').reshape(144,144,2)
def protected(pos,*,fresh=True,exact_class=True,full=False,upgrading=False,old=False,same_chunk=True,receipt=True,late=True,refs=True,foreign=False,same_state=False,be=False,stable_replacement=False,route=frozenset(),bearing=None):
 if not(fresh and exact_class and not full and not upgrading and not old and same_chunk and receipt and late and refs and not foreign):return False
 x,y,z=pos
 own=False
 if 0<=x<144 and 0<=z<144:
  lo,hi=map(int,mask[x,z]);own=hi!=255 and lo<=y<=hi+3
 else:own=pos in route
 if bearing and bearing[:2]==(x,z):own|=bearing[2]<y<=bearing[3] or y==bearing[2] and not stable_replacement
 return own and (be or not same_state)
# Concrete current source col: exact retained typed lower..high+3 and only recorded below.
x,z=72,142;lo,hi=map(int,mask[x,z]);p=(x,lo,z)
assert protected(p) and protected((x,hi+3,z)) and not protected((x,hi+4,z))
assert not protected((x,lo-1,z))
bearing=(x,z,lo-5,lo-1);assert protected((x,lo-5,z),bearing=bearing) and not protected((x,lo-6,z),bearing=bearing)
assert not protected((x+1,lo-5,z),bearing=bearing)
assert not protected((x,lo-5,z),bearing=bearing,stable_replacement=True)
assert protected(p,same_state=True,be=True)
route=frozenset({(72,24,144),(72,25,144)});assert protected((72,24,144),route=route)
assert not protected((73,24,144),route=route)
for key,value in (('fresh',False),('exact_class',False),('full',True),('upgrading',True),('old',True),('same_chunk',False),('receipt',False),('late',False),('refs',False),('foreign',True),('same_state',True)):
    assert not protected(p,**{key:value}),key
# Regression: an immediate full fill is not proof of the originally lower
# bearing; detect actual hidden air, retain extended actual bearing y=2.
def chain(states,bottom,old):
    gaps=[];guard=[]
    for y in range(bottom-1,-1,-1):
        state=states[y];guard.append(y)
        if state=='stable':
            if y<=old:return y,gaps,guard
        elif state=='air':gaps.append(y)
    raise ValueError('no actual native footing')
assert chain({2:'stable',3:'air',4:'stable',5:'stable',6:'stable'},7,3)==(2,[3],[6,5,4,3,2])
assert chain({2:'stable',3:'stable',4:'air',5:'stable',6:'stable'},7,3)==(3,[4],[6,5,4,3])
print('LOST_VILLAGE_EXTERNAL_WRITE_STATIC 11 negative guards + stable-bearing/identical-BE controls, exact authored/route/bearing boundaries and two hidden-support regressions; native hook not run')
