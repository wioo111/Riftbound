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
    private int rupture;
    public AcidBeetle(EntityType<? extends Monster> type, Level level) { super(type, level); }
    static AttributeSupplier.Builder attributes() { return basic(15, .245, 2, 11); }
    @Override protected void registerGoals() { commonGoals(true); visibleTargets(); goalSelector.addGoal(2, new Spit()); }
    @Override public void die(DamageSource source) {
        // A lethal blow sets health to zero before die(), so use vanilla's death time as the once-only guard.
        if (!level().isClientSide && deathTime == 0 && rupture == 0) { rupture = 14; cue("alert", .75F); }
        super.die(source);
    }
    @Override protected void tickDeath() {
        if (!level().isClientSide && rupture > 0 && --rupture == 0) acid(position(), 2.05, 2);
        super.tickDeath();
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
