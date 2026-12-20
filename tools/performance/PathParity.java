import dev.riftstrata.combat.WormPath;
import java.lang.management.ManagementFactory;
import java.util.*;

/** Differential test against the reference revision, compiled in a separate package. */
public final class PathParity {
    static final com.sun.management.ThreadMXBean BEAN=
        (com.sun.management.ThreadMXBean)ManagementFactory.getThreadMXBean();
    static volatile double consume;
    static volatile Object retained;
    static long bytes() {return BEAN.getThreadAllocatedBytes(Thread.currentThread().getId());}
    static void same(double a,double b) {
        if(Double.doubleToLongBits(a)!=Double.doubleToLongBits(b)) throw new AssertionError(a+" != "+b);
    }
    static void verify(List<baseline.WormPath.Pose> poses,WormPath.Samples values) {
        for (int i=0;i<poses.size();i++) {
            var p=poses.get(i).position(); var f=poses.get(i).forward();
            same(p.x(),values.x(i)); same(p.y(),values.y(i)); same(p.z(),values.z(i));
            same(f.x(),values.dx(i)); same(f.y(),values.dy(i)); same(f.z(),values.dz(i));
        }
    }
    static void run(int n,double spacing) {
        var old=new baseline.WormPath(n*spacing);
        var path=new WormPath(n*spacing);
        var a=new WormPath.Samples(n);
        var b=new WormPath.Samples(n);
        var blend=new WormPath.Samples(n);
        List<baseline.WormPath.Pose> last=null;
        Random r=new Random(12001);
        for(int t=0;t<6000;t++){
            double x=9*Math.cos(.031*t),y=Math.sin(.012*t)*6,z=Math.sin(.031*t)*9;
            if(t>=1000 && t<1900) {x=.001*t; y=0; z=0;}
            if(t==2000 || t==4000) {
                old.restore(old.snapshot());
                path.restore(path.snapshot());
            }
            if(t==3500){x+=15;y-=18;}
            old.record(new baseline.WormPath.Point(x,y,z));
            path.record(new WormPath.Point(x,y,z));
            if(t%97==0) {
                var oldSave=old.snapshot();var save=path.snapshot();
                if(oldSave.size()!=save.size()) throw new AssertionError("snapshot size");
                for(int i=0;i<save.size();i++) {
                    same(oldSave.get(i).x(),save.get(i).x());
                    same(oldSave.get(i).y(),save.get(i).y());
                    same(oldSave.get(i).z(),save.get(i).z());
                }
            }
            var expected=old.sample(spacing,n);
            path.sampleInto(spacing,b);
            verify(expected,b);
            if(last!=null) {
                float partial=r.nextFloat();
                blend.interpolate(a,b,partial);
                var lerp=new ArrayList<baseline.WormPath.Pose>();
                for (int i=0;i<n;i++) {
                    var u=last.get(i);var v=expected.get(i);
                    var forward=u.forward().times(1-partial).plus(v.forward().times(partial)).unit();
                    lerp.add(new baseline.WormPath.Pose(u.position().times(1-partial).plus(v.position().times(partial)),
                        forward.length()<.1?v.forward():forward));
                }
                verify(lerp,blend);
            }
            var swap=a;a=b;b=swap;last=expected;
        }
        System.out.println("PASS parts="+n+" 6000 sampled paths and 5999 interpolated paths, bit exact");
        int reps=30000;
        for(int pass=0;pass<8;pass++) for(int k=0;k<2;k++) {
            boolean ref=((pass+k)&1)==0;
            double acc=0;
            long memory=bytes(),start=System.nanoTime();
            if(ref) for(int j=0;j<reps;j++){
                var list=old.sample(spacing,n);
                retained=list;
                acc+=list.get(j%n).position().x();
            } else for(int j=0;j<reps;j++) {
                path.sampleInto(spacing,a);
                retained=a;
                acc+=a.x(j%n);
            }
            long elapsed=System.nanoTime()-start,allocated=bytes()-memory;
            consume=acc;
            if(pass>=3) System.out.printf(Locale.ROOT,"%d,%s,%d,%.1f,%.1f%n",n,ref?"before":"after",pass,elapsed/(double)reps,allocated/(double)reps);
        }
    }
    public static void main(String[] args){run(36,1.52);run(16,1.52);run(9,1.52*.52);}
}
