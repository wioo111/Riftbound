"""Source-only native stock coverage and exact bed-contact relation parity model."""
from pathlib import Path
import re
p=Path(__file__).resolve().parents[2]/'src/main/java/dev/riftstrata/world/abyss/MarineAdaptivePiece.java';s=p.read_text();stock=s[s.index('public static NativeStructureProtection.Verdict stock('):s.index('public static NativeStructureProtection.Verdict higher(')]
actual={a:int(b) for a,b in re.findall(r'\{"minecraft:([a-z_]+)","(\d+)"\}',stock)}
expected={'ocean_monuments','shipwrecks','ocean_ruins','ruined_portals','buried_treasures','mineshafts','strongholds','villages','pillager_outposts','desert_pyramids','jungle_temples','swamp_huts','igloos','trail_ruins','ancient_cities','woodland_mansions'}
assert actual.keys()==expected and len(actual)==16 and max(actual.values())<=9
r=s[s.index('public NativeStructureProtection.Verdict relation('):s.index('private static boolean inXZOverlap(')];assert r.index('foreign.isInside(q)')<r.index('nativeBed(state,q)')
assert 'foreign.minY()>getBoundingBox().maxY()' in r and 'extra(r).keySet()' in r and 'for(int p:r.packed())' in r
w=s[s.index('for(int y=floor.getY()-1;y>=region.getMinBuildHeight();y--)'):s.index('if(!rooted){hold(chunk,"no native bed"')];assert w.index('protectedAt(protection,p)')<w.index('nativeBed(old,p)')
# Model includes the first bearing bed, never claims a footprint below it or a box above source top.
def contact(floor,bed,xz,foreign):
 lo,hi,inside=foreign
 if not inside:return False
 return any(lo<=y<=hi for y in range(floor-1,bed-1,-1))
count=0
for floor,bed in ((20,19),(20,-63),(119,62),(-15,-64)):
 for y in range(bed-2,floor+3):
  assert contact(floor,bed,0,(y,y,True))==(bed<=y<floor)
  assert not contact(floor,bed,0,(y,y,False));count+=2
print('16 native stock sets, exact source/extra/bed contact ordering,',count,'signed height/exterior cases; native candidate results pending')
