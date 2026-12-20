package dev.riftstrata.kingslime;

import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.Level;

public final class CrownSlime extends Slime {
    private UUID parent;
    private boolean spiked;
    private long expires;

    public CrownSlime(EntityType<? extends CrownSlime> type,Level level) {
        super(type,level);
        setSize(1,true);
        xpReward=0;
        setPersistenceRequired();
    }

    void setParent(UUID owner,boolean hardVariant) {
        parent=owner;
        spiked=hardVariant;
        expires=level().getGameTime()+360;
    }

    @Override protected ResourceLocation getDefaultLootTable() { return new ResourceLocation("minecraft","empty"); }

    @Override public void tick() {
        if (level() instanceof ServerLevel world) {
            if (world.getGameTime()>=expires || parent==null) { discard(); return; }
            if (tickCount%10==0) {
                if (!(world.getEntity(parent) instanceof KingSlime boss) || !boss.isAlive() || distanceToSqr(boss)>32*32) {
                    discard();
                    return;
                }
                if (spiked && tickCount%40==0 && getTarget()!=null && distanceToSqr(getTarget())<8*8
                        && hasLineOfSight(getTarget())) {
                    var target=getTarget();
                    var arrow=new Arrow(world,this);
                    arrow.pickup=AbstractArrow.Pickup.DISALLOWED;
                    arrow.setBaseDamage(1);
                    arrow.shoot(target.getX()-getX(),target.getY(.45)-arrow.getY()+.12,target.getZ()-getZ(),.82f,5);
                    world.sendParticles(ParticleTypes.CRIT,getX(),getY()+.4,getZ(),6,.2,.16,.2,.01);
                    world.addFreshEntity(arrow);
                }
            }
        }
        super.tick();
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (parent!=null) tag.putUUID("CrownParent",parent);
        tag.putBoolean("CrownSpikes",spiked);
        tag.putLong("CrownExpiry",expires);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setSize(1,false);
        xpReward=0;
        parent=tag.hasUUID("CrownParent")?tag.getUUID("CrownParent"):null;
        expires=tag.getLong("CrownExpiry");
        spiked=tag.getBoolean("CrownSpikes");
    }
}
