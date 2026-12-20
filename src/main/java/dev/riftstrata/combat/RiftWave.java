package dev.riftstrata.combat;

import dev.riftstrata.RiftRay;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

/** Frozen local frame shared by rendering, markers, routing and damage. */
public record RiftWave(Vec3 origin, Vec3 forward, Vec3 axis, double gap, int opened, int index) {
    public static final int WARN=32, RUN=32, DELAY=36;
    public static final double STEP=.25, HALF=7;

    public static RiftWave of(RiftRay r,int i) {
        float angle=r.course()+(r.second()?(i==0?-30:30):0);
        Vec3 f=Vec3.directionFromRotation(0,angle);
        return new RiftWave(r.lock(),f,new Vec3(-f.z,0,f.x),r.segment()*2.5,r.opened(),i);
    }
    public double edge(int side) {
        int bit=side<0?1:2;
        return gap+side*((opened&bit)==0?2:3.5);
    }
    public int local(int age) { return age-index*DELAY; }
    public double depth(int age) { return 4-Math.max(0,Math.min(RUN,local(age)-WARN))*STEP; }
    public Vec3 at(double x,double z) { return origin.add(axis.scale(x)).add(forward.scale(z)); }
    public double lateral(Vec3 p) { return p.subtract(origin).dot(axis); }

    // Follow the connected surface from the wave's starting line. Missing ground,
    // liquid and steps above one block cut off this column for the rest of its path.
    private static double floor(Level world,Vec3 point,double y) {
        BlockPos base=BlockPos.containing(point.x,y+.001,point.z);
        if (!world.hasChunkAt(base)) return Double.NaN;
        for (int i=0;i>=-2;i--) {
            BlockPos pos=base.offset(0,i,0);
            if (!world.getFluidState(pos).isEmpty()) return Double.NaN;
            var shape=world.getBlockState(pos).getCollisionShape(world,pos);
            if (shape.isEmpty()) continue;
            double top=pos.getY()+shape.max(net.minecraft.core.Direction.Axis.Y);
            if (Math.abs(top-y)>1.001 || !world.getFluidState(pos.above()).isEmpty()
                || !world.getBlockState(pos.above()).getCollisionShape(world,pos.above()).isEmpty()
                || !world.getBlockState(pos.above(2)).getCollisionShape(world,pos.above(2)).isEmpty())
                return Double.NaN;
            return top;
        }
        return Double.NaN;
    }

    public double ground(Level w,double x,double z) {
        double y=origin.y;
        for (double d=4;d>z+.001;d-=.5) {
            y=floor(w,at(x,d),y);
            if (!Double.isFinite(y)) return y;
        }
        return floor(w,at(x,z),y);
    }

    public boolean walkable(Level w) {
        // Check the approach from the original feet and a two-block-wide passage.
        for (int i=0;i<=10;i++) {
            Vec3 p=at(gap*i/10,0);
            if (!Double.isFinite(floor(w,p,origin.y)) ||
                !w.noCollision(new AABB(p.x-.31,p.y+.02,p.z-.31,p.x+.31,p.y+1.81,p.z+.31))) return false;
        }
        for (int i=-2;i<=2;i++) if (!Double.isFinite(ground(w,gap+i*.5,-4))) return false;
        return true;
    }

    public boolean touches(Level w,Vec3 last,net.minecraft.world.entity.player.Player player,int age) {
        Vec3 now=player.position();
        AABB box=player.getBoundingBox();
        double d=depth(age);
        // Clip relative player travel against the two finite, moving strips.
        Vec3 a=last.subtract(origin), b=now.subtract(origin);
        double pad=Math.max(0,(Math.abs(axis.x)*box.getXsize()+Math.abs(axis.z)*box.getZsize())*.5-.08);
        Vec3 start=new Vec3(a.dot(axis),0,a.dot(forward)-depth(age-1));
        Vec3 end=new Vec3(b.dot(axis),0,b.dot(forward)-d);
        for (int side:new int[]{-1,1}) {
            double low=side<0?-HALF:edge(side),high=side<0?edge(side):HALF;
            var strip=new AABB(low-pad,-1,-.14-pad,high+pad,1,.14+pad);
            Vec3 contact=strip.contains(start)?start:strip.clip(start,end).orElse(strip.contains(end)?end:null);
            if (contact==null) continue;
            double x=Math.max(low,Math.min(high,contact.x));
            double y=ground(w,x,d);
            if (Double.isFinite(y) && box.minY<y+1.35 && box.maxY>y &&
                w.clip(new net.minecraft.world.level.ClipContext(at(x,d).add(0,y-origin.y+.45,0),
                    now.add(0,.55,0),net.minecraft.world.level.ClipContext.Block.COLLIDER,
                    net.minecraft.world.level.ClipContext.Fluid.NONE,player)).getType()==HitResult.Type.MISS) return true;
        }
        return false;
    }
}
