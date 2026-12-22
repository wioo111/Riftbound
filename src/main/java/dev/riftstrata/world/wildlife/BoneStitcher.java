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

public final class BoneStitcher extends WildMonster {
    private static final RawAnimation CROUCH = RawAnimation.begin().thenLoop("crouch");
    public BoneStitcher(EntityType<? extends Monster> type, Level level) { super(type, level); }
    @Override public net.minecraft.world.entity.MobType getMobType() { return net.minecraft.world.entity.MobType.UNDEAD; }
    static AttributeSupplier.Builder attributes() { return basic(16, .24, 4, 9); }
    @Override protected void registerGoals() { commonGoals(false); visibleTargets(); goalSelector.addGoal(2, new Leap()); }
    @Override RawAnimation resting() { return CROUCH; }
    private final class Leap extends Goal {
        private long ready, spring;
        private Vec3 locked;
        private boolean airborne;
        Leap() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() { return getTarget() != null && getTarget().isAlive(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void tick() {
            LivingEntity victim = getTarget();
            long now = level().getGameTime();
            if (victim == null) return;
            if (airborne) {
                if (distanceToSqr(victim) < 2.1 && hasLineOfSight(victim)) {
                    doHurtTarget(victim); airborne = false;
                } else if (now >= spring + 12 || (onGround() && now > spring + 2)) airborne = false;
                return;
            }
            if (locked != null && now >= spring) {
                Vec3 move = locked.subtract(position()).multiply(1, 0, 1).normalize().scale(.65);
                setDeltaMovement(move.x, .28, move.z); hasImpulse = true;
                locked = null; airborne = true; ready = now + 43;
                return;
            }
            if (locked == null && now >= ready && distanceToSqr(victim) < 26 && hasLineOfSight(victim) && onGround()) {
                getNavigation().stop();
                locked = victim.position();
                spring = now + 13;
                cue("alert", .81F);
                triggerAnim("body", "listen");
            } else if (locked == null && (tickCount + getId()) % 10 == 0) getNavigation().moveTo(victim, .86);
            getLookControl().setLookAt(victim, 32, 35);
        }
        @Override public void stop() { locked = null; airborne = false; getNavigation().stop(); }
    }
}
