package dev.riftstrata.combat;

import java.util.ArrayList;
import java.util.List;

/** Bounded per-worm head path, sampled at equal path distances in one pass. */
public final class WormPath {
    public record Point(double x, double y, double z) {
        public Point plus(Point p) { return new Point(x+p.x,y+p.y,z+p.z); }
        public Point minus(Point p) { return new Point(x-p.x,y-p.y,z-p.z); }
        public Point times(double scale) { return new Point(x*scale,y*scale,z*scale); }
        public double length() { return Math.sqrt(x*x+y*y+z*z); }
        public Point unit() {
            double l=length();
            return l<1e-4 ? new Point(0,0,0) : new Point(x/l,y/l,z/l);
        }
    }
    public record Pose(Point position, Point forward) {
        public float yaw() { return (float)Math.toDegrees(Math.atan2(-forward.x,forward.z)); }
        public float pitch() { return (float)Math.atan2(forward.y,Math.sqrt(forward.x*forward.x+forward.z*forward.z)); }
    }

    public static final int MAX_POINTS=512;
    // A recorded edge never changes. Cache its exact length beside the newer endpoint.
    // Start small; the bounded history grows only for slow or tightly coiled motion.
    private Point[] points=new Point[32];
    private double[] edges=new double[32];
    private int headIndex,count;
    private int index(int offset) { return (headIndex+offset)&(points.length-1); }

    private void reserve() {
        if(count<points.length) return;
        var next=new Point[count*2];
        var lengths=new double[count*2];
        for(int i=0;i<count;i++) {
            next[i]=points[index(i)];
            lengths[i]=edges[index(i)];
        }
        points=next;
        edges=lengths;
        headIndex=0;
    }
    private final double tailDistance;
    private double length;

    public WormPath(double tailDistance) {
        if(!Double.isFinite(tailDistance) || tailDistance<=0) throw new IllegalArgumentException("tailDistance");
        this.tailDistance=tailDistance;
    }

    /** Exact existing Eater pull behavior: fallback heads upward through coincident positions. */
    public static Pose rigidFollower(Point leader, Point follower, double spacing) {
        Point forward=leader.minus(follower).unit();
        double sq=forward.x*forward.x+forward.y*forward.y+forward.z*forward.z;
        if(sq<.1) forward=new Point(0,1,0);
        return new Pose(leader.minus(forward.times(spacing)),forward);
    }

    public void reset(Point head, Point forward) {
        Point normalized=forward.unit();
        if(normalized.length()<.1) normalized=new Point(0,0,1);
        restore(List.of(head,head.minus(normalized.times(tailDistance))));
    }

    /** Supply newest-to-oldest points. Use per-owner save points, never another creature's path. */
    public void restore(List<Point> newestFirst) {
        if(newestFirst.size()<2) throw new IllegalArgumentException("path requires head and fallback tail");
        java.util.Arrays.fill(points,null);
        headIndex=count=0;
        length=0;
        for(Point next:newestFirst) {
            if(count>=MAX_POINTS) break;
            double edge=count==0 ? 0 : points[count-1].minus(next).length();
            if(count>0 && edge<1e-4) continue;
            reserve();
            if(count>0) edges[count-1]=edge;
            points[count++]=next;
            length+=edge;
        }
        if(count==1) {
            points[count++]=points[0].minus(new Point(0,0,tailDistance));
            edges[0]=points[0].minus(points[1]).length();
            length=tailDistance;
        }
        trim();
    }

    /** Exact bounded path, newest first, for the owner's save data (not network sync). */
    public List<Point> snapshot() {
        var result=new ArrayList<Point>(count);
        for(int i=0;i<count;i++) result.add(points[index(i)]);
        return List.copyOf(result);
    }

    public void record(Point head) {
        if(count==0) { reset(head,new Point(0,0,1)); return; }
        double edge=head.minus(points[headIndex]).length();
        if(edge<1e-4) return;
        reserve();
        headIndex=index(-1);
        points[headIndex]=head;
        edges[headIndex]=edge;
        count++;
        length+=edge;
        trim();
    }

    private void trim() {
        while(count>2) {
            double edge=edges[index(count-2)];
            if(count<=MAX_POINTS && length-edge<tailDistance) return;
            length-=edge;
            points[index(--count)]=null;
        }
    }

    /** Per-owner storage. The render thread reads its own client entity, never server arrays. */
    public static final class Samples {
        private final double[] data;
        public Samples(int count) { data=new double[Math.multiplyExact(count,6)]; }
        public int size() { return data.length/6; }
        public double x(int i) { return data[i*6]; }
        public double y(int i) { return data[i*6+1]; }
        public double z(int i) { return data[i*6+2]; }
        public double dx(int i) { return data[i*6+3]; }
        public double dy(int i) { return data[i*6+4]; }
        public double dz(int i) { return data[i*6+5]; }

        public void interpolate(Samples a,Samples b,float partial) {
            if(a.size()!=size() || b.size()!=size()) throw new IllegalArgumentException("trail size");
            double previous=1-partial;
            for(int j=0;j<data.length;j+=6) {
                for(int k=j;k<j+6;k++) data[k]=a.data[k]*previous+b.data[k]*partial;
                double length=norm(data[j+3],data[j+4],data[j+5]);
                if(length<1e-4) System.arraycopy(b.data,j+3,data,j+3,3);
                else for(int k=j+3;k<j+6;k++) data[k]/=length;
            }
        }
        public List<Pose> snapshot() {
            var result=new ArrayList<Pose>(size());
            for(int i=0;i<size();i++) result.add(new Pose(new Point(x(i),y(i),z(i)),new Point(dx(i),dy(i),dz(i))));
            return result;
        }
    }

    private static double norm(double x,double y,double z) { return Math.sqrt(x*x+y*y+z*z); }

    /** I=0 denotes the first body part behind the head. Missing history extends the last tangent. */
    public void sampleInto(double spacing,Samples out) {
        if(!Double.isFinite(spacing) || spacing<=0) throw new IllegalArgumentException("spacing");
        if(count<2) throw new IllegalStateException("reset or restore the path before sampling");
        int segment=0,previous=-1;
        double start=0,edge=edges[headIndex],x=0,y=0,z=0;
        Point front=points[headIndex];
        for(int i=0;i<out.size();i++) {
            double at=(i+1)*spacing;
            while(at>start+edge && segment<count-2) {
                start+=edge;
                edge=edges[index(++segment)];
            }
            if(previous!=segment) {
                front=points[index(segment)];
                Point back=points[index(segment+1)];
                if(edge<1e-4) x=y=z=0;
                else {
                    x=(front.x-back.x)/edge;
                    y=(front.y-back.y)/edge;
                    z=(front.z-back.z)/edge;
                }
                previous=segment;
            }
            double distance=at-start;
            int j=i*6;
            out.data[j]=front.x-x*distance;
            out.data[j+1]=front.y-y*distance;
            out.data[j+2]=front.z-z*distance;
            out.data[j+3]=x; out.data[j+4]=y; out.data[j+5]=z;
        }
    }
    public List<Pose> sample(double spacing,int count) {
        if(count<0) throw new IllegalArgumentException("count");
        var result=new Samples(count);
        sampleInto(spacing,result);
        return result.snapshot();
    }
}
