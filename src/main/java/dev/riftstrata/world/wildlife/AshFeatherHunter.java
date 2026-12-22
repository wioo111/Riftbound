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

public final class AshFeatherHunter extends WildMonster {
    public AshFeatherHunter(EntityType<? extends Monster> type, Level level) { super(type, level); }
    static AttributeSupplier.Builder attributes() { return basic(17, .24, 2, 16); }
    @Override protected void registerGoals() { commonGoals(true); visibleTargets(); goalSelector.addGoal(2, new Crossbow()); }
    private final class Crossbow extends Goal {
        private long reloadUntil, fireAt;
        private int side = 1;
        Crossbow() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() { return getTarget() != null && getTarget().isAlive(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            LivingEntity target = getTarget();
            if (target == null) return;
            long now = level().getGameTime();
            getLookControl().setLookAt(target, 30, 32);
            // Reloading is stationary and audible; a side dodge only happens outside this window.
            if (now < reloadUntil) return;
            if (distanceToSqr(target) > 13 * 13 || !hasLineOfSight(target)) {
                fireAt = 0;
                if ((tickCount + getId()) % 10 == 0) getNavigation().moveTo(target, .95);
                return;
            }
            getNavigation().stop();
            if (fireAt == 0) {
                side = -side;
                getMoveControl().strafe(0, .55F * side);
                fireAt = now + 12;
                triggerAnim("body", "listen");
                return;
            }
            if (now < fireAt) return;
            var arrow = new net.minecraft.world.entity.projectile.Arrow(level(), AshFeatherHunter.this);
            Vec3 delta = target.getEyePosition().subtract(arrow.position());
            double flightTicks = Math.min(10, delta.length() / 1.8);
            Vec3 lead = target.getDeltaMovement().scale(flightTicks);
            if (lead.lengthSqr() > 4) lead = lead.normalize().scale(2);
            delta = delta.add(lead).add(0, delta.horizontalDistance() * .07, 0);
            arrow.setBaseDamage(2);
            arrow.setShotFromCrossbow(true);
            arrow.shoot(delta.x, delta.y, delta.z, 1.85F, 3.5F);
            level().addFreshEntity(arrow);
            cue("action", .7F); triggerAnim("body", "attack");
            fireAt = 0; reloadUntil = now + 42;
        }
        @Override public void stop() { fireAt = 0; getNavigation().stop(); }
    }
}
