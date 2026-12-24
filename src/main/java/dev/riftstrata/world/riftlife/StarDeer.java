package dev.riftstrata.world.riftlife;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraft.tags.FluidTags;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.Optional;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class StarDeer extends PathfinderMob implements GeoEntity {
    private static final EntityDataAccessor<Boolean> GRAZING=SynchedEntityData.defineId(StarDeer.class,EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Long> DRINK_START=SynchedEntityData.defineId(StarDeer.class,EntityDataSerializers.LONG);
    private static final RawAnimation DRINK=RawAnimation.begin().thenPlayAndHold("drink");
    private static final RawAnimation LEAP=RawAnimation.begin().thenLoop("leap");
    private int flightDelay;
    private long nextAntlerThreatCheck;
    private boolean antlerThreatened;
    private final AnimatableInstanceCache animations = GeckoLibUtil.createInstanceCache(this);
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation GRAZE = RawAnimation.begin().thenPlayAndHold("graze");
    private static final RawAnimation FLEE = RawAnimation.begin().thenLoop("flee");

    public StarDeer(EntityType<? extends StarDeer> type, Level level) { super(type, level); }

    static AttributeSupplier.Builder attributes() {
        return createMobAttributes().add(Attributes.MAX_HEALTH, 14).add(Attributes.MOVEMENT_SPEED, .26)
                .add(Attributes.FOLLOW_RANGE, 14);
    }

    static boolean canSpawn(EntityType<StarDeer> type, ServerLevelAccessor level,
                            MobSpawnType reason, BlockPos pos, RandomSource random) {
        return RiftLifeSpawn.surface(type, level, pos);
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(GRAZING,false);
        entityData.define(DRINK_START,-1L);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new PanicGoal(this, 1.42));
        goalSelector.addGoal(2, new AvoidEntityGoal<>(this, Player.class,
                entity -> entity instanceof Player player && !player.isCrouching() && !player.isCreative() && !player.isSpectator(), 7F, 1.15, 1.42,
                player -> true));
        goalSelector.addGoal(1, new AvoidEntityGoal<>(this, RiftHound.class, 10F, 1.20, 1.42));
        goalSelector.addGoal(3, new DrinkAtBank());
        goalSelector.addGoal(3, new GrazeOnMoss());
        goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, .66));
        goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 9F));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
    }

    /** Local predator interface: no targets are acquired by the deer. */
    public boolean separatedFromHerd() {
        return level().getEntitiesOfClass(StarDeer.class,getBoundingBox().inflate(8,3,8),
                other->other!=this && other.isAlive()).isEmpty();
    }

    private boolean threatened() {
        return level().getNearestPlayer(getX(),getY(),getZ(),7,
            e->e instanceof Player p && p.isAlive() && !p.isCreative() && !p.isSpectator()
                && !p.isCrouching() && hasLineOfSight(p))!=null
            || !level().getEntitiesOfClass(RiftHound.class,getBoundingBox().inflate(10,3,10),
                h->h.isAlive()&&hasLineOfSight(h)).isEmpty();
    }

    // A deer already wary of a visible nearby threat should withdraw its calm-perch
    // offer before attempting an escape, even if the native pathfinder cannot move.
    // Lazily share one existing local threat query, at most every five world ticks
    // per deer, across all current and prospective butterflies.
    private boolean threatenedAntlerPerch() {
        long now=level().getGameTime();
        if (now>=nextAntlerThreatCheck) {
            antlerThreatened=threatened();
            nextAntlerThreatCheck=now+5;
        }
        return antlerThreatened;
    }

    /** Authored perch at left lower antler fork, transformed by the drink pose and body yaw. */
    public Optional<Vec3> butterflyPerchSignal() {
        if (!isAlive() || hurtTime>0 || !onGround() || isInWaterOrBubble()
                || getDeltaMovement().horizontalDistanceSqr()>.015 || entityData.get(GRAZING)
                || flightDelay>0 || Math.abs(net.minecraft.util.Mth.wrapDegrees(getYHeadRot()-yBodyRot))>9
                || threatenedAntlerPerch()) return Optional.empty();
        long start=entityData.get(DRINK_START);
        double age=start<0?0:Math.max(0,level().getGameTime()-start);
        double dip=start<0?0:Math.min(1,Math.min(age/9,Math.max(0,(40-age)/9)));
        double a=Math.toRadians(-65*dip);
        // Local authored point (0,33,-10), relative to neck pivot (0,20,-6).
        double dy=13*Math.cos(a)+4*Math.sin(a);
        double dz=13*Math.sin(a)-4*Math.cos(a);
        Vec3 model=new Vec3(0,(20+dy)/16.0,(6-dz)/16.0);
        return Optional.of(position().add(model.yRot((float)Math.toRadians(-getYHeadRot()))));
    }

    private void accent(String cue,float volume) {
        SoundEvent sound=ForgeRegistries.SOUND_EVENTS.getValue(new ResourceLocation("riftstrata","rift.star_deer."+cue));
        if(sound!=null)playSound(sound,volume,.94f+getRandom().nextFloat()*.12f);
    }

    @Override protected void playStepSound(BlockPos pos,net.minecraft.world.level.block.state.BlockState state){
        if(!level().isClientSide)accent("hoof",.34f);
    }

    @Override protected SoundEvent getHurtSound(net.minecraft.world.damagesource.DamageSource source){
        return ForgeRegistries.SOUND_EVENTS.getValue(new ResourceLocation("riftstrata","rift.star_deer.hurt"));
    }
    @Override protected SoundEvent getDeathSound(){
        return ForgeRegistries.SOUND_EVENTS.getValue(new ResourceLocation("riftstrata","rift.star_deer.death"));
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if(!(level() instanceof ServerLevel server))return;
        if(flightDelay>0){
            // Permit butterflies to detach before a normal jump, never jump blindly at the void.
            if(--flightDelay==16 && onGround() && !getNavigation().isDone()) {
                var path=getNavigation().getPath();
                if(path!=null && !path.isDone()){
                    BlockPos next=path.getNextNodePos();
                    if(server.hasChunkAt(next)&&server.getBlockState(next.below()).isFaceSturdy(server,next.below(),Direction.UP)) getJumpControl().jump();
                }
            }
        } else if(tickCount%12==Math.floorMod(getId(),12) && onGround() && !getNavigation().isDone()
                && getDeltaMovement().horizontalDistanceSqr()>.015
                && !server.getEntitiesOfClass(RiftHound.class,getBoundingBox().inflate(7,3,7),
                    h->h.isAlive()&&hasLineOfSight(h)).isEmpty()) flightDelay=20;
        if(onGround() && getDeltaMovement().horizontalDistanceSqr()>.012 && tickCount%10==0){
            server.sendParticles(ParticleTypes.END_ROD,getX(),getY()+.08,getZ(),1,.16,.025,.16,.005);
        }
    }
    private final class DrinkAtBank extends Goal {
        private static final int RADIUS=6, SIDE=RADIUS*2+1, SAMPLES=32;
        private BlockPos bank,stand;
        private net.minecraft.world.level.pathfinder.Path approachPath;
        private long next, started, approachUntil;
        private int probeCursor;
        private boolean approaching;
        DrinkAtBank(){setFlags(java.util.EnumSet.of(Flag.MOVE,Flag.LOOK));}
        private boolean safe(){return onGround()&&!isInWaterOrBubble()&&!threatened();}
        @Override public boolean canUse(){
            long now=level().getGameTime();
            if(now<next)return false;
            next=now+90+Math.floorMod(getId(),19);
            if(!safe())return false;
            BlockPos feet=blockPosition();
            bank=null;stand=null;approachPath=null;approaching=false;
            if(level().hasChunkAt(feet)&&level().getBlockState(feet.below()).is(Blocks.MOSS_BLOCK)){
                for(Direction d:Direction.Plane.HORIZONTAL){
                    BlockPos adjacent=feet.relative(d);
                    if(drinkable(adjacent)){bank=adjacent;return true;}
                    // A natural source is contained below the dry moss bank, not spilling over it.
                    if(drinkable(adjacent.below())){bank=adjacent.below();return true;}
                }
            }
            return findNearbyBank(feet);
        }
        private boolean findNearbyBank(BlockPos feet){
            // At most 32 candidate cells per existing probe; rotate deterministically
            // through the same-height and one-lower layers. No distant pool registry.
            int area=SIDE*SIDE, total=2*area;
            int first=Math.floorMod(probeCursor+getId()*17,total);
            probeCursor=(probeCursor+SAMPLES)%total;
            for(int i=0;i<SAMPLES;i++){
                int sample=(first+i*17)%total;
                int plane=sample%area,dx=plane%SIDE-RADIUS,dz=plane/SIDE-RADIUS;
                if(dx*dx+dz*dz>RADIUS*RADIUS)continue;
                var source=feet.offset(dx,-(sample/area),dz);
                if(!drinkable(source)||!level().getFluidState(source).isSource())continue;
                BlockPos best=null;
                for(Direction dir:Direction.Plane.HORIZONTAL){
                    var neighbor=source.relative(dir);
                    for(int dy=0;dy<=1;dy++){
                        var candidate=neighbor.above(dy);
                        if(candidate.distSqr(feet)>RADIUS*RADIUS || !dryBank(candidate))continue;
                        if(best==null||candidate.distSqr(feet)<best.distSqr(feet))best=candidate;
                    }
                }
                if(best==null)continue;
                // At most one stock navigation plan in a probe, and only a short fully
                // loaded route. A blocked candidate can be reconsidered on a later probe.
                var path=getNavigation().createPath(best,0);
                if(path==null||!path.canReach()||path.getNodeCount()>16)return false;
                for(int j=0;j<path.getNodeCount();j++){
                    var node=path.getNode(j).asBlockPos();
                    if(!level().hasChunkAt(node)||!level().hasChunkAt(node.below())
                            ||node.distSqr(feet)>64||!level().getFluidState(node).isEmpty())return false;
                }
                stand=best.immutable();bank=source.immutable();approachPath=path;approaching=true;
                return true;
            }
            return false;
        }
        private boolean dryBank(BlockPos p){
            var floor=p.below();
            if(level().isOutsideBuildHeight(floor)||!level().hasChunkAt(p)||!level().hasChunkAt(floor)
                    ||!level().getBlockState(floor).is(Blocks.MOSS_BLOCK)
                    ||!level().getFluidState(p).isEmpty())return false;
            var body=getBoundingBox().move(Vec3.atBottomCenterOf(p).subtract(position()));
            return RiftLifeSpawn.loaded(level(),body)&&level().noCollision(StarDeer.this,body);
        }
        private boolean drinkable(BlockPos water){
            var below=water.below();
            var above=water.above();
            return !level().isOutsideBuildHeight(below)&&!level().isOutsideBuildHeight(above)
                    && level().hasChunkAt(water)&&level().hasChunkAt(below)&&level().hasChunkAt(above)
                    && level().getFluidState(water).is(FluidTags.WATER)
                    && level().getBlockState(below).isFaceSturdy(level(),below,Direction.UP)
                    && level().getBlockState(above).getCollisionShape(level(),above).isEmpty();
        }
        @Override public void start(){
            if(approaching){
                approachUntil=level().getGameTime()+90;
                if(!getNavigation().moveTo(approachPath,.76))approachUntil=level().getGameTime();
                return;
            }
            beginDrink();
        }
        private void beginDrink(){
            approaching=false;approachPath=null;
            started=level().getGameTime(); getNavigation().stop();
            float yaw=(float)Math.toDegrees(Math.atan2(bank.getZ()+.5-getZ(),bank.getX()+.5-getX()))-90;
            setYRot(yaw);setYBodyRot(yaw);setYHeadRot(yaw);
            entityData.set(DRINK_START,started);
        }
        @Override public boolean canContinueToUse(){
            if(approaching) return bank!=null&&stand!=null&&level().getGameTime()<approachUntil
                    && !isInWaterOrBubble()&&!threatened()&&drinkable(bank)
                    && level().getFluidState(bank).isSource()&&dryBank(stand)
                    && (blockPosition().equals(stand) || (getNavigation().getPath()==approachPath&&!getNavigation().isDone()));
            return bank!=null && level().getGameTime()-started<40 && drinkable(bank) && safe()
                 && level().hasChunkAt(blockPosition().below())
                 && level().getBlockState(blockPosition().below()).is(Blocks.MOSS_BLOCK)
                 && Math.abs(bank.getY()-blockPosition().getY())<=1
                 && Math.abs(bank.getX()-blockPosition().getX())+Math.abs(bank.getZ()-blockPosition().getZ())==1;
        }
        @Override public void tick(){
            if(!(level() instanceof ServerLevel server))return;
            if(approaching){
                if(blockPosition().equals(stand)&&safe()&&dryBank(stand))beginDrink();
                return;
            }
            long age=level().getGameTime()-started;
            if(age==12||age==24){
                accent("drink",.36f);
                server.sendParticles(ParticleTypes.SPLASH,bank.getX()+.5,bank.getY()+.85,bank.getZ()+.5,2,.08,.02,.08,.01);
                server.sendParticles(ParticleTypes.END_ROD,bank.getX()+.5,bank.getY()+.9,bank.getZ()+.5,1,.10,.01,.10,.001);
            }
            if(age==31)accent("antler",.22f);
        }
        @Override public boolean requiresUpdateEveryTick(){return true;}
        @Override public void stop(){
            if(approaching&&getNavigation().getPath()==approachPath)getNavigation().stop();
            bank=null;stand=null;approachPath=null;approaching=false;entityData.set(DRINK_START,-1L);
        }
    }

    /** Optional flavor: the moss under the animal is never consumed or replaced. */
    private final class GrazeOnMoss extends Goal {
        private final MossGrazeWindow window=new MossGrazeWindow();
        private boolean interrupted;

        GrazeOnMoss() { setFlags(java.util.EnumSet.of(Flag.MOVE,Flag.LOOK)); }

        private boolean eligiblePatch() {
            BlockPos floor=blockPosition().below();
            if (!onGround() || isInWaterOrBubble() || !level().hasChunkAt(floor)
                    || !level().getBlockState(floor).is(Blocks.MOSS_BLOCK)) return false;
            // Survival and adventure observers may crouch to watch; creative and spectator do not interfere.
            return level().getNearestPlayer(getX(),getY(),getZ(),7,
                    e -> e instanceof Player p && p.isAlive() && !p.isCreative() && !p.isSpectator()
                            && !p.isCrouching() && hasLineOfSight(p))==null;
        }

        @Override public boolean canUse() {
            return window.takeProbe(level().getGameTime(),getId()) && eligiblePatch();
        }

        @Override public void start() {
            getNavigation().stop();
            interrupted=false;
            window.begin(level().getGameTime());
            entityData.set(GRAZING,true);
        }

        @Override public boolean canContinueToUse() {
            return !interrupted && window.active(level().getGameTime());
        }

        @Override public void tick() {
            if (window.dueCheck(level().getGameTime()) && !eligiblePatch()) interrupted=true;
        }

        @Override public boolean requiresUpdateEveryTick() { return true; }

        @Override public void stop() {
            window.stop();
            entityData.set(GRAZING,false);
        }
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "movement", 3, state -> {
            // Death must immediately interrupt an ordinary or triggered clip. Vanilla removes
            // the entity at death tick 20; zero blend gives the authored sixteen ticks room.
            RawAnimation reaction = RiftLifeAnimation.lifecycle(this);
            if (reaction != null) {
                state.getController().transitionLength(0);
                return state.setAndContinue(reaction);
            }
            state.getController().transitionLength(3);
            return state.setAndContinue(entityData.get(DRINK_START)>=0 ? DRINK : entityData.get(GRAZING) ? GRAZE : !onGround() ? LEAP : !state.isMoving() ? IDLE : getDeltaMovement().horizontalDistanceSqr() > .071 ? FLEE : WALK);
        }));
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return animations; }
}
