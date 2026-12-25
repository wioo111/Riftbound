package dev.riftstrata.wall;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.MagmaCube;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/** Horizontally committed encounter: hold the lane, telegraph, recover; never excavate. */
public final class WallOfFlesh extends Monster implements GeoEntity {
    private static final EntityDataAccessor<Integer> ACTION =
        SynchedEntityData.defineId(WallOfFlesh.class, EntityDataSerializers.INT);
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final EntityDataAccessor<Boolean> RAGE_CUE =
        SynchedEntityData.defineId(WallOfFlesh.class, EntityDataSerializers.BOOLEAN);
    private static final RawAnimation HURT=RawAnimation.begin().thenPlay("hurt");
    private static final RawAnimation MOVE = RawAnimation.begin().thenLoop("advance");
    private static final RawAnimation WARN = RawAnimation.begin().thenPlayAndHold("warn");
    private static final RawAnimation RAGE_WARN=RawAnimation.begin().thenPlayAndHold("warn_rage");
    private static final RawAnimation DOUBLE = RawAnimation.begin().thenPlayAndHold("double");
    private static final RawAnimation REST = RawAnimation.begin().thenPlayAndHold("recover");
    private static final RawAnimation FLEE = RawAnimation.begin().thenPlayAndHold("retreat");
    private static final RawAnimation DEAD = RawAnimation.begin().thenPlayAndHold("death");
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final ServerBossEvent bar = new ServerBossEvent(getDisplayName(), BossEvent.BossBarColor.RED,
        BossEvent.BossBarOverlay.PROGRESS);
    private WallRules.State rhythm = WallRules.initial();
    private Direction heading = Direction.SOUTH;
    private UUID owner;
    private Vec3 telegraph;
    private Player quarry;
    private int retreatAge;
    private boolean assistSpent;
    private UUID assistId; // transient: a cold reload never restores an assistant
    private long assistUntil;

