package dev.riftstrata.world.abyss;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.SmoothSwimmingLookControl;
import net.minecraft.world.entity.ai.control.SmoothSwimmingMoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RandomSwimmingGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/** A passive wayfinding landmark. Its light is exclusively a client-side material. */
public final class LanternJelly extends WaterAnimal implements GeoEntity {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation SWIM = RawAnimation.begin().thenLoop("swim");
    private static final RawAnimation HURT = RawAnimation.begin().thenPlay("hurt");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("death");
    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);

    private static final EntityDataAccessor<Boolean> CONDENSED=SynchedEntityData.defineId(LanternJelly.class,EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> RESTING=SynchedEntityData.defineId(LanternJelly.class,EntityDataSerializers.BOOLEAN);
    private boolean resting;
    // Optional provenance only for a finite native structure resident.
    // Ordinary natural spawns and all old unmarked entities keep depth 6..30.
    private int authoredDepth;
    private static final String DISTRICT_DEPTH="RiftstrataAbyssDistrictDepth";
    private boolean validDistrictDepth(int depth){
        return isPersistenceRequired()&&depth>30&&depth<=level().getSeaLevel()-level().getMinBuildHeight();
    }
    void markDistrictDepth(int depth){authoredDepth=validDistrictDepth(depth)?depth:0;}
    private int minDepth(){return authoredDepth>30?Math.max(6,authoredDepth-4):6;}
    private int maxDepth(){return authoredDepth>30?Math.min(level().getSeaLevel()-level().getMinBuildHeight(),authoredDepth+4):30;}
    @Override public void addAdditionalSaveData(CompoundTag tag){
        super.addAdditionalSaveData(tag);
        if(validDistrictDepth(authoredDepth))tag.putInt(DISTRICT_DEPTH,authoredDepth);
        else tag.remove(DISTRICT_DEPTH);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag){
        super.readAdditionalSaveData(tag);
        authoredDepth=0;
        if(tag.contains(DISTRICT_DEPTH,3))markDistrictDepth(tag.getInt(DISTRICT_DEPTH));
    }

    private long condenseUntil,lastPulseSound=Long.MIN_VALUE;
    private Vec3 groupDrift=Vec3.ZERO;
    private boolean pushedUp;

    @Override protected void defineSynchedData(){
        super.defineSynchedData();entityData.define(CONDENSED,false);entityData.define(RESTING,false);
    }
    public boolean condensed(){return entityData.get(CONDENSED);}
    public boolean shelfResting(){return entityData.get(RESTING);}
    public int pulseOffset(){return Math.floorMod(getUUID().hashCode(),40);}
    public float pulsePhase(float partial){return (Math.floorMod(level().getGameTime()+pulseOffset(),40L)+partial)%40F;}
    public float pulseContraction(float partial){
        float p=pulsePhase(partial);
        float c=p<=10?p/10F:p<=26?(26-p)/16F:0F;
        c=c*c*(3-2*c);
        if(condensed())return .9F;
        return shelfResting()?c*.25F:c;
    }
    private SoundEvent sound(String name){
        return ForgeRegistries.SOUND_EVENTS.getValue(new ResourceLocation("riftstrata","lantern_jelly."+name));
    }
    @Override protected SoundEvent getHurtSound(DamageSource source){return sound("hurt");}
    @Override protected SoundEvent getDeathSound(){return sound("death");}

    @Override public void tick(){
        super.tick();
        if(!(level() instanceof ServerLevel world)||!isAlive())return;
        long now=world.getGameTime();
        if(!isInWater()||isPassenger()){
            groupDrift=Vec3.ZERO;condenseUntil=0;entityData.set(CONDENSED,false);return;
        }
        // Bounded, discontinuous local queries; no global herd or state map.
        if(Math.floorMod(now+pulseOffset(),12)==0){
            if(AbyssStalker.threatNear(this,5))condenseUntil=now+24;
        }
        entityData.set(CONDENSED,now<condenseUntil);
        if(Math.floorMod(now+pulseOffset(),20)==0){
            var peers=nearby(world,2.7,8);
            Vec3 repulsion=Vec3.ZERO;
            for(LanternJelly peer:peers){
                Vec3 away=position().subtract(peer.position()).multiply(1,0,1);
                double d=away.length();
                if(d>.05&&d<2.1)repulsion=repulsion.add(away.scale((2.1-d)*.018/d));
            }
            groupDrift=repulsion.lengthSqr()>.0016?repulsion.normalize().scale(.04):repulsion;
        }
        if((int)pulsePhase(0)==3 && pushedUp && !condensed() && !resting
            && (lastPulseSound==Long.MIN_VALUE||now-lastPulseSound>=80)){
            var peers=nearby(world,6,16);
            if(peers.stream().noneMatch(peer->peer.lastPulseSound!=Long.MIN_VALUE&&now-peer.lastPulseSound<20)){
                SoundEvent event=sound("pulse");
                if(event!=null){playSound(event,.24F,.94F+random.nextFloat()*.12F);lastPulseSound=now;}
            }
        }
    }
    private java.util.ArrayList<LanternJelly> nearby(ServerLevel world,double radius,int max){
        var peers=new java.util.ArrayList<LanternJelly>(max);
        world.getEntities(EntityTypeTest.forClass(LanternJelly.class),getBoundingBox().inflate(radius),
            other->other!=this&&other.isAlive()&&other.isInWater()&&distanceToSqr(other)<=radius*radius,peers,max);
        return peers;
    }

    private boolean waterVolume(ServerLevel world,AABB box){
        BlockPos lo=BlockPos.containing(box.minX+1e-5,box.minY+1e-5,box.minZ+1e-5);
        BlockPos hi=BlockPos.containing(box.maxX-1e-5,box.maxY-1e-5,box.maxZ-1e-5);
        if(hi.getX()-lo.getX()>2||hi.getY()-lo.getY()>2||hi.getZ()-lo.getZ()>2)return false;
        for(int x=lo.getX();x<=hi.getX();x++)for(int z=lo.getZ();z<=hi.getZ();z++){
            var chunk=world.getChunkSource().getChunkNow(x>>4,z>>4);
            if(chunk==null)return false;
            for(int y=lo.getY();y<=hi.getY();y++){
                var p=new BlockPos(x,y,z);
                if(world.isOutsideBuildHeight(p))return false;
                var fluid=chunk.getBlockState(p).getFluidState();
                if(!fluid.is(FluidTags.WATER)
                        ||y+fluid.getHeight(world,p)+1e-5<Math.min(y+1.0,box.maxY))return false;
            }
        }
        return true;
    }

    private boolean wetBox(ServerLevel world,AABB box){
        return world.getWorldBorder().isWithinBounds(box)&&waterVolume(world,box)&&world.noCollision(this,box);
    }

    private boolean wetMove(ServerLevel world,AABB box,Vec3 move){
        AABB swept=box.expandTowards(move);
        return world.getWorldBorder().isWithinBounds(swept)&&waterVolume(world,swept)
                &&world.noCollision(this,box.move(move));
    }

    /** Native downward recovery when the body's top is already out of the water.
     * Require every swept bottom footprint cell to remain genuine water; never move horizontally here.
     */
    private boolean recoverBelowSurface(ServerLevel world,AABB body){
        if(waterVolume(world,body))return false;
        Vec3 down=new Vec3(0,-.06,0);
        AABB swept=body.expandTowards(down);
        if(world.isOutsideBuildHeight(BlockPos.containing(swept.minX,swept.minY,swept.minZ))
                ||world.isOutsideBuildHeight(BlockPos.containing(swept.maxX-1e-5,swept.maxY-1e-5,swept.maxZ-1e-5))
                ||!world.getWorldBorder().isWithinBounds(swept))return false;
        // The footprint spans each occupied X/Z column across the entire vertical recovery.
        AABB bottom=new AABB(swept.minX,swept.minY,swept.minZ,swept.maxX,body.minY+.01,swept.maxZ);
        if(!waterVolume(world,bottom)||!world.noCollision(this,swept))return false;
        setDeltaMovement(down);
        return true;
    }

    public LanternJelly(EntityType<? extends WaterAnimal> type, Level level) {
        super(type, level);
        moveControl = new SmoothSwimmingMoveControl(this, 50, 35, 0.34F, 0.05F, false);
        lookControl = new SmoothSwimmingLookControl(this, 10);
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 6).add(Attributes.MOVEMENT_SPEED, 0.19);
    }

    public static boolean canSpawn(EntityType<LanternJelly> type, ServerLevelAccessor level,
                                   MobSpawnType reason, BlockPos pos, RandomSource random) {
        int depth = level.getSeaLevel() - pos.getY();
        return depth >= 6 && depth <= 30
            && level.getFluidState(pos).is(FluidTags.WATER)
            && level.getFluidState(pos.above()).is(FluidTags.WATER)
            && level.getFluidState(pos.below()).is(FluidTags.WATER);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new ShelfRest());
        goalSelector.addGoal(1,new RandomSwimmingGoal(this,.85,65){
            @Override protected Vec3 getPosition(){
                Vec3 p=super.getPosition();
                if(p==null||!(level() instanceof ServerLevel world))return null;
                double depth=world.getSeaLevel()-p.y;
                return depth>=minDepth()&&depth<=maxDepth()&&wetBox(world,getBoundingBox().move(p.subtract(position())))?p:null;
            }
        });
    }

    /** Short drifts near submerged shelves; does not seek or change blocks. */
    private final class ShelfRest extends Goal {
        private final RestWindow window = new RestWindow();

        ShelfRest() { setFlags(java.util.EnumSet.of(Flag.MOVE)); }

        private boolean calm() {
            return isInWater() && !isPassenger() && hurtTime == 0;
        }

        @Override public boolean canUse() {
            return calm() && window.probe(level().getGameTime(), getId()) && localShelf();
        }

        @Override public void start() {
            window.start(level().getGameTime());
            getNavigation().stop();
            setSpeed(0);
            resting = true;entityData.set(RESTING,true);
        }

        @Override public boolean canContinueToUse() {
            long now = level().getGameTime();
            return calm() && window.active(now) && level() instanceof ServerLevel server
                    && wetBox(server,getBoundingBox()) && (!window.recheck(now) || localShelf());
        }

        @Override public void stop() { resting = false;entityData.set(RESTING,false); }

        private boolean localShelf() {
            if (!(level() instanceof ServerLevel server)) return false;
            BlockPos feet = blockPosition();
            var chunk = server.getChunkSource().getChunkNow(feet.getX() >> 4, feet.getZ() >> 4);
            if (chunk == null || server.isOutsideBuildHeight(feet.below()) || server.isOutsideBuildHeight(feet.above()))
                return false;
            var foot = chunk.getBlockState(feet);
            var head = chunk.getBlockState(feet.above());
            // Plain source water only; kelp, bubble columns and flow are not quiet shelf water.
            if (!foot.is(Blocks.WATER) || !foot.getFluidState().isSource()
                    || !head.is(Blocks.WATER) || !head.getFluidState().isSource()) return false;
            BlockPos floorPos = feet.below();
            var floor = chunk.getBlockState(floorPos);
            // Magma can still have ordinary source water above before its bubble column forms.
            return !floor.is(Blocks.MAGMA_BLOCK) && floor.getFluidState().isEmpty()
                    && !floor.getBlock().hasDynamicShape()
                    && floor.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, floorPos)
                    && wetBox(server,getBoundingBox());
        }
    }

    static final class RestWindow {
        private long nextProbe = Long.MIN_VALUE;
        private long end;
        private long nextCheck;

        boolean probe(long now, int phase) {
            if (nextProbe == Long.MIN_VALUE) nextProbe = now + Math.floorMod(phase, 29);
            if (now < nextProbe) return false;
            nextProbe = now + 60L + Math.floorMod(phase, 29);
            return true;
        }

        void start(long now) {
            end = now + 30;
            nextCheck = now + 6;
            nextProbe = now + 140;
        }

        boolean active(long now) { return now < end; }

        boolean recheck(long now) {
            if (now < nextCheck) return false;
            nextCheck = now + 6;
            return true;
        }
    }

    @Override protected PathNavigation createNavigation(Level level) {
        return new WaterBoundPathNavigation(this, level);
    }

    @Override public void travel(Vec3 input) {
        if (isEffectiveAi() && isInWater()) {
            pushedUp=false;
            if (!resting || hurtTime > 0) moveRelative(getSpeed(), input);
            if(level() instanceof ServerLevel world && !resting && hurtTime==0 && !isPassenger()){
                float phase=pulsePhase(0);
                double dy=phase<10?.013:phase<26?-.006:-.002;
                if(condensed())dy*=.18;
                double depth=world.getSeaLevel()-getY();
                if(depth<minDepth())dy=Math.min(dy,-.018);
                else if(depth>maxDepth())dy=Math.max(dy,.018);
                Vec3 v=getDeltaMovement().add(groupDrift.scale(condensed()?.12:.3)).add(0,dy,0);
                double y=v.y;
                // In open water a normal contraction really rises and the relaxation
                // really sinks; depth boundaries and hurt/rest remain explicit exceptions.
                if(!condensed() && depth>=minDepth() && depth<=maxDepth())
                    y=phase<10?Math.max(.025,y):Math.min(-.012,y);
                v=new Vec3(v.x,Math.max(-.10,Math.min(.10,y)),v.z);
                AABB body=getBoundingBox();
                if(wetMove(world,body,v)){
                    setDeltaMovement(v);pushedUp=dy>0&&v.y>0;
                }else if(!recoverBelowSurface(world,body)){
                    // Native collision still decides motion; do not add active thrust into dry/blocked cells.
                    Vec3 damp=getDeltaMovement().scale(.55);
                    setDeltaMovement(wetMove(world,body,damp)?damp:Vec3.ZERO);
                }
            }else if(level() instanceof ServerLevel world && resting && hurtTime==0 && !isPassenger()){
                // Preserve harmless shelf drift, but never let resting inertia
                // bypass the same water-volume and collision checks as swimming.
                AABB body=getBoundingBox();
                Vec3 residual=getDeltaMovement();
                if(!wetMove(world,body,residual)&&!recoverBelowSurface(world,body)){
                    Vec3 damp=residual.scale(.55);
                    setDeltaMovement(wetMove(world,body,damp)?damp:Vec3.ZERO);
                }
            }
            double beforeY=getY();
            move(net.minecraft.world.entity.MoverType.SELF, getDeltaMovement());
            pushedUp=pushedUp&&getY()>beforeY+.0005;
            setDeltaMovement(getDeltaMovement().scale(resting && hurtTime == 0 ? 0.55 : 0.86));
        } else {
            super.travel(input);
        }
    }

    @Override public int getMaxSpawnClusterSize() {
        return 2;
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "drift", 2, state -> {
            if (isDeadOrDying()) return state.setAndContinue(DEATH);
            if (hurtTime > 0) return state.setAndContinue(HURT);
            return state.setAndContinue(state.isMoving() ? SWIM : IDLE);
        }));
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animationCache;
    }
}
