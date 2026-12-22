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

public final class SteleBearer extends WildMonster {
    public SteleBearer(EntityType<? extends Monster> type, Level level) { super(type, level); }
    @Override public net.minecraft.world.entity.MobType getMobType() { return net.minecraft.world.entity.MobType.UNDEAD; }
    static AttributeSupplier.Builder attributes() { return basic(24, .20, 4, 10); }
    @Override protected void registerGoals() { commonGoals(true); visibleTargets(); addMelee(); }
    @Override public boolean hurt(DamageSource source, float damage) {
        Entity impactor = source.getDirectEntity();
        if (!level().isClientSide && impactor != null && impactor != this) {
            Vec3 side = Vec3.directionFromRotation(0, yBodyRot + 74);
            Vec3 relative = impactor.position().subtract(position()).multiply(1, 0, 1).normalize();
            if (impactor instanceof net.minecraft.world.entity.projectile.Projectile)
                relative = impactor.getDeltaMovement().multiply(-1, 0, -1).normalize();
            if (relative.dot(side) > .66) {
                cue("action", .66F);
                triggerAnim("body", "listen");
                return super.hurt(source, damage * .22F);
            }
        }
        return super.hurt(source, damage);
    }
}
