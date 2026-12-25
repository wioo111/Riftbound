package dev.riftstrata.world.wildlife;

import java.util.EnumSet;
import java.util.Optional;
import dev.riftstrata.world.underground.CragBurrower;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import java.util.function.BiConsumer;
import dev.riftstrata.world.stealth.InvestigateSoundGoal;
import dev.riftstrata.world.stealth.SoundMemory;
import dev.riftstrata.world.stealth.LoadedDynamicListener;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.DynamicGameEventListener;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.core.animation.RawAnimation;

public final class SilentMiner extends WildMonster {
    private static final RawAnimation DIG = RawAnimation.begin().thenLoop("dig");
    private static final RawAnimation WAIT = RawAnimation.begin().thenLoop("idle");
    private final SoundMemory memory = new SoundMemory(this, SoundMemory.Category.STEP, SoundMemory.Category.ACTION,
            SoundMemory.Category.IMPACT, SoundMemory.Category.BELL);
    private final LoadedDynamicListener<SoundMemory> ears = new LoadedDynamicListener<>(memory);
    private InvestigateSoundGoal investigate;
    private int visibleTarget = Integer.MIN_VALUE;
    private Vec3 lastVisiblePosition;
    private BlockPos pursuitOrigin;
    private BlockPos workStand, activeWall;
    private Direction workFacing;
    private Vec3 vibration;
    private long disturbedUntil;
    private int nextProbe;
    // One transient native entity-data value, updated only when actual work begins or stops.
    // Both the authoritative contact and client sampling share this exact game-time origin.
    private static final int WORK_PERIOD=28, WORK_IMPACT=12;
    private static final net.minecraft.network.syncher.EntityDataAccessor<Long> DIG_START =
            net.minecraft.network.syncher.SynchedEntityData.defineId(SilentMiner.class,
                    net.minecraft.network.syncher.EntityDataSerializers.LONG);

    // Actual contacted wall and face; transient, dirty only on first impact/stop.
    private static final net.minecraft.network.syncher.EntityDataAccessor<Optional<BlockPos>> SCRATCH_WALL =
            net.minecraft.network.syncher.SynchedEntityData.defineId(SilentMiner.class,
                    net.minecraft.network.syncher.EntityDataSerializers.OPTIONAL_BLOCK_POS);
    private static final net.minecraft.network.syncher.EntityDataAccessor<Byte> SCRATCH_FACE =
            net.minecraft.network.syncher.SynchedEntityData.defineId(SilentMiner.class,
                    net.minecraft.network.syncher.EntityDataSerializers.BYTE);

    public SilentMiner(EntityType<? extends Monster> type, Level level) { super(type, level); addSoundGoals(); }
    @Override public net.minecraft.world.entity.MobType getMobType() { return net.minecraft.world.entity.MobType.UNDEAD; }
    static AttributeSupplier.Builder attributes() { return basic(24, .24, 6, 10); }

    @Override protected void defineSynchedData() { super.defineSynchedData(); entityData.define(DIG_START, -1L);
        entityData.define(SCRATCH_WALL,Optional.empty());entityData.define(SCRATCH_FACE,(byte)0);
    }
    boolean digging() { return entityData.get(DIG_START)>=0; }

    Optional<BlockPos> scratchWall(){return digging()&&!isDeadOrDying()?entityData.get(SCRATCH_WALL):Optional.empty();}
    Direction scratchFace(){return Direction.from3DDataValue(entityData.get(SCRATCH_FACE));}

    /** The first-trail cue may describe only a genuine loaded working wall, never replay a pick sound. */
    public Optional<BlockPos> workingWall(){
        return !level().isClientSide && digging() && activeWall!=null && wallReachable(activeWall,workFacing)
                ?Optional.of(activeWall):Optional.empty();
    }

    private boolean solidBarren(BlockPos pos,Direction side){
        if(!(level() instanceof ServerLevel server)||!server.hasChunkAt(pos))return false;
        BlockState rock=server.getBlockState(pos);
        return barrenRock(rock) && rock.isFaceSturdy(server,pos,side);
    }
    static boolean barrenRock(BlockState rock){
        return rock.is(BlockTags.BASE_STONE_OVERWORLD)||rock.is(Blocks.COBBLESTONE)||rock.is(Blocks.COBBLED_DEEPSLATE)
                ||rock.is(Blocks.STONE_BRICKS)||rock.is(Blocks.CRACKED_STONE_BRICKS)||rock.is(Blocks.MOSSY_STONE_BRICKS)
                ||rock.is(Blocks.DEEPSLATE_BRICKS)||rock.is(Blocks.CRACKED_DEEPSLATE_BRICKS);
    }

