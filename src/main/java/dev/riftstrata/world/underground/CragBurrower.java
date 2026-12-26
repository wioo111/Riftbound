package dev.riftstrata.world.underground;

import java.util.EnumSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import dev.riftstrata.Riftstrata;
import dev.riftstrata.world.landforms.OrdinaryHostileAdmission;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/** Near-wall ambusher; all movement and hits are owned by the logical server. */
public final class CragBurrower extends Monster implements GeoEntity {
    private static final ResourceLocation CORRUPTION = new ResourceLocation(Riftstrata.ID, "corruption");
    private static final TagKey<Biome> ORDINARY_CAVE = TagKey.create(Registries.BIOME,
            new ResourceLocation(Riftstrata.ID,"ordinary_cave_ecology"));
    private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(CragBurrower.class, EntityDataSerializers.INT);
    private static final int REST=0,WINDUP=1,DASH=2,RECOVER=3,DIG=4,EMERGE=5;
    private static final EntityDataAccessor<Float> SIZE=SynchedEntityData.defineId(CragBurrower.class,EntityDataSerializers.FLOAT);
    private static final RawAnimation DIG_ANIM=RawAnimation.begin().thenLoop("burrower.dig");
    private static final RawAnimation EMERGE_ANIM=RawAnimation.begin().thenPlayAndHold("burrower.emerge");
    private static final int WARNING_TICKS = 12, DASH_TICKS = 5, RECOVERY_TICKS = 18;
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("burrower.idle");
    private static final RawAnimation MOVE = RawAnimation.begin().thenLoop("burrower.move");
    private static final RawAnimation WARN = RawAnimation.begin().thenPlayAndHold("burrower.warning");
    private static final RawAnimation RUSH = RawAnimation.begin().thenPlayAndHold("burrower.dash");
    private static final RawAnimation RESET = RawAnimation.begin().thenPlayAndHold("burrower.recover");
    private static final RawAnimation HURT = RawAnimation.begin().thenPlayAndHold("burrower.hurt");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("burrower.death");
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private int nextRush,nextBurrowProbe;
    private boolean burrowActive,priorNoGravity,burrowGoalRunning,retreating;
    private int softY,walkIndex;
    private long nextRetreatProbe;
    private Vec3 entry,lastSafe,signalAt;
    private long signalUntil,lastBurrowMoveTick=Long.MIN_VALUE;
    private LivingEntity digTarget;
    private List<Vec3> planned=List.of();
    private final ArrayList<Vec3> visited=new ArrayList<>();
    static float stableSize(long id){return .9F+.2F*Math.floorMod(id,1001)/1000F;}
    public float bodyScale(){return entityData==null||!entityData.hasItem(SIZE)?1F:entityData.get(SIZE);}
    public boolean ochre(){return (getUUID().getMostSignificantBits()&1)!=0;}
    @Override public EntityDimensions getDimensions(Pose pose){return EntityDimensions.scalable(.90F*bodyScale(),.58F*bodyScale());}
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key){super.onSyncedDataUpdated(key);if(SIZE.equals(key))refreshDimensions();}
    @Override public AABB getBoundingBoxForCulling(){return getBoundingBox().inflate(1.1*bodyScale(),.5,1.1*bodyScale());}
    @Override protected SoundEvent getAmbientSound(){return null;}
    @Override protected SoundEvent getHurtSound(net.minecraft.world.damagesource.DamageSource source){return CragBurrowerSounds.HURT.get();}
    @Override protected SoundEvent getDeathSound(){return CragBurrowerSounds.DEATH.get();}

    /** Server-side, current actual excavation point, never an inferred or persistent event. */
    public boolean hasCurrentDiggingSignal(){
        return !level().isClientSide && burrowActive && !retreating && isAlive() && !isRemoved()
                && hurtTime==0 && signalAt!=null && level().getGameTime()<=signalUntil;
    }
    public Optional<Vec3> diggingSignal(){
        if(level().isClientSide||!burrowActive||retreating||!isAlive()||isRemoved()||hurtTime>0
                ||digTarget==null||digTarget!=getTarget()||!digTarget.isAlive()
                ||signalAt==null||level().getGameTime()>signalUntil||!level().hasChunkAt(blockPosition())
                ||digTarget.level()!=level()||!(digTarget instanceof Player p)||p.isCreative()||p.isSpectator()
                ||distanceToSqr(digTarget)>100) return Optional.empty();
        int phase=entityData.get(PHASE);
        if(!(level() instanceof ServerLevel world)||!allowedSweep(world,getBoundingBox(),softY,false)
                ||position().distanceToSqr(signalAt)>1e-7||!targetStillVisible(world))return Optional.empty();
        return phase==DIG||phase==EMERGE?Optional.of(signalAt):Optional.empty();
    }

    /** The actual excavated column's surface; consumers must verify intervening support. */
    public Optional<Vec3> diggingSurfaceSignal(){
        return diggingSignal().map(p->new Vec3(p.x,softY+1D,p.z));
    }
    @Override public boolean isInWall(){
        // Only suppress suffocation inside the exact verified soft layer; dynamic
        // hard placement, lava or unloaded space keeps ordinary vanilla behavior.
        if(burrowActive&&level() instanceof ServerLevel world&&allowedSweep(world,getBoundingBox(),softY,false,retreating))return false;
        return super.isInWall();
    }
    @Override public boolean isPushable(){return !burrowActive&&super.isPushable();}
    @Override public boolean doHurtTarget(net.minecraft.world.entity.Entity target){
        return !burrowActive&&super.doHurtTarget(target);
    }
    @Override public void travel(Vec3 movement){
        if(burrowActive){setDeltaMovement(Vec3.ZERO);return;}
        super.travel(movement);
    }
    @Override protected void customServerAiStep(){
        super.customServerAiStep();
        if(tickCount==1)entityData.set(SIZE,stableSize(getUUID().getLeastSignificantBits()));
        // Float/target goal interruption or a reopened emergency save must never
        // strand an active buried entity with an offensive AI or gravity disabled.
        if(burrowActive&&!burrowGoalRunning&&level() instanceof ServerLevel world){
            retreating=true;signalAt=null;retreat(world);
        }
    }


    public CragBurrower(EntityType<? extends CragBurrower> type, Level level) {
        super(type, level);
        xpReward = 3;
    }

    public static AttributeSupplier.Builder attributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 20)
            .add(Attributes.MOVEMENT_SPEED, .23).add(Attributes.ATTACK_DAMAGE, 6)
            .add(Attributes.FOLLOW_RANGE, 14);
    }

    public static boolean ordinaryCaveBiome(Holder<Biome> biome){
        return biome.is(ORDINARY_CAVE)&&!biome.is(Biomes.DEEP_DARK)&&!biome.is(CORRUPTION);
    }

    public static boolean canSpawn(EntityType<CragBurrower> type, ServerLevelAccessor level,
                                   MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (reason == MobSpawnType.NATURAL || reason == MobSpawnType.CHUNK_GENERATION) {
            if (pos.getY() > 35 || reason==MobSpawnType.NATURAL&&!level.hasChunkAt(pos)) return false;
            var biome=level.getBiome(pos);
            if(level.canSeeSky(pos))return false;
            if(!biome.is(CORRUPTION)
                    &&(reason!=MobSpawnType.NATURAL||!level.getLevel().dimension().equals(Level.OVERWORLD)
                        ||!ordinaryCaveBiome(biome)||!OrdinaryHostileAdmission.enabled(level.getLevel())))return false;
            if (!hasRockFace(level, pos)) return false;
        }
        return Monster.checkMonsterSpawnRules(type, level, reason, pos, random);
    }

    private static boolean hasRockFace(LevelReader level, BlockPos pos) {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            BlockPos side = pos.relative(facing);
            if (!level.hasChunkAt(side)) continue;
            var state = level.getBlockState(side);
            if ((state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(Blocks.BLACKSTONE))
                    && state.isFaceSturdy(level, side, facing.getOpposite())) return true;
        }
        return false;
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(PHASE, REST);
        entityData.define(SIZE,1F);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1,new BurrowGoal());
        goalSelector.addGoal(2, new AmbushGoal());
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, .82));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    private boolean targetIsReachable(LivingEntity target, double maxSqr) {
        return target instanceof Player player && player.isAlive() && !player.isCreative()
            && !player.isSpectator() && distanceToSqr(player) <= maxSqr
            && Math.abs(getY() - player.getY()) < 1.3 && getSensing().hasLineOfSight(player);
    }

    private boolean hasDrySupport(ServerLevel world, AABB next) {
        double x = (next.minX + next.maxX) * .5, z = (next.minZ + next.maxZ) * .5;
        BlockPos feet = BlockPos.containing(x, next.minY + .02, z);
        BlockPos floor = BlockPos.containing(x, next.minY - .08, z);
        if (!world.getFluidState(feet).isEmpty() || !world.getFluidState(floor).isEmpty()) return false;
        // Probe immediately below the projected center. A block elsewhere in
        // the column (or a ledge lower than the feet) is not support.
        AABB underFeet = new AABB(x - .12, next.minY - .08, z - .12,
                                  x + .12, next.minY - .002, z + .12);
        return world.getBlockCollisions(this, underFeet).iterator().hasNext();
    }

    /** Real one-layer passage through loaded, dry, continuous soft terrain.
     * No noPhysics switch, no block edits, no wall pass and no damage while buried.
     */
    public static boolean diggable(net.minecraft.world.level.block.state.BlockState state){
        return !state.hasBlockEntity()&&state.getFluidState().isEmpty()&&(state.is(Blocks.DIRT)||state.is(Blocks.COARSE_DIRT)
                ||state.is(Blocks.ROOTED_DIRT)||state.is(Blocks.PODZOL)||state.is(Blocks.CLAY)
                ||state.is(Blocks.GRAVEL)||state.is(Blocks.SAND)||state.is(Blocks.RED_SAND)
                ||state.is(Blocks.MUD)||state.is(Blocks.MOSS_BLOCK));
    }
    private static int floorMax(double n){return Mth.floor(n-1e-6);}
    private boolean loaded(ServerLevel world,AABB box){
        return box.minY>=world.getMinBuildHeight()&&box.maxY<world.getMaxBuildHeight()
                &&world.getWorldBorder().isWithinBounds(box)
                &&world.hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),
                        BlockPos.containing(box.maxX,box.maxY,box.maxZ));
    }
    private boolean allowedSweep(ServerLevel world,AABB box,int layer,boolean entities){
        return allowedSweep(world,box,layer,entities,false);
    }
    private boolean allowedSweep(ServerLevel world,AABB box,int layer,boolean entities,boolean recoverAir){
        if(!loaded(world,box))return false;
        int minX=Mth.floor(box.minX),maxX=floorMax(box.maxX),minZ=Mth.floor(box.minZ),maxZ=floorMax(box.maxZ);
        int minY=Mth.floor(box.minY),maxY=floorMax(box.maxY);
        if(minY<layer||maxY>layer+2||maxX-minX>3||maxZ-minZ>3)return false;
        // Normal travel requires continuous soft terrain. Only a local vertical
        // retreat or a reverse step on the actual historical trail may cross mined air.
        // Any hard block, fluid or block entity still rejects the entire sweep.
        for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++){
            BlockPos floor=new BlockPos(x,layer,z);
            if(!world.hasChunkAt(floor))return false;
            var floorState=world.getBlockState(floor);
            if(!diggable(floorState)&&!(recoverAir&&floorState.isAir()&&floorState.getFluidState().isEmpty()&&!floorState.hasBlockEntity()))return false;
            for(int y=minY;y<=maxY;y++){
                BlockPos cell=new BlockPos(x,y,z);
                var state=world.getBlockState(cell);
                if(!state.isAir()&&(y!=layer||!diggable(state)))return false;
                if(!state.getFluidState().isEmpty()||state.hasBlockEntity())return false;
            }
        }
        return !entities||world.getEntities(this,box,e->e.isAlive()&&!e.isSpectator()
                &&(e instanceof LivingEntity||e.isPickable())).isEmpty();
    }
    private AABB bodyAt(Vec3 point){return getDimensions(Pose.STANDING).makeBoundingBox(point);}
    private boolean safeSurface(ServerLevel world,Vec3 point){
        AABB box=bodyAt(point);
        return loaded(world,box.inflate(0,.12,0))&&world.noCollision(this,box)
                &&!world.containsAnyLiquid(box)&&hasDrySupport(world,box)
                &&world.getEntities(this,box,e->e.isAlive()&&!e.isSpectator()&&(e instanceof LivingEntity||e.isPickable())).isEmpty();
    }
    private boolean sameChunk(Vec3 a,Vec3 b){
        return Math.floorDiv(Mth.floor(a.x),16)==Math.floorDiv(Mth.floor(b.x),16)
                &&Math.floorDiv(Mth.floor(a.z),16)==Math.floorDiv(Mth.floor(b.z),16);
    }
    private List<Vec3> plan(ServerLevel world,LivingEntity target){
        Vec3 start=position();int layer=Mth.floor(start.y-.08);
        if(Math.abs(start.y-(layer+1D))>.06||!safeSurface(world,start))return List.of();
        Vec3 delta=target.position().subtract(start);
        Vec3 heading=new Vec3(delta.x,0,delta.z).normalize();
        if(heading.horizontalDistanceSqr()<.9)return List.of();
        final double depth=.76,length=2.0;
        Vec3 submerged=start.add(0,-depth,0),destination=start.add(heading.scale(length));
        ArrayList<Vec3> route=new ArrayList<>(18);
        for(int i=1;i<=4;i++)route.add(start.lerp(submerged,i/4D));
        for(int i=1;i<=10;i++)route.add(submerged.add(heading.scale(length*i/10D)));
        for(int i=1;i<=4;i++)route.add(destination.add(0,-depth*(1-i/4D),0));
        Vec3 prior=start;
        for(Vec3 next:route){
            // Entry and exit must stay in one loaded chunk; each projected
            // vertical escape is independently checked before going underground.
            Vec3 exit=new Vec3(next.x,start.y,next.z);
            AABB swept=bodyAt(prior).minmax(bodyAt(next));
            if(!sameChunk(start,next)||!allowedSweep(world,swept,layer,true)
                    ||!safeSurface(world,exit)||!allowedSweep(world,bodyAt(next).minmax(bodyAt(exit)),layer,true))
                return List.of();
            prior=next;
        }
        return List.copyOf(route);
    }
    private boolean targetStillVisible(ServerLevel world){
        if(!(digTarget instanceof Player p)||p!=getTarget()||!p.isAlive()||p.isCreative()||p.isSpectator()
                ||p.level()!=world||distanceToSqr(p)>100||Math.abs(entry.y-p.getY())>2.0)return false;
        // A real visibility ray from the surface (not the underground eye)
        // prevents pursuit through newly placed blocks or departure behind a wall.
        Vec3 surface=new Vec3(getX(),entry.y+.35,getZ()),eye=p.getEyePosition();
        AABB line=new AABB(surface,eye).inflate(.04);
        return loaded(world,line)&&world.clip(new ClipContext(surface,eye,ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,this)).getType()==HitResult.Type.MISS;
    }
    private boolean advance(ServerLevel world,Vec3 next){
        return advance(world,next,false);
    }
    private boolean advance(ServerLevel world,Vec3 next,boolean recoverAir){
        Vec3 from=position(),delta=next.subtract(from);
        if(world.getGameTime()==lastBurrowMoveTick||delta.lengthSqr()>.27*.27||!sameChunk(entry,next))return false;
        AABB swept=getBoundingBox().minmax(bodyAt(next));
        if(!allowedSweep(world,swept,softY,true,recoverAir))return false;
        // Only this bounded, fully swept move bypasses vanilla soft-floor collision.
        // Position/real AABB are server-authoritative; normal travel is paused,
        // noPhysics is never set. Every hard cell or intervening player rejects.
        setDeltaMovement(Vec3.ZERO);
        setPos(next.x,next.y,next.z);
        boolean arrived=position().distanceToSqr(next)<1e-7;
        if(arrived)lastBurrowMoveTick=world.getGameTime();
        return arrived;
    }
    private boolean safeExit(ServerLevel world,Vec3 at){
        return safeExit(world,at,false);
    }
    private boolean safeExit(ServerLevel world,Vec3 at,boolean recoverAir){
        return sameChunk(entry,at)&&safeSurface(world,at)
                &&allowedSweep(world,getBoundingBox().minmax(bodyAt(at)),softY,true,recoverAir);
    }
    private void finishBurrow(){
        burrowActive=false;burrowGoalRunning=false;retreating=false;
        setNoGravity(priorNoGravity);setDeltaMovement(Vec3.ZERO);signalAt=null;
        entityData.set(PHASE,REST);planned=List.of();visited.clear();
        entry=null;lastSafe=null;digTarget=null;nextBurrowProbe=tickCount+100;
    }
    private void retreat(ServerLevel world){
        signalAt=null;retreating=true;
        entityData.set(PHASE,EMERGE);
        if(entry==null){finishBurrow();return;}
        long now=world.getGameTime();
        if(now<nextRetreatProbe)return;
        Vec3 vertical=new Vec3(getX(),entry.y,getZ());
        if(visited.size()<24 && safeExit(world,vertical,true)){
            Vec3 delta=vertical.subtract(position());
            if(delta.lengthSqr()<1e-7){finishBurrow();return;}
            Vec3 next=position().add(delta.scale(Math.min(1,.20/delta.length())));
            if(advance(world,next,true)){
                visited.add(next);
                if(position().distanceToSqr(vertical)<1e-7)finishBurrow();
                return;
            }
        }
        // Reverse the actual historical path, including a partially completed
        // vertical escape, one still-valid swept step at a time.
        if(visited.size()>1 && position().distanceToSqr(visited.get(visited.size()-1))<1e-7){
            Vec3 previous=visited.get(visited.size()-2);
            if(advance(world,previous,true)){visited.remove(visited.size()-1);return;}
        }else if(visited.size()<=1 && safeExit(world,entry)){
            Vec3 delta=entry.subtract(position());
            if(delta.lengthSqr()<1e-7){finishBurrow();return;}
            if(delta.lengthSqr()<=.27*.27&&advance(world,entry)){finishBurrow();return;}
        }
        // All local routes currently blocked: neutral, no offense, probe every
        // six ticks rather than repeatedly evaluating the same collision.
        nextRetreatProbe=now+6;
    }
    private void particles(ServerLevel world,boolean emerging){
        BlockPos floor=new BlockPos(Mth.floor(getX()),softY,Mth.floor(getZ()));
        if(!world.hasChunkAt(floor)||!diggable(world.getBlockState(floor)))return;
        world.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,world.getBlockState(floor)),getX(),softY+1.04,getZ(),
                emerging?7:4,.22,.08,.22,emerging?.10:.035);
    }
    private final class BurrowGoal extends Goal{
        BurrowGoal(){setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK,Flag.JUMP));}
        @Override public boolean canUse(){
            if(burrowActive||tickCount<nextBurrowProbe||!onGround()||isInWater()||hurtTime>0
                    ||!(level() instanceof ServerLevel world))return false;
            nextBurrowProbe=tickCount+40;
            LivingEntity target=getTarget();
            if(!targetIsReachable(target,100)||distanceToSqr(target)<=25)return false;
            planned=plan(world,target);return !planned.isEmpty();
        }
        @Override public boolean canContinueToUse(){return burrowActive&&isAlive();}
        @Override public boolean requiresUpdateEveryTick(){return true;}
        @Override public void start(){
            entry=position();lastSafe=entry;softY=Mth.floor(entry.y-.08);
            priorNoGravity=isNoGravity();setNoGravity(true);getNavigation().stop();
            digTarget=getTarget();burrowActive=true;burrowGoalRunning=true;retreating=false;
            visited.clear();visited.add(entry);walkIndex=0;nextRetreatProbe=0;signalAt=null;
            entityData.set(PHASE,DIG);
        }
        @Override public void tick(){
            if(!(level() instanceof ServerLevel world))return;
            if(retreating||hurtTime>0||isInWater()||!targetStillVisible(world)){
                retreat(world);return;
            }
            if(walkIndex>=planned.size()){finishBurrow();return;}
            Vec3 next=planned.get(walkIndex),surface=new Vec3(next.x,entry.y,next.z);
            if(!safeSurface(world,surface)||!allowedSweep(world,bodyAt(next).minmax(bodyAt(surface)),softY,true)
                    ||!advance(world,next)){
                retreat(world);return;
            }
            visited.add(next);lastSafe=surface;walkIndex++;
            boolean emerging=walkIndex>14;
            entityData.set(PHASE,emerging?EMERGE:DIG);
            signalAt=position();signalUntil=world.getGameTime()+1;
            if(walkIndex==1||walkIndex==11)playSound(CragBurrowerSounds.DIG.get(),.58F,.85F);
            if(walkIndex==15)playSound(CragBurrowerSounds.EMERGE.get(),.8F,.9F);
            if(walkIndex%4==1||walkIndex==15)particles(world,emerging);
            if(walkIndex>=planned.size())finishBurrow();
        }
        @Override public void stop(){
            burrowGoalRunning=false;signalAt=null;
            if(burrowActive&&level() instanceof ServerLevel world){
                retreat(world);
            }
        }
    }
    private static boolean finite(Vec3 p){
        return Double.isFinite(p.x)&&Double.isFinite(p.y)&&Double.isFinite(p.z);
    }
    @Override public void addAdditionalSaveData(CompoundTag tag){
        super.addAdditionalSaveData(tag);
        if(burrowActive&&entry!=null&&finite(entry)&&visited.size()<=24){
            // Persist the actual authoritative position, not a synthetic safe
            // exit. Only cold retreat may move it, after fresh live checks.
            tag.putBoolean("NoGravity",priorNoGravity);
            tag.put("CragBurrowReturn",newDoubleList(entry.x,entry.y,entry.z));
            tag.putInt("CragBurrowLayer",softY);
            var trail=new net.minecraft.nbt.ListTag();
            for(Vec3 point:visited)trail.add(newDoubleList(point.x,point.y,point.z));
            tag.put("CragBurrowTrail",trail);
        }
    }
    @Override public void readAdditionalSaveData(CompoundTag tag){
        super.readAdditionalSaveData(tag);
        if(!tag.contains("CragBurrowReturn",Tag.TAG_LIST))return;
        var list=tag.getList("CragBurrowReturn",Tag.TAG_DOUBLE);
        if(list.size()!=3)return;
        Vec3 saved=new Vec3(list.getDouble(0),list.getDouble(1),list.getDouble(2));
        int layer=tag.getInt("CragBurrowLayer");
        if(!finite(saved)||!finite(position())||saved.distanceToSqr(position())>9
                ||!sameChunk(saved,position())||Math.abs(saved.y-(layer+1D))>.06)return;
        var route=tag.getList("CragBurrowTrail",Tag.TAG_LIST);
        ArrayList<Vec3> restored=new ArrayList<>();
        boolean valid=!route.isEmpty()&&route.size()<=24;
        Vec3 prev=null;
        for(int i=0;valid&&i<route.size();i++){
            var point=route.getList(i);
            if(point.size()!=3){valid=false;break;}
            Vec3 at=new Vec3(point.getDouble(0),point.getDouble(1),point.getDouble(2));
            if(!finite(at)||!sameChunk(saved,at)||at.subtract(saved).horizontalDistanceSqr()>6.25
                    ||at.y<saved.y-.77||at.y>saved.y+.01
                    ||(prev==null?at.distanceToSqr(saved)>1e-7:at.distanceToSqr(prev)>.27*.27)){
                valid=false;break;
            }
            restored.add(at);prev=at;
        }
        valid=valid&&prev!=null&&prev.distanceToSqr(position())<=1e-7;
        entry=saved;lastSafe=saved;softY=layer;priorNoGravity=isNoGravity();
        visited.clear();if(valid)visited.addAll(restored);
        setNoGravity(true);burrowActive=true;retreating=true;nextRetreatProbe=0;
        entityData.set(PHASE,EMERGE);
    }

    private final class AmbushGoal extends Goal {
        private LivingEntity victim;
        private Vec3 heading = Vec3.ZERO;
        private int age;
        private boolean hit;

        AmbushGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }

        @Override public boolean canUse() {
            return !burrowActive && tickCount >= nextRush && onGround() && !isInWater() && hasRockFace(level(), blockPosition())
                && targetIsReachable(getTarget(), 25);
        }

        @Override public boolean canContinueToUse() {
            return isAlive() && !isInWater()
                && age < WARNING_TICKS + DASH_TICKS + RECOVERY_TICKS
                && (age >= WARNING_TICKS + DASH_TICKS || victim == getTarget() && targetIsReachable(victim, 36));
        }

        @Override public boolean requiresUpdateEveryTick() { return true; }

        @Override public void start() {
            victim = getTarget();
            Vec3 delta = victim.position().subtract(position());
            heading = new Vec3(delta.x, 0, delta.z).normalize();
            age = 0;
            hit = false;
            getNavigation().stop();
            entityData.set(PHASE, WINDUP);
            if (heading.lengthSqr() > 0) {
                float yaw = (float)(Mth.atan2(heading.z, heading.x) * 180 / Math.PI) - 90;
                setYRot(yaw);
                setYBodyRot(yaw);
                setYHeadRot(yaw);
            }
            playSound(CragBurrowerSounds.WARN.get(), .52f, .83f);
        }

        @Override public void tick() {
            if (!(level() instanceof ServerLevel world)) return;
            if (age < WARNING_TICKS) {
                stopHorizontal();
                if (age == 0 || age == 6) {
                    var floor = world.getBlockState(blockPosition().below());
                    world.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, floor),
                        getX(), getY() + .15, getZ(), 7, .35, .10, .30, .06);
                }
            } else if (age < WARNING_TICKS + DASH_TICKS) {
                // Check the *whole* next bounding box and the foothold before moving.
                // Normal entity movement still collides; a wall never becomes passable.
                Vec3 step = heading.scale(.62);
                var next = getBoundingBox().move(step);
                BlockPos min = BlockPos.containing(next.minX, next.minY - .25, next.minZ);
                BlockPos max = BlockPos.containing(next.maxX, next.maxY, next.maxZ);
                if (!world.hasChunksAt(min, max) || !world.noCollision(CragBurrower.this, next)
                    || !hasDrySupport(world, next)) {
                    recover();
                    age = WARNING_TICKS + DASH_TICKS;
                } else {
                    entityData.set(PHASE, DASH);
                    setDeltaMovement(step.x, getDeltaMovement().y, step.z);
                    if (!hit && getBoundingBox().inflate(.16, .08, .16).intersects(victim.getBoundingBox())
                        && targetIsReachable(victim, 4)) {
                        hit = true;
                        doHurtTarget(victim);
                    }
                }
            } else {
                if (age == WARNING_TICKS + DASH_TICKS && !hit
                    && targetIsReachable(victim, 4)
                    && getBoundingBox().inflate(.16, .08, .16).intersects(victim.getBoundingBox())) {
                    hit = true;
                    doHurtTarget(victim);
                }
                recover();
            }
            age++;
        }

        private void recover() {
            entityData.set(PHASE, RECOVER);
            stopHorizontal();
        }

        private void stopHorizontal() {
            setDeltaMovement(0, getDeltaMovement().y, 0);
        }

        @Override public void stop() {
            stopHorizontal();
            entityData.set(PHASE, REST);
            nextRush = tickCount + 25 + getRandom().nextInt(16);
            victim = null;
        }
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "burrower", 0, state -> state.setAndContinue(
            isDeadOrDying() ? DEATH : hurtTime > 0 ? HURT : switch (entityData.get(PHASE)) {
                case WINDUP -> WARN;
                case DIG -> DIG_ANIM;
                case EMERGE -> EMERGE_ANIM;
                case DASH -> RUSH;
                case RECOVER -> RESET;
                default -> state.isMoving() ? MOVE : IDLE;
            })));
    }
}