    public WallOfFlesh(EntityType<? extends WallOfFlesh> type, Level level) {
        super(type, level);
        setNoGravity(true);
        setPersistenceRequired();
        xpReward = 45;
    }
    public static AttributeSupplier.Builder attributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 220).add(Attributes.ARMOR, 3)
            .add(Attributes.ATTACK_DAMAGE, 7).add(Attributes.FOLLOW_RANGE, WallRules.MAX_RANGE)
            .add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }
    public void commitLane(Direction lane, UUID player) {
        if (lane.getAxis().isHorizontal()) heading = lane;
        owner = player;
        faceLane();
    }
    private void faceLane() {
        setYRot(heading.toYRot()); setXRot(0); yBodyRot = getYRot(); setYHeadRot(getYRot());
    }
    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(ACTION, WallRules.Move.WALK.ordinal());
        entityData.define(RAGE_CUE,false);
    }
    @Override public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);bar.addPlayer(player);
    }
    @Override public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);bar.removePlayer(player);
    }
    @Override public boolean canChangeDimensions() {
        return allowsNativePortal(super.canChangeDimensions(), owner!=null, Level.NETHER.equals(level().dimension()));
    }
    static boolean allowsNativePortal(boolean vanillaAllows, boolean encounterOwned, boolean inNether) {
        return vanillaAllows && !(encounterOwned && inNether);
    }

    @Override public boolean isPushable() { return false; }
    @Override protected void doPush(net.minecraft.world.entity.Entity entity) {}

    static boolean chunksPresent(ServerLevel level, AABB aabb) {
        int x0 = ((int)Math.floor(aabb.minX)) >> 4, x1 = ((int)Math.floor(aabb.maxX)) >> 4;
        int z0 = ((int)Math.floor(aabb.minZ)) >> 4, z1 = ((int)Math.floor(aabb.maxZ)) >> 4;
        if (x1-x0 > 3 || z1-z0 > 3) return false;
        for (int x=x0;x<=x1;x++) for (int z=z0;z<=z1;z++)
            if (level.getChunkSource().getChunkNow(x,z)==null) return false;
        return true;
    }
    static boolean passage(ServerLevel level, AABB box) {
        return passage(level, box, null);
    }
    private static boolean passage(ServerLevel level, AABB box, net.minecraft.world.entity.Entity moving) {
        return box.minY > level.getMinBuildHeight()+2 && box.maxY < level.getMaxBuildHeight()-2
            && level.getWorldBorder().isWithinBounds(box) && chunksPresent(level,box) && level.noCollision(moving,box);
    }
    private boolean targetable(Player p) {
        return p!=null && p.level()==level() && p.isAlive() && !p.isCreative() && !p.isSpectator()
            && distanceToSqr(p)<WallRules.MAX_RANGE*WallRules.MAX_RANGE;
    }
    @Override protected void customServerAiStep() {
        if (!(level() instanceof ServerLevel server)) return;
        super.customServerAiStep();
        if (server.getDifficulty()==Difficulty.PEACEFUL) { leave(server);return; }
        faceLane();
        maintainAssist(server);
        bar.setProgress(getHealth()/getMaxHealth());
        setDeltaMovement(Vec3.ZERO);
        if (tickCount % 10 == 0 || !targetable(quarry)) {
            quarry = owner == null ? null : server.getPlayerByUUID(owner);
            if (owner==null && tickCount % 10==0) quarry = server.getNearestPlayer(this,WallRules.MAX_RANGE);
        }
        boolean near=targetable(quarry), rage=getHealth() <= getMaxHealth()*.5f;
        Vec3 direction=new Vec3(heading.getStepX(),0,heading.getStepZ());
        double speed=WallRules.advance(rhythm,rage);
        boolean canMove=passage(server,getBoundingBox().expandTowards(direction.scale(Math.max(speed,.20))),this);
        boolean inFront=near && quarry.position().subtract(position()).dot(direction)>1.7;
        var next=WallRules.step(rhythm,rage,canMove,near,inFront);
        if (next.next().mode()!=rhythm.mode()) {
            entityData.set(ACTION,next.next().mode().ordinal());
            entityData.set(RAGE_CUE,next.next().committedRage());
            if (next.next().mode()==WallRules.Move.WINDUP && inFront) {
                telegraph=bodySample(quarry);
                server.playSound(null,blockPosition(),WallContent.WARNING.get(),SoundSource.HOSTILE,1.0f,next.next().committedRage() ? 1.30f : 1.0f);
                signal(server,position().add(0,getBbHeight()*.82,0),telegraph,false);
            }
        }
        boolean enteringSecondWindup=next.next().mode()==WallRules.Move.SECOND_WINDUP
            && rhythm.mode()!=WallRules.Move.SECOND_WINDUP;
        rhythm=next.next();
        if (rhythm.mode()==WallRules.Move.RETREAT) {
            clearAssist(server);
            if (++retreatAge>=22) leave(server);
            return;
        }
        if (next.eyePulse()) shoot(server,false);
        // The lower ray shares the original locked aim. Show its own clipped lane after the upper pulse.
        if (enteringSecondWindup && telegraph!=null) {
            Vec3 lowMouth=position().add(0,getBbHeight()*.25,0);
            Vec3 marked=signal(server,lowMouth,telegraph,false);
            // Reuse the original warning for players with reduced particles.
            if (targetable(quarry) && marked.distanceToSqr(lowMouth)>1.0e-8)
                server.playSound(null,BlockPos.containing(lowMouth),WallContent.WARNING.get(),SoundSource.HOSTILE,.80f,.78f);
        }
        if (next.secondPulse()) {
            shoot(server,true);
            attemptAssist(server,quarry);
        }
        if (canMove && speed>0) move(MoverType.SELF,direction.scale(speed));
    }
    private Vec3 signal(ServerLevel level,Vec3 from,Vec3 target,boolean cast) {
        Vec3 step=target.subtract(from);
        if (step.lengthSqr()<.04) return from;
        Vec3 to=from.add(step.normalize().scale(WallRules.traceLength(step.length(),cast)));
        if (!chunksPresent(level,new AABB(from,to).inflate(.2))) return from;
        var obstruction=level.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,this));
        Vec3 end=obstruction.getType()==HitResult.Type.MISS ? to : obstruction.getLocation();
        var particle=cast ? ParticleTypes.FLAME : ParticleTypes.SMOKE;
        int points=cast ? 14 : 9;
        for (int i=1;i<=points;i++) {
            Vec3 point=from.lerp(end,i/(double)points);
            level.sendParticles(particle,point.x,point.y,point.z,1,.025,.025,.025,0);
        }
        return end;
    }
    private static Vec3 bodySample(Player player) {
        return player.getBoundingBox().getCenter().add(0,.23,0);
    }

    private void shoot(ServerLevel level,boolean lower) {
        if (telegraph==null || !targetable(quarry)) return;
        Vec3 from=position().add(0,getBbHeight()*(lower?.25:.82),0);
        Vec3 end=signal(level,from,telegraph,true), ray=end.subtract(from);
        if (ray.lengthSqr() > 1.0e-8)
            level.playSound(null,blockPosition(),WallContent.STRIKE.get(),SoundSource.HOSTILE,.8f,lower?.76f:1.04f);
        Vec3 body=bodySample(quarry);
        Vec3 offset=body.subtract(from);
        if (WallRules.pulseCanDamage(ray.x,ray.y,ray.z,offset.x,offset.y,offset.z,.79,
                () -> chunksPresent(level,new AABB(from,body).inflate(.2))
                    && level.clip(new ClipContext(from,body,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,this))
                        .getType()==HitResult.Type.MISS))
            quarry.hurt(damageSources().mobAttack(this),lower ? 5f : 7f);
    }
    @Override public boolean hurt(DamageSource source,float damage) {
        boolean hit=super.hurt(source,WallRules.coreExposed(rhythm) && source.getEntity() instanceof Player
            ? (float)(damage*WallRules.OPEN_CORE_MULTIPLIER) : damage);
        if(hit && !level().isClientSide && isAlive() && rhythm.mode()==WallRules.Move.WALK)
            triggerAnim("wall","hurt");
        return hit;
    }
    /** One real small vanilla Nether ally, after the first committed rage
     * double strike. Never searches or requests chunks beyond six local sites. */
    private void attemptAssist(ServerLevel level,Player player) {
        if (assistSpent || owner==null || !owner.equals(player==null?null:player.getUUID())
                || !targetable(player) || distanceToSqr(player)>16*16
                || !WallContent.ownsEncounter(level,getUUID())) return;
        assistSpent=true; // even obstruction or a Forge veto cannot cause repeated attempts
        var cube=new EphemeralAssist(level);
        cube.setSize(1,true); // no vanilla slime split at size 1
        var base=player.blockPosition();
        var left=heading.getCounterClockWise();
        for(int back:new int[]{0,2,4})for(int side:new int[]{-3,3}){
            BlockPos at=base.relative(heading.getOpposite(),back).relative(left,side);
            if(!level.getWorldBorder().isWithinBounds(at))continue;
            var chunk=level.getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4);
            if(chunk==null||level.isOutsideBuildHeight(at.below())||level.isOutsideBuildHeight(at.above()))continue;
            var floor=chunk.getBlockState(at.below());
            if(!(floor.is(Blocks.NETHERRACK)||floor.is(Blocks.BASALT)||floor.is(Blocks.BLACKSTONE))
                    ||!floor.isFaceSturdy(level,at.below(),Direction.UP)
                    ||!chunk.getBlockState(at).isAir()||!chunk.getBlockState(at.above()).isAir())continue;
            Vec3 place=Vec3.atBottomCenterOf(at);
            if(player.distanceToSqr(place)<6.25||player.distanceToSqr(place)>36||distanceToSqr(place)>18*18)continue;
            cube.moveTo(place.x,place.y,place.z,heading.toYRot(),0);
            // The bottom rests exactly on the verified solid floor. Keep the
            // lateral/top clearance margin, not a volume inside that support.
            AABB box=cube.getBoundingBox().inflate(.08,0,.08).expandTowards(0,.08,0);
            if(box.intersects(getBoundingBox())||!passage(level,box,cube)||level.containsAnyLiquid(box)
                    ||!chunksPresent(level,new AABB(cube.getEyePosition(),player.getEyePosition()).inflate(.1))
                    ||!cube.hasLineOfSight(player))continue;
            WallContent.markAssist(cube,getUUID(),owner);
            if(level.addFreshEntity(cube)){
                assistId=cube.getUUID();assistUntil=level.getGameTime()+160;
                cube.setTarget(player); // native AI and ordinary target events remain authoritative
                level.playSound(null,at,net.minecraft.sounds.SoundEvents.MAGMA_CUBE_SQUISH_SMALL,SoundSource.HOSTILE,.7f,.85f);
            }
            return; // one actual admission attempt, including a native event veto
        }
    }
    boolean keepsAssist(MagmaCube cube,UUID player) {
        return isAlive()&&rhythm.mode()!=WallRules.Move.RETREAT&&owner!=null&&owner.equals(player)
                &&cube.getUUID().equals(assistId)&&cube.getPersistentData().getUUID(WallContent.ASSIST_PARENT).equals(getUUID())
                &&cube.getPersistentData().getUUID(WallContent.ASSIST_PLAYER).equals(player)&&cube.distanceToSqr(this)<=24*24
                &&level() instanceof ServerLevel level&&level.isPositionEntityTicking(blockPosition())
                &&level.areEntitiesLoaded(new net.minecraft.world.level.ChunkPos(blockPosition()).toLong())
                &&level.getGameTime()<assistUntil&&cube.tickCount<160
                &&WallContent.ownsEncounter(level,getUUID())&&targetable(level.getPlayerByUUID(player));
    }
    /** Uses the unchanged vanilla entity type, attributes, packets, AI and renderer.
     * The server-only instance owns only this encounter's lifetime/contact guard;
     * its tagged vanilla disk form is rejected by WallContent.assistJoin. */
    private static final class EphemeralAssist extends MagmaCube {
        EphemeralAssist(ServerLevel level){super(EntityType.MAGMA_CUBE,level);}
        private WallOfFlesh validParent(){
            if(!(level() instanceof ServerLevel world)||world.getDifficulty()==Difficulty.PEACEFUL||!WallContent.isAssist(this))return null;
            var tag=getPersistentData();
            var found=world.getEntity(tag.getUUID(WallContent.ASSIST_PARENT));
            return found instanceof WallOfFlesh wall&&wall.keepsAssist(this,tag.getUUID(WallContent.ASSIST_PLAYER))?wall:null;
        }
        @Override public void tick(){
            if(validParent()==null){discard();return;}
            super.tick();
        }
        private boolean mayContact(LivingEntity victim){
            return victim instanceof Player&&validParent()!=null
                &&victim.getUUID().equals(getPersistentData().getUUID(WallContent.ASSIST_PLAYER));
        }
        @Override public void playerTouch(Player player){
            if(mayContact(player))super.playerTouch(player);
        }
        @Override protected void dealDamage(LivingEntity victim){
            if(mayContact(victim))super.dealDamage(victim);
        }
    }
    private void maintainAssist(ServerLevel level) {
        if(assistId==null)return;
        if(!(level.getEntity(assistId) instanceof MagmaCube cube)||!WallContent.isAssist(cube)){
            assistId=null;return; // absent helper is rejected if it later loads from disk
        }
        if(!cube.isAlive()||level.getGameTime()>=assistUntil||cube.tickCount>=160
                ||!keepsAssist(cube,owner))clearAssist(level);
    }
    void clearAssist(ServerLevel level) {
        UUID id=assistId;assistId=null;
        if(id!=null&&level.getEntity(id) instanceof MagmaCube cube&&WallContent.isAssist(cube)
                &&cube.getPersistentData().getUUID(WallContent.ASSIST_PARENT).equals(getUUID()))
            cube.discard();
    }
    private void leave(ServerLevel server) { clearAssist(server);discard(); }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);tag.putInt("WallHeading",heading.get2DDataValue());
        if(owner!=null)tag.putUUID("WallOwner",owner);
        if(assistSpent)tag.putBoolean("WallAssistSpent",true);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);heading=Direction.from2DDataValue(tag.getInt("WallHeading"));
        owner=tag.hasUUID("WallOwner") ? tag.getUUID("WallOwner") : null;
        assistSpent=tag.getBoolean("WallAssistSpent");assistId=null;assistUntil=0;
        rhythm=WallRules.initial(); telegraph=null; retreatAge=0; faceLane();
    }
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this,"wall",2,state->{
            if (isDeadOrDying()) return state.setAndContinue(DEAD);
            return state.setAndContinue(switch (WallRules.Move.values()[entityData.get(ACTION)]) {
                case WALK -> state.isMoving()?MOVE:IDLE;
                case WINDUP -> entityData.get(RAGE_CUE)?RAGE_WARN:WARN;
                case SECOND_WINDUP -> DOUBLE;
                case RECOVER -> REST;
                case RETREAT -> FLEE;
            });
        }).triggerableAnim("hurt",HURT));
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache(){return cache;}
}