    private Vec3 impactPoint(BlockPos wall,Direction facing){
        return Vec3.atCenterOf(wall).subtract(Vec3.atLowerCornerOf(facing.getNormal()).scale(.501));
    }

    private boolean wallReachable(BlockPos wall,Direction facing){
        if(wall==null||facing==null||!solidBarren(wall,facing.getOpposite()))return false;
        Vec3 impact=impactPoint(wall,facing);
        double distance=impact.subtract(position()).horizontalDistanceSqr();
        if(getEyePosition().distanceToSqr(impact)>3.25 || distance<.10 || distance>.64)return false;
        BlockHitResult hit=level().clip(new ClipContext(getEyePosition(),
                Vec3.atCenterOf(wall),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,this));
        return hit.getType()==HitResult.Type.BLOCK&&hit.getBlockPos().equals(wall)&&hit.getDirection()==facing.getOpposite();
    }

    private boolean chooseWall(){
        for(Direction facing:Direction.Plane.HORIZONTAL){
            BlockPos wall=blockPosition().relative(facing).above();
            if(wallReachable(wall,facing)){
                workStand=blockPosition();activeWall=wall;workFacing=facing;return true;
            }
        }
        return false;
    }

    private Player nearbyObserver(){
        return level().getNearestPlayer(getX(),getY(),getZ(),5,
                e->e instanceof Player p&&validPlayer(p)&&hasLineOfSight(p));
    }

    private void holdFacing(){
        if(workFacing==null)return;
        Vec3 toward=impactPoint(activeWall,workFacing).subtract(position());
        float yaw=(float)Math.toDegrees(Math.atan2(toward.z,toward.x))-90;
        setYRot(yaw);setYBodyRot(yaw);setYHeadRot(yaw);
    }
    @Override RawAnimation resting() { return digging() ? DIG : WAIT; }

    @Override public void tick(){
        super.tick();
        if(level() instanceof ServerLevel server){
            if(ears!=null)ears.refresh(server);
        }
    }
    @Override public void updateDynamicGameEventListener(BiConsumer<DynamicGameEventListener<?>, ServerLevel> change) {
        if (ears != null && level() instanceof ServerLevel server) change.accept(ears, server);
    }

    @Override protected void registerGoals() {
        super.registerGoals();
        // Mob construction calls this before instance fields are initialized. Install after construction.
        commonGoals(false);
        addMelee();
    }

