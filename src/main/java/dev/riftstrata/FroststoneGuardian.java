package dev.riftstrata;

import dev.riftstrata.combat.*;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class FroststoneGuardian extends Monster implements GeoEntity, dev.riftstrata.Arrival.Summoned {
    private int entrance;
    @Override public void handleEntityEvent(byte event) {
        if (event == dev.riftstrata.Arrival.FLASH) dev.riftstrata.Riftstrata.ENTER_FROST.show(this);
        else if (event == dev.riftstrata.Arrival.PREPARE) dev.riftstrata.Arrival.conceal(this);
        else super.handleEntityEvent(event);
    }

    @Override public void beginArrival() { entrance=dev.riftstrata.Arrival.prepare(this); }

    private static final EntityDataAccessor<String> ACTION = field(EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> AGE = field(EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> AIM = field(EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> SECOND = field(EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> ARMORED = field(EntityDataSerializers.BOOLEAN);
    private static <T> EntityDataAccessor<T> field(EntityDataSerializer<T> type) {
        return SynchedEntityData.defineId(FroststoneGuardian.class,type);
    }
    private final Encounter encounter = new Encounter();
    private final ServerBossEvent bar = new ServerBossEvent(getDisplayName(), BossEvent.BossBarColor.BLUE,
        BossEvent.BossBarOverlay.PROGRESS);
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    public FroststoneGuardian(EntityType<? extends FroststoneGuardian> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        xpReward = 40;
    }

    static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 240)
            .add(Attributes.MOVEMENT_SPEED, .27).add(Attributes.FOLLOW_RANGE, 36)
            .add(Attributes.ARMOR, 8).add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(ACTION, Action.NONE.clip);
        entityData.define(AGE, 0);
        entityData.define(AIM, 0f);
        entityData.define(SECOND, false);
        entityData.define(ARMORED, false);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bar.addPlayer(player);
    }

    @Override public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bar.removePlayer(player);
    }

    public Action action() { return Action.fromId(entityData.get(ACTION)); }
    public int age() { return entityData.get(AGE); }
    public float aim() { return entityData.get(AIM); }
    public boolean second() { return entityData.get(SECOND); }
    public boolean armored() { return entityData.get(ARMORED); }
    public void setSecond(boolean value) { entityData.set(SECOND,value); }
    public void setArmored(boolean value) { entityData.set(ARMORED,value); }

    public void sync(Action action, int age, float yaw) {
        entityData.set(ACTION,action.clip);
        entityData.set(AGE,age);
        entityData.set(AIM,yaw);
    }

    public void face(float yaw) {
        setYRot(yaw);
        setYHeadRot(yaw);
        setYBodyRot(yaw);
    }

    // Keep vanilla's horizontal separation for the other living entity, but do
    // not let contact shove this heavy guardian. Combat knockback stays separate.
    @Override public boolean isPushable() { return false; }

    @Override public boolean hurt(DamageSource source, float amount) {
        boolean reduce = armored() && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_ARMOR);
        return super.hurt(source, reduce ? amount*.55f : amount);
    }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) return;
        bar.setName(getDisplayName());
        bar.setProgress(getHealth()/getMaxHealth());
        bar.setColor(second() ? BossEvent.BossBarColor.PURPLE : BossEvent.BossBarColor.BLUE);
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (entrance!=0) {
            entrance=dev.riftstrata.Riftstrata.ENTER_FROST.advance(this,entrance);
            return;
        }
        encounter.tick(this);
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        encounter.save(tag,this);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        encounter.load(tag,this);
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new GuardianAnimations(this));
        controllers.add(dev.riftstrata.Riftstrata.ENTER_FROST.controller(this));
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
