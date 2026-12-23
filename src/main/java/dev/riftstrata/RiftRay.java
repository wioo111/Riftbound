package dev.riftstrata;

import dev.riftstrata.combat.*;
import net.minecraft.network.syncher.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.damagesource.DamageSource;
import java.util.*;
import net.minecraft.server.level.*;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

public class RiftRay extends Monster implements GeoEntity, dev.riftstrata.Arrival.Summoned {
    private int entrance;
    private Vec3 breach;

    @Override public void handleEntityEvent(byte event) {
        if (event == dev.riftstrata.Arrival.FLASH) dev.riftstrata.Riftstrata.ENTER_RAY.show(this);
        else if (event == dev.riftstrata.Arrival.PREPARE) dev.riftstrata.Arrival.conceal(this);
        else super.handleEntityEvent(event);
    }

    @Override public void beginArrival() { entrance=dev.riftstrata.Arrival.prepare(this); }

    private static final EntityDataAccessor<String> ACTION=field(EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> AGE=field(EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> SEGMENT=field(EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> SECOND=field(EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Vector3f> LOCK=field(EntityDataSerializers.VECTOR3);
    private static <T> EntityDataAccessor<T> field(EntityDataSerializer<T> type) {
        return SynchedEntityData.defineId(RiftRay.class,type);
    }
    private static final EntityDataAccessor<Float> COURSE=field(EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> OPENED=field(EntityDataSerializers.INT);
    public float course() { return entityData.get(COURSE); }
    public void course(float v) { entityData.set(COURSE,v); }
    public int opened() { return entityData.get(OPENED); }
    public void opened(int mask) { entityData.set(OPENED,mask); }
    private final ServerBossEvent bar=new ServerBossEvent(getDisplayName(),BossEvent.BossBarColor.BLUE,BossEvent.BossBarOverlay.PROGRESS);
    private final Set<UUID> pups=new HashSet<>();
    private final RayEncounter fight=new RayEncounter();
    private final AnimatableInstanceCache cache=GeckoLibUtil.createInstanceCache(this);

    public RiftRay(EntityType<? extends RiftRay> type,Level level) {
        super(type,level);
        setNoGravity(true);
        setPersistenceRequired();
        xpReward=50;
    }

    static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH,180).add(Attributes.ARMOR,4)
            .add(Attributes.FOLLOW_RANGE,40).add(Attributes.KNOCKBACK_RESISTANCE,1);
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(ACTION,RayAction.CRUISE.clip);
        entityData.define(AGE,0);
        entityData.define(COURSE,0f);
        entityData.define(OPENED,0);
        entityData.define(SEGMENT,0);
        entityData.define(SECOND,false);
        entityData.define(LOCK,new Vector3f());
    }

    public RayAction action() { return RayAction.from(entityData.get(ACTION)); }
    public int age() { return entityData.get(AGE); }
    public int segment() { return entityData.get(SEGMENT); }
    public boolean second() { return entityData.get(SECOND); }
    public Vec3 lock() { return new Vec3(entityData.get(LOCK)); }
    public void lock(Vec3 pos) { entityData.set(LOCK,pos.toVector3f()); }
    public void segment(int n) { entityData.set(SEGMENT,n); }
    public void phase(boolean value) { entityData.set(SECOND,value); }
    public void setAction(RayAction a,int age) {
        entityData.set(ACTION,a.clip);
        entityData.set(AGE,age);
    }

    @Override public void startSeenByPlayer(ServerPlayer p) { super.startSeenByPlayer(p); if (!(this instanceof RayPup)) bar.addPlayer(p); }
    @Override public void stopSeenByPlayer(ServerPlayer p) { super.stopSeenByPlayer(p); bar.removePlayer(p); }
    @Override protected void doPush(Entity other) {}
    @Override public boolean isPushable() { return false; }
    @Override public boolean causeFallDamage(float distance,float scale,net.minecraft.world.damagesource.DamageSource source) { return false; }
    @Override public void travel(Vec3 input) { setDeltaMovement(Vec3.ZERO); }
    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (entrance!=0) {
            if (entrance==4) breach=position();
            int t=entrance-4;
            if (breach!=null && t>=7) {
                // Dive through the horizontal breach, then flare out before combat.
                double u=Math.min(1,(t-7)/15.), v=Math.min(1,Math.max(0,(t-22)/10.));
                double drop=3.15*u*u*(3-2*u)-.88*v*v*(3-2*v);
                Vec3 next=breach.add(Vec3.directionFromRotation(0,getYRot()).scale(1.4*u*u))
                    .add(0,-drop,0);
                Vec3 step=next.subtract(position());
                if (step.lengthSqr()<.36 && RayFlight.clear(this,step)) setPos(next);
            }
            entrance=dev.riftstrata.Riftstrata.ENTER_RAY.advance(this,entrance);
            if (entrance==0) breach=null;
            return;
        }
        if (this instanceof RayPup pup) { pup.followOwner(); return; }
        Player p=level().getNearestPlayer(getX(),getY(),getZ(),40,e -> e instanceof Player target
            && target.isAlive() && !target.isSpectator() && !target.isCreative() && canAttack(target));
        // Immediate respawn can replace a player in one tick, even with the same UUID.
        if (getTarget()!=null && getTarget()!=p) fight.tick(this,null);
        setTarget(p);
        fight.tick(this,p);
    }

    public float bank, oldBank, heading, oldHeading, sweep, oldSweep;
    @Override public void tick() {
        super.tick();
        if (level().isClientSide) {
            oldHeading=heading;
            oldBank=bank;
            oldSweep=sweep;
            float change=net.minecraft.util.Mth.clamp(net.minecraft.util.Mth.wrapDegrees(getYRot()-heading),-14,14);
            heading+=change;
            bank+=(change*1.75f-bank)*.26f;
            sweep=net.minecraft.util.Mth.approach(sweep,second()?1:0,.085f);
        } else {
            bar.setProgress(getHealth()/getMaxHealth());
            bar.setName(getDisplayName());
            bar.setColor(second()?BossEvent.BossBarColor.YELLOW:BossEvent.BossBarColor.BLUE);
        }
    }

    public int pupCount() { return pups.size(); }
    boolean owns(UUID id) { return pups.contains(id); }
    void release(UUID id) { pups.remove(id); }

    public void summon(int side) {
        if (pupCount()>=2 || action()!=RayAction.WEAVE) return;
        RayPup pup=Riftstrata.PUP.get().create(level());
        if (pup==null) return;
        var pos=RayPup.marker(this,side);
        pup.moveTo(pos.x,pos.y,pos.z,getYRot(),0);
        if (!RayFlight.clear(pup,Vec3.ZERO) || !level().noCollision(pup,pup.getBoundingBox())) return;
        pup.bind(this,side);
        if (level().addFreshEntity(pup)) pups.add(pup.getUUID());
    }

    public void recall() {
        if (level() instanceof ServerLevel server) {
            for (UUID id:List.copyOf(pups))
                if (server.getEntity(id) instanceof RayPup pup) pup.discard();
        }
        pups.clear();
    }

    @Override public void die(DamageSource damage) {
        boolean firstDeath = !dead;
        super.die(damage);
        if (!firstDeath || !dead) return;
        recall();
        setAction(RayAction.CRUISE,0);
        lock(Vec3.ZERO);
    }

    @Override public void onRemovedFromWorld() {
        recall();
        super.onRemovedFromWorld();
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (!(this instanceof RayPup)) fight.save(this,tag);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setNoGravity(true);
        if (!(this instanceof RayPup)) fight.load(this,tag);
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new RayAnimations(this));
        if (!(this instanceof RayPup)) controllers.add(dev.riftstrata.Riftstrata.ENTER_RAY.controller(this));
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
