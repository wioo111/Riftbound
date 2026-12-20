import dev.riftstrata.combat.WormPath;
import dev.riftstrata.combat.WormPath.Point;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Run under Java 17, no Forge client or downloader needed. */
public final class WormPathTest {
    private static int assertions;
    private static void close(double expected,double actual) {
        assertions++;
        if(Math.abs(expected-actual)>1e-9 || !Double.isFinite(actual))
            throw new AssertionError("expected "+expected+" got "+actual);
    }
    private static void at(Point p,double x,double y,double z) { close(x,p.x()); close(y,p.y()); close(z,p.z()); }
    private static Point oldFollow(Point lead,Point follower,double spacing) {
        double dx=lead.x()-follower.x(),dy=lead.y()-follower.y(),dz=lead.z()-follower.z();
        double len=Math.sqrt(dx*dx+dy*dy+dz*dz);
        if(len<1e-4) return new Point(lead.x(),lead.y()-spacing,lead.z());
        return new Point(lead.x()-dx/len*spacing,lead.y()-dy/len*spacing,lead.z()-dz/len*spacing);
    }
    // Eater root keeps sparse stable slots in NBT. This replay reconstructs the slot
    // array from a saved list of present parts, then compares old/new geometry with
    // exactly the same split masks and scripted head motions.
    private record Slot(int index, Point p) {}
    private static Point[] copyThroughSlots(Point[] in) {
        var tags=new ArrayList<Slot>();
        for(int i=0;i<in.length;i++) if(in[i]!=null) tags.add(new Slot(i,in[i]));
        Point[] out=new Point[in.length];
        for(var tag:tags) out[tag.index]=tag.p;
        return out;
    }
    private static int splitReplay(int size,double spacing) {
        Point[] a=new Point[size], b=new Point[size];
        for(int i=0;i<size;i++){
            double t=spacing/11*i;
            a[i]=new Point(11*Math.cos(t),-3-i*.045,11*Math.sin(t));
            b[i]=a[i];
        }
        int visits=0;
        for(int tick=0;tick<80;tick++){
            if(tick==12) a[13]=b[13]=null;
            if(tick==32) a[40]=b[40]=null;
            if(tick==51) { a=copyThroughSlots(a); b=copyThroughSlots(b); }
            int heads=0;
            for(int i=0;i<size;i++){
                if(a[i]==null) { if(b[i]!=null) throw new AssertionError("sparse slot resurrected"); continue; }
                if(i==0 || a[i-1]==null) {
                    heads++;
                    var d=new Point(.11*Math.sin(tick+i),.17*Math.cos(tick*.19+i),-.24);
                    a[i]=a[i].plus(d); b[i]=b[i].plus(d);
                } else {
                    a[i]=oldFollow(a[i-1],a[i],spacing);
                    b[i]=WormPath.rigidFollower(b[i-1],b[i],spacing).position();
                }
                at(b[i],a[i].x(),a[i].y(),a[i].z());
                visits++;
            }
            close(tick<12?1:tick<32?2:3,heads);
        }
        return visits;
    }
    public static void main(String[] args) {
        var random=new Random(112338);
        int visits=splitReplay(67,.96)+splitReplay(72,1.15);
        close(10888,visits);
        // Compare old Eater pull at both difficulties, across split chains. New head poses
        // are independent; no part ever samples across the missing/dead slot.
        for(double spacing:new double[]{.96,1.15}) {
            var chains=new ArrayList<List<Point>>();
            for(int n:new int[]{11,1,17,37}) {
                var chain=new ArrayList<Point>();
                for(int j=0;j<n;j++) chain.add(new Point(random.nextDouble()*30,random.nextDouble()*5,j));
                chains.add(chain);
            }
            for(int time=0;time<40;time++) for(var chain:chains) {
                if(chain.size()<2) continue; // unchanged Eater root drops isolated survivors
                for(int i=1;i<chain.size();i++) {
                    var expected=oldFollow(chain.get(i-1),chain.get(i),spacing);
                    var pose=WormPath.rigidFollower(chain.get(i-1),chain.get(i),spacing);
                    at(pose.position(),expected.x(),expected.y(),expected.z());
                    close(Math.toDegrees(Math.atan2(-pose.forward().x(),pose.forward().z())),pose.yaw(), 1e-5);
                    close(Math.atan2(pose.forward().y(),Math.hypot(pose.forward().x(),pose.forward().z())),pose.pitch(),1e-6);
                    chain.set(i,pose.position());
                }
            }
            at(WormPath.rigidFollower(new Point(2,3,4),new Point(2,3,4),spacing).position(),2,3-spacing,4);
        }
        var a=new WormPath(10);
        a.reset(new Point(0,0,0),new Point(0,0,1));
        a.record(new Point(0,0,4));
        a.record(new Point(5,0,4));
        var arc=a.sample(2,6);
        at(arc.get(0).position(),3,0,4); at(arc.get(1).position(),1,0,4);
        at(arc.get(2).position(),0,0,3); at(arc.get(4).position(),0,0,-1);
        close(-90,arc.get(0).yaw()); close(0,arc.get(2).yaw());
        var reloaded=new WormPath(10);
        reloaded.restore(a.snapshot());
        for(int i=0;i<6;i++) {
            var expected=a.sample(2,6).get(i); var actual=reloaded.sample(2,6).get(i);
            at(actual.position(),expected.position().x(),expected.position().y(),expected.position().z());
            at(actual.forward(),expected.forward().x(),expected.forward().y(),expected.forward().z());
        }
        var bounded=new WormPath(220);
        bounded.reset(new Point(0,0,0),new Point(1,0,0));
        for(int i=1;i<700;i++) bounded.record(new Point(i*.15,0,0));
        close(WormPath.MAX_POINTS,bounded.snapshot().size());
        var b=new WormPath(30);
        b.restore(List.of(new Point(20,8,0),new Point(20,8,0),new Point(20,2,0),new Point(20,0,0)));
        var vertical=b.sample(3,4);
        at(vertical.get(1).position(),20,2,0); at(vertical.get(3).position(),20,-4,0);
        close(Math.PI/2,vertical.get(0).pitch(),1e-6);
        at(a.sample(2,1).get(0).position(),3,0,4); // independent owner paths
        var c=new WormPath(3);
        c.reset(new Point(14,20,0),new Point(1,0,0));
        for(int i=0;i<700;i++) c.record(new Point(14+i*.15,20,0));
        var longRun=c.sample(.5,6);
        at(longRun.get(5).position(),14+699*.15-3,20,0); // repeated ticks and chunk boundaries
        System.out.println("WormPath passed "+assertions+" assertions (pure Java geometry; no live Forge client)");
    }
    private static void close(double expected,double actual,double tolerance) {
        assertions++;
        if(Math.abs(expected-actual)>tolerance || !Double.isFinite(actual))
            throw new AssertionError("expected "+expected+" got "+actual);
    }
}
