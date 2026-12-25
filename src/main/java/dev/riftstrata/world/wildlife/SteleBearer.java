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
    // Transient ownership of an actual grave approach, only while its native goal is active.
    net.minecraft.core.BlockPos graveStand;
    public SteleBearer(EntityType<? extends Monster> type, Level level) { super(type, level); }
    @Override public net.minecraft.world.entity.MobType getMobType() { return net.minecraft.world.entity.MobType.UNDEAD; }
    static AttributeSupplier.Builder attributes() { return basic(32, .20, 8, 10); }
    @Override protected void registerGoals() { commonGoals(true); visibleTargets(); addMelee(); goalSelector.addGoal(5,new SteleGraveGoal(this)); }
    // Local actual movement; existing combat, damage and death lifecycle retained.
    @Override public void tick(){
        super.tick();
        // The native entity position snapshot precedes tick; sample completed travel.
        if (!(level() instanceof ServerLevel world) || !isAlive() || !onGround()) return;
        double dx=getX()-xo,dz=getZ()-zo;
        double speed=dx*dx+dz*dz;
        // Actual slow grave/stroll movement is about .038-.045 blocks/tick.
        if(speed<.001225 || speed>1 || Math.floorMod(tickCount+getId(),12)!=0)return;
        var contact=net.minecraft.core.BlockPos.containing(getX()-dx*1.5,getY()-.06,getZ()-dz*1.5);
        if(!world.hasChunkAt(contact))return;
        var ground=world.getBlockState(contact);
        if(ground.isAir() || !ground.getFluidState().isEmpty() || ground.getCollisionShape(world,contact).isEmpty())return;
        world.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK,
                net.minecraft.world.level.block.Blocks.POLISHED_ANDESITE.defaultBlockState()),
                contact.getX()+.5, getY()+.05, contact.getZ()+.5,4,.22,.02,.18,.025);
        // Event corresponds to actual movement, not a virtual resource or permanent terrain scar.
        cue("drag",.45F);
        if(Math.floorMod(tickCount+getId(),24)==0)cue("chain",.34F);
    }
    @Override protected void tickDeath(){
        // Original death sound remains; distinct stone-contact sound on the
        // authored delayed impact at tick16, once by native DeathTime.
        if(!level().isClientSide && deathTime==15)cue("fall",.85F);
        super.tickDeath();
    }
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
