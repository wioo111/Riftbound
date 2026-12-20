package dev.riftstrata.world.underground;

import java.util.EnumSet;
import dev.riftstrata.Riftstrata;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

/** Skittish cave life using vanilla spider climbing, collision, and pathfinding. */
public final class BloodSacCrawler extends Spider implements GeoEntity {
    private static final ResourceLocation CRIMSON = new ResourceLocation(Riftstrata.ID, "crimson");
    private static final EntityDataAccessor<Boolean> FLEEING = SynchedEntityData.defineId(BloodSacCrawler.class, EntityDataSerializers.BOOLEAN);
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("blood_sac_crawler.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("blood_sac_crawler.walk");
    private static final RawAnimation CLIMB = RawAnimation.begin().thenLoop("blood_sac_crawler.climb");
    private static final RawAnimation FLEE = RawAnimation.begin().thenLoop("blood_sac_crawler.flee");
    private static final RawAnimation HURT = RawAnimation.begin().thenPlayAndHold("blood_sac_crawler.hurt");
    private static final RawAnimation DEAD = RawAnimation.begin().thenPlayAndHold("blood_sac_crawler.death");
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private int panicTicks;
    private Vec3 threat;

    public BloodSacCrawler(EntityType<? extends Spider> type, Level level) {
        super(type, level);
        xpReward = 1;
    }

    public static AttributeSupplier.Builder attributes() {
        return Spider.createAttributes().add(Attributes.MAX_HEALTH,9)
            .add(Attributes.MOVEMENT_SPEED,.24).add(Attributes.FOLLOW_RANGE,8);
    }

    public static boolean canSpawn(EntityType<BloodSacCrawler> type, ServerLevelAccessor level,
                                   MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (reason == MobSpawnType.NATURAL || reason == MobSpawnType.CHUNK_GENERATION) {
            if (pos.getY()>35 || !level.getBiome(pos).is(CRIMSON) || level.canSeeSky(pos)) return false;
        }
        return checkMonsterSpawnRules(type,level,reason,pos,random);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0,new FloatGoal(this));
        goalSelector.addGoal(1,new FleeAfterHit());
        goalSelector.addGoal(3,new WallStep());
        goalSelector.addGoal(5,new WaterAvoidingRandomStrollGoal(this,.84));
        goalSelector.addGoal(6,new RandomLookAroundGoal(this));
        // Deliberately omit Spider's combat/target goals; retreat is its encounter.
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(FLEEING,false);
    }

    @Override public boolean hurt(DamageSource source,float damage) {
        boolean landed=super.hurt(source,damage);
        if (landed && !level().isClientSide && isAlive()) {
            panicTicks=42;
            entityData.set(FLEEING,true);
            threat=source.getSourcePosition();
        }
        return landed;
    }

    @Override public void tick() {
        super.tick();
        if (!level().isClientSide && panicTicks>0 && --panicTicks==0) entityData.set(FLEEING,false);
    }

    // Never inherit Spider jockey/effect variants for this ambient creature.
    @Override public net.minecraft.world.entity.SpawnGroupData finalizeSpawn(
        ServerLevelAccessor world, net.minecraft.world.DifficultyInstance difficulty, MobSpawnType reason,
        net.minecraft.world.entity.SpawnGroupData group, net.minecraft.nbt.CompoundTag tag) {
        return group;
    }

    private final class FleeAfterHit extends Goal {
        private Vec3 refuge;
        private int retry;
        FleeAfterHit() { setFlags(EnumSet.of(Flag.MOVE)); }
        @Override public boolean canUse() {
            if (panicTicks==0 || tickCount<retry) return false;
            retry=tickCount+8;
            refuge=threat==null || threat.distanceToSqr(position())<.01
                ? DefaultRandomPos.getPos(BloodSacCrawler.this,6,3)
                : DefaultRandomPos.getPosAway(BloodSacCrawler.this,6,3,threat);
            return refuge!=null && level().hasChunkAt(BlockPos.containing(refuge));
        }
        @Override public void start() { getNavigation().moveTo(refuge.x,refuge.y,refuge.z,1.58); }
        @Override public boolean canContinueToUse() { return panicTicks>0 && !getNavigation().isDone(); }
        @Override public void stop() { getNavigation().stop(); }
    }

    private final class WallStep extends Goal {
        private Direction wall;
        private int remaining;
        private int nextScan;
        WallStep() { setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK)); }

        @Override public boolean canUse() {
            if (tickCount<nextScan || !onGround() || panicTicks>0 || isInWater()) return false;
            nextScan=tickCount+28+getRandom().nextInt(15);
            BlockPos feet=blockPosition();
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos lower=feet.relative(side), upper=lower.above();
                if (!level().hasChunkAt(lower) || !level().hasChunkAt(upper)) continue;
                if (level().getBlockState(lower).isFaceSturdy(level(),lower,side.getOpposite())
                    && level().getBlockState(upper).isFaceSturdy(level(),upper,side.getOpposite())) {
                    wall=side;
                    return true;
                }
            }
            return false;
        }
        @Override public boolean canContinueToUse() {
            return remaining>0 && panicTicks==0 && !isInWater();
        }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() {
            remaining=12;
            getNavigation().stop();
        }
        @Override public void tick() {
            remaining--;
            BlockPos next=blockPosition().relative(wall);
            if (!level().hasChunkAt(next)
                || !level().getBlockState(next).isFaceSturdy(level(),next,wall.getOpposite())) {
                remaining=0;
                return;
            }
            setYRot(wall.toYRot());
            setYBodyRot(wall.toYRot());
            setYHeadRot(wall.toYRot());
            // Press against the wall; vanilla Spider sets its climbing state
            // on horizontal collision, then vanilla travel applies the climb.
            setDeltaMovement(.13*wall.getStepX(),getDeltaMovement().y,.13*wall.getStepZ());
        }
        @Override public void stop() {
            remaining=0;
            setDeltaMovement(0,Math.min(getDeltaMovement().y,0),0);
        }
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this,"crawl",1,state->state.setAndContinue(
            isDeadOrDying() ? DEAD : hurtTime>0 ? HURT : onClimbable() ? CLIMB
                : entityData.get(FLEEING) && state.isMoving() ? FLEE : state.isMoving() ? WALK : IDLE)));
    }
}
