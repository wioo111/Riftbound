package dev.riftstrata.world.underground;

import java.util.EnumSet;
import dev.riftstrata.Riftstrata;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3f;
import dev.riftstrata.world.wildlife.AcidBeetle;
import net.minecraft.core.Direction;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

/** Skittish cave life using vanilla spider climbing, collision, and pathfinding. */
public final class BloodSacCrawler extends Spider implements GeoEntity {
    private static final ResourceLocation CRIMSON = new ResourceLocation(Riftstrata.ID, "crimson");
    private static final EntityDataAccessor<Boolean> FLEEING = SynchedEntityData.defineId(BloodSacCrawler.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> TENSING=SynchedEntityData.defineId(BloodSacCrawler.class,EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> FORAGING=SynchedEntityData.defineId(BloodSacCrawler.class,EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> SIZE=SynchedEntityData.defineId(BloodSacCrawler.class,EntityDataSerializers.FLOAT);
    private static final DustParticleOptions SAC_TRACE=new DustParticleOptions(new Vector3f(.39F,.035F,.07F),.72F);
    private static final RawAnimation TENSE=RawAnimation.begin().thenPlayAndHold("blood_sac_crawler.tense");
    private static final RawAnimation FORAGE=RawAnimation.begin().thenLoop("blood_sac_crawler.forage");
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("blood_sac_crawler.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("blood_sac_crawler.walk");
    private static final RawAnimation CLIMB = RawAnimation.begin().thenLoop("blood_sac_crawler.climb");
    private static final RawAnimation FLEE = RawAnimation.begin().thenLoop("blood_sac_crawler.flee");
    private static final RawAnimation HURT = RawAnimation.begin().thenPlayAndHold("blood_sac_crawler.hurt");
    private static final RawAnimation DEAD = RawAnimation.begin().thenPlayAndHold("blood_sac_crawler.death");
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private int panicTicks;
    private Vec3 threat,lastObserved;
    private AcidBeetle feedingHost;
    private boolean wallActive, scaleChosen;
    private Direction activeWall;
    private int nextPulse,nextFeet,nextTrace,nextAlarm;

    static float stableSize(long id){return .9F+.2F*Math.floorMod(id,1001)/1000F;}
    public float bodyScale(){return entityData==null||!entityData.hasItem(SIZE)?1F:entityData.get(SIZE);}
    public boolean violet(){return (getUUID().getMostSignificantBits()&1)!=0;}
    @Override public EntityDimensions getDimensions(Pose pose){return EntityDimensions.scalable(.84F*bodyScale(),.53F*bodyScale());}
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> data){super.onSyncedDataUpdated(data);if(SIZE.equals(data))refreshDimensions();}
    @Override public AABB getBoundingBoxForCulling(){return getBoundingBox().inflate(.6*bodyScale());}
    @Override protected SoundEvent getAmbientSound(){return null;}
    @Override protected SoundEvent getHurtSound(DamageSource damage){return BloodSacCrawlerSounds.HURT.get();}
    @Override protected SoundEvent getDeathSound(){return BloodSacCrawlerSounds.DEATH.get();}


    public BloodSacCrawler(EntityType<? extends Spider> type, Level level) {
        super(type, level);
        xpReward = 1;
    }

    public static AttributeSupplier.Builder attributes() {
        return Spider.createAttributes().add(Attributes.MAX_HEALTH,9)
            .add(Attributes.MOVEMENT_SPEED,.24).add(Attributes.FOLLOW_RANGE,8);
    }

    public static boolean canSpawn(EntityType<BloodSacCrawler> type, ServerLevelAccessor level,
                                   MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (reason == MobSpawnType.NATURAL || reason == MobSpawnType.CHUNK_GENERATION) {
            if(pos.getY()>35||level.canSeeSky(pos))return false;
            if(!level.getBiome(pos).is(CRIMSON)){
                // New rare source only for an actual loaded mine plus living host.
                // No change to old crimson/chunk generation or normal monster spawn rules.
                if(reason!=MobSpawnType.NATURAL||level.getMaxLocalRawBrightness(pos)>7
                        ||!BloodSacMineHabitat.matches(level.getLevel(),pos))return false;
                // Actual authored host room has warm low light (native saved
                // light 5/6); use standard vanilla any-light checks plus the
                // explicit <=7 local limit only for this exceptional passive source.
                return checkAnyLightMonsterSpawnRules(type,level,reason,pos,random);
            }
        }
        return checkMonsterSpawnRules(type,level,reason,pos,random);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0,new FloatGoal(this));
        goalSelector.addGoal(1,new FleeAfterHit());
        goalSelector.addGoal(2,new HostForage());
        goalSelector.addGoal(3,new WallStep());
        goalSelector.addGoal(5,new WaterAvoidingRandomStrollGoal(this,.84));
        goalSelector.addGoal(6,new RandomLookAroundGoal(this));
        // Deliberately omit Spider's combat/target goals; retreat is its encounter.
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(FLEEING,false);
        entityData.define(TENSING,false);entityData.define(FORAGING,false);entityData.define(SIZE,1F);
    }

    @Override public boolean hurt(DamageSource source,float damage) {
        boolean landed=super.hurt(source,damage);
        if (landed && !level().isClientSide && isAlive()) {
            panicTicks=42;
            entityData.set(FLEEING,true);
            entityData.set(TENSING,true);
            entityData.set(FORAGING,false);
            feedingHost=null;
            threat=source.getSourcePosition();
            if(tickCount>=nextAlarm){playSound(BloodSacCrawlerSounds.TENSE.get(),.34F,.9F);nextAlarm=tickCount+18;}
        }
        return landed;
    }

    @Override public void tick() {
        super.tick();
        if(!(level() instanceof ServerLevel world)||!isAlive())return;
        if(!scaleChosen){
            scaleChosen=true;
            float scale=stableSize(getUUID().getLeastSignificantBits());
            AABB candidate=EntityDimensions.scalable(.84F*scale,.53F*scale).makeBoundingBox(position());
            if(loadedBox(candidate)&&level().getWorldBorder().isWithinBounds(candidate)
                    &&level().noCollision(this,candidate))entityData.set(SIZE,scale);
        }
        if(panicTicks>0){
            if(--panicTicks<=36)entityData.set(TENSING,false);
            if(panicTicks==0)entityData.set(FLEEING,false);
        }
        Vec3 now=position();
        boolean moved=lastObserved!=null&&lastObserved.distanceToSqr(now)>.0004;
        lastObserved=now;
        if(moved&&(onGround()||onClimbable())&&tickCount>=nextFeet){
            playSound(BloodSacCrawlerSounds.FEET.get(),.20F,panicTicks>0?1.16F:.93F);
            nextFeet=tickCount+(panicTicks>0?6:onClimbable()?8:10);
        }
        if(!moved&&panicTicks==0&&!entityData.get(FORAGING)&&tickCount>=nextPulse){
            playSound(BloodSacCrawlerSounds.PULSE.get(),.17F,.9F+bodyScale()*.1F);nextPulse=tickCount+84;
        }
        if(moved&&wallActive&&tickCount>=nextTrace)trace(world,now);

    }

    @Override public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag){
        super.addAdditionalSaveData(tag);
        if(scaleChosen)tag.putFloat("BloodSacScale",bodyScale());
        else tag.remove("BloodSacScale");
    }
    @Override public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag){
        super.readAdditionalSaveData(tag);
        float saved=tag.getFloat("BloodSacScale");
        scaleChosen=tag.contains("BloodSacScale",net.minecraft.nbt.Tag.TAG_FLOAT)&&Float.isFinite(saved);
        entityData.set(SIZE,scaleChosen?Math.max(.9F,Math.min(1.1F,saved)):1F);
    }

