package dev.riftstrata.brain;

import dev.riftstrata.combat.RayFlight;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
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

public final class BrainGuard extends Monster implements GeoEntity {
    private static final EntityDataAccessor<Boolean> CHARGING=SynchedEntityData.defineId(BrainGuard.class,EntityDataSerializers.BOOLEAN);
    private final AnimatableInstanceCache cache=GeckoLibUtil.createInstanceCache(this);
    private UUID owner;
    private int slot=-1, abandoned;
    private BlockPos ownerLast;
    private Vec3 charge;
    private boolean hit;
    public BrainGuard(EntityType<? extends BrainGuard> type,Level level) {
        super(type,level);
        setNoGravity(true);
        setPersistenceRequired();
        xpReward=0;
    }
    public static AttributeSupplier.Builder attributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH,7).add(Attributes.ATTACK_DAMAGE,2.5)
            .add(Attributes.FOLLOW_RANGE,30);
    }
    @Override protected void registerGoals() {}
    @Override protected void defineSynchedData() { super.defineSynchedData(); entityData.define(CHARGING,false); }
    @Override protected boolean shouldDropLoot() { return false; }
    @Override public boolean shouldDropExperience() { return false; }
    void bind(UUID id,int slot,BlockPos parentOrigin) { owner=id;this.slot=slot;ownerLast=parentOrigin; }
    int slot() { return slot; }
    private CthulhuBrain parent(ServerLevel w) {
        return owner!=null && w.getEntity(owner) instanceof CthulhuBrain b?b:null;
    }
    @Override public boolean hurt(DamageSource source,float amount) {
        if (level() instanceof ServerLevel w) {
            var b=parent(w);
            if ((b==null||!b.owns(this))&&!source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY))return false;
        }
        return super.hurt(source,amount);
    }
    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel w)||!isAlive())return;
        setDeltaMovement(Vec3.ZERO);
        if (owner==null||slot<0||slot>=20) { discard(); return; }
        var b=parent(w);
        if(b==null) {
            // A neighboring unloaded chunk could hold the parent. Don't age out through an unload.
            boolean known=ownerLast!=null;
            for(int dx=-16;known&&dx<=16;dx+=16) for(int dz=-16;known&&dz<=16;dz+=16)
                known=w.isPositionEntityTicking(ownerLast.offset(dx,0,dz));
            if (known) { if (++abandoned>=160) discard(); }
            else abandoned=0;
            entityData.set(CHARGING,false);
            charge=null;
            return;
        }
        if (!b.isAlive()||!b.owns(this)){ discard(); return; }
        abandoned=0;
        ownerLast=b.blockPosition();
        b.sight(this);
        var center=b.getBoundingBox().getCenter();
        var target=b.getTarget();
        // Three layers, separated slots, only one contiguous group active at a time.
        double theta=slot*Math.PI*2/20+b.tickCount*.041;
        double radius=2.4+(slot%2)*.36;
        Vec3 orbit=center.add(radius*Math.cos(theta),((slot%3)-1)*.86,radius*Math.sin(theta));
        int cycle=b.tickCount%100;
        int group=(b.tickCount/100)%5;
        boolean active=target instanceof Player p&&p.isAlive()&&distanceToSqr(p)<70&&slot%5==group;
        if (active && cycle>=25 && cycle<36) {
            if (charge==null) {
                charge=target.getBoundingBox().getCenter();
                hit=false;
                playSound(SoundEvents.SILVERFISH_AMBIENT,.6f,1.8f);
            }
        }
        var before=getBoundingBox();
        if(active&&charge!=null&&cycle>=36&&cycle<49&&distanceToSqr(b)<49) {
            entityData.set(CHARGING,true);
            Vec3 v=charge.subtract(before.getCenter());
            CthulhuBrain.face(this,v);
            Vec3 move=RayFlight.move(this,RayFlight.limit(v,.46));
            if(!hit&&RayFlight.strike(this,(Player)target,before,move,2.5f))hit=true;
        } else {
            entityData.set(CHARGING,active&&charge!=null&&cycle<36);
            if(!active||cycle>=49||cycle<25) charge=null;
            Vec3 v=orbit.subtract(before.getCenter());
            CthulhuBrain.face(this,charge==null?v:charge.subtract(before.getCenter()));
            RayFlight.move(this,RayFlight.limit(v,.24));
        }
    }
    @Override public void die(DamageSource source) {
        boolean firstDeath = !dead;
        super.die(source);
        if (firstDeath && dead && level() instanceof ServerLevel w) {
            var b=parent(w);
            if(b!=null) b.defeated(this,source);
        }
    }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if(owner!=null) tag.putUUID("BrainOwner",owner);
        tag.putInt("BrainSlot",slot);
        if(ownerLast!=null) tag.putLong("BrainOwnerLast",ownerLast.asLong());
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        owner=tag.hasUUID("BrainOwner")?tag.getUUID("BrainOwner"):null;
        slot=tag.getInt("BrainSlot");
        if(tag.contains("BrainOwnerLast"))ownerLast=BlockPos.of(tag.getLong("BrainOwnerLast"));
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this,"brain_guard",2,s->s.setAndContinue(
            RawAnimation.begin().thenLoop(entityData.get(CHARGING)?"guard.charge":"guard.orbit"))));
    }
}
