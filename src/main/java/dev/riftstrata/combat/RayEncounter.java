package dev.riftstrata.combat;

import dev.riftstrata.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import static dev.riftstrata.combat.RayAction.*;
import static dev.riftstrata.combat.RiftWave.*;

public final class RayEncounter {
    private final RayFlight flight=new RayFlight();
    private Vec3 last,landing;
    private int wait=40,hits,side=1;
    private boolean molted;

    private void enter(RiftRay ray,RayAction action) {
        ray.setAction(action,0);
        flight.reset();
        if (action!=WEAVE) {
            ray.recall();
            ray.lock(Vec3.ZERO);
            ray.opened(0);
            ray.segment(0);
        }
    }

    private void begin(RiftRay r,Player p) {
        Vec3 delta=r.position().subtract(p.position());
        float yaw=(float)Math.toDegrees(Math.atan2(-delta.x,delta.z));
        side=-side;
        r.lock(p.position());
        hits=0;
        last=p.position();
        if (r.getHealth()<=36) yaw+=side*50;
        for (int turn:new int[]{0,45,-45,90,-90,180}) {
            r.course(yaw+turn);
            for (int sign:new int[]{side,-side}) {
                r.segment(sign);
                var wave=of(r,0);
                var end=of(r,r.second()?1:0);
                if (!wave.walkable(r.level()) || r.second() && !end.walkable(r.level())) continue;
                // Walking to the first gap displaces the player along the second normal.
                landing=end.at(end.gap(),r.second()?-sign*1.05:2.85).add(0,.35,0);
                if (!RayFlight.clear(r,landing.subtract(r.position()))) continue;
                enter(r,WEAVE);
                r.playSound(Riftstrata.CALL.get(),1.3f,.9f);
                r.summon(-1);
                r.summon(1);
                return;
            }
        }
        // No reachable lane. Make one harmless, fixed low pass if the hull fits.
        landing=p.position().add(Vec3.directionFromRotation(0,yaw).scale(3)).add(0,.4,0);
        if (RayFlight.clear(r,landing.subtract(r.position()))) enter(r,GLIDE);
        else { enter(r,CRUISE); wait=18; }
    }

    private void steer(RiftRay ray,Vec3 point,double speed) {
        Vec3 v=point.subtract(ray.position());
        if (v.lengthSqr()<.001) return;
        RayFlight.face(ray,v);
        RayFlight.move(ray,RayFlight.limit(v,speed));
    }

    private void weave(RiftRay r,Player p,int age) {
        int count=r.second()?2:1;
        int i=age>=DELAY && count==2?1:0;
        RiftWave wave=of(r,i);
        int local=wave.local(age);
        if (local==1 && i==1) r.playSound(Riftstrata.CALL.get(),1,1.55f);
        if (local==WARN) r.playSound(Riftstrata.RUSH.get(),1,i==0?.8f:1.5f);
        for (int k=0;k<count;k++) {
            RiftWave current=of(r,k);
            int t=current.local(age);
            if (t>WARN && t<=WARN+RUN && (hits&(1<<k))==0 && current.touches(r.level(),last,p,age)) {
                hits|=1<<k;
                p.hurt(r.damageSources().mobAttack(r),5);
            }
        }
        last=p.position();
        if (local<=WARN) {
            double x=Mth.clamp((local-10)/22.,0,1)*14-7;
            steer(r,wave.at(i==0?x:-x,4).add(0,3.5,0),.85);
        } else if (i==count-1) {
            steer(r,landing,.53);
        }
        if (age>=WARN+RUN+(count-1)*DELAY) enter(r,BRAKE);
    }

    public void tick(RiftRay ray,Player player) {
        RayAction action=ray.action();
        int age=ray.age()+1;
        if (player==null || !player.isAlive() || player.isCreative() || player.isSpectator()) {
            if (action==MOLT) return;
            if (action!=CRUISE) enter(ray,CRUISE);
            ray.setAction(CRUISE,0);
            wait=Math.max(wait,30);
            return;
        }
        if (action==MOLT) {
            ray.setAction(MOLT,age);
            if (age==25) { ray.phase(true); ray.playSound(Riftstrata.SHED.get(),1.4f,1); }
            if (age>=50) { molted=true; enter(ray,CRUISE); wait=26; }
            return;
        }
        if (!molted && ray.getHealth()<=90 && action!=WEAVE && action!=GLIDE) {
            enter(ray,MOLT);
            ray.playSound(Riftstrata.CALL.get(),1,.65f);
            return;
        }
        ray.setAction(action,age);
        switch (action) {
            case CRUISE -> {
                RayFlight.face(ray,player.position().subtract(ray.position()));
                flight.cruise(ray,player);
                if (--wait<=0 && flight.ready() && ray.distanceTo(player)<15 && ray.hasLineOfSight(player)) begin(ray,player);
            }
            case WEAVE -> weave(ray,player,age);
            case GLIDE -> {
                steer(ray,landing,.65);
                if (age>=20 || ray.position().distanceTo(landing)<.25) enter(ray,BRAKE);
            }
            case BRAKE -> {
                RayFlight.face(ray,player.position().subtract(ray.position()));
                if (age>=(ray.second()?44:36)) { enter(ray,CRUISE); wait=34; }
            }
            default -> {}
        }
    }

    public void save(RiftRay ray,CompoundTag tag) {
        tag.putBoolean("RaySecond",ray.second());
        tag.putBoolean("Molted",molted);
        if (ray.action()==MOLT) tag.putInt("MoltAge",ray.age());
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
        wait=tag.contains("Refocus") ? Mth.clamp(tag.getInt("Refocus"),30,40) : 40;
    }
}
