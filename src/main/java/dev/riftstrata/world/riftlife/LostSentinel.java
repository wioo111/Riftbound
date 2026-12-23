package dev.riftstrata.world.riftlife;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class LostSentinel extends Monster implements GeoEntity {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("patrol");
    private static final RawAnimation HIT = RawAnimation.begin().thenPlay("hit");
    private final AnimatableInstanceCache animations = GeckoLibUtil.createInstanceCache(this);
    private BlockPos post;
    private int patrolPhase;

    public LostSentinel(EntityType<? extends LostSentinel> type, Level level) { super(type,level); }

    static AttributeSupplier.Builder attributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, .20)
                .add(Attributes.ARMOR, 3).add(Attributes.ATTACK_DAMAGE, 4).add(Attributes.FOLLOW_RANGE, 11);
    }

    static boolean canSpawn(EntityType<LostSentinel> type, ServerLevelAccessor level,
                            MobSpawnType reason, BlockPos pos, RandomSource random) {
        return level.getDifficulty() != Difficulty.PEACEFUL && RiftLifeSpawn.surface(type,level,pos);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0,new FloatGoal(this));
        goalSelector.addGoal(1,new MeleeAttackGoal(this,.94,false));
        goalSelector.addGoal(2,new LookAtPlayerGoal(this,Player.class,8));
        targetSelector.addGoal(1,new NearestAttackableTargetGoal<>(this,Player.class,true));
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (post == null) post = blockPosition();
        if (getTarget() != null && (getTarget().blockPosition().distSqr(post) > 196 || !hasLineOfSight(getTarget()))) {
            setTarget(null);
            getNavigation().stop();
        }
        if (getTarget() != null || tickCount % 28 != 0 || !getNavigation().isDone()) return;
        if (blockPosition().distSqr(post) > 64) {
            if (safePatrolStop(post))
                getNavigation().moveTo(post.getX()+.5,post.getY(),post.getZ()+.5,.8);
            return;
        }
        // Visit four points around the original post; each probe is local and may be skipped.
        Direction course = Direction.from2DDataValue(patrolPhase++ & 3);
        for (int dy: new int[]{0,1,-1}) {
            BlockPos p = post.relative(course,5).offset(0,dy,0);
            if (!safePatrolStop(p)) continue;
            if (getNavigation().moveTo(p.getX()+.5,p.getY(),p.getZ()+.5,.75)) break;
        }
    }

    private boolean safePatrolStop(BlockPos feet) {
        if (!(level() instanceof ServerLevel server) || server.isOutsideBuildHeight(feet.below())
                || server.isOutsideBuildHeight(feet.above(2))) return false;
        var chunk=server.getChunkSource().getChunkNow(feet.getX() >> 4, feet.getZ() >> 4);
        if (chunk == null) return false;
        BlockPos below=feet.below();
        var floor=chunk.getBlockState(below);
        // Native support shape reads only local state for ordinary terrain, but
        // the empty view also prevents custom support-state neighbor loads.
        return SentinelPatrolFooting.canStop(true, floor.getBlock().hasDynamicShape(),
            () -> floor.getFluidState().isEmpty() && floor.isFaceSturdy(EmptyBlockGetter.INSTANCE,below,Direction.UP),
            chunk.getBlockState(feet).isAir(), chunk.getBlockState(feet.above()).isAir(),
            chunk.getBlockState(feet.above(2)).isAir());
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (post != null) tag.putLong("PatrolPost",post.asLong());
        tag.putInt("PatrolPhase",patrolPhase & 3);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("PatrolPost",Tag.TAG_LONG)) post = BlockPos.of(tag.getLong("PatrolPost"));
        patrolPhase = tag.getInt("PatrolPhase") & 3;
    }

    @Override public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && !level().isClientSide) triggerAnim("body", "hit");
        return hit;
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "body", 3, state -> {
            // Death must immediately interrupt an ordinary or triggered clip. Vanilla removes
            // the entity at death tick 20; zero blend gives the authored sixteen ticks room.
            RawAnimation reaction = RiftLifeAnimation.lifecycle(this);
            if (reaction != null) {
                state.getController().transitionLength(0);
                return state.setAndContinue(reaction);
            }
            state.getController().transitionLength(3);
            if (state.getController().isPlayingTriggeredAnimation())
                return software.bernie.geckolib.core.object.PlayState.CONTINUE;
            return state.setAndContinue(state.isMoving() ? WALK : IDLE);
        }).triggerableAnim("hit", HIT).receiveTriggeredAnimations());
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return animations; }
}
