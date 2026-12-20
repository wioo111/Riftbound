package dev.riftstrata.moon;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class MoonTrueEye extends Monster implements GeoEntity {
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private UUID parent, targetId;
    private int organ, absent, warning;
    private BlockPos lastParentPosition;

    public MoonTrueEye(EntityType<? extends Monster> type, Level world) {
        super(type, world);
        setNoGravity(true);
        xpReward = 0;
    }
    public static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 2).add(Attributes.MOVEMENT_SPEED, 0)
            .add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }
    void configure(UUID boss, int eye, BlockPos position) { parent = boss; organ = eye; lastParentPosition = position.immutable(); }
    @Override public boolean isPickable() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean hurt(DamageSource source, float amount) { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public void tick() {
        super.tick();
        setDeltaMovement(Vec3.ZERO);
        if (!(level() instanceof ServerLevel world)) return;
        Entity found = parent == null ? null : world.getEntity(parent);
        if (!(found instanceof MoonLord boss && boss.authorizesEye(this, organ))) {
            warning = 0;
            targetId = null;
            if (parent == null || found != null) { discard(); return; }
            // A neighbor chunk can remain active after the boss chunk leaves entity ticking.
            // Require continuous loaded entity data at the last confirmed, stationary boss position.
            boolean loaded = parentActive(world, lastParentPosition);
            absent = MoonAnatomy.absenceTicks(absent, loaded);
            if (absent >= MoonAnatomy.ORPHAN_GRACE) discard();
            return;
        }
        absent = 0;
        lastParentPosition = boss.blockPosition().immutable();
        if (!parentActive(world, lastParentPosition)) {
            warning = 0;
            targetId = null;
            return;
        }
        double angle = (tickCount + organ * 70) * .029;
        Vec3 orbit = boss.position().add(Math.cos(angle) * 3.5, 2.5 + .45 * Math.sin(angle), Math.sin(angle) * 3.5);
        Vec3 step = orbit.subtract(position()).scale(.15);
        AABB next = getBoundingBox().move(step);
        if (MoonLord.loaded(world, next) && world.noCollision(this, next)) setPos(getX() + step.x, getY() + step.y, getZ() + step.z);
        if (warning == 0 && boss.eyeOpportunity(organ)) {
            Player target = world.getNearestPlayer(getX(), getY(), getZ(), 16, e -> e instanceof Player p && p.isAlive() && !p.isCreative() && !p.isSpectator());
            if (target != null && hasLineOfSight(target)) { warning = 15; targetId = target.getUUID(); }
        }
        if (warning > 0) {
            Player target = targetId == null ? null : world.getPlayerByUUID(targetId);
            if (target == null || !target.isAlive() || target.distanceToSqr(this) > 16 * 16 || target.isSpectator() || target.isCreative()) { warning = 0; return; }
            Vec3 from = position().add(0,.28,0), to = target.getEyePosition();
            if (!MoonLord.loaded(world, new AABB(from,to)) ||
                world.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS) { warning = 0; return; }
            if (warning % 3 == 0) for (int i = 1; i <= 8; i++) {
                Vec3 marker = from.lerp(to, i / 8.0);
                world.sendParticles(ParticleTypes.WITCH,marker.x,marker.y,marker.z,1,0,0,0,0);
            }
            if (--warning == 0) target.hurt(damageSources().mobAttack(this), 4);
        }
    }
    private static boolean parentActive(ServerLevel world, BlockPos position) {
        return position != null && world.isPositionEntityTicking(position)
            && world.areEntitiesLoaded(new ChunkPos(position).toLong());
    }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (parent != null) tag.putUUID("MoonParent", parent);
        tag.putInt("MoonOrgan", organ);
        if (lastParentPosition != null) tag.putLong("LastMoonPosition", lastParentPosition.asLong());
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        parent = tag.hasUUID("MoonParent") ? tag.getUUID("MoonParent") : null;
        organ = tag.getInt("MoonOrgan");
        lastParentPosition = tag.contains("LastMoonPosition", 4) ? BlockPos.of(tag.getLong("LastMoonPosition")) : null;
    }
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "orbit", 2,
            state -> state.setAndContinue(RawAnimation.begin().thenLoop("animation.moon_true_eye.idle"))));
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
