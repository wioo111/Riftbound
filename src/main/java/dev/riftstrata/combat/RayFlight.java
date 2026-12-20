package dev.riftstrata.combat;

import dev.riftstrata.RiftRay;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;

/** Positions refer to the bottom centre of the hull. Only move() integrates position. */
public final class RayFlight {
    private Vec3 velocity=Vec3.ZERO, goal;
    private int ttl, stalled, flank=1;
    private double best;

    public void reset() {
        goal=null;
        ttl=stalled=0;
        velocity=Vec3.ZERO;
    }

    // Minkowski expansion turns the moving AABB into a point on a segment.
    public static boolean intersects(AABB hull, Vec3 delta, AABB target) {
        AABB expanded=target.inflate(hull.getXsize()/2,hull.getYsize()/2,hull.getZsize()/2);
        Vec3 start=hull.getCenter();
        return expanded.contains(start) || expanded.contains(start.add(delta)) ||
            expanded.clip(start,start.add(delta)).isPresent();
    }

    public static boolean clear(Entity e, Vec3 step) {
        var level=e.level();
        var hull=e.getBoundingBox().deflate(1.0e-5);
        var sweep=hull.expandTowards(step);
        if (!level.hasChunksAt(net.minecraft.core.BlockPos.containing(sweep.minX,sweep.minY,sweep.minZ),
                net.minecraft.core.BlockPos.containing(sweep.maxX,sweep.maxY,sweep.maxZ))
                || !level.getWorldBorder().isWithinBounds(sweep) || sweep.minY<level.getMinBuildHeight()
                || sweep.maxY>=level.getMaxBuildHeight()) return false;
        for (var shape:level.getBlockCollisions(e,sweep))
            for (var box:shape.toAabbs()) if (intersects(hull,step,box)) return false;
        return true;
    }

    public static boolean strike(LivingEntity attacker, Player player, AABB before, Vec3 delta, float damage) {
        if (!intersects(before,delta,player.getBoundingBox()) || !attacker.hasLineOfSight(player)) return false;
        // Consume contact even on a shield block. Retrying behind the player bypasses the shield.
        player.hurt(attacker.damageSources().mobAttack(attacker),damage);
        return true;
    }

    public static Vec3 move(Entity e,Vec3 step) {
        var old=e.position();
        if (!clear(e,step)) {
            double lo=0,hi=1;
            for (int i=0;i<9;i++) {
                double mid=(lo+hi)/2;
                if (clear(e,step.scale(mid))) lo=mid; else hi=mid;
            }
            step=step.scale(lo);
        }
        e.move(MoverType.SELF,step);
        return e.position().subtract(old);
    }

    public static Vec3 limit(Vec3 v,double speed) {
        return v.lengthSqr()>speed*speed ? v.normalize().scale(speed) : v;
    }

    public boolean ready() { return goal!=null && stalled<40; }

    private void choose(RiftRay ray,LivingEntity target) {
        Vec3 look=target.getLookAngle().multiply(1,0,1).normalize();
        if (look.lengthSqr()<.1) look=new Vec3(0,0,1);
        // The camera may still face the previous start point. Climb away from the
        // player before turning, instead of crossing their eyes a second time.
        Vec3 outward=ray.position().subtract(target.position()).multiply(1,0,1).normalize();
        boolean depart=ray.distanceTo(target)<5 && outward.lengthSqr()>.5;
        if (depart) look=outward;
        flank=-flank;
        Vec3 candidate=null;
        double bestScore=Double.MAX_VALUE;
        for (int i=0;i<12;i++) {
            double theta=flank*(.7+i*.52);
            Vec3 offset=look.yRot((float)theta).scale(8+ray.getRandom().nextDouble()*2)
                .add(0,4+ray.getRandom().nextDouble()*2,0);
            Vec3 point=target.position().add(offset);
            Vec3 travel=point.subtract(ray.position());
            if (depart && travel.dot(outward)<1) continue;
            if (!ray.level().hasChunkAt(net.minecraft.core.BlockPos.containing(point))
                || !ray.level().noCollision(ray,ray.getBoundingBox().move(travel))) continue;

            var hit=ray.level().clip(new ClipContext(point.add(0,.75,0),target.getEyePosition(),
                ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,ray));
            if (hit.getType()!=HitResult.Type.MISS) continue;
            double score=travel.length()+i*.4+(offset.dot(look)<0 ? 18 : 0)
                +(clear(ray,travel)?0:14)+(travel.length()<3?7:0);
            if (score<bestScore) { candidate=point; bestScore=score; }
        }
        goal=candidate;
        ttl=30+ray.getRandom().nextInt(21);
        stalled=0;
        best=Double.MAX_VALUE;
    }

    public void cruise(RiftRay ray,LivingEntity target) {
        if (--ttl<=0 || stalled>=40) choose(ray,target);
        if (goal==null) { velocity=Vec3.ZERO; return; }
        Vec3 diff=goal.subtract(ray.position());
        if (diff.length()<best-.05) { best=diff.length(); stalled=0; } else stalled++;
        Vec3 desired=limit(diff.scale(.21),.48);
        if (!clear(ray,desired.scale(2.5))) {
            Vec3 side=new Vec3(-desired.z,0,desired.x).normalize().scale(.4*flank);
            desired=Vec3.ZERO;
            for (Vec3 escape:new Vec3[]{side,side.reverse(),new Vec3(0,.38,0)}) {
                if (clear(ray,escape.scale(3))) { desired=escape; break; }
            }
        }
        velocity=move(ray,velocity.add(limit(desired.subtract(velocity),.085)));
    }

    public static void face(RiftRay ray,Vec3 toward) {
        float yaw=(float)(Mth.atan2(toward.z,toward.x)*Mth.RAD_TO_DEG)-90;
        ray.setYRot(Mth.approachDegrees(ray.getYRot(),yaw,12));
        ray.setYHeadRot(ray.getYRot());
        ray.setYBodyRot(ray.getYRot());
    }
}
