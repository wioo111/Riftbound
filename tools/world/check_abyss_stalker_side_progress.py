"""Review actual source side extension contract and timing-bound models; no native hit claim."""
from pathlib import Path
import json,math,itertools
root=Path(__file__).resolve().parents[2]
s=(root/'src/main/java/dev/riftstrata/world/abyss/AbyssStalker.java').read_text()
for t in ('CIRCLE_BASE_TICKS = 25, CIRCLE_MAX_TICKS = 45','CIRCLE_MIN_PROGRESS = .005',
  'elapsed>=CIRCLE_BASE_TICKS&&elapsed<CIRCLE_MAX_TICKS','previousDistance-remainingDistance>CIRCLE_MIN_PROGRESS',
  'getNavigation().isDone() || !hasLineOfSight(prey)','!openWater(side) || !openWater(position()) || !openWater(prey.position())',
  'lastCircleDistance=position().distanceTo(side)','if (!Double.isFinite(lastCircleDistance)) {retreat();return;}','scale(getRandom().nextBoolean() ? 3.5 : -3.5)',
  'getNavigation().moveTo(side.x, side.y, side.z, 1.15)','WARNING_TICKS = 18, RUSH_TICKS = 10, REST_TICKS = 75',
  '.add(Attributes.ATTACK_DAMAGE, 7)','rushVelocity = aim.normalize().scale(.48)','doHurtTarget(prey)',
  'retreat();  // one attempt, including a blocked bite'):
 assert t in s,t

def step(age,previous,remaining,navigating=True,open_all=True,sight=True):
 if not math.isfinite(remaining):return 'RETREAT'
 if remaining<=1:
  return 'WARNING' if open_all and (age<25 or sight) else 'RETREAT'
 if age<25:return 'ORIGINAL_CIRCLE'
 return 'EXTEND' if age<45 and math.isfinite(previous) and math.isfinite(remaining) and previous-remaining>.005 and navigating and open_all and sight else 'RETREAT'
checks=0
for age,previous,remaining,navigating,open_all,sight in itertools.product((24,25,26,44,45), (1.01,1.2,2.0,3.5,float('nan')), (1.01,1.2,1.8,3.5,float('nan')), (False,True),(False,True),(False,True)):
 out=step(age,previous,remaining,navigating,open_all,sight)
 if out=='EXTEND': assert 25<=age<45 and navigating and open_all and sight and previous-remaining>.005
 if age>=45 and not remaining<=1:assert out=='RETREAT'
 if age>=25 and not (navigating and open_all and sight) and not remaining<=1:assert out=='RETREAT'
 if age>=25 and previous<=remaining and not remaining<=1:assert out=='RETREAT'
 checks+=1
for age in (1,24,25,44,45):
 assert step(age,1.01,.99)=='WARNING';assert step(age,1.01,.99,open_all=False)=='RETREAT'
assert step(25,1.2,1.2)=='RETREAT' and step(25,1.2,1.19)=='EXTEND' and step(25,1.2,1.199)=='RETREAT'
case=json.loads((root/'docs/combat/abyss-stalker-native-side/dc1-observed-old-zero.json').read_text())['actualNativeCase']
phases=[(x['tick'],x['details'])for x in case['timeline']if x['event']=='source_phase' and 'AbyssStalker.PHASE' in x['details']]
assert phases==[(1,'AbyssStalker.PHASE=0'),(2,'AbyssStalker.PHASE=1'),(26,'AbyssStalker.PHASE=4'),(48,'AbyssStalker.PHASE=0'),(126,'AbyssStalker.PHASE=1'),(149,'AbyssStalker.PHASE=4'),(171,'AbyssStalker.PHASE=0')]
# Hypothetical progress schedules only; old observer did not collect side-waypoint distance.
for speed,expected in ((.09,'WARNING'),(.05,'RETREAT'),(0.,'RETREAT')):
 prior=3.5;history=[]
 for i in range(1,46):
  current=max(0,prior-speed);v=step(i,prior,current);history.append(v);prior=current
  if v in ('WARNING','RETREAT'):break
 assert history[-1]==expected
print(f'PASS {checks} side continuation guard models and native old phase proof. Same-condition native hit pending.')
