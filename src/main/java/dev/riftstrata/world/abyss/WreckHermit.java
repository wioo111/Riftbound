package dev.riftstrata.world.abyss;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.AABB;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/** A territorial floor-crawler, placed once with the wreck rather than biome spawning. */
public final class WreckHermit extends WaterAnimal implements GeoEntity {
    private static final int OPEN = 0, WITHDRAW = 1, SHELL = 2, EMERGE = 3, TELL = 4, SNAP = 5, PEEK = 6, DASH = 7, HIDE = 8, SHARK_HIDE = 9;
    private static final int WITHDRAW_TICKS = 6, SHELL_TICKS = 22, EMERGE_TICKS = 18, TELL_TICKS = 12;
    private static final EntityDataAccessor<Integer> PHASE =
        SynchedEntityData.defineId(WreckHermit.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(WreckHermit.class, EntityDataSerializers.FLOAT);
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation SCUTTLE = RawAnimation.begin().thenLoop("scuttle");
    private static final RawAnimation[] CLIPS = {IDLE, RawAnimation.begin().thenPlayAndHold("withdraw"),
        RawAnimation.begin().thenLoop("shell"), RawAnimation.begin().thenPlayAndHold("emerge"),
        RawAnimation.begin().thenPlayAndHold("tell"), RawAnimation.begin().thenPlayAndHold("snap"), RawAnimation.begin().thenPlayAndHold("peek"),
        RawAnimation.begin().thenLoop("dash"), RawAnimation.begin().thenLoop("shell"), RawAnimation.begin().thenLoop("shell")};
    private static final RawAnimation HURT = RawAnimation.begin().thenPlayAndHold("hurt"),
        DEATH = RawAnimation.begin().thenPlayAndHold("death");
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private BlockPos home;
    private Player opponent;
    private Vec3 step = Vec3.ZERO;
    private int ticks, guardAt, snapAt, nextThreat, nextTrace, nextShellSound;
    private boolean shark, scaleChosen;

    public int shellVariant() { return Math.floorMod(getUUID().getMostSignificantBits(), 6); }
    public float bodyScale() { return entityData == null || !entityData.hasItem(SIZE) ? 1F : entityData.get(SIZE); }
    @Override public EntityDimensions getDimensions(Pose pose) { return EntityDimensions.scalable(.82F * bodyScale(), .64F * bodyScale()); }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (SIZE.equals(accessor)) refreshDimensions();
    }
    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(.3); }
    @Override protected SoundEvent getAmbientSound() { return null; }
    @Override protected SoundEvent getHurtSound(DamageSource damage) { return WreckHermitSounds.HURT.get(); }
    @Override protected SoundEvent getDeathSound() { return WreckHermitSounds.DEATH.get(); }
    private void shellClack() {
        if (tickCount < nextShellSound) return;
        nextShellSound = tickCount + 12;
        SoundEvent event = shellVariant()==4 ? WreckHermitSounds.COPPER.get() :
            shellVariant()==5 ? WreckHermitSounds.CORAL.get() : WreckHermitSounds.WOOD.get();
        playSound(event,.48F,1F/bodyScale());
    }

    public WreckHermit(EntityType<? extends WaterAnimal> type, Level level) { super(type, level); }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 10).add(Attributes.MOVEMENT_SPEED, .11)
            .add(Attributes.ATTACK_DAMAGE, 3);
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(PHASE, OPEN);
        entityData.define(SIZE, 1F);
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (home != null) tag.putLong("WreckHome", home.asLong());
        if(scaleChosen) tag.putFloat("HermitScale",bodyScale());
        else tag.remove("HermitScale");
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("WreckHome", 4)) home = BlockPos.of(tag.getLong("WreckHome"));
        float saved = tag.getFloat("HermitScale");
        scaleChosen = tag.contains("HermitScale", 5) && Float.isFinite(saved);
        entityData.set(SIZE,scaleChosen ? Math.max(.9F,Math.min(1.1F,saved)) : 1F);
    }

    private void phase(int next, int duration) {
        entityData.set(PHASE, next);
        ticks = duration;
        step = Vec3.ZERO;
    }

    private boolean forward(Vec3 source) {
        Vec3 to = source.subtract(position()).multiply(1, 0, 1);
        if (to.horizontalDistanceSqr() < .09) return false;
        Vec3 facing = Vec3.directionFromRotation(0, yBodyRot);
        return facing.dot(to.normalize()) >= .55;
    }

    @Override public boolean hurt(DamageSource source, float damage) {
        Vec3 from = source.getSourcePosition();
        // In-place shielding applies only to positioned attacks from an entity;
        // environmental damage and flanking always use the original damage.
        if (entityData.get(PHASE) == SHELL && from != null && source.getEntity() != null && forward(from))
            return super.hurt(source, damage * .3F);
        return super.hurt(source, damage);
    }

    private boolean usableOpponent(Player p) {
        return p != null && p.isAlive() && p.isUnderWater() && !p.isCreative() && !p.isSpectator()
            && distanceToSqr(p) <= 5 * 5 && p.distanceToSqr(Vec3.atCenterOf(home)) <= 6 * 6;
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (home == null) home = blockPosition();
        if (!scaleChosen) {
            scaleChosen=true; // even a collision-safe 1.0 fallback is a stable choice
            float scale = .9F + .2F * Math.floorMod(getUUID().getLeastSignificantBits(),1001)/1000F;
            AABB box = EntityDimensions.scalable(.82F*scale,.64F*scale).makeBoundingBox(position());
            if (loaded(box) && level().noCollision(this,box)) entityData.set(SIZE,scale);
        }
        if (!isInWater() || level().getDifficulty() == Difficulty.PEACEFUL) {
            if (entityData.get(PHASE) != OPEN) phase(OPEN, 0);
            opponent = null;
            step = Vec3.ZERO;
            shark=false;nextThreat=tickCount;
            return;
        }
        int stage = entityData.get(PHASE);
        if (tickCount >= nextThreat) {
            nextThreat = tickCount + 12;
            shark = AbyssStalker.threatNear(this, 7);
        }
        // Only ordinary locomotion is interrupted: preserve all original attack and shield stages.
        if (shark && (stage==OPEN || stage==PEEK || stage==DASH || stage==HIDE || stage==EMERGE&&!usableOpponent(opponent))) {
            phase(SHARK_HIDE, 0); opponent=null; shellClack(); return;
        }
        if (stage==SHARK_HIDE) {
            if (!shark) phase(EMERGE, EMERGE_TICKS);
            return;
        }
        if (stage==PEEK || stage==DASH || stage==HIDE) {
            if (stage!=HIDE && (!usableOpponent(opponent) || !hasLineOfSight(opponent))) {
                phase(HIDE,12); shellClack(); return;
            }
            if (--ticks>0) return;
            if (stage==PEEK) {
                Vec3 cross=opponent.position().subtract(position()).multiply(1,0,1).normalize();
                Vec3 lateral=new Vec3(-cross.z,0,cross.x).scale(.11);
                if (walkable(position().add(lateral.scale(2)))) { phase(DASH,12); step=lateral; }
                else if (walkable(position().subtract(lateral.scale(2)))) { phase(DASH,12); step=lateral.scale(-1); }
                else phase(HIDE,12);
                shellClack();
            } else if (stage==DASH) { phase(HIDE,12); shellClack(); }
            else { phase(OPEN,0); guardAt=tickCount+21; }
            return;
        }
        if (stage == OPEN) {
            if ((tickCount + getId()) % 10 != 0) return;
            opponent = level().getNearestPlayer(getX(), getY(), getZ(), 5, e -> e instanceof Player p && usableOpponent(p));
            if (opponent != null && !hasLineOfSight(opponent)) opponent = null;
            if (opponent != null) {
                if (horizontalDistanceTo(opponent) <= 2.8 && tickCount >= guardAt) {
                    turnTo(opponent.position());
                    phase(WITHDRAW, WITHDRAW_TICKS);
                    return;
                }
                if (horizontalDistanceTo(opponent)>2.8 && tickCount>=guardAt) {
                    turnTo(opponent.position()); phase(PEEK,6); shellClack();
                } else {
                    Vec3 cross = opponent.position().subtract(position()).multiply(1, 0, 1).normalize();
                    step = new Vec3(-cross.z, 0, cross.x).scale(.045);
                    if (!walkable(position().add(step))) step = step.scale(-1);
                }
                return;
            }
            Vec3 center = Vec3.atBottomCenterOf(home);
            if (position().distanceToSqr(center) > .7) step = center.subtract(position()).multiply(1, 0, 1).normalize().scale(.055);
            else if (getRandom().nextInt(4) == 0) {
                step = Vec3.directionFromRotation(0, getRandom().nextInt(360)).scale(.04);
                turnTo(position().add(step));
            } else if (!walkable(position().add(step)) || getRandom().nextInt(3) == 0) step = Vec3.ZERO;
            return;
        }

        if (stage == TELL && (!usableOpponent(opponent) || !hasLineOfSight(opponent))) {
            phase(OPEN, 0);
            snapAt = tickCount + 25;
            return;
        }
        if (--ticks > 0) return;
        if (stage == WITHDRAW) { phase(SHELL, SHELL_TICKS); shellClack(); }
        else if (stage == SHELL) phase(EMERGE, EMERGE_TICKS);
        else if (stage == EMERGE && usableOpponent(opponent) && horizontalDistanceTo(opponent) <= 2.15
            && tickCount >= snapAt && hasLineOfSight(opponent)) {
            turnTo(opponent.position());
            phase(TELL, TELL_TICKS);
            playSound(WreckHermitSounds.CLAW.get(), .85F, 1.32F);
            if (level() instanceof ServerLevel server)
                server.sendParticles(ParticleTypes.BUBBLE, getX(), getY()+.35, getZ(), 4, .28, .12, .28, .03);
        } else if (stage == TELL) {
            phase(SNAP, 9);
            playSound(WreckHermitSounds.CLAW.get(), .55F, .85F);
            snapAt = tickCount + 44;
            if (usableOpponent(opponent) && distanceToSqr(opponent) <= 2.25 * 2.25
                && forward(opponent.position()) && hasLineOfSight(opponent)) doHurtTarget(opponent);
        } else {
            phase(OPEN, 0);
            guardAt = tickCount + 21;
        }
    }

    private double horizontalDistanceTo(Player player) {
        return player.position().subtract(position()).horizontalDistance();
    }

    private void turnTo(Vec3 point) {
        Vec3 delta = point.subtract(position());
        float dir = (float) Math.toDegrees(Math.atan2(-delta.x, delta.z));
        setYRot(dir);
        setYHeadRot(dir);
        yBodyRot = dir;
    }

    private boolean loaded(AABB box) {
        double maxX=box.maxX-1e-5,maxZ=box.maxZ-1e-5;
        return level().hasChunkAt(BlockPos.containing(box.minX,box.minY,box.minZ))
            && level().hasChunkAt(BlockPos.containing(box.minX,box.minY,maxZ))
            && level().hasChunkAt(BlockPos.containing(maxX,box.minY,box.minZ))
            && level().hasChunkAt(BlockPos.containing(maxX,box.minY,maxZ));
    }

    private boolean walkable(Vec3 destination) {
        if (home == null || destination.distanceToSqr(Vec3.atBottomCenterOf(home)) > 4.5 * 4.5) return false;
        BlockPos pos = BlockPos.containing(destination.x, destination.y + .03, destination.z);
        if (!level().hasChunkAt(pos) || !level().getFluidState(pos).is(FluidTags.WATER)) return false;
        BlockPos base = pos.below();
        AABB moved=getBoundingBox().move(destination.subtract(position()));
        return loaded(moved) && level().getBlockState(base).isFaceSturdy(level(), base, Direction.UP)
            && level().noCollision(this, moved);
    }

    @Override public void travel(Vec3 input) {
        if (isEffectiveAi() && isInWater()) {
            int stage=entityData.get(PHASE);
            boolean mayStep = (stage==OPEN || stage==DASH) && walkable(position().add(step));
            if (stage==DASH && !mayStep) { phase(HIDE,12); shellClack(); }
            Vec3 delta = (mayStep ? step : Vec3.ZERO).add(0, -.08, 0);
            setDeltaMovement(delta);
            Vec3 before=position();
            move(MoverType.SELF, delta);
            if (mayStep && before.subtract(position()).horizontalDistanceSqr()>.0006 &&
                level() instanceof ServerLevel server && tickCount>=nextTrace) {
                BlockPos floor=blockPosition().below();
                if (server.hasChunkAt(floor) && server.getBlockState(floor).is(net.minecraft.tags.BlockTags.SAND)) {
                    server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,server.getBlockState(floor)),
                        getX(),getY()+.07,getZ(),3,.22,.03,.22,.008);
                }
                playSound(WreckHermitSounds.FEET.get(),.23F,1F/bodyScale());
                nextTrace=tickCount+8;
            }
        } else super.travel(input);
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "body", 2, state -> {
            if (isDeadOrDying()) return state.setAndContinue(DEATH);
            int stage = entityData.get(PHASE);
            if (stage == OPEN) return state.setAndContinue(hurtTime > 0 ? HURT : state.isMoving() ? SCUTTLE : IDLE);
            return state.setAndContinue(CLIPS[stage]);
        }));
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
