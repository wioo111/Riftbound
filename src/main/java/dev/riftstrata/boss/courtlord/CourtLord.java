package dev.riftstrata.boss.courtlord;

import dev.riftstrata.combat.RayFlight;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class CourtLord extends Monster implements GeoEntity {
    static final double ARENA_HALF=2.30, LORD_CENTER_HALF=1.75;
    static final int GUARD=0, FEINT=1, THRUST=2, RECOVER=3, SHATTER=4, FINALE=5, WITHDRAW=6;
    static final int GUARD_TICKS=34, FEINT_TICKS=27, THRUST_TICKS=14, RECOVER_TICKS=48, SHATTER_TICKS=34, FINALE_TICKS=59;
    private static final EntityDataAccessor<Integer> PHASE=SynchedEntityData.defineId(CourtLord.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> BROKEN=SynchedEntityData.defineId(CourtLord.class,EntityDataSerializers.BOOLEAN);
    private static final RawAnimation[] ACTIONS={RawAnimation.begin().thenLoop("guard"),
        RawAnimation.begin().thenPlayAndHold("feint"),RawAnimation.begin().thenPlayAndHold("thrust"),
        RawAnimation.begin().thenLoop("recover"),RawAnimation.begin().thenPlayAndHold("shatter"),
        RawAnimation.begin().thenPlayAndHold("finale"),RawAnimation.begin().thenLoop("withdraw")};
    private static final RawAnimation DEATH=RawAnimation.begin().thenPlayAndHold("death");
    private final AnimatableInstanceCache cache=GeckoLibUtil.createInstanceCache(this);
    private final ServerBossEvent bar=new ServerBossEvent(getDisplayName(),BossEvent.BossBarColor.BLUE,BossEvent.BossBarOverlay.PROGRESS);
    private BlockPos home;
    private boolean managed;
    private int age,absent;
    private Vec3 locked=new Vec3(0,0,1);

    public CourtLord(EntityType<? extends CourtLord> type,Level level) {
        super(type,level);
        setPersistenceRequired();
        xpReward=65;
    }
    static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH,170).add(Attributes.ARMOR,3)
            .add(Attributes.KNOCKBACK_RESISTANCE,1).add(Attributes.MOVEMENT_SPEED,.18);
    }
    void bind(BlockPos anchor) { home=anchor.immutable(); managed=true; }
    public boolean broken() { return entityData.get(BROKEN); }
    @Override protected void defineSynchedData() {
        super.defineSynchedData(); entityData.define(PHASE,GUARD); entityData.define(BROKEN,false);
    }
    @Override public void startSeenByPlayer(ServerPlayer p) { super.startSeenByPlayer(p); bar.addPlayer(p); }
    @Override public void stopSeenByPlayer(ServerPlayer p) { super.stopSeenByPlayer(p); bar.removePlayer(p); }
    @Override public boolean isPushable() { return false; }
    @Override protected void doPush(Entity e) {
        int phase=entityData.get(PHASE);
        // Native grounded contact only. Keep scripted attacks, riding and
        // airborne movement free of this neutral stance correction.
        if (level().isClientSide || (phase!=GUARD && phase!=RECOVER)
                || !(e instanceof ServerPlayer p) || !p.isAlive() || p.isSpectator() || p.isCreative()
                || !onGround() || !p.onGround() || p.isPassenger() || p.isVehicle()
                || !getBoundingBox().intersects(p.getBoundingBox())) return;
        Vec3 before=p.getDeltaMovement();
        super.doPush(e);
        // Entity.push marks hasImpulse; the owning player is excluded from
        // that ordinary tracking broadcast. Use the native self-inclusive
        // tracking flag only for a genuine nonzero horizontal push.
        if (p.getDeltaMovement().subtract(before).horizontalDistanceSqr()>1.0E-8)
            p.hurtMarked=true;
    }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    private void phase(int phase) { entityData.set(PHASE,phase);age=0; }
    private void face(Vec3 v) {
        if (v.horizontalDistanceSqr()<.01) return;
        float yaw=(float)Math.toDegrees(Math.atan2(-v.x,v.z));
        setYRot(yaw);setYBodyRot(yaw);setYHeadRot(yaw);
    }
    static boolean inside(double dx,double dz,double dy) {
        return Math.abs(dx)<=ARENA_HALF && Math.abs(dz)<=ARENA_HALF && Math.abs(dy)<=1.5;
    }
    static boolean bossStepInside(double dx,double dz,double dy) {
        return Math.abs(dx)<=LORD_CENTER_HALF && Math.abs(dz)<=LORD_CENTER_HALF && Math.abs(dy)<=1.5;
    }
    static boolean impact(int state,int time) {
        return state==THRUST && time==7 || state==FINALE && (time==19 || time==41);
    }
    static boolean guarded(int state,boolean broken,double dot) {
        return state==GUARD && !broken && dot>=.35;
    }
    enum AimCue {
        NONE(0F), FEINT(.75F), OPENING(1.25F), REPRISE(1.65F);
        final float pitch;
        AimCue(float pitch) { this.pitch=pitch; }
    }
    static AimCue aimCue(int state,int age) {
        if(state==FEINT && age==9) return AimCue.FEINT;
        if(state==FINALE && age==7) return AimCue.OPENING;
        if(state==FINALE && age==29) return AimCue.REPRISE;
        return AimCue.NONE;
    }
    private void cue(ServerLevel level,Vec3 origin,Vec3 dir,AimCue kind) {
        playSound(CourtLordContent.CHIME.get(),1.3F,kind.pitch);
        for(int i=1;i<=7;i++) {
            Vec3 p=origin.add(dir.scale(i*.42));
            level.sendParticles(ParticleTypes.CRIT,p.x,p.y+.25,p.z,1,0,0,0,0);
        }
        // The second lock keeps the same centerline, but adds one paired marker
        // near the front of the weapon. It is a warning, not the damage boundary.
        if(kind==AimCue.REPRISE) {
            Vec3 base=origin.add(dir.scale(1.26)).add(0,.35,0);
            Vec3 side=new Vec3(-dir.z,0,dir.x).scale(.36);
            for (Vec3 p : new Vec3[]{base.add(side),base.subtract(side)})
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK,p.x,p.y,p.z,1,0,0,0,0);
        }
    }
    private void step(ServerLevel level,Vec3 center,double speed) {
        Vec3 delta=locked.scale(speed), next=position().add(delta), off=next.subtract(center);
        if(bossStepInside(off.x,off.z,off.y) && CourtLordContent.footing(level,next) && RayFlight.clear(this,delta))
            move(MoverType.SELF,delta);
    }
    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level)) return;
        if(home==null) home=blockPosition();
        Vec3 center=Vec3.atBottomCenterOf(home);
        if(level.getDifficulty()==Difficulty.PEACEFUL) { leave(level);return; }
        bar.setProgress(getHealth()/getMaxHealth());
        bar.setColor(broken()?BossEvent.BossBarColor.RED:BossEvent.BossBarColor.BLUE);
        int phase=entityData.get(PHASE);
        if(phase==WITHDRAW) { if(++age>=22) leave(level);return; }
        if(managed && !CourtLordContent.footing(level,position())) { phase(WITHDRAW);return; }
        Player p=level.getNearestPlayer(center.x,center.y,center.z,5.0,e->{
            if(!(e instanceof Player q)|| !q.isAlive() || q.isSpectator() || q.isCreative()) return false;
            Vec3 d=q.position().subtract(center);
            return inside(d.x,d.z,d.y);
        });
        if(p==null) {
            if(++absent>=100 && managed) phase(WITHDRAW);
            else if(age>0 && phase!=RECOVER && phase!=SHATTER) phase(RECOVER);
            return;
        }
        absent=0;
        ++age;
        if(!broken() && getHealth()<=getMaxHealth()*.5F) {
            entityData.set(BROKEN,true);
            level.sendParticles(ParticleTypes.ENCHANT,getX(),getY()+1.3,getZ(),18,.55,.6,.55,.15);
            playSound(CourtLordContent.CHIME.get(),1.5F,1.5F);
            phase(SHATTER);return;
        }
        if(phase==GUARD) {
            face(p.position().subtract(position()));
            if(age>=GUARD_TICKS) phase(broken()?FINALE:FEINT);
        } else if(phase==FEINT) {
            if(age<=8) face(p.position().subtract(position()));
            var aim=aimCue(phase,age);
            if(aim!=AimCue.NONE) { locked=facing();cue(level,position(),locked,aim); }
            if(age>=FEINT_TICKS) phase(THRUST);
        } else if(phase==THRUST) {
            if(age>=4 && age<=7) step(level,center,.32);
            if(impact(phase,age)) attack(p,8);
            if(age>=THRUST_TICKS) phase(RECOVER);
        } else if(phase==FINALE) {
            var aim=aimCue(phase,age);
            if(aim!=AimCue.NONE) { face(p.position().subtract(position()));locked=facing();cue(level,position(),locked,aim); }
            if((age>=16&&age<=19)||(age>=38&&age<=41)) step(level,center,.38);
            if(impact(phase,age)) attack(p,age==19?9:10);
            if(age>=FINALE_TICKS) phase(RECOVER);
        } else if(phase==SHATTER) {
            if(age>=SHATTER_TICKS) phase(RECOVER);
        } else if(phase==RECOVER && age>=RECOVER_TICKS) {
            phase(GUARD);
        }
    }
    private Vec3 facing() { return Vec3.directionFromRotation(0,getYRot()).multiply(1,0,1).normalize(); }
    private void attack(Player p,float amount) {
        Vec3 d=p.position().subtract(position());
        if(d.horizontalDistanceSqr()<=3.15*3.15 && locked.dot(d.multiply(1,0,1).normalize())>=.55
                && hasLineOfSight(p)) p.hurt(damageSources().mobAttack(this),amount);
    }
    @Override public boolean hurt(DamageSource source,float amount) {
        if(managed && home!=null && source.getEntity() instanceof Player owner) {
            Vec3 off=owner.position().subtract(Vec3.atBottomCenterOf(home));
            if(!inside(off.x,off.z,off.y)) return false;
        }
        Entity from=source.getDirectEntity();
        if(from!=null) {
            double dot=facing().dot(from.position().subtract(position()).multiply(1,0,1).normalize());
            if(guarded(entityData.get(PHASE),broken(),dot)) {
                amount*=.27F;
                if(!level().isClientSide) age=Math.max(age,GUARD_TICKS-8); // retaliation still telegraphed
            }
        }
        return super.hurt(source,amount);
    }
    @Override public void die(DamageSource source) {
        boolean alreadyDying = getPose()==Pose.DYING;
        super.die(source);
        // Forge can cancel the death before vanilla changes pose; do not clear its scheduler slot then.
        if (!alreadyDying && getPose()==Pose.DYING && managed && level() instanceof ServerLevel server)
            CourtLordContent.ENCOUNTER.finish(server,getUUID());
    }
    /** The loaded canonical arena, only after the vanilla death path commits. */
    public java.util.Optional<BlockPos> defeatedCourtAnchor() {
        return managed && getPose()==Pose.DYING ? java.util.Optional.ofNullable(home) : java.util.Optional.empty();
    }
    private void leave(ServerLevel level) {
        if(managed) CourtLordContent.ENCOUNTER.finish(level,getUUID());
        discard();
    }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if(home!=null) tag.putLong("CourtHome",home.asLong());
        tag.putBoolean("CourtManaged",managed);tag.putBoolean("CourtBroken",broken());
        tag.putBoolean("CourtWithdraw",entityData.get(PHASE)==WITHDRAW);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if(tag.contains("CourtHome")) home=BlockPos.of(tag.getLong("CourtHome"));
        managed=tag.getBoolean("CourtManaged");entityData.set(BROKEN,tag.getBoolean("CourtBroken"));
        phase(tag.getBoolean("CourtWithdraw")?WITHDRAW:RECOVER); // Never replay armed hit frames.
    }
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar r) {
        r.add(new AnimationController<>(this,"court_lord",3,s->s.setAndContinue(
            isDeadOrDying()?DEATH:ACTIONS[entityData.get(PHASE)])));
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
