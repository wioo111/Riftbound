package dev.riftbound.world.riftlife;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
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
        if (blockPosition().distSqr(post) > 64 && level().hasChunkAt(post)) {
            getNavigation().moveTo(post.getX()+.5,post.getY(),post.getZ()+.5,.8);
            return;
        }
        // Visit four points around the original post; each probe is local and may be skipped.
        Direction course = Direction.from2DDataValue(patrolPhase++ & 3);
        for (int dy: new int[]{0,1,-1}) {
            BlockPos p = post.relative(course,5).offset(0,dy,0);
            if (!level().hasChunkAt(p) || !level().getBlockState(p.below()).isFaceSturdy(level(),p.below(),Direction.UP)
                    || !level().getBlockState(p).isAir() || !level().getBlockState(p.above()).isAir()) continue;
            if (getNavigation().moveTo(p.getX()+.5,p.getY(),p.getZ()+.5,.75)) break;
        }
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
        controllers.add(new AnimationController<>(this,"body",3,state -> state.setAndContinue(state.isMoving() ? WALK : IDLE))
                .triggerableAnim("hit", HIT));
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return animations; }
}
