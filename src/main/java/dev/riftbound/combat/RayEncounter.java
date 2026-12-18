package dev.riftbound.combat;

import dev.riftbound.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import static dev.riftbound.combat.RayAction.*;

/** Server-only flight state. All trajectories are discarded on reload. */
public final class RayEncounter {
    private final RayFlight flight=new RayFlight();
    private Vec3 direction=Vec3.ZERO;
    private double remaining;
    private boolean hit, callDue, molted, lastBehind;
    private int wait=40, summonCooldown, segments;

    private void enter(RiftRay ray,RayAction action) {
        ray.setAction(action,0);
        flight.reset();
        if (action!=WINDUP && action!=DIVE) ray.lock(Vec3.ZERO);
        if (action==CRUISE || action==MOLT || action==CALL) ray.segment(0);
    }

    private static Vec3 aim(Player p) { return p.position().add(0,.32,0); }

    private boolean feasible(RiftRay ray,Player p) {
        Vec3 diff=aim(p).subtract(ray.position());
        return diff.horizontalDistance()>=5 && diff.horizontalDistance()<=14 && diff.y<=-1.6 && diff.y>=-8
            && ray.hasLineOfSight(p) && RayFlight.clear(ray,diff);
    }

    private void charge(RiftRay ray,Player player,int index) {
        ray.segment(index);
        ray.lock(aim(player));
        enter(ray,WINDUP);
    }

    public void tick(RiftRay ray,Player player) {
        if (summonCooldown>0) summonCooldown--;
        RayAction action=ray.action();
        int age=ray.age()+1;
        if (action==MOLT) {
            if (player==null) return;
            ray.setAction(MOLT,age);
            if (age==25) {
                ray.phase(true);
                ray.playSound(Riftbound.SHED.get(),1.4f,1);
            }
            if (age>=50) { molted=true; enter(ray,CRUISE); wait=26; }
            return;
        }
        if (player==null || !player.isAlive() || player.isCreative() || player.isSpectator()) {
            if (action!=CRUISE) enter(ray,CRUISE);
            ray.setAction(CRUISE,0);
            wait=Math.max(wait,30);
            return;
        }
        if (!molted && ray.getHealth()<=ray.getMaxHealth()*.5f && action!=DIVE) {
            enter(ray,MOLT);
            ray.recall();
            ray.playSound(Riftbound.CALL.get(),1,.65f);
            return;
        }
        ray.setAction(action,age);
        if (action!=DIVE && action!=WINDUP) RayFlight.face(ray,player.position().subtract(ray.position()));
        switch (action) {
            case CRUISE -> {
                flight.cruise(ray,player);
                if (--wait>0 || !flight.ready() || !feasible(ray,player)) break;
                boolean behind=ray.position().subtract(player.position()).multiply(1,0,1).dot(player.getLookAngle())<0;
                if (behind && lastBehind && wait> -45) break;
                if (!ray.second() && callDue && summonCooldown==0 && ray.pupCount()<3) {
                    enter(ray,CALL);
                    callDue=false;
                    summonCooldown=240;
                    ray.playSound(Riftbound.CALL.get(),1.3f,1);
                } else {
                    lastBehind=behind;
                    segments=ray.second() ? (ray.getHealth()<=ray.getMaxHealth()*.2f ? 3 : 2) : 1;
                    charge(ray,player,1);
                }
            }
            case CALL -> {
                if (age==18 || age==30) ray.summon(age==18 ? -1 : 1);
                if (age>=36) { enter(ray,CRUISE); wait=12; }
            }
            case WINDUP -> {
                int lock=ray.second()?8:14;
                if (age<=lock) ray.lock(aim(player));
                Vec3 diff=ray.lock().subtract(ray.position());
                RayFlight.face(ray,diff);
                if (age==lock) {
                    if (!feasible(ray,player)) { enter(ray,CRUISE); wait=20; return; }
                    ray.playSound(Riftbound.LOCK.get(),1.6f,1+ray.segment()*.1f);
                    direction=diff.normalize();
                    remaining=diff.horizontalDistance()+3.2;
                }
                if (age>=(ray.second()?16:24)) {
                    hit=false;
                    enter(ray,DIVE);
                    ray.playSound(Riftbound.RUSH.get(),1,ray.second()?1.2f:1);
                }
            }
            case DIVE -> {
                Vec3 step=direction.scale(Math.min(1.15,remaining/direction.horizontalDistance()));
                step=new Vec3(step.x,Math.max(step.y,ray.lock().y-ray.getY()),step.z);
                var hull=ray.getBoundingBox();
                Vec3 delta=RayFlight.move(ray,step);
                remaining-=delta.horizontalDistance();
                if (!hit) hit=RayFlight.strike(ray,player,hull,delta,ray.second()?5:7);
                if (age>=14 || remaining<.001 || delta.distanceToSqr(step)>.00001) {
                    if (ray.segment()<segments && delta.distanceToSqr(step)<=.00001) enter(ray,REPOSITION);
                    else enter(ray,BRAKE);
                }
            }
            case REPOSITION -> {
                flight.cruise(ray,player);
                if (age>=12 && flight.ready() && feasible(ray,player)) charge(ray,player,ray.segment()+1);
                else if (age>=45) { enter(ray,CRUISE); wait=30; }
            }
            case BRAKE -> {
                // Broadside low pass. The first 20 ticks stay inside sword reach.
                Vec3 side=new Vec3(-direction.z,0,direction.x).normalize();
                if (age<=20) RayFlight.move(ray,side.scale(.024));
                if (age>=(ray.second()?40:32)) {
                    if (!ray.second()) callDue=true;
                    enter(ray,CRUISE);
                    wait=33;
                }
            }
            default -> {}
        }
    }

    public void save(RiftRay ray,CompoundTag tag) {
        tag.putBoolean("RaySecond",ray.second());
        tag.putBoolean("Molted",molted);
        if (ray.action()==MOLT) tag.putInt("MoltAge",ray.age());
        tag.putInt("SummonCooldown",summonCooldown);
        tag.putBoolean("CallDue",callDue);
        tag.putInt("Refocus",ray.action()==CRUISE ? Math.max(30,wait) : 30);
    }

    public void load(RiftRay ray,CompoundTag tag) {
        molted=tag.getBoolean("Molted");
        ray.phase(molted || tag.getBoolean("RaySecond"));
        if (!molted && tag.contains("MoltAge")) {
            int age=Mth.clamp(tag.getInt("MoltAge"),0,49);
            ray.setAction(MOLT,age);
            ray.phase(age>=25);
        } else enter(ray,CRUISE);
        summonCooldown=Mth.clamp(tag.getInt("SummonCooldown"),0,240);
        callDue=tag.getBoolean("CallDue");
        wait=tag.contains("Refocus") ? Mth.clamp(tag.getInt("Refocus"),30,40) : 40;
    }
}
