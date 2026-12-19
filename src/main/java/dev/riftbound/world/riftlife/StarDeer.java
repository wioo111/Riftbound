package dev.riftbound.world.riftlife;

import net.minecraft.core.BlockPos;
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
    private final AnimatableInstanceCache animations = GeckoLibUtil.createInstanceCache(this);
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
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

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new PanicGoal(this, 1.42));
        goalSelector.addGoal(2, new AvoidEntityGoal<>(this, Player.class,
                entity -> entity instanceof Player player && !player.isCrouching() && !player.isCreative() && !player.isSpectator(), 7F, 1.15, 1.42,
                player -> true));
        goalSelector.addGoal(3, new WaterAvoidingRandomStrollGoal(this, .66));
        goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 9F));
        goalSelector.addGoal(5, new RandomLookAroundGoal(this));
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "movement", 3, state ->
                state.setAndContinue(!state.isMoving() ? IDLE : getDeltaMovement().horizontalDistanceSqr() > .071 ? FLEE : WALK)));
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return animations; }
}
