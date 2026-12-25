package dev.riftstrata.world.riftlife;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.syncher.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

/** An airborne ambusher at the Far Rift's rocky margins; no water-source dependency. */
public final class VoidEel extends Monster implements GeoEntity {
    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(VoidEel.class, EntityDataSerializers.INT);
    private static final RawAnimation LURK = RawAnimation.begin().thenLoop("lurk");
    private static final RawAnimation DRAW = RawAnimation.begin().thenLoop("draw");
    private static final RawAnimation SNAP = RawAnimation.begin().thenLoop("snap");
    private static final RawAnimation FADE = RawAnimation.begin().thenPlayAndHold("rift_enter");
    private static final RawAnimation REVEAL = RawAnimation.begin().thenPlayAndHold("rift_leave");
    private final AnimatableInstanceCache animations = GeckoLibUtil.createInstanceCache(this);
    private BlockPos anchor;
    private Player prey;
    private Vec3 bearing = Vec3.ZERO;
    private int windup, strike, cooldown;
    private int phaseTicks;
    private long phaseReady;
    private BlockPos liveRift;
    private FloatingWhale whale;
    private SoundEvent voice(String cue){
        return ForgeRegistries.SOUND_EVENTS.getValue(new ResourceLocation("riftstrata","rift.void_eel."+cue));
    }
    private void accent(String cue,float volume){
        SoundEvent sound=voice(cue);
        if(sound!=null)playSound(sound,volume,.94f+.10f*getRandom().nextFloat());
    }
    @Override protected SoundEvent getHurtSound(DamageSource source){return voice("hurt");}
    @Override protected SoundEvent getDeathSound(){return voice("death");}

    @Override public AABB getBoundingBoxForCulling(){
        // Long authored rig needs a margin only in rendering, never in physical collision or hit reach.
        return super.getBoundingBoxForCulling().inflate(4.4,1.6,4.4);
    }

    /** Only existing actual local airstone updrafts or an active paired gate's arrival. */
    private BlockPos nearbyRift(ServerLevel server){
        if(anchor==null || !server.dimension().equals(ANCHOR_DIMENSION))return null;
        Player nearby=server.getNearestPlayer(getX(),getY(),getZ(),10,true);
        if(nearby instanceof ServerPlayer p){
            var trip=p.getPersistentData().getCompound("riftstrata_far_rift");
            if(trip.getBoolean("pair") && !trip.getBoolean("pending") && trip.contains("gate",Tag.TAG_LONG)
                    && trip.contains("stand",Tag.TAG_LONG) && trip.contains("rift_departure",Tag.TAG_LONG)){
                BlockPos at=BlockPos.of(trip.getLong("rift_departure"));
                BlockPos gate=BlockPos.of(trip.getLong("gate"));
                if(at.distSqr(anchor)<=25 && server.hasChunkAt(at)
                        && server.getBlockState(at).isAir() && server.getBlockState(at.above()).isAir()
                        && dev.riftstrata.encounter.RiftResonance.activeGate(server.getServer().overworld(),gate))
                    return at;
            }
        }
        BlockPos feet=blockPosition();
        for(int column=0;column<5;column++){
            BlockPos start=column==0?feet:feet.relative(switch(column){case 1->Direction.NORTH;case 2->Direction.SOUTH;case 3->Direction.WEST;default->Direction.EAST;},2);
            for(int depth=1;depth<=6;depth++){
                BlockPos below=start.below(depth);
                if(!server.hasChunkAt(below))break;
                var block=server.getBlockState(below);
                if(block.isAir())continue;
                if(block.is(Blocks.AMETHYST_BLOCK)&&server.hasChunkAt(below.below())
                        && (server.getBlockState(below.below()).is(Blocks.END_STONE)||server.getBlockState(below.below()).is(Blocks.SMOOTH_BASALT))){
                    BlockPos at=below.above(2);
                    if(at.distSqr(anchor)<=25 && server.getBlockState(at).isAir())return at;
                }
                break;
            }
        }
        return null;
    }

    private void reveal(){
        phaseTicks=28;entityData.set(STATE,4);phaseReady=level().getGameTime()+150;
    }

    @Override public boolean hurt(DamageSource source,float amount){
        boolean applied=super.hurt(source,amount);
        if(applied&&isAlive()&&!level().isClientSide){
            if(entityData.get(STATE)==3)reveal();
            else if(windup>0||strike>0)reset();
        }
        return applied;
    }

