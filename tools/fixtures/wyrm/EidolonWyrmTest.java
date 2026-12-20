import dev.riftstrata.wyrm.WyrmFight;
import dev.riftstrata.wyrm.WyrmFight.Act;
import dev.riftstrata.combat.WormPath;
import dev.riftstrata.combat.WormPath.Point;
import java.util.EnumSet;
import java.util.List;

/** Tests production timeline and per-owner path geometry without a running Minecraft instance. */
public final class EidolonWyrmTest {
    private static int checks;
    private static void check(boolean ok) { checks++;if(!ok)throw new AssertionError("check "+checks); }

    public static void main(String[] args) {
        check(WyrmFight.phase(280,280)==1);
        check(WyrmFight.phase(174,280)==1);
        check(WyrmFight.phase(173.5f,280)==2);
        check(WyrmFight.phase(70.1f,280)==2);
        check(WyrmFight.phase(70,280)==3);
        var moves=EnumSet.noneOf(Act.class);
        for(int p=1;p<=3;p++) for(int cycle=0;cycle<120;cycle++) {
            Act act=WyrmFight.pick(p,cycle,false); moves.add(act);
            check(WyrmFight.pick(p,cycle,true)==Act.DIVE);
            check(act.lock>=16 && act.lock<=act.duration);
            check(!WyrmFight.strike(act,act.lock-1));
            check(WyrmFight.strike(act,act.lock));
            check(!WyrmFight.strike(act,act.duration+1));
            check(WyrmFight.recover(act,true,true)>=22);
            check(WyrmFight.recover(act,true,true)<=WyrmFight.recover(act,false,false));
        }
        check(moves.equals(EnumSet.of(Act.DIVE,Act.RISE,Act.MIST,Act.CALL,Act.CROSS,Act.VORTEX)));
        check(!WyrmFight.strike(Act.SHED,Act.SHED.lock));
        check(!WyrmFight.strike(Act.RECOVER,15));
        check(Act.VORTEX.recovery>Act.RISE.recovery);
        final double spacing=1.52;
        WormPath adult=new WormPath(16*spacing), young=new WormPath(9*spacing*.52);
        adult.reset(new Point(0,40,0),new Point(0,1,0));
        young.reset(new Point(100,28,100),new Point(-1,0,0));
        var untouched=young.sample(spacing*.52,9);
        for(int i=0;i<180;i++) {
            double a=i*.035;
            Point head=new Point(Math.cos(a)*11,40+Math.sin(a*.55)*7,Math.sin(a)*11);
            adult.record(head);
            var poses=adult.sample(spacing,16);
            check(poses.size()==16);
            check(young.sample(spacing*.52,9).equals(untouched)); // separate sibling and reload state
            Point previous=head;
            for(var pose:poses) {
                double delta=previous.minus(pose.position()).length();
                check(Double.isFinite(delta) && delta>=0 && delta<=spacing+1e-7);
                check(Math.abs(pose.forward().length()-1)<1e-7);
                check(Float.isFinite(pose.yaw()) && Float.isFinite(pose.pitch()));
                previous=pose.position();
            }
        }
        var up=new Point(42,48,50);
        adult.reset(up,new Point(0,1,0));
        check(Math.abs(adult.sample(spacing,16).get(15).position().y()-(48-16*spacing))<1e-7);
        check(Math.abs(adult.sample(spacing,16).get(0).pitch()-Math.PI/2)<1e-6);
        adult.restore(List.of(new Point(4,40,6),new Point(4,40,6),new Point(4,42,6)));
        check(Math.abs(adult.sample(spacing,16).get(0).position().y()-41.52)<1e-7);
        check(young.sample(spacing*.52,9).equals(untouched));
        System.out.println("PASS Wyrm timeline, actual path isolation/finite poses/spacing/reset: "+checks+" assertions");
    }
}
