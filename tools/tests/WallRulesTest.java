import dev.riftbound.wall.WallRules;
import static dev.riftbound.wall.WallRules.*;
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
        System.out.println("Wall of Flesh: "+checks+" combat rule checks");
    }
}
