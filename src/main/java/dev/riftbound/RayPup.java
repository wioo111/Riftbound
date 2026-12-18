package dev.riftbound;

import dev.riftbound.combat.*;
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
    private Vec3 rush=Vec3.ZERO;

    public RayPup(EntityType<? extends RayPup> type,Level level) {
        super(type,level);
        xpReward=0;
    }

    static AttributeSupplier.Builder pupAttributes() {
        return createMobAttributes().add(Attributes.MAX_HEALTH,6).add(Attributes.FOLLOW_RANGE,32)
            .add(Attributes.ATTACK_DAMAGE,2);
    }
    void bind(RiftRay parent) { owner=parent.getUUID(); }
    @Override protected boolean shouldDropLoot() { return false; }
    @Override public boolean shouldDropExperience() { return false; }

    void followOwner() {
        if (++life>=300 || owner==null) { discard(); return; }
        var parent=((ServerLevel)level()).getEntity(owner);
        if (!(parent instanceof RiftRay ray)) {
            rush=Vec3.ZERO;
            if (++missing>=20) discard();
            return;
        }
        // The live owner is authoritative. Its roster is intentionally not restored on reload.
        if (!ray.isAlive() || !ray.owns(getUUID()) || ray.second() || ray.action()==RayAction.MOLT) {
            discard();
            return;
        }
        missing=0;
        if (!(ray.getTarget() instanceof Player p) || !p.isAlive() || p.isCreative() || p.isSpectator()) {
            rush=Vec3.ZERO;
            setAction(RayAction.CRUISE,0);
            return;
        }
        int age=life%72;
        Vec3 diff=p.getEyePosition().subtract(position());
        RayFlight.face(this,diff);
        if (age==49 && hasLineOfSight(p)) rush=diff.normalize().scale(.72);
        if (age>=49 && age<61 && rush.lengthSqr()>0) {
            setAction(RayAction.DIVE,age-49);
            var hull=getBoundingBox();
            var delta=RayFlight.move(this,rush);
            if (RayFlight.strike(this,p,hull,delta,2) || delta.distanceToSqr(rush)>.001) rush=Vec3.ZERO;
        } else {
            rush=Vec3.ZERO;
            setAction(RayAction.CRUISE,age);
            double a=life*.065+getId();
            Vec3 perch=p.position().add(4*Math.cos(a),3+Math.sin(a),4*Math.sin(a));
            RayFlight.move(this,RayFlight.limit(perch.subtract(position()),.29));
        }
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