    // Never inherit Spider jockey/effect variants for this ambient creature.
    @Override public net.minecraft.world.entity.SpawnGroupData finalizeSpawn(
        ServerLevelAccessor world, net.minecraft.world.DifficultyInstance difficulty, MobSpawnType reason,
        net.minecraft.world.entity.SpawnGroupData group, net.minecraft.nbt.CompoundTag tag) {
        return group;
    }

    private final class FleeAfterHit extends Goal {
        private Vec3 refuge;
        private int retry;
        FleeAfterHit() { setFlags(EnumSet.of(Flag.MOVE)); }
        @Override public boolean canUse() {
            if (panicTicks==0 || tickCount<retry) return false;
            retry=tickCount+8;
            refuge=threat==null || threat.distanceToSqr(position())<.01
                ? DefaultRandomPos.getPos(BloodSacCrawler.this,6,3)
                : DefaultRandomPos.getPosAway(BloodSacCrawler.this,6,3,threat);
            return refuge!=null && level().hasChunkAt(BlockPos.containing(refuge));
        }
        @Override public void start() { getNavigation().moveTo(refuge.x,refuge.y,refuge.z,1.58); }
        @Override public boolean canContinueToUse() { return panicTicks>0 && !getNavigation().isDone(); }
        @Override public void stop() { getNavigation().stop(); }
    }

