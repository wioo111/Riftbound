package dev.riftstrata.world.wildlife;

import java.util.function.Consumer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.DynamicGameEventListener;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

abstract class WildMonster extends Monster implements GeoEntity {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("death");
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    WildMonster(EntityType<? extends Monster> type, Level level) { super(type, level); }

    static AttributeSupplier.Builder basic(double health, double speed, double hit, double range) {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, health).add(Attributes.MOVEMENT_SPEED, speed)
                .add(Attributes.ATTACK_DAMAGE, hit).add(Attributes.FOLLOW_RANGE, range);
    }

    void commonGoals(boolean wander) {
        goalSelector.addGoal(0, new FloatGoal(this));
        if (wander) goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, .72));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 5));
        goalSelector.addGoal(9, new RandomLookAroundGoal(this));
    }

    void visibleTargets() { targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true)); }
    void addMelee() { goalSelector.addGoal(2, new MeleeAttackGoal(this, 1, false)); }

    boolean validPlayer(Player player) { return player.isAlive() && !player.isSpectator() && !player.isCreative(); }

    @Override public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && !level().isClientSide) triggerAnim("body", "attack");
        return hit;
    }

    @Override public boolean hurt(DamageSource source, float damage) {
        boolean applied = super.hurt(source, damage);
        if (applied && isAlive() && !level().isClientSide && canPlayHurtAnimation()) triggerAnim("body", "hurt");
        return applied;
    }

    protected boolean canPlayHurtAnimation() { return true; }

    @Override protected SoundEvent getHurtSound(DamageSource ignored) { return creatureSound("hurt"); }
    @Override protected SoundEvent getDeathSound() { return creatureSound("death"); }

    SoundEvent creatureSound(String cue) { return WildCreatures.sound(getType(), cue); }

    void cue(String cue, float volume) {
        if (!level().isClientSide) playSound(creatureSound(cue), volume, .93f + random.nextFloat() * .14f);
    }

    RawAnimation resting() { return IDLE; }
    RawAnimation movementAnimation(boolean moving) { return moving ? WALK : resting(); }

    // Vanilla death removal is at tick 20. The authored 19-tick clip must
    // start immediately even when a previous attack or investigation is still triggered.
    RawAnimation deathAnimation() { return isDeadOrDying() ? DEATH : null; }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        AnimationController<WildMonster> controller = new AnimationController<>(this, "body", 3, state -> {
            RawAnimation death = deathAnimation();
            if (death != null) {
                state.getController().transitionLength(0);
                return state.setAndContinue(death);
            }
            state.getController().transitionLength(3);
            if (state.getController().isPlayingTriggeredAnimation())
                return software.bernie.geckolib.core.object.PlayState.CONTINUE;
            return state.setAndContinue(movementAnimation(state.isMoving()));
        }).receiveTriggeredAnimations();
        for (String name : new String[]{"attack", "hurt", "listen", "action"}) {
            controller.triggerableAnim(name, RawAnimation.begin().thenPlay(name));
        }
        if (this instanceof LongNightBeast.Coffin)
            for(String name:new String[]{"break_axe","break_fire"})controller.triggerableAnim(name,RawAnimation.begin().thenPlay(name));
        controllers.add(controller);
    }

    @Override public final AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
