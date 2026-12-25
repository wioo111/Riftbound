"""Static actual-source contract and bounded orbital geometry; no native dive claim."""
from pathlib import Path
import math,itertools,json
p=Path(__file__).resolve().parents[2]/'src/main/java/dev/riftstrata/world/underground/CorrosionWing.java';s=p.read_text()
for t in ('distanceToSqr(p) <= 81 && home.distanceToSqr(p.position()) <= 100','target!=null && hasLineOfSight(target)?target.position():null',
          'visiblePlayerFeet==null)return home.add(2.6*Math.cos(theta),rise,2.6*Math.sin(theta))','Mth.clamp(visiblePlayerFeet.y+2.35,home.y-4,home.y+rise)',
          'if (cruise==null || --search<=0) chooseCruise(target);','moveChecked(RayFlight.limit(cruise.subtract(position()).scale(.16),.30));',
          'if (d.lengthSqr()<=31 && d.horizontalDistanceSqr()>=1)','locked=d.normalize().scale(.59)','WINDUP_TICKS=12, DIVE_TICKS=8, RECOVERY_TICKS=18',
          'if (target==null || !hasLineOfSight(target)) recover();','!RayFlight.clear(this, d)','.add(Attributes.ATTACK_DAMAGE, 6)'):
    assert t in s,t

def orbit(home,rise,turn,target=None):
    x,y,z=home;theta=turn*math.pi/3
    if target is None:return x+2.6*math.cos(theta),y+rise,z+2.6*math.sin(theta)
    tx,ty,tz=target;dx,dz=tx-x,tz-z
    if dx*dx+dz*dz>.04:theta=math.atan2(dz,dx)+(1 if turn%2==0 else -1)*math.pi/3
    return x+2.6*math.cos(theta),max(y-4,min(y+rise,ty+2.35)),z+2.6*math.sin(theta)

observed=json.loads((Path(__file__).resolve().parents[2]/"docs/combat/corrosion-wing-native-approach/dc1-observed-old-zero.json").read_text())["actualNativeCase"]
H=tuple(observed["actualCreatureStart"]);P=tuple(observed["actualPlayerStart"]);R=6.25
# Observed old initial feet; orbit calculation at same input, not an invented old native turn trajectory.
for flip in (1,2):
 old=orbit(H,R,flip);new=orbit(H,R,flip,P)
 assert old[1]==137.4 and new[1]==132.35
 dx=new[0]-P[0];dy=(new[1]+.32)-(P[1]+.9);dz=new[2]-P[2]
 assert 1<=dx*dx+dz*dz and dx*dx+dy*dy+dz*dz<=31 and new[1]-P[1]>=1.3
checks=0
for rise,turn,dx,dy,dz in itertools.product((.35,1.25,6.25),range(-6,7),(-8,0,8),(-15,-3,0,2,15),(-8,0,8)):
 target=(H[0]+dx,H[1]+dy,H[2]+dz);q=orbit(H,rise,turn,target);idle=orbit(H,rise,turn)
 assert math.isclose(math.hypot(q[0]-H[0],q[2]-H[2]),2.6,abs_tol=1e-10)
 assert H[1]-4<=q[1]<=H[1]+rise and idle==orbit(H,rise,turn,None)
 assert math.isclose(math.hypot(idle[0]-H[0],idle[2]-H[2]),2.6,abs_tol=1e-10)
 checks+=1
print(f'PASS {checks} bounded position/idle/low/high orbit models and two actual input launch-cone models; native warning/dive/HP retest pending')
