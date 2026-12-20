package dev.riftstrata.world.ancient;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/** An optional room resident that investigates scenery and never consumes it. */
public final class RuinScavenger extends PathfinderMob implements GeoEntity {
    private static final byte CALM = 0, FORAGE = 1, FLEE = 2;
    private static final int FLEE_TICKS = 40, SENSE_INTERVAL = 10, FORAGE_INTERVAL = 32;
    private static final double HOME_RADIUS = 9;
    private static final int[][] FOOD_OFFSETS = {{0, 0}, {2, 0}, {-2, 0}, {0, 2}, {0, -2},
        {2, 2}, {2, -2}, {-2, 2}, {-2, -2}};
    private static final EntityDataAccessor<Byte> POSE = SynchedEntityData.defineId(
        RuinScavenger.class, EntityDataSerializers.BYTE);
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("scavenger.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("scavenger.walk");
    private static final RawAnimation ROOTLE = RawAnimation.begin().thenLoop("scavenger.rootle");
    private static final RawAnimation BOLT = RawAnimation.begin().thenLoop("scavenger.bolt");
    private static final RawAnimation HURT = RawAnimation.begin().thenPlay("scavenger.hurt");
    private static final RawAnimation REST = RawAnimation.begin().thenPlay("scavenger.death");

    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);
    private BlockPos home, interest;
    private Vec3 threat;
    private int fleeRemaining, forageRemaining;

    public RuinScavenger(EntityType<? extends RuinScavenger> type, Level level) {
        super(type, level);
        setCanPickUpLoot(false);
        xpReward = 0;
    }

    public static AttributeSupplier.Builder attributes() {
        return createMobAttributes().add(Attributes.MAX_HEALTH, 8)
            .add(Attributes.MOVEMENT_SPEED, .27).add(Attributes.FOLLOW_RANGE, 8);
    }

    @Override protected void registerGoals() {
        // All activity is specified below; no item temptation or combat goals.
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(POSE, CALM);
    }

    @Override public boolean canPickUpLoot() {
        return false;
    }

