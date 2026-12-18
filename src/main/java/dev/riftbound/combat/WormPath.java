package dev.riftbound.combat;

import java.util.ArrayDeque;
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
    private final ArrayDeque<Point> path=new ArrayDeque<>();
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
        path.clear();
        length=0;
        for(Point next:newestFirst) {
            if(path.size()>=MAX_POINTS) break;
            Point last=path.peekLast();
            double edge=last==null ? 0 : last.minus(next).length();
            if(last!=null && edge<1e-4) continue;
            path.addLast(next);
            length+=edge;
        }
        if(path.size()==1) {
            path.addLast(path.peekFirst().minus(new Point(0,0,tailDistance)));
            length=tailDistance;
        }
        trim();
    }

    /** Exact bounded path, newest first, for the owner's save data (not network sync). */
    public List<Point> snapshot() { return List.copyOf(path); }

    public void record(Point head) {
        Point old=path.peekFirst();
        if(old==null) { reset(head,new Point(0,0,1)); return; }
        double edge=head.minus(old).length();
        if(edge<1e-4) return;
        path.addFirst(head);
        length+=edge;
        trim();
    }

    private void trim() {
        while(path.size()>2) {
            Point tail=path.removeLast();
            double edge=path.peekLast().minus(tail).length();
            if(path.size()>=MAX_POINTS || length-edge>=tailDistance) length-=edge;
            else { path.addLast(tail); return; }
        }
    }

    /** I=0 denotes the first body part behind the head. Missing history extends the last tangent. */
    public List<Pose> sample(double spacing, int count) {
        if(!Double.isFinite(spacing) || spacing<=0 || count<0) throw new IllegalArgumentException("spacing/count");
        if(path.size()<2) throw new IllegalStateException("reset or restore the path before sampling");
        var cursor=path.iterator();
        Point front=cursor.next(), back=cursor.next();
        double start=0, edge=front.minus(back).length();
        var result=new ArrayList<Pose>(count);
        for(int i=0;i<count;i++) {
            double at=(i+1)*spacing;
            while(at>start+edge && cursor.hasNext()) {
                start+=edge; front=back; back=cursor.next(); edge=front.minus(back).length();
            }
            Point forward=front.minus(back).unit();
            result.add(new Pose(front.minus(forward.times(at-start)),forward));
        }
        return result;
    }
}
