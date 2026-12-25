package dev.riftstrata.world.riftlife;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import dev.riftstrata.Riftstrata;
import dev.riftstrata.world.underground.CragBurrower;
import net.minecraft.network.syncher.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.level.*;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class RockShell extends PathfinderMob implements GeoEntity {
    private static final EntityDataAccessor<Boolean> TUCKED = SynchedEntityData.defineId(RockShell.class, EntityDataSerializers.BOOLEAN);
    private static final ResourceLocation CORRUPTION=new ResourceLocation(Riftstrata.ID,"corruption");
    private static final EntityDataAccessor<Byte> POSTURE=SynchedEntityData.defineId(RockShell.class,EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Float> SIZE=SynchedEntityData.defineId(RockShell.class,EntityDataSerializers.FLOAT);
    private static final byte ACTIVE=0,TUCKING=1,FOLDED=2,RISING=3;
    private static final RawAnimation TUCK=RawAnimation.begin().thenPlayAndHold("tuck");
    private static final RawAnimation RISE=RawAnimation.begin().thenPlayAndHold("rise");
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation GUARD = RawAnimation.begin().thenLoop("guard");
    private final AnimatableInstanceCache animations = GeckoLibUtil.createInstanceCache(this);
    private int guardTicks,recovery;
    private boolean scaleChosen;
    private int phaseAge, restUntil, vibrationUntil, nextRest, alarmUntil, nextVoice;
    static float stableSize(long id){return .9F+.2F*Math.floorMod(id,1001)/1000F;}
    public float bodyScale(){return entityData==null||!entityData.hasItem(SIZE)?1F:entityData.get(SIZE);}
    public int pigment(){return (int)(getUUID().getMostSignificantBits()&3);}
    @Override public EntityDimensions getDimensions(Pose pose){return EntityDimensions.scalable(.94F*bodyScale(),.75F*bodyScale());}
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key){super.onSyncedDataUpdated(key);if(SIZE.equals(key))refreshDimensions();}
    @Override public net.minecraft.world.phys.AABB getBoundingBoxForCulling(){return getBoundingBox().inflate(.3*bodyScale());}
    @Override protected SoundEvent getAmbientSound(){return null;}
    @Override protected SoundEvent getHurtSound(DamageSource source){return RockShellSounds.HURT.get();}
    @Override protected SoundEvent getDeathSound(){return RockShellSounds.DEATH.get();}


    public RockShell(EntityType<? extends RockShell> type, Level level) { super(type, level); }

    static AttributeSupplier.Builder attributes() {
        return createMobAttributes().add(Attributes.MAX_HEALTH, 18).add(Attributes.MOVEMENT_SPEED, .18)
                .add(Attributes.KNOCKBACK_RESISTANCE, .36);
    }

    static boolean canSpawn(EntityType<RockShell> type, ServerLevelAccessor level,
                            MobSpawnType reason, BlockPos pos, RandomSource random) {
        if(level.getLevel().dimension().equals(Level.OVERWORLD) && level.getBiome(pos).is(CORRUPTION)){
            // Rare coexistence with actual burrowing fauna: deep, dark, supported
            // corruption cave beside a natural rock face; old Far Rift branch unchanged.
            if(pos.getY()>35 || pos.getY()<=level.getMinBuildHeight()+4 || level.canSeeSky(pos)
                    ||level.getMaxLocalRawBrightness(pos)>7 || !level.getFluidState(pos).isEmpty()
                    || !level.getFluidState(pos.above()).isEmpty())return false;
            BlockPos floor=pos.below();
            if(!rock(level,floor) || !level.getBlockState(floor).isFaceSturdy(level,floor,Direction.UP))return false;
            for(Direction dir:Direction.Plane.HORIZONTAL){
                BlockPos p=pos.relative(dir);
                if(level.hasChunkAt(p) && rock(level,p) && level.getBlockState(p).isFaceSturdy(level,p,dir.getOpposite()))return true;
            }
            return false;
        }
        return RiftLifeSpawn.surface(type, level, pos);
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(TUCKED, false);
        entityData.define(POSTURE,ACTIVE);entityData.define(SIZE,1F);
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (scaleChosen) tag.putFloat("RockShellScale", bodyScale());
        else tag.remove("RockShellScale");
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        float saved = tag.getFloat("RockShellScale");
        scaleChosen = tag.contains("RockShellScale", 5) && Float.isFinite(saved);
        entityData.set(SIZE, scaleChosen ? Math.max(.9F, Math.min(1.1F, saved)) : 1F);
    }

    private void chooseScale() {
        if (scaleChosen) return;
        scaleChosen = true; // keep a safe 1.0 fallback across reload, as with the wreck hermit
        float wanted = stableSize(getUUID().getLeastSignificantBits());
        var fit = EntityDimensions.scalable(.94F*wanted, .75F*wanted).makeBoundingBox(position());
        // Include the one-block collision-shape search margin, rejecting unloaded boundaries.
        var margin = fit.inflate(1.0);
        double maxX = margin.maxX - 1e-5, maxZ = margin.maxZ - 1e-5;
        if (!level().hasChunkAt(BlockPos.containing(margin.minX, margin.minY, margin.minZ))
                || !level().hasChunkAt(BlockPos.containing(margin.minX, margin.minY, maxZ))
                || !level().hasChunkAt(BlockPos.containing(maxX, margin.minY, margin.minZ))
                || !level().hasChunkAt(BlockPos.containing(maxX, margin.minY, maxZ))) return;
        if (level().noCollision(this, fit)) entityData.set(SIZE, wanted);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new Goal() {
            { setFlags(java.util.EnumSet.of(Flag.MOVE, Flag.JUMP,Flag.LOOK)); }
            @Override public boolean canUse() { return (guardTicks>0||entityData.get(POSTURE)!=ACTIVE)&&!isInWater(); }
            @Override public void start() { getNavigation().stop(); }
            @Override public void tick() { getNavigation().stop(); }
        });
        goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, .73));
        goalSelector.addGoal(3, new RandomLookAroundGoal(this));
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        boolean combat = source.getEntity() instanceof LivingEntity;
        boolean applied = super.hurt(source, combat && guardTicks > 0 ? amount * .55F : amount);
        if (!level().isClientSide && applied && combat && isAlive() && !isInWater() && guardTicks == 0 && recovery == 0) {
            guardTicks = 35;
            entityData.set(TUCKED,true);
            if(entityData.get(POSTURE)==ACTIVE||entityData.get(POSTURE)==RISING) beginTuck();
        }
        return applied;
    }

    private static boolean rock(LevelReader level, BlockPos p){
        if(!level.hasChunkAt(p))return false;
        var block=level.getBlockState(p);
        return block.getFluidState().isEmpty()&&(block.is(BlockTags.BASE_STONE_OVERWORLD)
            ||block.is(Blocks.BLACKSTONE)||block.is(Blocks.END_STONE)||block.is(Blocks.SMOOTH_BASALT)
            ||block.is(Blocks.COBBLED_DEEPSLATE)||block.is(Blocks.DEEPSLATE_BRICKS));
    }
    @Override protected void customServerAiStep(){
        super.customServerAiStep();
        chooseScale();
        if(recovery>0)--recovery;
        if(guardTicks>0&&(--guardTicks==0||isInWater())){
            guardTicks=0;recovery=75;entityData.set(TUCKED,false);
        }
        // Environmental posture NEVER grants or refreshes combat guardTicks.
        if(isInWater()||!onGround()){
            restUntil=0;vibrationUntil=0;alarmUntil=0;
            // Original combat guard may continue during knockback; only water cancels it.
            if(!isInWater()&&guardTicks>0){
                if(entityData.get(POSTURE)==ACTIVE||entityData.get(POSTURE)==RISING)beginTuck();
                else if(entityData.get(POSTURE)==TUCKING&&++phaseAge>=8)setPosture(FOLDED);
            }else setPosture(ACTIVE);
            return;
        }
        ++phaseAge;
        if(level() instanceof ServerLevel vibrationWorld && tickCount%12==Math.floorMod(getId(),12)){
            var diggers=new java.util.ArrayList<CragBurrower>(4);
            vibrationWorld.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(CragBurrower.class),
                    getBoundingBox().inflate(7,3,7),CragBurrower::hasCurrentDiggingSignal,diggers,4);
            for(var bug:diggers){
                var signal=bug.diggingSurfaceSignal();
                if(signal.isPresent()&&dev.riftstrata.world.underground.GroundVibration.connected(vibrationWorld,position(),signal.get(),7)){
                    vibrationUntil=tickCount+20;break;
                }
            }
        }
        byte pose=entityData.get(POSTURE);
        if(pose==FOLDED && guardTicks==0 && tickCount>=vibrationUntil && tickCount<restUntil
                && tickCount%8==Math.floorMod(getId(),8)){
            Player visitor=level().getNearestPlayer(getX(),getY(),getZ(),3.4,
                e->e instanceof Player p&&p.isAlive()&&!p.isSpectator()&&!p.isCreative()&&!p.isCrouching()&&hasLineOfSight(p));
            if(visitor!=null){
                restUntil=0;alarmUntil=tickCount+32;nextRest=tickCount+180;
            }
        }
        if(pose==ACTIVE && guardTicks==0 && tickCount>=vibrationUntil && tickCount>=nextRest
            && tickCount%120==Math.floorMod(getId(),120) && rock(level(),blockPosition().below())
            && getDeltaMovement().horizontalDistanceSqr()<.006){
            if(level().getNearestPlayer(getX(),getY(),getZ(),3.4,
                    e->e instanceof Player p&&p.isAlive()&&!p.isSpectator()&&!p.isCreative()&&!p.isCrouching()&&hasLineOfSight(p))==null){
                restUntil=tickCount+76;nextRest=tickCount+180;
            }
        }
        // Close again once, if the visitor persists after the revealing rise;
        // no defense or added damage resistance for ordinary startling.
        if(pose==ACTIVE && alarmUntil>tickCount && tickCount%8==Math.floorMod(getId(),8)){
            Player near=level().getNearestPlayer(getX(),getY(),getZ(),1.5,
                    e->e instanceof Player p&&p.isAlive()&&!p.isSpectator()&&!p.isCreative()&&!p.isCrouching()&&hasLineOfSight(p));
            if(near!=null){restUntil=tickCount+30;alarmUntil=0;}
        }
        boolean hold=guardTicks>0||tickCount<restUntil||tickCount<vibrationUntil;
        if(hold&&(pose==ACTIVE||pose==RISING)){beginTuck();return;}
        if(pose==TUCKING&&phaseAge>=8){setPosture(FOLDED);return;}
        if(pose==FOLDED&&!hold){setPosture(RISING);return;}
        if(pose==RISING){
            if(phaseAge==3)riseFeedback();
            if(phaseAge>=12)setPosture(ACTIVE);
        }
        if(pose!=ACTIVE)getNavigation().stop();
    }
    private void setPosture(byte value){
        if(entityData.get(POSTURE)!=value){entityData.set(POSTURE,value);phaseAge=0;}
    }
    private void beginTuck(){
        setPosture(TUCKING);getNavigation().stop();
        if(tickCount>=nextVoice){playSound(RockShellSounds.SCRAPE.get(),.72F,.92F+pigment()*.05F);nextVoice=tickCount+18;}
    }
    private void riseFeedback(){
        if(tickCount>=nextVoice){playSound(RockShellSounds.PEBBLES.get(),.7F,.94F+pigment()*.04F);nextVoice=tickCount+18;}
        if(level() instanceof ServerLevel world){
            BlockPos floor=blockPosition().below();
            if(rock(world,floor))world.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,world.getBlockState(floor)),
                    getX(),getY()+.64*bodyScale(),getZ(),8,.4*bodyScale(),.12,.4*bodyScale(),.08);
        }
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "pose", 4, state -> {
            // Death must immediately interrupt an ordinary or triggered clip. Vanilla removes
            // the entity at death tick 20; zero blend gives the authored sixteen ticks room.
            RawAnimation reaction = RiftLifeAnimation.lifecycle(this);
            if (reaction != null && (isDeadOrDying()||entityData.get(POSTURE)==ACTIVE)) {
                state.getController().transitionLength(0);
                return state.setAndContinue(reaction);
            }
            byte pose=entityData.get(POSTURE);
            state.getController().transitionLength(pose==ACTIVE?4:0);
            return state.setAndContinue(pose==TUCKING?TUCK:pose==FOLDED?GUARD:pose==RISING?RISE:state.isMoving()?WALK:IDLE);
        }));
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return animations; }
}
