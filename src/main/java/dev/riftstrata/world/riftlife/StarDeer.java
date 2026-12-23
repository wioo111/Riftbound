package dev.riftstrata.world.riftlife;

import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class StarDeer extends PathfinderMob implements GeoEntity {
    private static final EntityDataAccessor<Boolean> GRAZING=SynchedEntityData.defineId(StarDeer.class,EntityDataSerializers.BOOLEAN);
    private final AnimatableInstanceCache animations = GeckoLibUtil.createInstanceCache(this);
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation GRAZE = RawAnimation.begin().thenPlayAndHold("graze");
    private static final RawAnimation FLEE = RawAnimation.begin().thenLoop("flee");

    public StarDeer(EntityType<? extends StarDeer> type, Level level) { super(type, level); }

    static AttributeSupplier.Builder attributes() {
        return createMobAttributes().add(Attributes.MAX_HEALTH, 14).add(Attributes.MOVEMENT_SPEED, .26)
                .add(Attributes.FOLLOW_RANGE, 14);
    }

    static boolean canSpawn(EntityType<StarDeer> type, ServerLevelAccessor level,
                            MobSpawnType reason, BlockPos pos, RandomSource random) {
        return RiftLifeSpawn.surface(type, level, pos);
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(GRAZING,false);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new PanicGoal(this, 1.42));
        goalSelector.addGoal(2, new AvoidEntityGoal<>(this, Player.class,
                entity -> entity instanceof Player player && !player.isCrouching() && !player.isCreative() && !player.isSpectator(), 7F, 1.15, 1.42,
                player -> true));
        goalSelector.addGoal(3, new GrazeOnMoss());
        goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, .66));
        goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 9F));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
    }

    /** Optional flavor: the moss under the animal is never consumed or replaced. */
    private final class GrazeOnMoss extends Goal {
        private final MossGrazeWindow window=new MossGrazeWindow();
        private boolean interrupted;

        GrazeOnMoss() { setFlags(java.util.EnumSet.of(Flag.MOVE,Flag.LOOK)); }

        private boolean eligiblePatch() {
            BlockPos floor=blockPosition().below();
            if (!onGround() || isInWaterOrBubble() || !level().hasChunkAt(floor)
                    || !level().getBlockState(floor).is(Blocks.MOSS_BLOCK)) return false;
            // Survival and adventure observers may crouch to watch; creative and spectator do not interfere.
            return level().getNearestPlayer(getX(),getY(),getZ(),7,
                    e -> e instanceof Player p && p.isAlive() && !p.isCreative() && !p.isSpectator()
                            && !p.isCrouching() && hasLineOfSight(p))==null;
        }

        @Override public boolean canUse() {
            return window.takeProbe(level().getGameTime(),getId()) && eligiblePatch();
        }

        @Override public void start() {
            getNavigation().stop();
            interrupted=false;
            window.begin(level().getGameTime());
            entityData.set(GRAZING,true);
        }

        @Override public boolean canContinueToUse() {
            return !interrupted && window.active(level().getGameTime());
        }

        @Override public void tick() {
            if (window.dueCheck(level().getGameTime()) && !eligiblePatch()) interrupted=true;
        }

        @Override public boolean requiresUpdateEveryTick() { return true; }

        @Override public void stop() {
            window.stop();
            entityData.set(GRAZING,false);
        }
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "movement", 3, state -> {
            // Death must immediately interrupt an ordinary or triggered clip. Vanilla removes
            // the entity at death tick 20; zero blend gives the authored sixteen ticks room.
            RawAnimation reaction = RiftLifeAnimation.lifecycle(this);
            if (reaction != null) {
                state.getController().transitionLength(0);
                return state.setAndContinue(reaction);
            }
            state.getController().transitionLength(3);
            return state.setAndContinue(entityData.get(GRAZING) ? GRAZE : !state.isMoving() ? IDLE : getDeltaMovement().horizontalDistanceSqr() > .071 ? FLEE : WALK);
        }));
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return animations; }
}
