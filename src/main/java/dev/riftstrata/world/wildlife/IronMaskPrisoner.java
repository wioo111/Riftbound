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

public final class IronMaskPrisoner extends WildMonster {
    private long guardUntil;
    public IronMaskPrisoner(EntityType<? extends Monster> type, Level level) { super(type, level); }
    @Override public net.minecraft.world.entity.MobType getMobType() { return net.minecraft.world.entity.MobType.UNDEAD; }
    static AttributeSupplier.Builder attributes() { return basic(23, .23, 4, 11); }
    @Override protected void registerGoals() { commonGoals(true); visibleTargets(); addMelee(); }
    @Override public boolean hurt(DamageSource source, float damage) {
        if (level().isClientSide) return super.hurt(source, damage);
        long now = level().getGameTime();
        if (source.getEntity() instanceof LivingEntity attacker && attacker.getMainHandItem().getItem() instanceof net.minecraft.world.item.AxeItem
                && source.getDirectEntity() == attacker && damage >= 3) {
            guardUntil = now + 45;
            cue("alert", .8F);
            triggerAnim("body", "action");
        }
        if (source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.AbstractArrow arrow && now >= guardUntil
                && incomingWallFacing(arrow.getDeltaMovement())) {
            // AbstractArrow handles physical reversal and pickup on a rejected hit.
            cue("action", .73F);
            triggerAnim("body", "listen");
            return false;
        }
        if (damage >= 6 && source.getDirectEntity() != null && source.getDirectEntity() == source.getEntity()) {
            addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 22, 0));
            guardUntil = Math.max(guardUntil, now + 22);
        }
        return super.hurt(source, damage);
    }
    boolean guardExposed() { return level().getGameTime() < guardUntil; }
    private boolean incomingWallFacing(Vec3 travel) {
        Vec3 towardSource = new Vec3(-travel.x, 0, -travel.z).normalize();
        return Vec3.directionFromRotation(0, yBodyRot).dot(towardSource) > .46D;
    }
}
