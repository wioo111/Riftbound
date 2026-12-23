package dev.riftstrata.world.riftlife;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.syncher.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

/** An airborne ambusher at the Far Rift's rocky margins; no water-source dependency. */
public final class VoidEel extends Monster implements GeoEntity {
    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(VoidEel.class, EntityDataSerializers.INT);
    private static final RawAnimation LURK = RawAnimation.begin().thenLoop("lurk");
    private static final RawAnimation DRAW = RawAnimation.begin().thenLoop("draw");
    private static final RawAnimation SNAP = RawAnimation.begin().thenLoop("snap");
    private final AnimatableInstanceCache animations = GeckoLibUtil.createInstanceCache(this);
    private BlockPos anchor;
    private Player prey;
    private Vec3 bearing = Vec3.ZERO;
    private int windup, strike, cooldown;

    public VoidEel(EntityType<? extends VoidEel> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    static AttributeSupplier.Builder attributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 15).add(Attributes.ATTACK_DAMAGE, 5)
                .add(Attributes.FOLLOW_RANGE, 6);
    }

    static boolean canSpawn(EntityType<VoidEel> type, ServerLevelAccessor level,
                            MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (level.getDifficulty() == Difficulty.PEACEFUL || !RiftLifeSpawn.surface(type,level,pos)) return false;
        // Crouched ambush beside a cliff or boulder; at most four adjacent blocks.
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos edge = pos.relative(dir);
            if (level.getLevel().hasChunkAt(edge) && (level.getBlockState(edge).isFaceSturdy(level,edge,dir.getOpposite())
                    || level.getBlockState(edge.below()).isAir())) return true;
        }
        return false;
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(STATE, 0);
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (anchor == null) anchor = blockPosition();
        if (cooldown > 0) --cooldown;
        if (strike > 0) {
            if (!track() || !moveSafely(bearing)) { reset(); return; }
            if (distanceToSqr(prey) <= 1.45 * 1.45) { doHurtTarget(prey); reset(); return; }
            if (--strike == 0) reset();
            return;
        }
        if (windup > 0) {
            setDeltaMovement(Vec3.ZERO);
            if (!track()) { reset(); return; }
            face(prey.position().subtract(position()));
            if (--windup == 0) {
                bearing = prey.position().subtract(position()).normalize().scale(.32);
                strike = 10;
                entityData.set(STATE, 2);
            }
            return;
        }
        if (cooldown == 0 && tickCount % 10 == 0 && distanceToSqr(Vec3.atBottomCenterOf(anchor)) < 4) {
            // Use vanilla's non-creative/non-spectator filter before choosing the closest prey.
            prey = level().getNearestPlayer(getX(), getY(), getZ(), 4.5, true);
            if (track()) {
                windup = 15;
                entityData.set(STATE, 1);
                return;
            }
            prey = null;
        }
        Vec3 offset = Vec3.atCenterOf(anchor).subtract(position());
        Vec3 retreat = offset.lengthSqr() > .32 ? offset.normalize().scale(.085) : Vec3.ZERO;
        if (!moveSafely(retreat)) setDeltaMovement(Vec3.ZERO);
        if (retreat.lengthSqr() > .001) face(retreat);
    }

    private boolean track() {
        return prey != null && prey.isAlive() && !prey.isSpectator() && !prey.isCreative()
                && distanceToSqr(prey) <= 36 && hasLineOfSight(prey);
    }

    private void face(Vec3 direction) {
        if (direction.horizontalDistanceSqr() < .001) return;
        float yaw = (float) (Mth.atan2(direction.z, direction.x) * 180 / Math.PI) - 90F;
        setYRot(yaw);
        yBodyRot = yaw;
        setYHeadRot(yaw);
    }

    private boolean moveSafely(Vec3 velocity) {
        AABB swept = getBoundingBox().expandTowards(velocity);
        if (!RiftLifeSpawn.loaded(level(),swept) || !level().noCollision(this,swept)) return false;
        setDeltaMovement(velocity);
        return true;
    }

    private void reset() {
        prey = null;
        setDeltaMovement(Vec3.ZERO);
        strike = windup = 0;
        cooldown = 70;
        entityData.set(STATE,0);
    }

    private static final String SAVED_ANCHOR = "VoidEelAnchor";
    private static final ResourceKey<Level> ANCHOR_DIMENSION =
        ResourceKey.create(Registries.DIMENSION, new ResourceLocation("riftstrata", "far_rift"));

    private boolean anchorStorageAllowed() {
        return VoidEelAnchor.storageAllowed(!level().isClientSide, level().dimension().equals(ANCHOR_DIMENSION));
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (anchorStorageAllowed() && anchor != null) tag.putLong(SAVED_ANCHOR, anchor.asLong());
        else tag.remove(SAVED_ANCHOR);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        anchor = null;
        if (!anchorStorageAllowed() || !tag.contains(SAVED_ANCHOR, Tag.TAG_LONG)) return;
        BlockPos saved = BlockPos.of(tag.getLong(SAVED_ANCHOR));
        if (VoidEelAnchor.local(saved.distSqr(blockPosition()),
                !level().isOutsideBuildHeight(saved), level().getWorldBorder().isWithinBounds(saved)))
            anchor = saved;
        // No saved target, timers, movement state or world/chunk request.
    }

    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "motion", 2, state -> {
            // Death must immediately interrupt an ordinary or triggered clip. Vanilla removes
            // the entity at death tick 20; zero blend gives the authored sixteen ticks room.
            RawAnimation reaction = RiftLifeAnimation.lifecycle(this);
            if (reaction != null) {
                state.getController().transitionLength(0);
                return state.setAndContinue(reaction);
            }
            state.getController().transitionLength(2);
            return state.setAndContinue(switch (entityData.get(STATE)) {
                case 1 -> DRAW;
                case 2 -> SNAP;
                default -> LURK;
            });
        }));
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return animations; }
}
