import dev.riftstrata.wall.WallRules;
import static dev.riftstrata.wall.WallRules.*;
public class WallRulesTest {
    private static int checks;
    private static void ok(boolean c){checks++; if(!c) throw new AssertionError("check "+checks);}
    private static State go(State s,int n,boolean rage,boolean pass,boolean alive,boolean front) {
        while(n-- >0) s=step(s,rage,pass,alive,front).next(); return s;
    }
    public static void main(String[] args) {
        var normal=go(initial(),INTERMISSION,false,true,true,true);
        ok(normal.mode()==Move.WINDUP);
        var n=go(normal,WARNING-1,false,true,true,true);ok(n.mode()==Move.WINDUP);
        var p=step(n,false,true,true,true);ok(p.eyePulse()&&!p.secondPulse());ok(coreExposed(p.next()));
        ok(!coreExposed(go(p.next(),RECOVERY,false,true,true,true)));
        var rage=go(initial(),INTERMISSION,true,true,true,true);
        var r=step(go(rage,RAGE_WARNING-1,true,true,true,true),true,true,true,true);
        ok(r.eyePulse() && r.next().mode()==Move.SECOND_WINDUP);
        var r2=step(go(r.next(),SECOND_WARNING-1,true,true,true,true),true,true,true,true);
        ok(r2.secondPulse() && !r2.eyePulse() && coreExposed(r2.next()));
        ok(go(initial(),BLOCKED_LIMIT,false,false,true,true).mode()==Move.RETREAT);
        ok(go(initial(),ABSENT_LIMIT,false,true,false,true).mode()==Move.RETREAT);
        ok(go(initial(),200,false,true,true,false).mode()==Move.WALK);
        ok(advance(initial(),true)>advance(initial(),false));
        ok(advance(new State(Move.RETREAT,0,0,0),true)==0);
        ok(pulseHits(20,0,0,10,.5,0,.67));ok(!pulseHits(20,0,0,10,1,0,.67));
        ok(!pulseHits(20,0,0,-1,0,0,.67));ok(!pulseHits(20,0,0,22,0,0,.67));
        ok(!pulseHits(0,0,0,0,0,0,.67));
        ok(!step(n,false,true,false,true).eyePulse());
        var crossing=go(normal,RAGE_WARNING-1,true,true,true,true);
        ok(!step(crossing,true,true,true,true).eyePulse());
        ok(step(go(crossing,WARNING-RAGE_WARNING,true,true,true,true),true,true,true,true).eyePulse());
        double[] a={8,0,-1.04}, b={6.6,0,-.15}; // emitter Z=.50; wall spans X[5,6], Z[0,1]
        double lineAtWall=.50+a[2]*5/a[0], bodyAtWall=.50+b[2]*5/b[0];
        ok(lineAtWall<0 && bodyAtWall>0 && bodyAtWall<1); // centerline outside, whole body behind cover
        ok(pulseHits(a[0],a[1],a[2],b[0],b[1],b[2],.79));
        ok(!pulseCanDamage(a[0],a[1],a[2],b[0],b[1],b[2],.79,()->false));
        ok(pulseCanDamage(a[0],a[1],a[2],b[0],b[1],b[2],.79,()->true));
        ok(!pulseCanDamage(a[0],a[1],a[2],6.6,0,3,.79,()->{throw new AssertionError("far target must not raycast");}));
        double origin=5.002, range=10, eye=1.62-origin, torso=1.13-origin;
        ok(!pulseHits(range,eye,0,range,torso,0,.79)); // old locked-eye ray could not hit a fixed torso
        double distance=Math.hypot(range,torso), cast=traceLength(distance,true)/distance;
        ok(pulseCanDamage(range*cast,torso*cast,0,range,torso,0,.79,()->true));
        ok(!pulseCanDamage(range*cast,torso*cast,0,range,torso,0,.79,()->false));
        ok(!pulseCanDamage(range*cast,torso*cast,0,range,torso,1.05,.79,()->true));
        double crouch=.98-1.525, lowerDistance=Math.hypot(range,crouch);
        double lower=traceLength(lowerDistance,true)/lowerDistance;
        ok(pulseCanDamage(range*lower,crouch*lower,0,range,crouch,0,.79,()->true));
        ok(traceLength(21.9,true)==22 && traceLength(22.5,true)==22);
        ok(traceLength(10,false)==10);
        System.out.println("Wall of Flesh: "+checks+" combat rule checks");
    }
}