    // A short-lived hollow crimson particle trace emitted only at a genuine
    // traversal/forage position. No block edit, item entity, permanent contamination,
    // persistent decal or loot source. Vanilla particle lifetime handles unloading.
    private void trace(ServerLevel world,Vec3 at){
        nextTrace=tickCount+60;
        if(wallActive&&activeWall!=null){
            BlockPos face=blockPosition().relative(activeWall);
            if(!world.hasChunkAt(face)||!world.getBlockState(face).isFaceSturdy(world,face,activeWall.getOpposite()))return;
            // Draw the hollow outline just outside the actual wall face.
            Vec3 center=Vec3.atCenterOf(face).subtract(new Vec3(activeWall.getStepX()*.508,0,activeWall.getStepZ()*.508));
            for(int i=0;i<8;i++){
                double q=i*Math.PI/4,h=Math.cos(q)*.23,v=Math.sin(q)*.18;
                world.sendParticles(SAC_TRACE,center.x-activeWall.getStepZ()*h,center.y+v,
                        center.z+activeWall.getStepX()*h,1,0,0,0,0);
            }
        }else{
            for(int i=0;i<8;i++){
                double q=i*Math.PI/4;
                world.sendParticles(SAC_TRACE,at.x+Math.cos(q)*.23,at.y+.06,at.z+Math.sin(q)*.19,1,0,0,0,0);
            }
        }
    }
    private boolean safeStand(BlockPos p){
        if(!level().hasChunkAt(p)||!level().getBlockState(p).isAir()||!level().getFluidState(p).isEmpty())return false;
        BlockPos floor=p.below();
        if(!level().getBlockState(floor).isFaceSturdy(level(),floor,Direction.UP)||!level().getFluidState(floor).isEmpty())return false;
        AABB box=getDimensions(Pose.STANDING).makeBoundingBox(Vec3.atBottomCenterOf(p));
        return loadedBox(box)&&level().noCollision(this,box)&&!level().containsAnyLiquid(box);
    }
    private boolean loadedBox(AABB box){
        for(int x=(int)Math.floor(box.minX)>>4;x<=(int)Math.floor(box.maxX)>>4;x++)
            for(int z=(int)Math.floor(box.minZ)>>4;z<=(int)Math.floor(box.maxZ)>>4;z++)
                if(!level().hasChunk(x,z))return false;
        return true;
    }
    private final class HostForage extends Goal{
        private int next,deadline,settle;
        private AcidBeetle host;
        private BlockPos stand;
        private Path route;
        HostForage(){setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));}
        @Override public boolean canUse(){
            if(tickCount<next||panicTicks>0||isInWater()||!onGround()||!(level() instanceof ServerLevel world))return false;
            next=tickCount+64+(getId()&15);
            var hosts=new java.util.ArrayList<AcidBeetle>(4);
            world.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(AcidBeetle.class),
                getBoundingBox().inflate(8,3,8),h->h.isAlive()&&!h.isInWater(),hosts,4);
            hosts.sort(java.util.Comparator.comparingDouble(h->distanceToSqr(h)));
            for(var h:hosts){
                if(distanceToSqr(h)>64||!hasLineOfSight(h))continue;
                var peers=new java.util.ArrayList<BloodSacCrawler>(2);
                world.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(BloodSacCrawler.class),
                        h.getBoundingBox().inflate(8,3,8),c->c!=BloodSacCrawler.this&&c.feedingHost==h&&c.isAlive(),peers,2);
                if(peers.size()>=2)continue;
                int start=Math.floorMod(getId(),4);
                Direction[] dirs={Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST};
                for(int i=0;i<4;i++){
                    Direction dir=dirs[(start+i)%4];
                    BlockPos dst=h.blockPosition().relative(dir,3);
                    if(!safeStand(dst))continue;
                    Path path=getNavigation().createPath(dst,0);
                    if(path==null||!path.canReach()||path.getNodeCount()>16)continue;
                    boolean loaded=true;
                    for(int j=0;j<path.getNodeCount();j++)if(!level().hasChunkAt(path.getNode(j).asBlockPos())){loaded=false;break;}
                    if(!loaded)continue;
                    host=h;stand=dst;route=path;return true;
                }
            }
            return false;
        }
        @Override public void start(){
            feedingHost=host;deadline=tickCount+100;settle=0;
            getNavigation().moveTo(route,.77);
        }
        @Override public boolean canContinueToUse(){
            return feedingHost==host&&host!=null&&host.isAlive()&&!host.isRemoved()&&host.level()==level()
                    &&!host.isInWater()&&panicTicks==0&&!isInWater()&&tickCount<deadline&&distanceToSqr(host)<=64
                    &&level().hasChunkAt(host.blockPosition())&&hasLineOfSight(host)&&safeStand(stand)
                    &&(settle==0||(position().distanceToSqr(Vec3.atBottomCenterOf(stand))<.6
                    &&distanceToSqr(host)>=4&&distanceToSqr(host)<=25));
        }
        @Override public boolean requiresUpdateEveryTick(){return true;}
        @Override public void tick(){
            if(!canContinueToUse()){deadline=0;return;}
            if(settle==0){
                if(position().distanceToSqr(Vec3.atBottomCenterOf(stand))<.6){
                    getNavigation().stop();
                    if(distanceToSqr(host)<4||distanceToSqr(host)>25){deadline=0;return;}
                    settle=tickCount+24;entityData.set(FORAGING,true);
                    playSound(BloodSacCrawlerSounds.FORAGE.get(),.27F,.94F);
                    if(level() instanceof ServerLevel world&&tickCount>=nextTrace)trace(world,position());
                }else if(getNavigation().isDone())deadline=0;
            }else{
                getNavigation().stop();
                if(tickCount>=settle)deadline=0;
            }
        }
        @Override public void stop(){
            getNavigation().stop();entityData.set(FORAGING,false);
            feedingHost=null;host=null;stand=null;route=null;settle=0;
            next=tickCount+100;
        }
    }

    private final class WallStep extends Goal {
        private Direction wall;
        private int remaining;
        private int nextScan;
        WallStep() { setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK)); }

        @Override public boolean canUse() {
            if (tickCount<nextScan || !onGround() || panicTicks>0 || isInWater()) return false;
            nextScan=tickCount+28+getRandom().nextInt(15);
            BlockPos feet=blockPosition();
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BlockPos lower=feet.relative(side), upper=lower.above();
                if (!level().hasChunkAt(lower) || !level().hasChunkAt(upper)) continue;
                if (level().getBlockState(lower).isFaceSturdy(level(),lower,side.getOpposite())
                    && level().getBlockState(upper).isFaceSturdy(level(),upper,side.getOpposite())) {
                    wall=side;
                    return true;
                }
            }
            return false;
        }
        @Override public boolean canContinueToUse() {
            return remaining>0 && panicTicks==0 && !isInWater();
        }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() {
            remaining=12;wallActive=true;activeWall=wall;
            getNavigation().stop();
        }
        @Override public void tick() {
            remaining--;
            BlockPos next=blockPosition().relative(wall);
            if (!level().hasChunkAt(next)
                || !level().getBlockState(next).isFaceSturdy(level(),next,wall.getOpposite())) {
                remaining=0;
                return;
            }
            // Follow an actual supported tangent along the same real wall if
            // available; otherwise preserve the old native climbing press.
            Direction tangent=((getId()&1)==0)?wall.getClockWise():wall.getCounterClockWise();
            BlockPos tangentFeet=blockPosition().relative(tangent);
            BlockPos nextWall=tangentFeet.relative(wall);
            Vec3 horizontal=new Vec3(tangent.getStepX()*.10,0,tangent.getStepZ()*.10);
            AABB sweep=getBoundingBox().expandTowards(horizontal);
            if(onGround()&&level().hasChunkAt(nextWall)&&safeStand(tangentFeet)&&loadedBox(sweep)
                    &&level().noCollision(BloodSacCrawler.this,sweep)
                    &&level().getBlockState(nextWall).isFaceSturdy(level(),nextWall,wall.getOpposite())){
                setYRot(tangent.toYRot());setYBodyRot(tangent.toYRot());setYHeadRot(tangent.toYRot());
                setDeltaMovement(horizontal.x+.035*wall.getStepX(),getDeltaMovement().y,horizontal.z+.035*wall.getStepZ());
                return;
            }
            setYRot(wall.toYRot());
            setYBodyRot(wall.toYRot());
            setYHeadRot(wall.toYRot());
            // Press against the wall; vanilla Spider sets its climbing state
            // on horizontal collision, then vanilla travel applies the climb.
            setDeltaMovement(.13*wall.getStepX(),getDeltaMovement().y,.13*wall.getStepZ());
        }
        @Override public void stop() {
            remaining=0;wallActive=false;activeWall=null;
            setDeltaMovement(0,Math.min(getDeltaMovement().y,0),0);
        }
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this,"crawl",1,state->state.setAndContinue(
            isDeadOrDying() ? DEAD : entityData.get(TENSING)?TENSE : hurtTime>0 ? HURT : entityData.get(FORAGING)?FORAGE : onClimbable() ? CLIMB
                : entityData.get(FLEEING) && state.isMoving() ? FLEE : state.isMoving() ? WALK : IDLE)));
    }
}
