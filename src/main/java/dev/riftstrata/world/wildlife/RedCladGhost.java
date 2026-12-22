package dev.riftstrata.world.wildlife;

import java.util.EnumSet;
import java.util.function.BiConsumer;
import dev.riftstrata.world.stealth.InvestigateSoundGoal;
import dev.riftstrata.world.stealth.SoundMemory;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.DynamicGameEventListener;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.core.animation.RawAnimation;

public final class RedCladGhost extends WildMonster {
    private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> VEILED =
            net.minecraft.network.syncher.SynchedEntityData.defineId(RedCladGhost.class,
                    net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);
    private static final RawAnimation VEIL = RawAnimation.begin().thenLoop("veil");
    private long unveilAt, nextVeil;
    public RedCladGhost(EntityType<? extends Monster> type, Level level) { super(type, level); }
    @Override public net.minecraft.world.entity.MobType getMobType() { return net.minecraft.world.entity.MobType.UNDEAD; }
    static AttributeSupplier.Builder attributes() { return basic(17, .25, 4, 10); }
    @Override protected void defineSynchedData() { super.defineSynchedData(); entityData.define(VEILED, false); }
    @Override protected void registerGoals() { commonGoals(true); visibleTargets(); addMelee(); }
    @Override RawAnimation movementAnimation(boolean moving) { return entityData.get(VEILED) ? VEIL : super.movementAnimation(moving); }
    @Override public boolean hurt(DamageSource source, float amount) {
        if (entityData.get(VEILED) && source.getEntity() instanceof LivingEntity) return false;
        return super.hurt(source, amount);
    }
    @Override public boolean doHurtTarget(Entity target) {
        if (entityData.get(VEILED) || level().getGameTime() < unveilAt + 12) return false;
        return super.doHurtTarget(target);
    }
    void revealFor(int ticks) {
        if (entityData.get(VEILED)) { entityData.set(VEILED, false); unveilAt = level().getGameTime(); }
        nextVeil = Math.max(nextVeil, level().getGameTime() + ticks);
    }
    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        long now = level().getGameTime();
        LivingEntity target = getTarget();
        if (entityData.get(VEILED) && (now >= unveilAt || target == null || !hasLineOfSight(target))) {
            entityData.set(VEILED, false);
            unveilAt = now;
            nextVeil = now + 105;
            triggerAnim("body", "listen"); cue("alert", .72F);
        } else if (!entityData.get(VEILED) && now >= nextVeil && target != null
                && distanceToSqr(target) > 9 && distanceToSqr(target) < 40 && hasLineOfSight(target)) {
            entityData.set(VEILED, true);
            unveilAt = now + 17;
        } else if (!entityData.get(VEILED) && now == unveilAt + 12 && target != null && hasLineOfSight(target)
                && distanceToSqr(target) < 30) {
            Vec3 v = target.position().subtract(position()).multiply(1, 0, 1).normalize().scale(.46);
            setDeltaMovement(v.x, .1, v.z); hasImpulse = true;
        }
    }
}
