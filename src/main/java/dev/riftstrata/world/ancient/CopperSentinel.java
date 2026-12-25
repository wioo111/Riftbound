package dev.riftstrata.world.ancient;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraftforge.registries.ForgeRegistries;
import dev.riftstrata.world.riftlife.LostSentinel;
import dev.riftstrata.world.wildlife.LamplessWatchman;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/** A single structure-local encounter; deliberately has no roam or global target goal. */
public final class CopperSentinel extends Monster implements GeoEntity {
    private static final byte ASLEEP = 0, WARNING = 1, CHASE = 2, SWING = 3, RETURN = 4, SCAN = 5, TURN = 6, PATROL = 7, WAIT = 8;
    private static final int SENSE_INTERVAL = 6, WARNING_TICKS = 16, CHASE_TICKS = 56;
    private static final int HIT_TICK = 14, SWING_TICKS = 28, REST_TICKS = 70;
    private static final double SENSE_SQ = 36, LEASH_SQ = 64, STRIKE_SQ = 5.29;
    private static final EntityDataAccessor<Byte> POSE = SynchedEntityData.defineId(
        CopperSentinel.class, EntityDataSerializers.BYTE);
    private static final RawAnimation SLEEP_CLIP = RawAnimation.begin().thenLoop("sentinel.sleep");
    private static final RawAnimation AWAKE_CLIP = RawAnimation.begin().thenLoop("sentinel.awake");
    private static final RawAnimation SCAN_LEFT = RawAnimation.begin().thenPlayAndHold("sentinel.scan_left");
    private static final RawAnimation SCAN_RIGHT = RawAnimation.begin().thenPlayAndHold("sentinel.scan_right");
    private static final RawAnimation TURN_CLIP = RawAnimation.begin().thenPlayAndHold("sentinel.turn");
    private static final RawAnimation TURN_LEFT_CLIP = RawAnimation.begin().thenPlayAndHold("sentinel.turn_left");
    private static final EntityDataAccessor<Boolean> TURN_LEFT = SynchedEntityData.defineId(CopperSentinel.class, EntityDataSerializers.BOOLEAN);
    private static final RawAnimation WARNING_LEFT = RawAnimation.begin().thenPlayAndHold("sentinel.warning_left");
    private static final RawAnimation WARNING_CLIP = RawAnimation.begin().thenPlayAndHold("sentinel.warning");
    private static final RawAnimation WALK_CLIP = RawAnimation.begin().thenLoop("sentinel.walk");
    private static final RawAnimation SWING_CLIP = RawAnimation.begin().thenPlay("sentinel.swing");
    private static final RawAnimation HURT_CLIP = RawAnimation.begin().thenPlay("sentinel.hurt");
    private static final RawAnimation DEATH_CLIP = RawAnimation.begin().thenPlay("sentinel.death");

    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);
    private Map<UUID, Vec3> nearbyPositions = new HashMap<>();
    private BlockPos home;
    private Player quarry;
    private Vec3 strikeAxis = Vec3.ZERO;
    private int phaseTicks, patrolPhase;
    private BlockPos destination;
    private boolean needsHome;
    private float turnFrom, turnTo;
    private long nextPatrol, patrolDeadline, nextYield, nextStep;
    private long mechanicalStep=Long.MIN_VALUE;

    public boolean isPatrolling() { return pose()==PATROL && destination!=null; }
    public long lastMechanicalStep() { return mechanicalStep; }

    private SoundEvent sound(String cue) {
        return ForgeRegistries.SOUND_EVENTS.getValue(new ResourceLocation("riftstrata","copper_sentinel."+cue));
    }
    private void cue(String name,float volume) {
        SoundEvent event=sound(name);
        if(event!=null && !level().isClientSide) playSound(event,volume,.95F+random.nextFloat()*.10F);
    }
    @Override protected SoundEvent getHurtSound(DamageSource source){return sound("hurt");}
    @Override protected SoundEvent getDeathSound(){return sound("death");}
    @Override protected void playStepSound(BlockPos pos,BlockState state) {
        super.playStepSound(pos,state);
        if(level() instanceof ServerLevel world && world.getGameTime()>=nextStep){
            nextStep=world.getGameTime()+16;
            mechanicalStep=world.getGameTime();
            cue("step",.52F); cue("ratchet",.28F);
            // Transient oxide-coloured flakes only; never place ore/valuable drops or persistent trails.
            world.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,Blocks.OXIDIZED_COPPER.defaultBlockState()),
                getX(),getY()+.12,getZ(),2,.18,.08,.18,.008);
        }
    }
    @Override public boolean hurt(DamageSource source,float amount) {
        boolean applied=super.hurt(source,amount);
        if(applied && isAlive() && !level().isClientSide && (pose()==SWING && phaseTicks<HIT_TICK || pose()==WARNING))
            stopPursuit();
        return applied;
    }

    public CopperSentinel(EntityType<? extends CopperSentinel> type, Level level) {
        super(type, level);
        xpReward = 2;
    }

    public static AttributeSupplier.Builder attributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 24)
            .add(Attributes.ATTACK_DAMAGE, 7.0).add(Attributes.ARMOR, 2.0)
            .add(Attributes.MOVEMENT_SPEED, .23).add(Attributes.FOLLOW_RANGE, 8.0);
    }

    @Override protected void registerGoals() {
        // Deliberately omit vanilla retaliation, random wandering, and target goals.
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(POSE, ASLEEP);
        entityData.define(TURN_LEFT,false);
    }

    @Override protected boolean shouldDespawnInPeaceful() { return false; }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel world) || !isAlive()) return;
        if (home == null) home = blockPosition();
        if (world.getDifficulty() == Difficulty.PEACEFUL) {
            if (pose() != ASLEEP) {
                stopPursuit();
                changePose(ASLEEP);
            }
            return;
        }

        long now=world.getGameTime();
        if (idlePatrolPose() && tickCount%SENSE_INTERVAL==0) {
            Player moving=senseMovement(world);
            if (moving!=null) {
                quarry=moving; nearbyPositions.clear(); destination=null;
                beginTurn(quarry.position());
                changePose(WARNING);
                world.sendParticles(ParticleTypes.ELECTRIC_SPARK,getX(),getY()+1.15,getZ(),5,.17,.1,.17,.025);
                return;
            }
        }
        switch (pose()) {
            case ASLEEP -> {
                if (now<nextPatrol || tickCount%12!=0) return;
                preparePatrol(world,now);
            }
            case SCAN -> {
                getNavigation().stop();
                setYRot(turnFrom);setYBodyRot(turnFrom);
                if (++phaseTicks>=6) {cue("lock",.66F);changePose(TURN);}
            }
            case TURN -> {
                ++phaseTicks;
                segmentedTurn(phaseTicks,9);
                if (phaseTicks>=9) {
                    if (destination!=null && startRoute(world,destination,.70)) {
                        patrolDeadline=now+120;changePose(PATROL);
                    } else stopPursuit();
                }
            }
            case PATROL -> {
                if (destination==null || now>=patrolDeadline
                    || (tickCount%8==0 && !roadFoot(world,destination))) {
                    stopPursuit();return;
                }
                if(getNavigation().isDone()) {
                    boolean arrived=destination.closerToCenterThan(position(),1.05);
                    destination=null;
                    if(!arrived){stopPursuit();return;}
                    nextPatrol=now+24;changePose(ASLEEP);return;
                }
                if(now>=nextYield && tickCount%6==0 && blockedByPatrol(world)) {
                    nextYield=now+80;
                    getNavigation().stop();changePose(WAIT);
                }
            }
            case WAIT -> {
                getNavigation().stop();
                if (++phaseTicks>=18) {
                    if (blockedByPatrol(world) || destination==null || !startRoute(world,destination,.7))
                        stopPursuit();
                    else {patrolDeadline=now+90;changePose(PATROL);}
                }
            }
            case WARNING -> {
                if (!tracksQuarry()) { stopPursuit(); return; }
                getNavigation().stop();
                ++phaseTicks;
                if(phaseTicks<6){setYRot(turnFrom);setYBodyRot(turnFrom);}
                else {
                    if(phaseTicks==6)cue("lock",.84F);
                    segmentedTurn(phaseTicks-6,10);
                }
                if (phaseTicks >= WARNING_TICKS) changePose(CHASE);
            }
            case CHASE -> {
                if (!tracksQuarry() || ++phaseTicks >= CHASE_TICKS) { stopPursuit(); return; }
                faceQuarry();
                if (distanceToSqr(quarry) <= STRIKE_SQ) {
                    getNavigation().stop();
                    Vec3 difference = quarry.position().subtract(position());
                    strikeAxis = new Vec3(difference.x, 0, difference.z).normalize();
                    changePose(SWING);
                    cue("ratchet",.58F);
                } else if (phaseTicks % 8 == 1) {
                    getNavigation().moveTo(quarry, 1.06);
                }
            }
            case SWING -> {
                ++phaseTicks;
                if (phaseTicks == HIT_TICK) cue("strike",.82F);
                if (phaseTicks == HIT_TICK && tracksQuarry() && distanceToSqr(quarry) <= STRIKE_SQ) {
                    Vec3 difference = quarry.position().subtract(position());
                    Vec3 direction = new Vec3(difference.x, 0, difference.z).normalize();
                    if (strikeAxis.dot(direction) >= .65) doHurtTarget(quarry);
                }
                if (phaseTicks >= SWING_TICKS) stopPursuit();
            }
            case RETURN -> {
                ++phaseTicks;
                if (phaseTicks % 15 == 1 && !home.closerToCenterThan(position(), 1.3)
                    && world.hasChunkAt(home) && getNavigation().isDone()) {
                    startRoute(world,home,.78);
                }
                if (phaseTicks >= REST_TICKS) {
                    getNavigation().stop();
                    nextPatrol=now+40;
                    changePose(ASLEEP);
                }
            }
            default -> stopPursuit();
        }
    }

    private boolean idlePatrolPose() {
        byte p=pose();
        return p==ASLEEP || p==SCAN || p==TURN || p==PATROL || p==WAIT;
    }
    private void beginTurn(Vec3 target) {
        getNavigation().stop();
        turnFrom=getYRot();
        Vec3 v=target.subtract(position());
        turnTo=turnFrom+Mth.wrapDegrees((float)(Mth.atan2(v.z,v.x)*180/Math.PI)-90-turnFrom);
        entityData.set(TURN_LEFT,turnTo<turnFrom);
        cue("ratchet",.45F);
    }
    private void segmentedTurn(int tick,int duration) {
        int part=Math.min(3,Math.max(0,(tick*3)/duration));
        float yaw=turnFrom+(turnTo-turnFrom)*part/3F;
        setYRot(yaw);setYBodyRot(yaw);setYHeadRot(yaw);
    }

    private boolean roadFoot(ServerLevel world,BlockPos feet) {
        if(world.isOutsideBuildHeight(feet.below()) || world.isOutsideBuildHeight(feet.above())) return false;
        var chunk=world.getChunkSource().getChunkNow(feet.getX()>>4,feet.getZ()>>4);
        if(chunk==null)return false;
        var floor=chunk.getBlockState(feet.below());
        return !floor.getBlock().hasDynamicShape() && floor.getFluidState().isEmpty()
            && floor.isFaceSturdy(EmptyBlockGetter.INSTANCE,feet.below(),Direction.UP)
            && chunk.getBlockState(feet).isAir() && chunk.getBlockState(feet.above()).isAir();
    }
    private boolean paved(ServerLevel world,BlockPos feet) {
        if(!roadFoot(world,feet))return false;
        var chunk=world.getChunkSource().getChunkNow(feet.getX()>>4,feet.getZ()>>4);
        var floor=chunk.getBlockState(feet.below());
        return floor.is(Blocks.STONE_BRICKS)||floor.is(Blocks.CRACKED_STONE_BRICKS)
            ||floor.is(Blocks.DEEPSLATE_BRICKS)||floor.is(Blocks.DEEPSLATE_TILES)
            ||floor.is(Blocks.POLISHED_ANDESITE)||floor.is(Blocks.SMOOTH_BASALT)
            ||floor.is(Blocks.POLISHED_BLACKSTONE_BRICKS)||floor.is(Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS)
            ||floor.is(Blocks.YELLOW_TERRACOTTA)||floor.is(Blocks.POLISHED_DEEPSLATE);
    }
    private boolean startRoute(ServerLevel world,BlockPos feet,double speed) {
        if(!roadFoot(world,feet) || !home.closerToCenterThan(Vec3.atBottomCenterOf(feet),8))return false;
        var path=getNavigation().createPath(feet,0);
        return path!=null && path.canReach() && getNavigation().moveTo(path,speed);
    }
    private void preparePatrol(ServerLevel world,long now) {
        // Old anchor stays authoritative. Return on any loss of safe route rather than roam.
        if(needsHome && !home.closerToCenterThan(position(),1.3) || !home.closerToCenterThan(position(),7.0)) {
            stopPursuit();return;
        }
        needsHome=false;
        Direction course=Direction.from2DDataValue(patrolPhase++&3);
        BlockPos candidate=null;
        // At most six original roadway candidates within four blocks of home.
        scan: for(int dist:new int[]{3,2}) for(int dy:new int[]{0,1,-1}) {
            var at=home.relative(course,dist).offset(0,dy,0);
            if(!paved(world,at)||at.closerToCenterThan(position(),1.05))continue;
            candidate=at;break scan;
        }
        if(candidate==null){
            if(!home.closerToCenterThan(position(),1.05)){stopPursuit();return;}
            nextPatrol=now+40;return;
        }
        destination=candidate;beginTurn(Vec3.atBottomCenterOf(candidate));changePose(SCAN);
    }
    private boolean blockedByPatrol(ServerLevel world) {
        if(destination==null)return false;
        Vec3 travel=Vec3.atBottomCenterOf(destination).subtract(position()).multiply(1,0,1);
        if(travel.lengthSqr()<.1)return false;
        for(var resident:world.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,getBoundingBox().inflate(1.3,.9,1.3),
                e->e.isAlive() && (e instanceof LostSentinel || e instanceof LamplessWatchman))) {
            Vec3 toward=resident.position().subtract(position()).multiply(1,0,1);
            if(toward.lengthSqr()<=1.69 && toward.lengthSqr()>.01 && hasLineOfSight(resident)
                && travel.normalize().dot(toward.normalize())>.55) return true;
        }
        return false;
    }

    private Player senseMovement(ServerLevel world) {
        Map<UUID, Vec3> observations = new HashMap<>();
        Player nearest = null;
        double best = SENSE_SQ;
        for (Player player : world.getEntitiesOfClass(Player.class, getBoundingBox().inflate(6, 2, 6),
                p -> p.isAlive() && !p.isCreative() && !p.isSpectator() && !p.isCrouching())) {
            double distance = distanceToSqr(player);
            if (distance > SENSE_SQ || !home.closerToCenterThan(player.position(), 8.0)
                || !hasLineOfSight(player)) continue;
            Vec3 current = player.position();
            observations.put(player.getUUID(), current);
            Vec3 previous = nearbyPositions.get(player.getUUID());
            if (distance <= best && (player.isSprinting() || player.swinging
                || previous != null && current.distanceToSqr(previous) >= .0625)) {
                best = distance;
                nearest = player;
            }
        }
        nearbyPositions = observations;
        return nearest;
    }

    private boolean tracksQuarry() {
        return quarry != null && quarry.isAlive() && !quarry.isCreative() && !quarry.isSpectator()
            && quarry.level() == level() && distanceToSqr(quarry) <= LEASH_SQ
            && home.closerToCenterThan(position(), 8.0)
            && home.closerToCenterThan(quarry.position(), 8.0) && hasLineOfSight(quarry);
    }

    private void faceQuarry() {
        getLookControl().setLookAt(quarry, 30, 25);
    }

    private void stopPursuit() {
        quarry = null;
        destination=null;needsHome=true;
        strikeAxis = Vec3.ZERO;
        getNavigation().stop();
        nearbyPositions.clear();
        changePose(RETURN);
    }

    private void changePose(byte pose) {
        entityData.set(POSE, pose);
        phaseTicks = 0;
    }

    private byte pose() {
        return entityData.get(POSE);
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (home != null) tag.putLong("CopperSentinelHome", home.asLong());
        tag.putInt("CopperPatrolPhase",patrolPhase & 3);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("CopperSentinelHome", Tag.TAG_LONG)) {
            home = BlockPos.of(tag.getLong("CopperSentinelHome"));
        }
        patrolPhase=tag.getInt("CopperPatrolPhase")&3;
        mechanicalStep=Long.MIN_VALUE;
        // Do not resume a previously telegraphed attack after unload.
        stopPursuit();
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animationCache;
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "sentinel", 2, state -> {
            if (isDeadOrDying()) return state.setAndContinue(DEATH_CLIP);
            if (pose() == SWING) return state.setAndContinue(SWING_CLIP);
            if (hurtTime > 0) return state.setAndContinue(HURT_CLIP);
            if (pose() == WARNING) return state.setAndContinue(entityData.get(TURN_LEFT)?WARNING_LEFT:WARNING_CLIP);
            if (pose() == SCAN) return state.setAndContinue(entityData.get(TURN_LEFT)?SCAN_LEFT:SCAN_RIGHT);
            if (pose() == TURN) return state.setAndContinue(entityData.get(TURN_LEFT)?TURN_LEFT_CLIP:TURN_CLIP);
            if (state.isMoving()) return state.setAndContinue(WALK_CLIP);
            return state.setAndContinue(pose() == ASLEEP ? SLEEP_CLIP : AWAKE_CLIP);
        }));
    }
}
