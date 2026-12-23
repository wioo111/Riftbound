package dev.riftstrata;

import dev.riftstrata.combat.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import java.util.UUID;

public final class RayPup extends RiftRay {
    private UUID owner;
    private int life, missing;
    private int side;

    public RayPup(EntityType<? extends RayPup> type,Level level) {
        super(type,level);
        xpReward=0;
    }

    static AttributeSupplier.Builder pupAttributes() {
        return createMobAttributes().add(Attributes.MAX_HEALTH,6).add(Attributes.FOLLOW_RANGE,32)
            .add(Attributes.ATTACK_DAMAGE,2);
    }
    void bind(RiftRay parent,int sign) { owner=parent.getUUID(); side=sign; }
    @Override protected boolean shouldDropLoot() { return false; }
    @Override public boolean shouldDropExperience() { return false; }

    void followOwner() {
        if (++life>=300 || owner==null) { discard(); return; }
        var parent=((ServerLevel)level()).getEntity(owner);
        if (!(parent instanceof RiftRay ray)) {

            if (++missing>=20) discard();
            return;
        }
        // The live owner is authoritative. Its roster is intentionally not restored on reload.
        if (!ray.isAlive() || !ray.owns(getUUID()) || ray.action()!=RayAction.WEAVE) {
            discard();
            return;
        }
        missing=0;
        RayFlight.face(this,ray.lock().subtract(position()));
        RayFlight.move(this,RayFlight.limit(marker(ray,side).subtract(position()),.78));
    }

    static Vec3 marker(RiftRay ray,int side) {
        var w=RiftWave.of(ray,ray.second() && ray.age()>=RiftWave.DELAY?1:0);
        double x=w.edge(side), z=w.depth(ray.age());
        double ground=w.ground(ray.level(),x,z);
        return w.at(x,z).add(0,(Double.isFinite(ground)?ground-ray.lock().y:0)+1.05,0);
    }

    @Override public void die(net.minecraft.world.damagesource.DamageSource source) {
        boolean firstDeath = !dead;
        super.die(source);
        if (!firstDeath || !dead) return;
        if (owner!=null && level() instanceof ServerLevel world && world.getEntity(owner) instanceof RiftRay r
                && r.owns(getUUID()) && r.action()==RayAction.WEAVE)
            r.opened(r.opened() | (side<0?1:2));
    }

    @Override public void onRemovedFromWorld() {
        if (owner!=null && level() instanceof ServerLevel world && world.getEntity(owner) instanceof RiftRay ray)
            ray.release(getUUID());
        super.onRemovedFromWorld();
    }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (owner!=null) tag.putUUID("Owner",owner);
        tag.putInt("Life",life);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("Owner")) owner=tag.getUUID("Owner");
        life=Math.max(0,tag.getInt("Life"));
    }
}
