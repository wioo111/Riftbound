package dev.riftstrata.world.ancient;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/** A single structure-local encounter; deliberately has no roam or global target goal. */
public final class CopperSentinel extends Monster implements GeoEntity {
    private static final byte ASLEEP = 0, WARNING = 1, CHASE = 2, SWING = 3, RETURN = 4;
    private static final int SENSE_INTERVAL = 6, WARNING_TICKS = 16, CHASE_TICKS = 56;
    private static final int HIT_TICK = 14, SWING_TICKS = 28, REST_TICKS = 70;
    private static final double SENSE_SQ = 36, LEASH_SQ = 64, STRIKE_SQ = 5.29;
    private static final EntityDataAccessor<Byte> POSE = SynchedEntityData.defineId(
        CopperSentinel.class, EntityDataSerializers.BYTE);
    private static final RawAnimation SLEEP_CLIP = RawAnimation.begin().thenLoop("sentinel.sleep");
    private static final RawAnimation AWAKE_CLIP = RawAnimation.begin().thenLoop("sentinel.awake");
    private static final RawAnimation WARNING_CLIP = RawAnimation.begin().thenPlay("sentinel.warning");
    private static final RawAnimation WALK_CLIP = RawAnimation.begin().thenLoop("sentinel.walk");
    private static final RawAnimation SWING_CLIP = RawAnimation.begin().thenPlay("sentinel.swing");
    private static final RawAnimation HURT_CLIP = RawAnimation.begin().thenPlay("sentinel.hurt");
    private static final RawAnimation DEATH_CLIP = RawAnimation.begin().thenPlay("sentinel.death");

    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);
    private Map<UUID, Vec3> nearbyPositions = new HashMap<>();
    private BlockPos home;
    private Player quarry;
    private Vec3 strikeAxis = Vec3.ZERO;
    private int phaseTicks;

    public CopperSentinel(EntityType<? extends CopperSentinel> type, Level level) {
        super(type, level);
        xpReward = 2;
    }

    public static AttributeSupplier.Builder attributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 16)
            .add(Attributes.ATTACK_DAMAGE, 4.0).add(Attributes.ARMOR, 2.0)
            .add(Attributes.MOVEMENT_SPEED, .23).add(Attributes.FOLLOW_RANGE, 8.0);
    }

    @Override protected void registerGoals() {
        // Deliberately omit vanilla retaliation, random wandering, and target goals.
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(POSE, ASLEEP);
    }

    @Override protected boolean shouldDespawnInPeaceful() { return false; }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel world) || !isAlive()) return;
        if (home == null) home = blockPosition();
        if (world.getDifficulty() == Difficulty.PEACEFUL) {
            if (pose() != ASLEEP) {
                stopPursuit();
                changePose(ASLEEP);
            }
            return;
        }

        switch (pose()) {
            case ASLEEP -> {
                if (tickCount % SENSE_INTERVAL != 0) return;
                Player moving = senseMovement(world);
                if (moving != null) {
                    quarry = moving;
                    nearbyPositions.clear();
                    faceQuarry();
                    changePose(WARNING);
                    playSound(SoundEvents.IRON_GOLEM_REPAIR, .8f, .63f);
                    world.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 1.15, getZ(),
                        5, .17, .1, .17, .025);
                }
            }
            case WARNING -> {
                if (!tracksQuarry()) { stopPursuit(); return; }
                faceQuarry();
                if (++phaseTicks >= WARNING_TICKS) changePose(CHASE);
            }
            case CHASE -> {
                if (!tracksQuarry() || ++phaseTicks >= CHASE_TICKS) { stopPursuit(); return; }
                faceQuarry();
                if (distanceToSqr(quarry) <= STRIKE_SQ) {
                    getNavigation().stop();
                    Vec3 difference = quarry.position().subtract(position());
                    strikeAxis = new Vec3(difference.x, 0, difference.z).normalize();
                    changePose(SWING);
                    playSound(SoundEvents.IRON_GOLEM_STEP, .7f, .76f);
                } else if (phaseTicks % 8 == 1) {
                    getNavigation().moveTo(quarry, 1.06);
                }
            }
            case SWING -> {
                ++phaseTicks;
                if (phaseTicks == HIT_TICK && tracksQuarry() && distanceToSqr(quarry) <= STRIKE_SQ) {
                    Vec3 difference = quarry.position().subtract(position());
                    Vec3 direction = new Vec3(difference.x, 0, difference.z).normalize();
                    if (strikeAxis.dot(direction) >= .65) doHurtTarget(quarry);
                }
                if (phaseTicks >= SWING_TICKS) stopPursuit();
            }
            case RETURN -> {
                ++phaseTicks;
                if (phaseTicks % 15 == 1 && !home.closerToCenterThan(position(), 1.3)
                    && world.hasChunkAt(home)) {
                    getNavigation().moveTo(home.getX() + .5, home.getY(), home.getZ() + .5, .78);
                }
                if (phaseTicks >= REST_TICKS) {
                    getNavigation().stop();
                    changePose(ASLEEP);
                }
            }
            default -> stopPursuit();
        }
    }

    private Player senseMovement(ServerLevel world) {
        Map<UUID, Vec3> observations = new HashMap<>();
        Player nearest = null;
        double best = SENSE_SQ;
        for (Player player : world.getEntitiesOfClass(Player.class, getBoundingBox().inflate(6, 2, 6),
                p -> p.isAlive() && !p.isCreative() && !p.isSpectator() && !p.isCrouching())) {
            double distance = distanceToSqr(player);
            if (distance > SENSE_SQ || !home.closerToCenterThan(player.position(), 8.0)
                || !hasLineOfSight(player)) continue;
            Vec3 current = player.position();
            observations.put(player.getUUID(), current);
            Vec3 previous = nearbyPositions.get(player.getUUID());
            if (distance <= best && (player.isSprinting() || player.swinging
                || previous != null && current.distanceToSqr(previous) >= .0625)) {
                best = distance;
                nearest = player;
            }
        }
        nearbyPositions = observations;
        return nearest;
    }

    private boolean tracksQuarry() {
        return quarry != null && quarry.isAlive() && !quarry.isCreative() && !quarry.isSpectator()
            && quarry.level() == level() && distanceToSqr(quarry) <= LEASH_SQ
            && home.closerToCenterThan(position(), 8.0)
            && home.closerToCenterThan(quarry.position(), 8.0) && hasLineOfSight(quarry);
    }

    private void faceQuarry() {
        getLookControl().setLookAt(quarry, 30, 25);
    }

    private void stopPursuit() {
        quarry = null;
        strikeAxis = Vec3.ZERO;
        getNavigation().stop();
        nearbyPositions.clear();
        changePose(RETURN);
    }

    private void changePose(byte pose) {
        entityData.set(POSE, pose);
        phaseTicks = 0;
    }

    private byte pose() {
        return entityData.get(POSE);
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (home != null) tag.putLong("CopperSentinelHome", home.asLong());
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("CopperSentinelHome", Tag.TAG_LONG)) {
            home = BlockPos.of(tag.getLong("CopperSentinelHome"));
        }
        // Do not resume a previously telegraphed attack after unload.
        stopPursuit();
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animationCache;
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "sentinel", 2, state -> {
            if (isDeadOrDying()) return state.setAndContinue(DEATH_CLIP);
            if (pose() == SWING) return state.setAndContinue(SWING_CLIP);
            if (hurtTime > 0) return state.setAndContinue(HURT_CLIP);
            if (pose() == WARNING) return state.setAndContinue(WARNING_CLIP);
            if (state.isMoving()) return state.setAndContinue(WALK_CLIP);
            return state.setAndContinue(pose() == ASLEEP ? SLEEP_CLIP : AWAKE_CLIP);
        }));
    }
}