    private Vec3 roamTarget(long time){
        Vec3 home=Vec3.atCenterOf(anchor);
        if(liveRift!=null)return Vec3.atCenterOf(liveRift);
        double angle=time*.017+(getUUID().getLeastSignificantBits()&31)*.196;
        return home.add(1.65*Math.cos(angle),.55+.45*Math.sin(angle*2),1.65*Math.sin(angle));
    }
    private void drift(Vec3 desired){
        if(moveSafely(desired)){face(desired);return;}
        // At island edge use alternatives without requesting additional chunks.
        Vec3 up=new Vec3(desired.x*.25,.055,desired.z*.25);
        if(position().distanceToSqr(Vec3.atCenterOf(anchor))<36&&moveSafely(up)){face(up);return;}
        Vec3 side=new Vec3(-desired.z,0,desired.x);
        if(position().distanceToSqr(Vec3.atCenterOf(anchor))<36&&moveSafely(side)){face(side);return;}
        setDeltaMovement(Vec3.ZERO);
    }

    public VoidEel(EntityType<? extends VoidEel> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    static AttributeSupplier.Builder attributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.ATTACK_DAMAGE, 7)
                .add(Attributes.FOLLOW_RANGE, 6);
    }

    static boolean canSpawn(EntityType<VoidEel> type, ServerLevelAccessor level,
                            MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (level.getDifficulty() == Difficulty.PEACEFUL || !RiftLifeSpawn.surface(type,level,pos)) return false;
        // Crouched ambush beside a cliff or boulder; at most four adjacent blocks.
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos edge = pos.relative(dir);
            if (level.getLevel().hasChunkAt(edge) && (level.getBlockState(edge).isFaceSturdy(level,edge,dir.getOpposite())
                    || level.getBlockState(edge.below()).isAir())) return true;
        }
        return false;
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(STATE, 0);
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (anchor == null) anchor = blockPosition();
        if (!(level() instanceof ServerLevel server))return;
        long now=server.getGameTime();
        if (cooldown > 0) --cooldown;
        if(tickCount%40==Math.floorMod(getId(),40)||tickCount==1)liveRift=nearbyRift(server);
        if(tickCount%12==Math.floorMod(getId(),12))
            whale=server.getEntitiesOfClass(FloatingWhale.class,getBoundingBox().inflate(12,4,12),
                 w->w.isAlive() && w.getBoundingBoxForCulling().inflate(.5,.2,.5).intersects(getBoundingBox()))
                 .stream().findFirst().orElse(null);
        if(whale!=null&&whale.isAlive()&&whale.level()==level()
                && whale.getBoundingBoxForCulling().inflate(.5,.2,.5).intersects(getBoundingBox())){
            if(windup>0||strike>0)reset();
            if(entityData.get(STATE)==3)reveal();
            Vec3 retreat=position().subtract(whale.position());
            if(retreat.lengthSqr()>.003 && position().distanceToSqr(Vec3.atCenterOf(anchor))<36)
                drift(retreat.normalize().scale(.10));
            else setDeltaMovement(Vec3.ZERO);
            if(entityData.get(STATE)==4 && --phaseTicks<=0)entityData.set(STATE,0);
            return;
        }
        int state=entityData.get(STATE);
        if(state==3 || state==4){
            if(state==3&&(liveRift==null || --phaseTicks<=0)){reveal();return;}
            if(state==4&&--phaseTicks<=0){entityData.set(STATE,0);setDeltaMovement(Vec3.ZERO);return;}
            setDeltaMovement(Vec3.ZERO);
            return; // no prey acquisition or damage in any concealment or emergence pose
        }
        if (strike > 0) {
            if (!track() || !moveSafely(bearing)) { reset(); return; }
            if (distanceToSqr(prey) <= 1.45 * 1.45) { doHurtTarget(prey); reset(); return; }
            if (--strike == 0) reset();
            return;
        }
        if (windup > 0) {
            setDeltaMovement(Vec3.ZERO);
            if (!track()) { reset(); return; }
            face(prey.position().subtract(position()));
            if (--windup == 0) {
                bearing = prey.position().subtract(position()).normalize().scale(.32);
                strike = 10;
                entityData.set(STATE, 2);
                accent("snap",.72f);
            }
            return;
        }
        if(liveRift!=null && now>=phaseReady && distanceToSqr(Vec3.atCenterOf(liveRift))<1.44){
            setDeltaMovement(Vec3.ZERO);phaseTicks=28;entityData.set(STATE,3);accent("rift",.4f);
            server.sendParticles(ParticleTypes.REVERSE_PORTAL,getX(),getY(),getZ(),3,.12,.1,.18,.01);
            return;
        }
        if (cooldown == 0 && tickCount % 10 == 0 && distanceToSqr(Vec3.atBottomCenterOf(anchor)) < 4) {
            // Use vanilla's non-creative/non-spectator filter before choosing the closest prey.
            prey = level().getNearestPlayer(getX(), getY(), getZ(), 4.5, true);
            if (track()) {
                windup = 15;
                entityData.set(STATE, 1);
                accent("open",.58f);
                return;
            }
            prey = null;
        }
        Vec3 offset=roamTarget(now).subtract(position());
        Vec3 retreat=offset.lengthSqr()>.12?offset.normalize().scale(.075):Vec3.ZERO;
        drift(retreat);
        if(retreat.lengthSqr()>.001 && tickCount%140==Math.floorMod(getId(),140))accent("glide",.44f);
    }

    private boolean track() {
        return prey != null && prey.level()==level() && prey.isAlive() && !prey.isSpectator() && !prey.isCreative()
                && distanceToSqr(prey) <= 36 && hasLineOfSight(prey);
    }

    private void face(Vec3 direction) {
        if (direction.horizontalDistanceSqr() < .001) return;
        float desired = (float) (Mth.atan2(direction.z, direction.x) * 180 / Math.PI) - 90F;
        float yaw=getYRot()+Mth.clamp(Mth.wrapDegrees(desired-getYRot()),-8,8);
        setYRot(yaw);
        yBodyRot = yaw;
        setYHeadRot(yaw);
    }

    private boolean moveSafely(Vec3 velocity) {
        AABB swept = getBoundingBox().expandTowards(velocity);
        if (!RiftLifeSpawn.loaded(level(),swept) || !level().noCollision(this,swept)) return false;
        setDeltaMovement(velocity);
        return true;
    }

    private void reset() {
        prey = null;
        setDeltaMovement(Vec3.ZERO);
        strike = windup = 0;
        cooldown = 70;
        entityData.set(STATE,0);
    }

    private static final String SAVED_ANCHOR = "VoidEelAnchor";
    private static final ResourceKey<Level> ANCHOR_DIMENSION =
        ResourceKey.create(Registries.DIMENSION, new ResourceLocation("riftstrata", "far_rift"));

    private boolean anchorStorageAllowed() {
        return VoidEelAnchor.storageAllowed(!level().isClientSide, level().dimension().equals(ANCHOR_DIMENSION));
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (anchorStorageAllowed() && anchor != null) tag.putLong(SAVED_ANCHOR, anchor.asLong());
        else tag.remove(SAVED_ANCHOR);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        anchor = null;
        if (!anchorStorageAllowed() || !tag.contains(SAVED_ANCHOR, Tag.TAG_LONG)) return;
        BlockPos saved = BlockPos.of(tag.getLong(SAVED_ANCHOR));
        if (VoidEelAnchor.local(saved.distSqr(blockPosition()),
                !level().isOutsideBuildHeight(saved), level().getWorldBorder().isWithinBounds(saved)))
            anchor = saved;
        // No saved target, timers, movement state or world/chunk request.
    }

    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "motion", 2, state -> {
            // Death must immediately interrupt an ordinary or triggered clip. Vanilla removes
            // the entity at death tick 20; zero blend gives the authored sixteen ticks room.
            RawAnimation reaction = RiftLifeAnimation.lifecycle(this);
            if (reaction != null) {
                state.getController().transitionLength(0);
                return state.setAndContinue(reaction);
            }
            state.getController().transitionLength(2);
            return state.setAndContinue(switch (entityData.get(STATE)) {
                case 1 -> DRAW;
                case 2 -> SNAP;
                case 3 -> FADE;
                case 4 -> REVEAL;
                default -> LURK;
            });
        }));
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return animations; }
}
