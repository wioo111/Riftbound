package dev.riftstrata.world.underground;

import java.util.EnumSet;
import dev.riftstrata.Riftstrata;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/** Near-wall ambusher; all movement and hits are owned by the logical server. */
public final class CragBurrower extends Monster implements GeoEntity {
    private static final ResourceLocation CORRUPTION = new ResourceLocation(Riftstrata.ID, "corruption");
    private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(CragBurrower.class, EntityDataSerializers.INT);
    private static final int REST = 0, WINDUP = 1, DASH = 2, RECOVER = 3;
    private static final int WARNING_TICKS = 12, DASH_TICKS = 5, RECOVERY_TICKS = 18;
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("burrower.idle");
    private static final RawAnimation MOVE = RawAnimation.begin().thenLoop("burrower.move");
    private static final RawAnimation WARN = RawAnimation.begin().thenPlayAndHold("burrower.warning");
    private static final RawAnimation RUSH = RawAnimation.begin().thenPlayAndHold("burrower.dash");
    private static final RawAnimation RESET = RawAnimation.begin().thenPlayAndHold("burrower.recover");
    private static final RawAnimation HURT = RawAnimation.begin().thenPlayAndHold("burrower.hurt");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("burrower.death");
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private int nextRush;

    public CragBurrower(EntityType<? extends CragBurrower> type, Level level) {
        super(type, level);
        xpReward = 3;
    }

    public static AttributeSupplier.Builder attributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 14)
            .add(Attributes.MOVEMENT_SPEED, .23).add(Attributes.ATTACK_DAMAGE, 3)
            .add(Attributes.FOLLOW_RANGE, 14);
    }

    public static boolean canSpawn(EntityType<CragBurrower> type, ServerLevelAccessor level,
                                   MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (reason == MobSpawnType.NATURAL || reason == MobSpawnType.CHUNK_GENERATION) {
            if (pos.getY() > 35 || !level.getBiome(pos).is(CORRUPTION) || level.canSeeSky(pos)) return false;
            if (!hasRockFace(level, pos)) return false;
        }
        return Monster.checkMonsterSpawnRules(type, level, reason, pos, random);
    }

    private static boolean hasRockFace(LevelReader level, BlockPos pos) {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            BlockPos side = pos.relative(facing);
            if (!level.hasChunkAt(side)) continue;
            var state = level.getBlockState(side);
            if ((state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(Blocks.BLACKSTONE))
                    && state.isFaceSturdy(level, side, facing.getOpposite())) return true;
        }
        return false;
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(PHASE, REST);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new AmbushGoal());
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, .82));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    private boolean targetIsReachable(LivingEntity target, double maxSqr) {
        return target instanceof Player player && player.isAlive() && !player.isCreative()
            && !player.isSpectator() && distanceToSqr(player) <= maxSqr
            && Math.abs(getY() - player.getY()) < 1.3 && getSensing().hasLineOfSight(player);
    }

    private boolean hasDrySupport(ServerLevel world, AABB next) {
        double x = (next.minX + next.maxX) * .5, z = (next.minZ + next.maxZ) * .5;
        BlockPos feet = BlockPos.containing(x, next.minY + .02, z);
        BlockPos floor = BlockPos.containing(x, next.minY - .08, z);
        if (!world.getFluidState(feet).isEmpty() || !world.getFluidState(floor).isEmpty()) return false;
        // Probe immediately below the projected center. A block elsewhere in
        // the column (or a ledge lower than the feet) is not support.
        AABB underFeet = new AABB(x - .12, next.minY - .08, z - .12,
                                  x + .12, next.minY - .002, z + .12);
        return world.getBlockCollisions(this, underFeet).iterator().hasNext();
    }

    private final class AmbushGoal extends Goal {
        private LivingEntity victim;
        private Vec3 heading = Vec3.ZERO;
        private int age;
        private boolean hit;

        AmbushGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }

        @Override public boolean canUse() {
            return tickCount >= nextRush && onGround() && !isInWater() && hasRockFace(level(), blockPosition())
                && targetIsReachable(getTarget(), 25);
        }

        @Override public boolean canContinueToUse() {
            return isAlive() && !isInWater()
                && age < WARNING_TICKS + DASH_TICKS + RECOVERY_TICKS
                && (age >= WARNING_TICKS + DASH_TICKS || victim == getTarget() && targetIsReachable(victim, 36));
        }

        @Override public boolean requiresUpdateEveryTick() { return true; }

        @Override public void start() {
            victim = getTarget();
            Vec3 delta = victim.position().subtract(position());
            heading = new Vec3(delta.x, 0, delta.z).normalize();
            age = 0;
            hit = false;
            getNavigation().stop();
            entityData.set(PHASE, WINDUP);
            if (heading.lengthSqr() > 0) {
                float yaw = (float)(Mth.atan2(heading.z, heading.x) * 180 / Math.PI) - 90;
                setYRot(yaw);
                setYBodyRot(yaw);
                setYHeadRot(yaw);
            }
            playSound(SoundEvents.GRAVEL_BREAK, .52f, .63f);
        }

        @Override public void tick() {
            if (!(level() instanceof ServerLevel world)) return;
            if (age < WARNING_TICKS) {
                stopHorizontal();
                if (age == 0 || age == 6) {
                    var floor = world.getBlockState(blockPosition().below());
                    world.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, floor),
                        getX(), getY() + .15, getZ(), 7, .35, .10, .30, .06);
                }
            } else if (age < WARNING_TICKS + DASH_TICKS) {
                // Check the *whole* next bounding box and the foothold before moving.
                // Normal entity movement still collides; a wall never becomes passable.
                Vec3 step = heading.scale(.62);
                var next = getBoundingBox().move(step);
                BlockPos min = BlockPos.containing(next.minX, next.minY - .25, next.minZ);
                BlockPos max = BlockPos.containing(next.maxX, next.maxY, next.maxZ);
                if (!world.hasChunksAt(min, max) || !world.noCollision(CragBurrower.this, next)
                    || !hasDrySupport(world, next)) {
                    recover();
                    age = WARNING_TICKS + DASH_TICKS;
                } else {
                    entityData.set(PHASE, DASH);
                    setDeltaMovement(step.x, getDeltaMovement().y, step.z);
                    if (!hit && getBoundingBox().inflate(.16, .08, .16).intersects(victim.getBoundingBox())
                        && targetIsReachable(victim, 4)) {
                        hit = true;
                        doHurtTarget(victim);
                    }
                }
            } else {
                if (age == WARNING_TICKS + DASH_TICKS && !hit
                    && targetIsReachable(victim, 4)
                    && getBoundingBox().inflate(.16, .08, .16).intersects(victim.getBoundingBox())) {
                    hit = true;
                    doHurtTarget(victim);
                }
                recover();
            }
            age++;
        }

        private void recover() {
            entityData.set(PHASE, RECOVER);
            stopHorizontal();
        }

        private void stopHorizontal() {
            setDeltaMovement(0, getDeltaMovement().y, 0);
        }

        @Override public void stop() {
            stopHorizontal();
            entityData.set(PHASE, REST);
            nextRush = tickCount + 25 + getRandom().nextInt(16);
            victim = null;
        }
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "burrower", 0, state -> state.setAndContinue(
            isDeadOrDying() ? DEATH : hurtTime > 0 ? HURT : switch (entityData.get(PHASE)) {
                case WINDUP -> WARN;
                case DASH -> RUSH;
                case RECOVER -> RESET;
                default -> state.isMoving() ? MOVE : IDLE;
            })));
    }
}