    void addSoundGoals() {
        investigate = new InvestigateSoundGoal(this, memory, .96, phase -> {
            if (phase == InvestigateSoundGoal.Phase.LISTEN) {
                cue("alert", .58F);
                triggerAnim("body", "listen");
            }
        });
        goalSelector.addGoal(3, investigate);
        goalSelector.addGoal(6, new MiningGoal());
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if ((tickCount + getId()) % 5 != 0) return;
        if(level() instanceof ServerLevel server && (tickCount+getId())%10==0){
            vibration=null;
            var diggers=new java.util.ArrayList<CragBurrower>(4);
            server.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(CragBurrower.class),
                    getBoundingBox().inflate(8,3,8),CragBurrower::hasCurrentDiggingSignal,diggers,4);
            for(CragBurrower bug:diggers){
                Optional<Vec3> source=bug.diggingSurfaceSignal();
                if(source.isPresent()&&dev.riftstrata.world.underground.GroundVibration.connected(server,position(),source.get(),8)){
                    vibration=source.get();disturbedUntil=server.getGameTime()+20;break;
                }
            }
        }
        LivingEntity target = getTarget();
        if (target != null) {
            if (!target.isAlive() || target.level()!=level() || target instanceof Player p && !validPlayer(p)
                    || distanceToSqr(target) > 100 || !hasLineOfSight(target)) {
                if (visibleTarget == target.getId()) loseSight();
                else clearSight();
                setTarget(null);
                getNavigation().stop();
            } else {
                see(target);
            }
            return;
        }
        if (lastVisiblePosition != null) loseSight();
        // Hearing never targets the emitter. Even an unrelated player must be physically close and seen.
        Player near = level().getNearestPlayer(getX(), getY(), getZ(), 3.2,
                entity -> entity instanceof Player p && validPlayer(p) && !p.isCrouching() && hasLineOfSight(p));
        if (near != null) {
            setTarget(near);
            if (getTarget() == near) see(near);
        }
    }

    private void see(LivingEntity target) {
        if (visibleTarget != target.getId()) pursuitOrigin = blockPosition();
        visibleTarget = target.getId();
        lastVisiblePosition = target.position();
    }

    private void loseSight() {
        if (lastVisiblePosition != null) investigate.rememberVisualLoss(lastVisiblePosition, pursuitOrigin);
        clearSight();
    }

    private void clearSight() {
        visibleTarget = Integer.MIN_VALUE;
        lastVisiblePosition = null;
        pursuitOrigin = null;
    }

    private final class MiningGoal extends Goal {
        private long started;
        private boolean returning;
        private boolean settling;
        private Path pendingRoute;
        MiningGoal() { setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK)); }
        private boolean calm(){return getTarget()==null&&onGround()&&!isInWaterOrBubble()
                && hurtTime==0&&level().getGameTime()>=disturbedUntil&&nearbyObserver()==null;}
        private BlockPos savedWall(){return workStand==null||workFacing==null?null:workStand.relative(workFacing).above();}
        private boolean atSavedWall(){BlockPos wall=savedWall();return wall!=null&&wallReachable(wall,workFacing);}
        private boolean canSettle(){
            if(!(level() instanceof ServerLevel server)||workStand==null||workFacing==null||!onGround()
                    ||!solidBarren(savedWall(),workFacing.getOpposite()))return false;
            Vec3 center=Vec3.atBottomCenterOf(workStand),delta=center.subtract(position());
            double horizontal=delta.horizontalDistanceSqr();
            if(Math.abs(delta.y)>.125||horizontal>1.21||horizontal<.0025)return false;
            // Only a same-height, short final step. Every column under the real
            // swept body must be loaded, dry, supported and clear of collision.
            var swept=getBoundingBox().expandTowards(delta.x,0,delta.z);
            int minX=(int)Math.floor(swept.minX+1e-6),maxX=(int)Math.floor(swept.maxX-1e-6);
            int minZ=(int)Math.floor(swept.minZ+1e-6),maxZ=(int)Math.floor(swept.maxZ-1e-6);
            for(int x=minX;x<=maxX;x++)for(int z=minZ;z<=maxZ;z++){
                var p=new BlockPos(x,workStand.getY(),z);
                if(!server.hasChunkAt(p)||!server.getWorldBorder().isWithinBounds(p)
                        ||server.isOutsideBuildHeight(p.below())||server.isOutsideBuildHeight(p.above())
                        ||!server.getFluidState(p).isEmpty()||!server.getFluidState(p.above()).isEmpty())return false;
                var support=server.getBlockState(p.below());
                if(!support.getFluidState().isEmpty()||!support.isFaceSturdy(server,p.below(),Direction.UP))return false;
            }
            return server.noCollision(SilentMiner.this,swept);
        }
        private void steerCenter(){
            if(!canSettle()||atSavedWall()){
                getMoveControl().setWantedPosition(getX(),getY(),getZ(),0);return;
            }
            Vec3 c=Vec3.atBottomCenterOf(workStand);
            getMoveControl().setWantedPosition(c.x,c.y,c.z,.72);
        }
        @Override public boolean canUse() {
            if(tickCount<nextProbe||!calm())return false;
            nextProbe=tickCount+14;
            returning=false;settling=false;pendingRoute=null;
            if(workStand!=null&&workFacing!=null&&workStand.distSqr(blockPosition())<=64
                    &&level().hasChunkAt(workStand)&&solidBarren(savedWall(),workFacing.getOpposite())){
                if(atSavedWall()){activeWall=savedWall();return true;}
                if(canSettle()){returning=true;settling=true;return true;}
                var route=getNavigation().createPath(workStand,0);
                if(route!=null&&route.canReach()){
                    pendingRoute=route;returning=true;return true;
                }
                workStand=null;workFacing=null;
            }
            if(chooseWall())return true;
            // Only inspect a cardinal six-block local ray around the current mine floor.
            BlockPos feet=blockPosition();
            for(int step=1;step<=6;step++)for(Direction facing:Direction.Plane.HORIZONTAL){
                BlockPos stand=feet.relative(facing,step),wall=stand.relative(facing).above();
                if(!level().hasChunkAt(stand)||!level().getBlockState(stand).isAir()
                        ||!level().getBlockState(stand.above()).isAir()
                        ||!level().getBlockState(stand.below()).isFaceSturdy(level(),stand.below(),Direction.UP)
                        ||!solidBarren(wall,facing.getOpposite()))continue;
                var route=getNavigation().createPath(stand,0);
                if(route==null||!route.canReach())continue;
                workStand=stand;workFacing=facing;pendingRoute=route;returning=true;return true;
            }
            nextProbe=tickCount+80;return false;
        }
        @Override public boolean canContinueToUse(){
            if(!calm())return false;
            if(!returning)return digging()&&wallReachable(activeWall,workFacing);
            if(workStand==null||workFacing==null)return false;
            long age=level().getGameTime()-started;
            if(settling)return age<32&&!atSavedWall()&&canSettle();
            if(!getNavigation().isDone()&&age<120)return true;
            return !atSavedWall()&&canSettle();
        }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() {
            if(returning){
                started=level().getGameTime();
                if(settling){getNavigation().stop();steerCenter();return;}
                var route=pendingRoute;pendingRoute=null;
                if(route==null||!getNavigation().moveTo(route,.72)){
                    getNavigation().stop();returning=false;settling=false;workStand=null;workFacing=null;
                    nextProbe=tickCount+80;
                }
                return;
            }
            getNavigation().stop();holdFacing();started=level().getGameTime();
            entityData.set(DIG_START,started);
        }
        @Override public void tick() {
            if(returning){
                if(!settling&&(getNavigation().isDone()||level().getGameTime()-started>=120)
                        &&!atSavedWall()&&canSettle()){
                    settling=true;started=level().getGameTime();getNavigation().stop();
                }
                if(settling)steerCenter();
                return;
            }
            if(!calm() || !wallReachable(activeWall,workFacing)){
                stop();return;
            }
            holdFacing();
            if((level().getGameTime()-started)%WORK_PERIOD!=WORK_IMPACT || !(level() instanceof ServerLevel server))return;
            Vec3 point=impactPoint(activeWall,workFacing);
            // A visual scrape is owned solely by the actual accepted contact, never a predicted wall.
            if(entityData.get(SCRATCH_WALL).isEmpty()){
                entityData.set(SCRATCH_FACE,(byte)workFacing.getOpposite().get3DDataValue());
                entityData.set(SCRATCH_WALL,Optional.of(activeWall.immutable()));
            }
            // Only one real accepted contact creates the spatial sound and short ash/stone particles.
            server.playSound(null,point.x,point.y,point.z,creatureSound("action"),getSoundSource(),.48F,.93F+getRandom().nextFloat()*.14F);
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,server.getBlockState(activeWall)),
                    point.x,point.y,point.z,3,.055,.1,.055,.015);
            server.sendParticles(ParticleTypes.ASH,point.x,point.y-.12,point.z,1,.02,.035,.02,.001);
        }
        @Override public void stop() {
            entityData.set(DIG_START,-1L);entityData.set(SCRATCH_WALL,Optional.empty());activeWall=null;pendingRoute=null;
            long age=level().getGameTime()-started;
            boolean failedReturn=returning&&calm()&&workStand!=null&&!atSavedWall()
                    &&(settling?(age>=32||!canSettle()):((getNavigation().isDone()||age>=120)&&!canSettle()));
            if(returning)getNavigation().stop();
            if(settling)getMoveControl().setWantedPosition(getX(),getY(),getZ(),0);
            if(failedReturn){workStand=null;workFacing=null;nextProbe=Math.max(nextProbe,tickCount+14);}
            returning=false;settling=false;
            Player p=nearbyObserver();
            if(p!=null)getLookControl().setLookAt(p,35,30);
            else if(vibration!=null)getLookControl().setLookAt(vibration.x,vibration.y,vibration.z,35,25);
        }
    }

    @Override public void registerControllers(software.bernie.geckolib.core.animation.AnimatableManager.ControllerRegistrar c){
        var controller=new software.bernie.geckolib.core.animation.AnimationController<WildMonster>(this,"body",3,state->{
            RawAnimation death=deathAnimation();
            if(death!=null){state.getController().transitionLength(0);return state.setAndContinue(death);}
            if(digging()){
                state.getController().transitionLength(0);
                return state.setAndContinue(DIG);
            }
            state.getController().transitionLength(3);
            if(state.getController().isPlayingTriggeredAnimation())return software.bernie.geckolib.core.object.PlayState.CONTINUE;
            return state.setAndContinue(movementAnimation(state.isMoving()));
        }){
            @Override protected double adjustTick(double tick){
                // Keep Gecko's own transition/reset bookkeeping for every animation.
                double ordinary=super.adjustTick(tick);
                long origin=entityData.get(DIG_START);
                if(origin<0 || isDeadOrDying() || !level().isClientSide
                        || !DIG.equals(getCurrentRawAnimation())
                        || getAnimationState()!=software.bernie.geckolib.core.animation.AnimationController.State.RUNNING)
                    return ordinary;
                // Gecko 4.8.6 passes the entity age plus frame-time fraction to its
                // controller. Replace only the running dig clip's age, not the
                // animation resource or any other clip's clock. Modulo keeps it
                // strictly within the native 28-tick loop, including after reload.
                long elapsed=level().getGameTime()-origin;
                if(elapsed<0)return 0;
                return (elapsed%WORK_PERIOD)+(tick-Math.floor(tick));
            }
        }.receiveTriggeredAnimations();
        for(String name:new String[]{"attack","hurt","listen","action"})
            controller.triggerableAnim(name,RawAnimation.begin().thenPlay(name));
        c.add(controller);
    }
}
