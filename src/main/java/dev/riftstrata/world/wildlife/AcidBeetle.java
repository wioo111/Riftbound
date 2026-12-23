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

public final class AcidBeetle extends WildMonster {
    private static final int RUPTURE_TICKS = 14;
    private static final String RUPTURE_TAG = "WildAcidRupture";
    private int rupture;
    public AcidBeetle(EntityType<? extends Monster> type, Level level) { super(type, level); }
    static AttributeSupplier.Builder attributes() { return basic(15, .245, 2, 11); }
    @Override protected void registerGoals() { commonGoals(true); visibleTargets(); goalSelector.addGoal(2, new Spit()); }
    @Override public void die(DamageSource source) {
        boolean firstDeath = !dead;
        super.die(source);
        if (!firstDeath || !dead) return;
        if (!level().isClientSide && deathTime == 0 && rupture == 0) { rupture = RUPTURE_TICKS; cue("alert", .75F); }
    }
    @Override protected void tickDeath() {
        if (!level().isClientSide && rupture > 0 && --rupture == 0) acid(position(), 2.05, 2);
        super.tickDeath();
    }
    // Only an explicitly accepted, still-pending death burst may survive a chunk
    // unload or world restart. Vanilla persists Health and DeathTime, but those
    // alone do not prove Forge accepted die(); legacy or canceled deaths must not arm it.
    static int pendingRupture(boolean dying, int age, int remaining) {
        return dying && age >= 0 && age < RUPTURE_TICKS
                && remaining == RUPTURE_TICKS - age ? remaining : 0;
    }
    @Override public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        int pending = pendingRupture(isDeadOrDying(), deathTime, rupture);
        if (pending > 0) tag.putInt(RUPTURE_TAG, pending);
    }
    @Override public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        rupture = tag.contains(RUPTURE_TAG, net.minecraft.nbt.Tag.TAG_INT)
                ? pendingRupture(isDeadOrDying(), deathTime, tag.getInt(RUPTURE_TAG)) : 0;
    }
    private void acid(Vec3 impact, double radius, int damage) {
        if (!(level() instanceof ServerLevel server)) return;
        server.sendParticles(net.minecraft.core.particles.ParticleTypes.SNEEZE, impact.x, impact.y + .3, impact.z,
                12, radius * .3, .2, radius * .3, .025);
        cue("action", .65F);
        var area = new net.minecraft.world.phys.AABB(impact, impact).inflate(radius, 1.1, radius);
        for (Player p : level().getEntitiesOfClass(Player.class, area, this::validPlayer))
            if (p.position().distanceToSqr(impact) <= radius * radius && hasLineOfSight(p))
                p.hurt(damageSources().mobAttack(this), damage);
    }
    private final class Spit extends Goal {
        private long ready, spitAt;
        private Vec3 predicted;
        Spit() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() { return getTarget() != null && getTarget().isAlive(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            LivingEntity t = getTarget(); if (t == null) return;
            getLookControl().setLookAt(t, 28, 28);
            long now = level().getGameTime();
            if (predicted != null) {
                if (now >= spitAt) {
                    Vec3 from = getEyePosition();
                    var hit = level().clip(new net.minecraft.world.level.ClipContext(from, predicted,
                            net.minecraft.world.level.ClipContext.Block.COLLIDER,
                            net.minecraft.world.level.ClipContext.Fluid.NONE, AcidBeetle.this));
                    Vec3 end = hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? predicted : hit.getLocation();
                    if (level() instanceof ServerLevel server) {
                        for (int i = 1; i <= 10; i++) {
                            Vec3 point = from.lerp(end, i / 10.0);
                            server.sendParticles(net.minecraft.core.particles.ParticleTypes.ITEM_SLIME,
                                    point.x, point.y, point.z, 1, 0, 0, 0, 0);
                        }
                    }
                    if (hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS) acid(end, 1.7, 3);
                    predicted = null; ready = now + 52;
                }
                return;
            }
            if (distanceToSqr(t) > 7 * 7 || !hasLineOfSight(t)) {
                if ((tickCount + getId()) % 9 == 0) getNavigation().moveTo(t, 1);
            } else if (now >= ready) {
                getNavigation().stop();
                Vec3 lead = t.getDeltaMovement().multiply(1, 0, 1).scale(7);
                if (lead.lengthSqr() > 2.25) lead = lead.normalize().scale(1.5);
                predicted = t.position().add(lead).add(0, .55, 0);
                spitAt = now + 16; cue("alert", .7F); triggerAnim("body", "attack");
            }
        }
        @Override public void stop() { predicted = null; getNavigation().stop(); }
    }
}
