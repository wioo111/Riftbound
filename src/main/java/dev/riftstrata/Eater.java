package dev.riftstrata;

import java.util.*;
import dev.riftstrata.combat.WormPath;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.*;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.*;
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

/** One persistent encounter. Gaps in the ordered array separate independent worms.
 * Each visible part is a real attackable entity, reconstructed from its owner's save. */
public final class Eater extends Monster implements GeoEntity, dev.riftstrata.Arrival.Summoned {
    private int entrance;
    @Override public void handleEntityEvent(byte event) {
        if (event == dev.riftstrata.Arrival.FLASH) dev.riftstrata.Riftstrata.ENTER_EATER.show(this);
        else if (event == dev.riftstrata.Arrival.PREPARE) dev.riftstrata.Arrival.conceal(this);
        else super.handleEntityEvent(event);
    }

    @Override public void beginArrival() { entrance=dev.riftstrata.Arrival.prepare(this); }

    public static final int ROOT=0, HEAD=1, BODY=2, TAIL=3, SPIT=4;
    private static final EntityDataAccessor<Integer> FORM=SynchedEntityData.defineId(Eater.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> YAW=SynchedEntityData.defineId(Eater.class,EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> PITCH=SynchedEntityData.defineId(Eater.class,EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> LARGE=SynchedEntityData.defineId(Eater.class,EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> OPEN=SynchedEntityData.defineId(Eater.class,EntityDataSerializers.BOOLEAN);
    private final AnimatableInstanceCache cache=GeckoLibUtil.createInstanceCache(this);
    private ServerBossEvent bar;
    private int displayedHeads=-1;
    private net.minecraft.network.chat.Component displayedName;
    private Eater owner;
    private Eater[] parts;
    private ListTag pending;
    private Vec3 velocity=Vec3.ZERO;
    private int age, lost, cooldown, shotDelay, strikeDelay, slot=-1;
    private Vec3 lock;
    private boolean launched, retreat;
    private Player quarry;
    private DamageSource lastBlow;
    private final List<Eater> shots=new ArrayList<>();
    public float heading, oldHeading, lean, oldLean;

    public Eater(EntityType<? extends Eater> type, Level world) {
        super(type,world);
        setNoAi(true);
        setNoGravity(true);
        setPersistenceRequired();
        noPhysics=true;
        if (root()) {
            bar=new ServerBossEvent(getDisplayName(),BossEvent.BossBarColor.PURPLE,BossEvent.BossBarOverlay.PROGRESS);
            xpReward=85;
        } else xpReward=0;
    }
    private boolean root() { return getType()==Riftstrata.EATER.get(); }
    /** Read-only root attribution for final-encounter collection rewards, never a segment payout. */
    public Eater craftsContributionRoot() { return root() ? this : form()!=SPIT ? owner : null; }
    static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH,12).add(Attributes.KNOCKBACK_RESISTANCE,1);
    }
    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(FORM,ROOT);
        entityData.define(YAW,0f);
        entityData.define(PITCH,0f);
        entityData.define(LARGE,false);
        entityData.define(OPEN,false);
    }
    public int form() { return entityData.get(FORM); }
    public boolean large() { return entityData.get(LARGE); }
    @Override public boolean isPickable() { return !root() && super.isPickable(); }
    @Override public boolean isPushable() { return false; }
    @Override public boolean isInWall() { return false; }
    @Override public boolean isPushedByFluid() { return false; }
    @Override protected boolean shouldDespawnInPeaceful() { return true; }
    @Override public void startSeenByPlayer(ServerPlayer p) { super.startSeenByPlayer(p); if(bar!=null) bar.addPlayer(p); }
    @Override public void stopSeenByPlayer(ServerPlayer p) { super.stopSeenByPlayer(p); if(bar!=null) bar.removePlayer(p); }

    private void change(int role) {
        if (form()==role) return;
        entityData.set(FORM,role);
        getAttribute(Attributes.ARMOR).setBaseValue((role==HEAD?0:role==BODY?4:7)+(large()?2:0));
        velocity=Vec3.ZERO;
        age=0;
        launched=false;
        cooldown=0;
        entityData.set(OPEN,false);
    }
    private Eater create(Vec3 pos, int role, float hp) {
        Eater part=(role==SPIT?Riftstrata.SPIT:Riftstrata.SEGMENT).get().create(level());
        if (part==null) throw new IllegalStateException("Missing Eater entity");
        part.owner=this;
        part.entityData.set(LARGE,large());
        part.change(role);
        part.setHealth(hp);
        part.moveTo(pos.x,pos.y,pos.z,0,0);
        level().addFreshEntity(part);
        return part;
    }
    private void assemble() {
        if (pending==null) entityData.set(LARGE,level().getDifficulty()==Difficulty.HARD);
        parts=new Eater[large()?72:67];
        if (pending!=null) {
            for (Tag tag:pending) {
                CompoundTag c=(CompoundTag)tag;
                int i=c.getInt("Slot");
                if (i>=0 && i<parts.length && parts[i]==null && c.getFloat("HP")>0)
                    parts[i]=create(new Vec3(c.getDouble("X"),c.getDouble("Y"),c.getDouble("Z")),BODY,c.getFloat("HP"));
            }
            pending=null;
        } else {
            double step=spacing()/11;
            for(int i=0;i<parts.length;i++) {
                double angle=step*i;
                Vec3 pos=position().add(11*Math.cos(angle),-3-i*.045,11*Math.sin(angle));
                parts[i]=create(pos,BODY,6);
            }
        }
    }
    private double spacing() { return large()?1.15:.96; }
    private boolean live(int index) {
        return index>=0 && index<parts.length && parts[index]!=null && parts[index].isAlive();
    }
    @Override public boolean hurt(DamageSource source,float amount) {
        if (source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source,amount);
        if (root() || source.getEntity() instanceof Eater || source.getEntity()==null) return false;
        return super.hurt(source,form()==SPIT && amount>0 ? 12:amount);
    }
    @Override public void die(DamageSource source) {
        if (root()) { clearParts(); super.die(source); return; }
        if (isRemoved()) return;
        if (owner!=null && form()!=SPIT) owner.lastBlow=source;
        if (level() instanceof ServerLevel world) {
            world.sendParticles(ParticleTypes.DRAGON_BREATH,getX(),getY()+.5,getZ(),6,.28,.28,.28,.02);
            playSound(SoundEvents.SLIME_SQUISH,1,.7f);
        }
        discard();
    }
    private void clearParts() {
        if (parts!=null) for(Eater part:parts) if(part!=null) part.discard();
        shots.forEach(Entity::discard);
        if(bar!=null) bar.removeAllPlayers();
    }
    private void orient(Vec3 v) {
        if(v.lengthSqr()<1e-6) return;
        entityData.set(YAW,(float)Math.toDegrees(Math.atan2(-v.x,v.z)));
        entityData.set(PITCH,(float)Math.atan2(v.y,v.horizontalDistance()));
    }
    private void follow(Eater prev) {
        var pose=WormPath.rigidFollower(new WormPath.Point(prev.getX(),prev.getY(),prev.getZ()),
            new WormPath.Point(getX(),getY(),getZ()),spacing());
        var p=pose.position();
        setPos(p.x(),p.y(),p.z());
        entityData.set(YAW,pose.yaw());
        entityData.set(PITCH,pose.pitch());
    }
    private void burrow(Player target,int slot) {
        age++;
        Vec3 diff=target.position().subtract(position());
        double speed=large()?.88:.74;
        if (age<=9) {
            velocity=velocity.add(0,-.048,0);
        } else if (launched) {
            velocity=velocity.add(0,-.042,0);
            if (velocity.y<0 && (diff.y>2.6 || age>52)) {
                launched=false;
                age=9;
            }
        } else if (cooldown>0) {
            if (--cooldown==0) {
                Vec3 aim=lock.subtract(position()).normalize();
                velocity=aim.scale(speed).add(0,.15,0);
                launched=true;
                age=10;
                playSound(Riftstrata.RUSH.get(),1,.6f);
            }
        } else {
            // Reposition below the player before each breach. Never edit the terrain.
            Vec3 radial=diff.multiply(-1,0,-1).normalize();
            if (radial.lengthSqr()<.1) radial=new Vec3(Math.cos(slot),0,Math.sin(slot));
            Vec3 goal=diff.add(0,-4,0).add(radial.yRot(.35f).scale(4));
            velocity=velocity.lerp(goal.normalize().scale(speed*.8),large()?.26:.21);
            if (age>34 && Math.abs(diff.horizontalDistance()-4)<1.8 && Math.abs(diff.y-4)<1.5) {
                lock=target.position().add(0,.5,0);
                cooldown=large()?15:21;
                velocity=Vec3.ZERO;
                playSound(Riftstrata.LOCK.get(),1,.65f);
            }
        }
        if (cooldown>0) {
            ServerLevel w=(ServerLevel)level();
            Vec3 line=position().subtract(lock).multiply(1,0,1).normalize();
            for(int k=-2;k<=2;k++) {
                Vec3 mark=lock.add(line.scale(k));
                w.sendParticles(ParticleTypes.WITCH,mark.x,lock.y-.31,mark.z,2,.1,.08,.1,0);
            }
        }
        entityData.set(OPEN,cooldown>0 || launched && velocity.y>.18);
        setPos(position().add(velocity));
        orient(cooldown>0?lock.subtract(position()):velocity);
    }
    private void combat(Player p) {
        shots.removeIf(Entity::isRemoved);
        if (strikeDelay>0) strikeDelay--;
        if (shotDelay>0) shotDelay--;
        for (int i=0;i<parts.length;i++) {
            Eater e=parts[i];
            if (e==null) continue;
            if (e.form()==HEAD) e.burrow(p,i); else e.follow(parts[i-1]);
            if (strikeDelay==0 && e.getBoundingBox().intersects(p.getBoundingBox()) && e.hasLineOfSight(p)) {
                strikeDelay=18;
                float hp=p.getHealth();
                p.hurt(damageSources().mobAttack(e),e.form()==HEAD?6:e.form()==BODY?3:2);
                if (p.getHealth()<hp) net.minecraft.world.item.enchantment.EnchantmentHelper.doPostHurtEffects(p,e);
            }
            if (large() && shotDelay==0 && shots.size()<4 && e.form()!=TAIL && e.isAlive() &&
                    e.distanceTo(p)>3 && e.distanceTo(p)<24 && random.nextInt(e.form()==HEAD?
                    12+(int)(e.getHealth()*3):300)==0 && (e.form()==HEAD || level().canSeeSky(e.blockPosition()))
                    && e.hasLineOfSight(p)) {
                Eater spit=create(e.getBoundingBox().getCenter(),SPIT,1);
                spit.velocity=p.getEyePosition().subtract(spit.position()).normalize().scale(.43);
                shots.add(spit);
                e.playSound(SoundEvents.LLAMA_SPIT,1,.75f);
                shotDelay=32;
            }
        }
    }
    private void spit() {
        if(++age>80 || !level().getBlockState(blockPosition()).isAir()) { discard(); return; }
        setPos(position().add(velocity));
        Player p=level().getNearestPlayer(this,2);
        if(p!=null && !p.isCreative() && getBoundingBox().intersects(p.getBoundingBox())) {
            p.hurt(damageSources().mobAttack(this),4);
            discard();
        }
    }
    @Override public void tick() {
        noPhysics=true;
        setDeltaMovement(Vec3.ZERO);
        super.tick();
        setDeltaMovement(Vec3.ZERO);
        if(level().isClientSide) {
            oldHeading=heading; oldLean=lean;
            heading=Mth.approachDegrees(heading,entityData.get(YAW),40);
            lean=Mth.approach(lean,entityData.get(PITCH),.35f);
            return;
        }
        if(!isAlive()) return;
        if(!root()) {
            if(owner==null || !owner.isAlive()) discard();
            else if(form()==SPIT) spit();
            return;
        }
        if(parts==null) assemble();
        float remaining=0;
        int heads=0;
        for(int i=0;i<parts.length;i++) {
            if(!live(i)) { parts[i]=null; continue; }
            boolean front=!live(i-1), back=!live(i+1);
            if(front && back) { parts[i].discard(); parts[i]=null; continue; }
            parts[i].slot=i;
            if(front) heads++;
            parts[i].change(front?HEAD:back?TAIL:BODY);
            remaining+=parts[i].getHealth();
        }
        if (entrance!=0 && live(0)) {
            Eater head=parts[0];
            double dy=entrance<=17?.34:entrance<=36?-.23:0;
            var step=new Vec3(-.12,dy,.09);
            head.setPos(head.position().add(step));
            head.orient(step);
            for(int i=1;i<parts.length;i++) if(live(i) && live(i-1)) parts[i].follow(parts[i-1]);
            entrance=dev.riftstrata.Riftstrata.ENTER_EATER.advance(head,entrance,"motion");
            return;
        }
        entrance=0;
        bar.setProgress(Math.min(1,remaining/(6*parts.length)));
        if (heads!=displayedHeads || !java.util.Objects.equals(displayedName,getCustomName())) {
            displayedHeads=heads;
            displayedName=getCustomName();
            bar.setName(getDisplayName().copy().append("  ×"+heads));
        }
        if(remaining==0) {
            if(lastBlow!=null) super.hurt(lastBlow,1000); else discard();
            return;
        }
        Player p=level().getNearestPlayer(getX(),getY(),getZ(),52,x->x instanceof Player t &&
            !t.isCreative() && !t.isSpectator() && t.isAlive());
        if(quarry!=null && !quarry.isAlive()) retreat=true;
        if(p==null || retreat) {
            shots.forEach(Entity::discard);
            if(++lost>100) { clearParts(); discard(); return; }
            for(Eater part:parts) if(part!=null) part.setPos(part.position().add(0,-.22,0));
            return;
        }
        quarry=p;
        lost=0;
        setPos(p.position().add(0,.5,0));
        combat(p);
    }
    /** The vanilla close sequence may unload a living tail before serializing its root. */
    static boolean savesChainSlot(boolean owned, boolean originalSlot, boolean alive, Entity.RemovalReason reason,
                                  float hp, Vec3 position) {
        if (!owned || !originalSlot || !Float.isFinite(hp) || hp <= 0
                || !Double.isFinite(position.x) || !Double.isFinite(position.y) || !Double.isFinite(position.z)) {
            return false;
        }
        return reason == null ? alive : reason == Entity.RemovalReason.UNLOADED_TO_CHUNK;
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Large",large());
        if (!root()) {
            tag.putInt("WormRole",form());
            tag.putInt("WormSlot",slot);
            tag.putBoolean("Locked",cooldown>0);
            return;
        }
        tag.putBoolean("Retreat",retreat);
        if(parts==null) { if(pending!=null) tag.put("Chain",pending); return; }
        ListTag list=new ListTag();
        for(int i=0;i<parts.length;i++) {
            var part=parts[i];
            if (part == null || !savesChainSlot(part.owner == this, part.slot == i, part.isAlive(),
                    part.getRemovalReason(), part.getHealth(), part.position())) continue;
            CompoundTag node=new CompoundTag();
            node.putInt("Slot",i);
            node.putFloat("HP",part.getHealth());
            node.putDouble("X",part.getX());
            node.putDouble("Y",part.getY());
            node.putDouble("Z",part.getZ());
            list.add(node);
        }
        tag.put("Chain",list);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        retreat=tag.getBoolean("Retreat");
        entityData.set(LARGE,tag.getBoolean("Large"));
        if(tag.contains("Chain")) pending=tag.getList("Chain",Tag.TAG_COMPOUND);
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache(){ return cache; }
    private static final RawAnimation EMERGE=RawAnimation.begin().thenPlay("arrival.eater");
    private static final RawAnimation SWIM=RawAnimation.begin().thenLoop("swim"),
        BITE=RawAnimation.begin().thenLoop("bite"), FLINCH=RawAnimation.begin().thenPlay("flinch");
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar c) {
        c.add(new AnimationController<Eater>(this,"motion",2,s->
            s.setAndContinue(hurtTime>0?FLINCH:entityData.get(OPEN)?BITE:SWIM))
            .triggerableAnim("enter",EMERGE));

    }
}
