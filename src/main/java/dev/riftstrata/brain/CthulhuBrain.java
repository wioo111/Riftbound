package dev.riftstrata.brain;

import dev.riftstrata.combat.RayFlight;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.UUID;

public final class CthulhuBrain extends Monster implements GeoEntity, dev.riftstrata.Arrival.Summoned {
    private int entrance;
    @Override public void handleEntityEvent(byte event) {
        if (event == dev.riftstrata.Arrival.FLASH) dev.riftstrata.Riftstrata.ENTER_BRAIN.show(this);
        else if (event == dev.riftstrata.Arrival.PREPARE) dev.riftstrata.Arrival.conceal(this);
        else super.handleEntityEvent(event);
    }

    @Override public void beginArrival() { entrance=dev.riftstrata.Arrival.prepare(this); }

    public static final int SHIELDED=0, OPENING=1, EXPOSED=2, WINDUP=3, LUNGE=4, RECOVER=5;
    private static final EntityDataAccessor<Integer> ACTION=SynchedEntityData.defineId(CthulhuBrain.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> ECHO_X=SynchedEntityData.defineId(CthulhuBrain.class,EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> ECHO_Z=SynchedEntityData.defineId(CthulhuBrain.class,EntityDataSerializers.FLOAT);
    private final ServerBossEvent bar=new ServerBossEvent(getDisplayName(),BossEvent.BossBarColor.RED,BossEvent.BossBarOverlay.PROGRESS);
    private final AnimatableInstanceCache cache=GeckoLibUtil.createInstanceCache(this);
    private GuardRoster roster;
    private final BlockPos[] lastSeen=new BlockPos[20];
    private final int[] missing=new int[20];
    private int age, idle, cursor, search;
    private boolean opened, struck;
    private Vec3 locked, destination;

    public CthulhuBrain(EntityType<? extends CthulhuBrain> type,Level level) {
        super(type,level);
        setNoGravity(true);
        setPersistenceRequired();
        xpReward=65;
    }
    public static AttributeSupplier.Builder attributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH,148).add(Attributes.ARMOR,2)
            .add(Attributes.ATTACK_DAMAGE,6).add(Attributes.FOLLOW_RANGE,30).add(Attributes.KNOCKBACK_RESISTANCE,.65);
    }
    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(ACTION,SHIELDED);
        entityData.define(ECHO_X,0f);
        entityData.define(ECHO_Z,0f);
    }
    public int action() { return entityData.get(ACTION); }
    public float echoX() { return entityData.get(ECHO_X); }
    public float echoZ() { return entityData.get(ECHO_Z); }
    private void state(int action) { age=0; entityData.set(ACTION,action); }
    @Override protected void registerGoals() {}
    @Override public boolean removeWhenFarAway(double d) { return false; }
    @Override public void startSeenByPlayer(ServerPlayer p) { super.startSeenByPlayer(p); bar.addPlayer(p); }
    @Override public void stopSeenByPlayer(ServerPlayer p) { super.stopSeenByPlayer(p); bar.removePlayer(p); }
    @Override public boolean hurt(DamageSource source,float amount) {
        if (!level().isClientSide && (!opened || action()==OPENING) && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY))
            return false;
        return super.hurt(source,amount);
    }
    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel world) || !isAlive())return;
        setDeltaMovement(Vec3.ZERO);
        if (entrance!=0) {
            entrance=dev.riftstrata.Riftstrata.ENTER_BRAIN.advance(this,entrance);
            return;
        }
        ++age;
        if (roster==null) roster=new GuardRoster(world.getDifficulty()==Difficulty.HARD?20:world.getDifficulty()==Difficulty.EASY?12:16);
        bar.setProgress(opened ? getHealth()/getMaxHealth(): (float)roster.remaining()/roster.size());
        if (world.getDifficulty()==Difficulty.PEACEFUL) { clearGuards(world); discard(); return; }
        if (tickCount%10==1||getTarget()==null&&idle==0) setTarget(world.getNearestPlayer(getX(),getY(),getZ(),30,true));
        if (!(getTarget() instanceof Player p)||!p.isAlive()||p.isCreative()||p.isSpectator()||distanceToSqr(p)>900) {
            if (++idle>=200) { clearGuards(world); discard(); }
            if (opened && action()!=OPENING && action()!=EXPOSED) state(EXPOSED);
            return;
        }
        idle=0;
        Vec3 toward=p.getBoundingBox().getCenter().subtract(getBoundingBox().getCenter());
        CthulhuBrain.face(this,toward);
        switch(action()){
            case SHIELDED -> {
                maintainGuard(world,p);
                if (roster.clear()){
                    opened=true;
                    state(OPENING);
                    playSound(SoundEvents.ELDER_GUARDIAN_CURSE,1,.8f);
                } else if (age<30||toward.lengthSqr()>36) RayFlight.move(this,RayFlight.limit(toward,.065));
                // Phase one only repositions through collision; it cannot leave its roster behind.
            }
            case OPENING -> { if (age>=26) state(EXPOSED); }
            case EXPOSED -> {
                if (toward.lengthSqr()>13) RayFlight.move(this,RayFlight.limit(toward,.13));
                if (age>=36 && toward.lengthSqr()<196) {
                    destination=chooseDestination(world,p);
                    locked=p.getBoundingBox().getCenter();
                    Vec3 center=p.position().subtract(position());
                    entityData.set(ECHO_X,(float)center.x);
                    entityData.set(ECHO_Z,(float)center.z);
                    state(WINDUP);
                    playSound(SoundEvents.ENDERMAN_STARE,.8f,1.2f);
                    if (destination!=null) world.sendParticles(ParticleTypes.REVERSE_PORTAL,destination.x,destination.y+.7,destination.z,18,.3,.35,.3,.02);
                }
            }
            case WINDUP -> {
                if (age==8||age==16) world.sendParticles(ParticleTypes.CRIMSON_SPORE,getX(),getY()+.8,getZ(),12,.5,.3,.5,.02);
                if (age>=24) {
                    if (destination!=null && legal(world,p,destination)){
                        teleportTo(destination.x,destination.y,destination.z);
                        playSound(SoundEvents.ENDERMAN_TELEPORT,.9f,.72f);
                    }
                    state(LUNGE);
                    struck=false;
                }
            }
            case LUNGE -> {
                if (locked!=null) {
                    var box=getBoundingBox();
                    var change=RayFlight.move(this,RayFlight.limit(locked.subtract(box.getCenter()),.38));
                    if (!struck && RayFlight.strike(this,p,box,change,6))struck=true;
                }
                if (age>=12) state(RECOVER);
            }
            case RECOVER -> { if (age>=24) state(EXPOSED); }
            default -> state(opened?EXPOSED:SHIELDED);
        }
    }
    private Vec3 chooseDestination(ServerLevel world,Player p) {
        double phase=(search++%8)*Math.PI/4;
        for (int i=0;i<8;i++) {
            double a=phase+i*Math.PI/4;
            for (double y:new double[]{.4,1.1,-.4}) {
                Vec3 pos=p.position().add(4.9*Math.cos(a),y,4.9*Math.sin(a));
                if (legal(world,p,pos))return pos;
            }
        }
        return null;
    }
    static void face(Mob mob,Vec3 vector) {
        if (vector.horizontalDistanceSqr()<1e-7) return;
        float yaw=(float)(Math.atan2(vector.z,vector.x)*180/Math.PI)-90;
        mob.setYRot(yaw); mob.setYHeadRot(yaw); mob.setYBodyRot(yaw);
    }
    static boolean loaded(ServerLevel w,net.minecraft.world.phys.AABB box) {
        return w.hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),
            BlockPos.containing(box.maxX,box.maxY,box.maxZ));
    }
    private boolean legal(ServerLevel w,Player p,Vec3 pos) {
        var box=getBoundingBox().move(pos.subtract(position()));
        return loaded(w,box) && w.getWorldBorder().isWithinBounds(box) && w.noCollision(this,box)
            && !w.containsAnyLiquid(box) && !box.inflate(.3).intersects(p.getBoundingBox())
            && Math.abs(pos.y-p.getY())<=1.5
            && w.clip(new net.minecraft.world.level.ClipContext(box.getCenter(),p.getEyePosition(),
                net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,this)).getType()
                ==net.minecraft.world.phys.HitResult.Type.MISS;
    }
    private void maintainGuard(ServerLevel w,Player p) {
        int slot=cursor++%roster.size();
        if (roster.defeated(slot))return;
        UUID existing=roster.id(slot);
        if (existing!=null) {
            if (w.getEntity(existing) instanceof BrainGuard) { missing[slot]=0; return; }
            // Unloaded guards retain their identity; only a loaded, repeatedly checked absence can be replaced.
            if (lastSeen[slot]==null||!w.isPositionEntityTicking(lastSeen[slot])){ missing[slot]=0; return; }
            if (++missing[slot]<6) return;
            roster.releaseMissing(slot,existing);
            missing[slot]=0;
        }
        var guard=BrainContent.GUARD.get().create(w);
        if (guard==null) return;
        for (int i=0;i<12;i++) {
            double angle=(slot*11+i*5)*Math.PI/12;
            double radius=i<8?1.8:2.7;
            Vec3 pos=position().add(radius*Math.cos(angle),.15+(slot%3)*.45,radius*Math.sin(angle));
            guard.moveTo(pos.x,pos.y,pos.z,getYRot(),0);
            var box=guard.getBoundingBox();
            if (!loaded(w,box)||!w.getWorldBorder().isWithinBounds(box)||!w.noCollision(guard,box)
                ||w.containsAnyLiquid(box)||box.intersects(p.getBoundingBox()))continue;
            guard.bind(getUUID(),slot,blockPosition());
            if (w.addFreshEntity(guard)){
                roster.reserve(slot,guard.getUUID());
                lastSeen[slot]=guard.blockPosition();
                break;
            }
        }
    }
    boolean owns(BrainGuard guard) { return roster!=null && roster.owns(guard.slot(),guard.getUUID())&& !opened; }
    void sight(BrainGuard guard) { if (owns(guard))lastSeen[guard.slot()]=guard.blockPosition(); }
    void defeated(BrainGuard guard,DamageSource source) {
        if (roster!=null && roster.defeat(guard.slot(),guard.getUUID())) {
            if (isAlive() && !opened)
                dev.riftstrata.world.crafts.CraftCollections.recordContribution(this,source);
            playSound(SoundEvents.AMETHYST_BLOCK_HIT,.6f,1.3f);
        }
    }
    private void clearGuards(ServerLevel world) {
        if (roster==null) return;
        for (int i=0;i<roster.size();i++)
            if (roster.id(i)!=null && world.getEntity(roster.id(i))instanceof BrainGuard g) g.discard();
    }
    @Override public void die(DamageSource source) {
        boolean firstDeath = !dead;
        super.die(source);
        if (!firstDeath || !dead) return;
        if (level() instanceof ServerLevel w) clearGuards(w);
        bar.removeAllPlayers();
    }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("BrainOpened",opened);
        tag.putInt("BrainOpeningRemaining",action()==OPENING?Math.max(1,26-age):0);
        if (roster==null) return;
        tag.putInt("BrainGuardCount",roster.size());
        tag.putInt("BrainClearMask",roster.mask());
        for (int i=0;i<roster.size();i++) if (roster.id(i)!=null) {
            tag.putUUID("BrainGuard"+i,roster.id(i));
            if(lastSeen[i]!=null) tag.putLong("BrainLast"+i,lastSeen[i].asLong());
        }
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        int count=tag.getInt("BrainGuardCount");
        if (count>=12&&count<=20) {
            roster=new GuardRoster(count);
            roster.restoreMask(tag.getInt("BrainClearMask"));
            for(int i=0;i<count;i++) if(!roster.defeated(i)&&tag.hasUUID("BrainGuard"+i)){
                roster.reserve(i,tag.getUUID("BrainGuard"+i));
                if(tag.contains("BrainLast"+i))lastSeen[i]=BlockPos.of(tag.getLong("BrainLast"+i));
            }
        }
        opened=tag.getBoolean("BrainOpened") && roster!=null && roster.clear();
        int remaining=tag.getInt("BrainOpeningRemaining");
        state(opened?(remaining>0?OPENING:EXPOSED):SHIELDED);
        if(action()==OPENING) age=26-Math.min(remaining,26);
        // Never replay a pending attack on reload.
        locked=null;
        destination=null;
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this,"brain",0,s->s.setAndContinue(switch(action()){
            case OPENING -> RawAnimation.begin().thenPlay("brain.open");
            case WINDUP -> RawAnimation.begin().thenPlay("brain.windup");
            case LUNGE -> RawAnimation.begin().thenPlay("brain.lunge");
            case RECOVER -> RawAnimation.begin().thenPlay("brain.recover");
            case EXPOSED -> RawAnimation.begin().thenLoop("brain.exposed");
            default -> RawAnimation.begin().thenLoop("brain.idle");
        })));
        controllers.add(dev.riftstrata.Riftstrata.ENTER_BRAIN.controller(this));
    }
}
