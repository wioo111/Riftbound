package dev.riftstrata;

import dev.riftstrata.combat.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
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
import static dev.riftstrata.combat.AerialPursuit.*;

public final class CthulhuEye extends Monster implements GeoEntity, dev.riftstrata.Arrival.Summoned {
    private int entrance;
    @Override public void handleEntityEvent(byte event) {
        if (event == dev.riftstrata.Arrival.FLASH) dev.riftstrata.Riftstrata.ENTER_EYE.show(this);
        else if (event == dev.riftstrata.Arrival.PREPARE) dev.riftstrata.Arrival.conceal(this);
        else super.handleEntityEvent(event);
    }

    @Override public void beginArrival() { entrance=dev.riftstrata.Arrival.prepare(this); }

    private static final EntityDataAccessor<String> CLIP=SynchedEntityData.defineId(CthulhuEye.class,EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> AGE=SynchedEntityData.defineId(CthulhuEye.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> TEETH=SynchedEntityData.defineId(CthulhuEye.class,EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> PASS=SynchedEntityData.defineId(CthulhuEye.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> LOCK_TICK=SynchedEntityData.defineId(CthulhuEye.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> PITCH=SynchedEntityData.defineId(CthulhuEye.class,EntityDataSerializers.FLOAT);
    private static final Tuning FIRST=new Tuning(.62,10,1.22,2.9,.2,24,12,9,20,36,1,6);
    private static final Tuning SECOND=new Tuning(.82,9,1.65,2.9,.2,20,10,8,18,40,3,5);
    private static final Tuning FRENZY=new Tuning(1.05,9,2.05,2.7,.18,16,7,6,14,30,4,5);
    private final java.util.Set<java.util.UUID> brood=new java.util.HashSet<>();
    private java.util.UUID owner;
    private int life;
    private final ServerBossEvent bar=new ServerBossEvent(getDisplayName(),BossEvent.BossBarColor.PURPLE,BossEvent.BossBarOverlay.PROGRESS);
    private final AnimatableInstanceCache cache=GeckoLibUtil.createInstanceCache(this);
    private AerialPursuit pursuit;
    private int rest=42, transformation=-1,orbit=1;
    private boolean transformed;
    public float lean,oldLean,heading,oldHeading;

    public CthulhuEye(EntityType<? extends CthulhuEye> type,Level level) {
        super(type,level);
        setNoGravity(true);
        setPersistenceRequired();
        xpReward=servant()?0:65;
    }
    public boolean servant() { return getType()==Riftstrata.SERVANT.get(); }
    public boolean frenzy() {
        return teeth() && level().getDifficulty()==net.minecraft.world.Difficulty.HARD && getHealth()<=getMaxHealth()*.25f;
    }
    private Tuning tuning() { return frenzy()?FRENZY:teeth()?SECOND:FIRST; }
    static AttributeSupplier.Builder servantAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH,6).add(Attributes.FOLLOW_RANGE,32);
    }
    private void spawnServant(int i) {
        if (brood.size()>=4 || getTarget()==null) return;
        var child=Riftstrata.SERVANT.get().create(level());
        if (child==null) return;
        var direction=getTarget().getEyePosition().subtract(getBoundingBox().getCenter()).normalize();
        Vec3 spot=getBoundingBox().getCenter().add(direction.scale(1.6))
            .add(new Vec3(-direction.z,0,direction.x).scale((i%2==0?-1:1)*.55));
        child.moveTo(spot.x,spot.y,spot.z,getYRot(),0);
        child.owner=getUUID();
        if (RayFlight.clear(child,Vec3.ZERO) && level().addFreshEntity(child)) brood.add(child.getUUID());
    }
    private void clearBrood() {
        if (level() instanceof ServerLevel w)
            for (var id:java.util.List.copyOf(brood))
                if (w.getEntity(id) instanceof CthulhuEye child) child.discard();
        brood.clear();
    }
    @Override public void onRemovedFromWorld() {
        if (owner!=null && level() instanceof ServerLevel w && w.getEntity(owner) instanceof CthulhuEye parent)
            parent.brood.remove(getUUID());
        clearBrood();
        super.onRemovedFromWorld();
    }
    private void follow() {
        if (owner==null || ++life>180 || !(((ServerLevel)level()).getEntity(owner) instanceof CthulhuEye boss)
                || !boss.isAlive() || !boss.brood.contains(getUUID()) || !(boss.getTarget() instanceof Player p)
                || !p.isAlive() || p.isCreative() || p.isSpectator()) { discard(); return; }
        Vec3 v=p.getEyePosition().subtract(getBoundingBox().getCenter());
        face(v);
        var before=getBoundingBox();
        Vec3 delta=RayFlight.move(this,RayFlight.limit(v,.22));
        pose("flight",life);
        if (RayFlight.strike(this,p,before,delta,2)) discard();
    }
    static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH,160).add(Attributes.ARMOR,3)
            .add(Attributes.FOLLOW_RANGE,40).add(Attributes.KNOCKBACK_RESISTANCE,1);
    }
    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(CLIP,"idle");
        entityData.define(AGE,0);
        entityData.define(TEETH,false);
        entityData.define(PASS,0);
        entityData.define(PITCH,0f);
        entityData.define(LOCK_TICK,12);
    }
    public String clip() { return entityData.get(CLIP); }
    public int age() { return entityData.get(AGE); }
    public boolean teeth() { return entityData.get(TEETH); }
    public int pass() { return entityData.get(PASS); }
    public boolean locked() { return clip().equals("windup") && age()>=entityData.get(LOCK_TICK); }
    private void pose(String key,int age) {
        entityData.set(CLIP,key);
        entityData.set(AGE,age);
    }
    private void stopAttack() {
        pursuit=null;
        entityData.set(PASS,0);
        pose("idle",0);
        rest=35;
    }
    @Override public void startSeenByPlayer(ServerPlayer p) { super.startSeenByPlayer(p); if (!servant()) bar.addPlayer(p); }
    @Override public void stopSeenByPlayer(ServerPlayer p) { super.stopSeenByPlayer(p); bar.removePlayer(p); }
    @Override protected void doPush(Entity other) {}
    @Override public boolean isPushable() { return false; }
    @Override public boolean causeFallDamage(float distance,float scale,DamageSource source) { return false; }
    @Override public void travel(Vec3 input) { setDeltaMovement(Vec3.ZERO); }
    @Override public void die(DamageSource source) {
        boolean firstDeath = !dead;
        super.die(source);
        if (!firstDeath || !dead) return;
        stopAttack();
        clearBrood();
        pose("death",0);
    }
    private void face(Vec3 v) {
        float yaw=(float)Math.toDegrees(Math.atan2(-v.x,v.z));
        setYRot(Mth.approachDegrees(getYRot(),yaw,18));
        setYHeadRot(getYRot());
        setYBodyRot(getYRot());
        entityData.set(PITCH,(float)Math.atan2(v.y,v.horizontalDistance()));
    }
    private void cue(AerialPursuit.Event e) {
        switch(e.cue()) {
            case WARNING -> playSound(SoundEvents.PHANTOM_AMBIENT,1.1f,teeth()?1.5f:.85f);
            case LOCK -> { face(e.direction()); playSound(Riftstrata.LOCK.get(),1.6f,1+e.number()*.14f); }
            case PASS -> playSound(Riftstrata.RUSH.get(),1,teeth()?1.45f:.85f);
            case BLOCKED -> playSound(SoundEvents.STONE_HIT,.9f,.6f);
            default -> {}
        }
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (entrance!=0) {
            entrance=dev.riftstrata.Riftstrata.ENTER_EYE.advance(this,entrance);
            return;
        }
        if (servant()) { follow(); return; }
        boolean hard=level().getDifficulty()==net.minecraft.world.Difficulty.HARD;
        Player p=level().getNearestPlayer(getX(),getY(),getZ(),40,e->e instanceof Player t &&
            t.isAlive() && !t.isCreative() && !t.isSpectator() && canAttack(t));
        if (p!=getTarget()) { stopAttack(); clearBrood(); setTarget(p); }
        if (p==null) return;
        Vec3 diff=p.getEyePosition().subtract(getBoundingBox().getCenter());
        if (pursuit==null || (pursuit.phase()!=Phase.DASH && pursuit.phase()!=Phase.BRAKE && !locked())) face(diff);
        if (transformation>=0 || (!transformed && getHealth()<=getMaxHealth()*(hard?.65f:.5f) &&
                (pursuit==null || pursuit.phase()!=Phase.DASH))) {
            if (transformation<0) { stopAttack(); playSound(SoundEvents.ENDERMAN_SCREAM,1,.75f); }
            pose("transform",++transformation);
            if (transformation<22 && distanceTo(p)<5) {
                Vec3 outward=position().subtract(p.position()).multiply(1,0,1).normalize();
                RayFlight.move(this,outward.scale(.17).add(0,.12,0));
            }
            if (hard && transformation>=9 && transformation<=27 && transformation%6==3) spawnServant(transformation/6);
            if (transformation==27) {
                entityData.set(TEETH,true);
                getAttribute(Attributes.ARMOR).setBaseValue(0);
                playSound(SoundEvents.RAVAGER_ROAR,1.3f,1.4f);
            }
            if (transformation>=54) { transformed=true; transformation=-1; rest=24; }
            return;
        }
        if (pursuit==null && rest>0) {
            int t=rest--;
            if (!teeth() && (t==24 || t==12 || hard && t==30)) spawnServant(t/12);
            double angle=(getId()%7)*.8+orbit*t*.028;
            Vec3 point=p.position().add(Math.cos(angle)*9,1.2+Math.min(3,t*.1),Math.sin(angle)*9);
            Vec3 step=RayFlight.limit(point.subtract(position()),.49);
            if (!RayFlight.clear(this,step.scale(2))) {
                step=new Vec3(-step.z,.16,step.x);
                if (!RayFlight.clear(this,step)) step=new Vec3(0,.3,0);
            }
            RayFlight.move(this,step);
            pose("flight",t);
            return;
        }
        if (pursuit==null) {
            orbit=-orbit;
            entityData.set(LOCK_TICK,tuning().lock());
            pursuit=new AerialPursuit(tuning(),this,p,this::cue);
        }
        pursuit.tick();
        if (pursuit==null || !isAlive()) return;
        if (pursuit.done()) { stopAttack(); return; }
        entityData.set(PASS,pursuit.number());
        pose(switch(pursuit.phase()) {
            case WARN -> "windup";
            case DASH -> "rush";
            case BRAKE -> "brake";
            case RECOVERY -> "recover";
            default -> "flight";
        },pursuit.age());
    }
    @Override public void tick() {
        super.tick();
        if (level().isClientSide) {
            oldLean=lean; oldHeading=heading;
            lean=Mth.approach(lean,entityData.get(PITCH),.14f);
            heading=Mth.approachDegrees(heading,getYRot(),20);
        } else {
            if (servant()) return;
            bar.setProgress(getHealth()/getMaxHealth());
            bar.setColor(teeth()?BossEvent.BossBarColor.RED:BossEvent.BossBarColor.PURPLE);
            bar.setName(getDisplayName());
        }
    }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (owner!=null) tag.putUUID("EyeOwner",owner);
        tag.putBoolean("Transformed",transformed);
        tag.putInt("Transformation",transformation);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setNoGravity(true);
        stopAttack();
        if (tag.hasUUID("EyeOwner")) owner=tag.getUUID("EyeOwner");
        transformed=tag.getBoolean("Transformed");
        transformation=!transformed && tag.contains("Transformation")?Mth.clamp(tag.getInt("Transformation"),-1,53):-1;
        entityData.set(TEETH,transformed || transformation>=27);
        if (teeth()) getAttribute(Attributes.ARMOR).setBaseValue(0);
    }
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar c) { c.add(new EyeAnimations(this));
        if (!servant()) c.add(dev.riftstrata.Riftstrata.ENTER_EYE.controller(this));
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
