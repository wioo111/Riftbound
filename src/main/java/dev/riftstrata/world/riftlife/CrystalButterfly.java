package dev.riftstrata.world.riftlife;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.player.Player;
import java.util.Optional;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class CrystalButterfly extends PathfinderMob implements GeoEntity {
    private final AnimatableInstanceCache animations = GeckoLibUtil.createInstanceCache(this);
    private static final RawAnimation FLIGHT = RawAnimation.begin().thenLoop("fly");
    private static final RawAnimation REST=RawAnimation.begin().thenLoop("perch");
    private static final RawAnimation UNFOLD=RawAnimation.begin().thenPlayAndHold("unfold");
    private static final EntityDataAccessor<Byte> PRESENTATION=
            SynchedEntityData.defineId(CrystalButterfly.class,EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Float> SIZE=
            SynchedEntityData.defineId(CrystalButterfly.class,EntityDataSerializers.FLOAT);
    private static final byte FLYING=0, FOLDED=1, OPENING=2;
    private enum Relation { NONE, ANTLER, WHALE }
    private BlockPos waypoint, anchor, perch, homePerch;
    private Vec3 escapeTarget;
    private int escapeUntil, relationSlot;
    private long lastVoice=Long.MIN_VALUE/2;
    private LivingEntity partner;
    private Relation relation=Relation.NONE;
    private int relationDeadline, nextRelation, perchDeadline, settleUntil, openUntil;
    private boolean resting;

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(PRESENTATION,FLYING);
        entityData.define(SIZE,1F);
    }
    static float stableSize(long bits){return .9F+.2F*Math.floorMod(bits,1001)/1000F;}
    public float bodyScale(){return entityData==null||!entityData.hasItem(SIZE)?1F:entityData.get(SIZE);}
    public int pigment(){return Math.floorMod(getUUID().getMostSignificantBits(),3);}
    @Override public EntityDimensions getDimensions(Pose pose){return EntityDimensions.scalable(.43F*bodyScale(),.42F*bodyScale());}
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key){
        super.onSyncedDataUpdated(key);if(SIZE.equals(key))refreshDimensions();
    }
    @Override public AABB getBoundingBoxForCulling(){return getBoundingBox().inflate(.95*bodyScale());}
    @Override protected SoundEvent getAmbientSound(){return null;}
    @Override protected SoundEvent getHurtSound(DamageSource damage){return voicePermit()?ButterflySounds.TWINGE.get():null;}
    @Override protected SoundEvent getDeathSound(){return voicePermit()?ButterflySounds.FADE.get():null;}


    public CrystalButterfly(EntityType<? extends CrystalButterfly> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    static AttributeSupplier.Builder attributes() {
        return createMobAttributes().add(Attributes.MAX_HEALTH, 4).add(Attributes.FOLLOW_RANGE, 12);
    }
    static boolean canSpawn(EntityType<CrystalButterfly> type, ServerLevelAccessor level,
                            MobSpawnType reason, BlockPos pos, RandomSource random) {
        return RiftLifeSpawn.surface(type, level, pos);
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (anchor == null) anchor = blockPosition();
        if (tickCount==1) entityData.set(SIZE,stableSize(getUUID().getLeastSignificantBits()));
        if (tickCount>=openUntil && entityData.get(PRESENTATION)==OPENING) entityData.set(PRESENTATION,FLYING);
        // A standing observer disturbs nearby fold/antler behavior, not all butterflies globally.
        Player disturbance=(tickCount%8==0) ? level().getNearestPlayer(getX(),getY(),getZ(),2.4,
                e->e instanceof Player p && p.isAlive()&&!p.isSpectator()&&!p.isCreative()
                        && !p.isCrouching() && hasLineOfSight(p)) : null;
        if(hurtTime>0 || disturbance!=null){
            if(perch!=null || relation!=Relation.NONE) leaveActivity(true);
            if(disturbance!=null){
                Vec3 away=position().subtract(disturbance.position());
                if(away.horizontalDistanceSqr()>.001){
                    Vec3 target=position().add(new Vec3(away.x,0,away.z).normalize().scale(2.1)).add(0,.6,0);
                    if(insideHome(target)){escapeTarget=target;escapeUntil=tickCount+18;}
                }
            }
            nextRelation=tickCount+100;
        }
        if(escapeTarget!=null){
            if(tickCount<escapeUntil && position().distanceToSqr(escapeTarget)>.04 && glide(escapeTarget,3,.15))return;
            escapeTarget=null;
        }
        if(relation==Relation.NONE && perch==null && homePerch!=null && tickCount>=nextRelation
                && tickCount%16==0 && perchSupport(homePerch) && homePerch.distSqr(anchor)<=144){
            perch=homePerch;perchDeadline=tickCount+104;homePerch=null;
        }
        // Entity queries run only at an individually staggered, bounded cadence.
        if(relation==Relation.NONE && perch==null && hurtTime==0 && disturbance==null
                && tickCount>=nextRelation && Math.floorMod(tickCount+(getUUID().getLeastSignificantBits()&63),64)==0)
            considerRelation();
        if(relation!=Relation.NONE && followRelation())return;

        if (tickCount % 16 == 0) {
            boolean rechecked = waypoint != null && waypoint.distSqr(anchor) <= 144 && valid(waypoint);
            int retained = rechecked ? nearbyEmission(waypoint) : 0;
            BlockPos best = retained > 0 ? waypoint : null;
            int score = retained > 0 ? retained : -1;
            boolean tryPerch = perch==null && hurtTime==0 && tickCount>=nextRelation
                    && Math.floorMod(tickCount/16+(getUUID().getLeastSignificantBits()&15),12)==0;
            BlockPos rest=null;
            int habitat=-1;
            // Recheck an existing lamp within the original six-candidate budget. A weaker light
            // or an empty sample cannot interrupt a genuine lure, and extinguishing it releases it.
            for (int i = 0; i < lightProbeCount(rechecked); i++) {
                BlockPos pos = blockPosition().offset(random.nextInt(9) - 4, random.nextInt(5) - 2, random.nextInt(9) - 4);
                if (pos.distSqr(anchor) > 144 || !valid(pos)) continue;
                int emission = nearbyEmission(pos);
                if(tryPerch && perchSupport(pos)){
                    int rank=habitatRank(pos);
                    // Only a flower/crystal neighbor may override a normal ambient light lure.
                    if(rank>habitat){habitat=rank;rest=pos;}
                }
                if (preferLight(score, emission)) {
                    score = emission;
                    best = pos;
                }
            }
            waypoint = best != null ? best : valid(anchor) ? anchor : null;
            if(perch!=null && !resting && score>0 && habitatRank(perch)==0) leaveActivity(false);
            if(rest!=null && (score<=0 || habitat>0)){
                perch=rest;perchDeadline=tickCount+104;
            }
        }
        if(perch!=null && glideToPerch())return;
        Vec3 velocity = getDeltaMovement().scale(.62);
        if (waypoint != null) {
            Vec3 offset = Vec3.atCenterOf(waypoint).subtract(position());
            if (offset.lengthSqr() > .18) velocity = velocity.add(offset.normalize().scale(.044));
        }
        AABB travel = getBoundingBox().expandTowards(velocity);
        if (RiftLifeSpawn.loaded(level(), travel) && level().noCollision(this, travel)) {
            setDeltaMovement(velocity);
            if (velocity.horizontalDistanceSqr() > .00012) {
                float heading = (float) (Mth.atan2(velocity.z, velocity.x) * 180 / Math.PI) - 90F;
                setYRot(heading);
                yBodyRot = heading;
                setYHeadRot(heading);
            }
        } else {
            setDeltaMovement(Vec3.ZERO);
            waypoint = null;
        }
    }

    private boolean perchSupport(BlockPos air){
        if(!valid(air))return false;
        BlockPos floor=air.below();
        var state=level().getBlockState(floor);
        return (state.is(Blocks.MOSS_BLOCK)||state.is(Blocks.END_STONE)||state.is(Blocks.AMETHYST_BLOCK)
                ||state.is(Blocks.CALCITE)||state.is(Blocks.SMOOTH_BASALT))
                && state.getFluidState().isEmpty()&&state.isFaceSturdy(level(),floor,Direction.UP);
    }
    private int habitatRank(BlockPos air){
        int rank=0;
        for(Direction dir:Direction.values()){
            BlockPos p=air.relative(dir);
            if(!level().hasChunkAt(p))continue;
            var state=level().getBlockState(p);
            if(state.is(BlockTags.FLOWERS)) return 2;
            if(state.is(Blocks.AMETHYST_BLOCK)||state.is(Blocks.BUDDING_AMETHYST)||state.is(Blocks.AMETHYST_CLUSTER)
                    ||state.is(Blocks.LARGE_AMETHYST_BUD)||state.is(Blocks.MEDIUM_AMETHYST_BUD)||state.is(Blocks.SMALL_AMETHYST_BUD))rank=1;
        }
        return rank;
    }
    private boolean insideHome(Vec3 v){return anchor!=null&&v.distanceToSqr(Vec3.atCenterOf(anchor))<=144;}
    private boolean glide(Vec3 target,double limit,double close){
        if(!insideHome(target))return false;
        Vec3 d=target.subtract(position());double length=d.length();
        if(length>limit)return false;
        Vec3 speed=d.scale(length<=close?.38:Math.min(.5,.14/length));
        AABB travel=getBoundingBox().expandTowards(speed);
        if(!RiftLifeSpawn.loaded(level(),travel)||!level().noCollision(this,travel)||level().containsAnyLiquid(travel))return false;
        setDeltaMovement(speed);
        return true;
    }
    private boolean glideToPerch(){
        if(hurtTime>0||tickCount>=perchDeadline||(resting&&tickCount>=settleUntil)||!perchSupport(perch)){
            if(resting&&tickCount>=settleUntil)homePerch=null;
            leaveActivity(false);return false;
        }
        Vec3 target=Vec3.atBottomCenterOf(perch).add(0,.04,0);
        if(!glide(target,7,.13)){leaveActivity(false);return false;}
        if(!resting && position().distanceToSqr(target)<=.0225){
            resting=true;homePerch=perch;settleUntil=tickCount+40;entityData.set(PRESENTATION,FOLDED);
            voice(ButterflySounds.PERCH.get(),.22F);
        }
        return true;
    }
    private void considerRelation(){
        // Each candidate query is local and at most once per 64 ticks; at most
        // the nearest two deer/whales inspected, no forced chunks or partner relays.
        var deer=level().getEntitiesOfClass(StarDeer.class,getBoundingBox().inflate(6,4,6), e->e.isAlive());
        deer.sort(java.util.Comparator.comparingDouble(d->distanceToSqr(d)));
        for(int i=0;i<Math.min(2,deer.size());i++){
            StarDeer d=deer.get(i); Optional<Vec3> point=d.butterflyPerchSignal();
            if(point.isPresent()&&acquire(d,Relation.ANTLER,point.get(),2,100))return;
        }
        var whales=level().getEntitiesOfClass(FloatingWhale.class,getBoundingBox().inflate(8,7,8), e->e.isAlive());
        whales.sort(java.util.Comparator.comparingDouble(w->distanceToSqr(w)));
        for(int i=0;i<Math.min(2,whales.size());i++){
            FloatingWhale w=whales.get(i); Optional<Vec3> point=w.flightSignal();
            if(point.isPresent()&&acquire(w,Relation.WHALE,point.get(),3,100))return;
        }
    }
    private boolean acquire(LivingEntity candidate,Relation kind,Vec3 target,int cap,int duration){
        if(!insideHome(target)||!level().hasChunkAt(candidate.blockPosition())||!hasLineOfSight(candidate))return false;
        var existing=level().getEntitiesOfClass(CrystalButterfly.class,candidate.getBoundingBox().inflate(12),
                b->b!=this && b.partner==candidate && b.relation==kind);
        if(existing.size()>=cap)return false;
        boolean[] used=new boolean[cap];
        for(var peer:existing)if(peer.relationSlot>=0&&peer.relationSlot<cap)used[peer.relationSlot]=true;
        int slot=0;while(slot<cap&&used[slot])slot++;
        if(slot>=cap)return false;
        partner=candidate;relation=kind;relationSlot=slot;relationDeadline=tickCount+duration;
        return true;
    }
    private boolean followRelation(){
        if(partner==null||!partner.isAlive()||partner.isRemoved()||partner.level()!=level()
                ||!level().hasChunkAt(partner.blockPosition())||tickCount>=relationDeadline||hurtTime>0
                ||!hasLineOfSight(partner)){
            leaveActivity(false);return false;
        }
        Optional<Vec3> signal=Optional.empty();
        if(relation==Relation.ANTLER&&partner instanceof StarDeer d)signal=d.butterflyPerchSignal();
        else if(relation==Relation.WHALE&&partner instanceof FloatingWhale w)signal=w.flightSignal();
        if(signal.isEmpty()){leaveActivity(true);return false;}
        Vec3 target=signal.get();
        if(relation==Relation.ANTLER){
            double lateral=relationSlot==0?-.28:.28;
            target=target.add(lateral*Mth.cos(partner.getYHeadRot()*((float)Math.PI/180F)),0,lateral*Mth.sin(partner.getYHeadRot()*((float)Math.PI/180F)));
        }else{
            double lateral=relationSlot-1;
            Vec3 motion=partner.getDeltaMovement().normalize();
            target=target.add(-motion.z*lateral*.85,-.25,motion.x*lateral*.85).subtract(motion.scale(relationSlot==1?.55:0));
        }
        if(!glide(target,9,.14)){leaveActivity(false);return false;}
        if(relation==Relation.ANTLER && !resting && position().distanceToSqr(target)<=.035){
            resting=true;entityData.set(PRESENTATION,FOLDED);voice(ButterflySounds.PERCH.get(),.2F);
        }
        return true;
    }
    private void leaveActivity(boolean disturbed){
        boolean wasFolded=resting;
        partner=null;relation=Relation.NONE;perch=null;resting=false;settleUntil=0;
        waypoint=anchor!=null&&valid(anchor)?anchor:null;
        nextRelation=tickCount+100;
        if(wasFolded){
            entityData.set(PRESENTATION,OPENING);openUntil=tickCount+12;
            voice(ButterflySounds.WINGS.get(),disturbed?.35F:.22F);
        }
    }
    private void voice(SoundEvent sound,float volume){
        if(voicePermit())playSound(sound,volume,.9F+pigment()*.07F);
    }
    private boolean voicePermit(){
        if(level().isClientSide)return false;
        long now=level().getGameTime();
        if(now-lastVoice<80)return false;
        // Event-based local dedupe: whichever actual butterfly vocalizes first
        // silences the nearby burst without silencing an otherwise isolated follower.
        var peers=level().getEntitiesOfClass(CrystalButterfly.class,getBoundingBox().inflate(5),
                b->b!=this && now-b.lastVoice<30);
        if(!peers.isEmpty())return false;
        lastVoice=now;return true;
    }

    static int lightProbeCount(boolean rechecked) { return rechecked ? 5 : 6; }

    static boolean preferLight(int chosen, int candidate) { return candidate > chosen; }

    private int nearbyEmission(BlockPos pos) {
        BlockPos below = pos.below();
        int emission = level().getBlockState(below).getLightEmission(level(), below);
        for (var dir : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            BlockPos adjacent = pos.relative(dir);
            if (level().hasChunkAt(adjacent)) emission = Math.max(emission,
                    level().getBlockState(adjacent).getLightEmission(level(), adjacent));
        }
        return emission;
    }

    private boolean valid(BlockPos pos) {
        return level().hasChunkAt(pos) && !level().isOutsideBuildHeight(pos)
                && pos.getY() > level().getMinBuildHeight() + 4
                && level().getBlockState(pos).isAir() && level().getFluidState(pos).isEmpty();
    }

    @Override public boolean causeFallDamage(float distance, float multiplier, net.minecraft.world.damagesource.DamageSource source) {
        return false;
    }

    @Override public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (anchor != null) tag.putLong("RiftButterflyAnchor", anchor.asLong());
    }

    @Override public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        anchor = readRiftAnchor(tag, blockPosition(), level()::isOutsideBuildHeight,
                level().getWorldBorder()::isWithinBounds);
        waypoint = null;
        entityData.set(SIZE,stableSize(getUUID().getLeastSignificantBits()));
    }

    static BlockPos readRiftAnchor(net.minecraft.nbt.CompoundTag tag, BlockPos current,
            java.util.function.Predicate<BlockPos> outsideBuild, java.util.function.Predicate<BlockPos> insideBorder) {
        if (!tag.contains("RiftButterflyAnchor", net.minecraft.nbt.Tag.TAG_LONG)) return null;
        BlockPos candidate = BlockPos.of(tag.getLong("RiftButterflyAnchor"));
        // Keep normal 12-block home range and small movement overshoot, but reject relocated saves.
        if (candidate.distSqr(current) > 256 || outsideBuild.test(candidate) || !insideBorder.test(candidate)) return null;
        return candidate; // Chunk availability is deliberately irrelevant to restoring home.
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "wings", 0, state -> {
            // Death must immediately interrupt an ordinary or triggered clip. Vanilla removes
            // the entity at death tick 20; zero blend gives the authored sixteen ticks room.
            RawAnimation reaction = RiftLifeAnimation.lifecycle(this);
            if (reaction != null) {
                state.getController().transitionLength(0);
                return state.setAndContinue(reaction);
            }
            state.getController().transitionLength(0);
            return state.setAndContinue(entityData.get(PRESENTATION)==FOLDED?REST:entityData.get(PRESENTATION)==OPENING?UNFOLD:FLIGHT);
        }));
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return animations; }
}