    @Override protected boolean shouldDropLoot() {
        return false;
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        boolean accepted = super.hurt(source, amount);
        if (accepted && isAlive() && level() instanceof ServerLevel world) {
            if (home == null) home = blockPosition();
            if (source.getEntity() != null) {
                startFlee(world, source.getEntity().position());
            } else {
                startFlee(world, position().add(-getLookAngle().x, 0, -getLookAngle().z));
            }
        }
        return accepted;
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel world) || !isAlive()) return;
        if (home == null) home = blockPosition();

        if (fleeRemaining > 0) {
            if (--fleeRemaining == 0) {
                threat = null;
                getNavigation().stop();
                entityData.set(POSE, CALM);
            } else if (fleeRemaining % 10 == 0 && getNavigation().isDone()) {
                escapePath(world);
            }
            return;
        }

        if (tickCount % SENSE_INTERVAL == 0) {
            Player closest = null;
            double best = 12.25;
            for (Player player : world.getEntitiesOfClass(Player.class, getBoundingBox().inflate(3.5, 1.5, 3.5),
                    p -> p.isAlive() && !p.isSpectator() && !p.isCreative() && !p.isCrouching())) {
                double distance = distanceToSqr(player);
                if (distance < best && hasLineOfSight(player)) {
                    best = distance;
                    closest = player;
                }
            }
            if (closest != null) {
                startFlee(world, closest.position());
                return;
            }
        }

        if (forageRemaining > 0 && --forageRemaining == 0) entityData.set(POSE, CALM);
        if (interest != null) {
            if (interest.closerToCenterThan(position(), 1.65)) {
                getNavigation().stop();
                if (foodHint(world, interest)) {
                    getLookControl().setLookAt(interest.getX() + .5, interest.getY() + .1, interest.getZ() + .5);
                    forageRemaining = 17;
                    entityData.set(POSE, FORAGE);
                }
                interest = null;
            } else if (getNavigation().isDone()) {
                interest = null;
            }
        }
        if (forageRemaining > 0 || interest != null || tickCount % FORAGE_INTERVAL != 0) return;
        if (!withinHome(position()) && world.hasChunkAt(home)) {
            followLocalPath(world, home, .7);
            return;
        }
        BlockPos here = blockPosition();
        int offsetStart = random.nextInt(FOOD_OFFSETS.length);
        for (int i = 0; i < FOOD_OFFSETS.length; i++) {
            int[] offset = FOOD_OFFSETS[(offsetStart + i) % FOOD_OFFSETS.length];
            BlockPos feet = here.offset(offset[0], 0, offset[1]);
            BlockPos food = feet.below();
            if (!foodHint(world, food) || !withinHome(Vec3.atBottomCenterOf(feet))) continue;
            if (food.closerToCenterThan(position(), 1.65)
                || followLocalPath(world, feet, .72)) {
                interest = food;
                break;
            }
        }
    }

    private static boolean foodHint(ServerLevel world, BlockPos soil) {
        if (!world.hasChunkAt(soil)) return false;
        var below = world.getBlockState(soil);
        var above = world.getBlockState(soil.above());
        return below.is(Blocks.MOSS_BLOCK) || above.is(Blocks.BROWN_MUSHROOM)
            || above.is(Blocks.RED_MUSHROOM);
    }

    private void startFlee(ServerLevel world, Vec3 from) {
        boolean newlyStartled = fleeRemaining == 0;
        threat = from;
        fleeRemaining = FLEE_TICKS;
        forageRemaining = 0;
        interest = null;
        entityData.set(POSE, FLEE);
        getNavigation().stop();
        if (newlyStartled) {
            playSound(SoundEvents.RABBIT_HURT, .55f, .74f);
            world.sendParticles(ParticleTypes.POOF, getX(), getY() + .3, getZ(), 3, .13, .06, .13, .03);
        }
        escapePath(world);
    }

    private void escapePath(ServerLevel world) {
        Vec3 safe = DefaultRandomPos.getPosAway(this, 6, 2, threat);
        if (safe != null && withinHome(safe) && world.hasChunkAt(BlockPos.containing(safe))
                && safe.distanceToSqr(threat) > position().distanceToSqr(threat)) {
            followLocalPath(world, BlockPos.containing(safe), 1.34);
        }
    }

    private boolean followLocalPath(ServerLevel world, BlockPos destination, double speed) {
        if (!world.hasChunkAt(destination) || !withinHome(Vec3.atBottomCenterOf(destination))) return false;
        var path = getNavigation().createPath(destination, 0);
        if (path == null || !path.canReach() || path.getNodeCount() > 36) return false;
        // A reachable endpoint alone does not rule out a path that detours
        // through a different room or into a not-yet-loaded chunk.
        boolean returning = !withinHome(position());
        double previousDistance = home.distToCenterSqr(getX(), getY(), getZ());
        for (int i = 0; i < path.getNodeCount(); i++) {
            BlockPos node = path.getNode(i).asBlockPos();
            if (!world.hasChunkAt(node)) return false;
            Vec3 here = Vec3.atBottomCenterOf(node);
            double distance = home.distToCenterSqr(here.x, here.y, here.z);
            if (!withinHome(here) && (!returning || distance > previousDistance + .25)) return false;
            if (withinHome(here)) returning = false;
            previousDistance = distance;
        }
        return getNavigation().moveTo(path, speed);
    }

    private boolean withinHome(Vec3 position) {
        return home.closerToCenterThan(position, HOME_RADIUS);
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (home != null) tag.putLong("RuinScavengerHome", home.asLong());
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setCanPickUpLoot(false);
        if (tag.contains("RuinScavengerHome", Tag.TAG_LONG)) home = BlockPos.of(tag.getLong("RuinScavengerHome"));
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animationCache;
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "scavenger", 2, state -> {
            if (isDeadOrDying()) return state.setAndContinue(REST);
            if (hurtTime > 0) return state.setAndContinue(HURT);
            byte pose = entityData.get(POSE);
            if (pose == FLEE && state.isMoving()) return state.setAndContinue(BOLT);
            if (pose == FORAGE) return state.setAndContinue(ROOTLE);
            return state.setAndContinue(state.isMoving() ? WALK : IDLE);
        }));
    }
}
