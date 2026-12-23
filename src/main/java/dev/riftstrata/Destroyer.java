package dev.riftstrata;

import dev.riftstrata.combat.WormPath;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/** One health pool and one owned chain. Disposable body entities only provide local hitboxes/rendering. */
public final class Destroyer extends Monster implements GeoEntity, dev.riftstrata.Arrival.Summoned {
    private int entrance;
    @Override public void handleEntityEvent(byte event) {
        if (event == dev.riftstrata.Arrival.FLASH) dev.riftstrata.Riftstrata.ENTER_MACHINE.show(this);
        else if (event == dev.riftstrata.Arrival.PREPARE) dev.riftstrata.Arrival.conceal(this);
        else super.handleEntityEvent(event);
    }

    @Override public void beginArrival() { entrance=dev.riftstrata.Arrival.prepare(this); }

    public static final int HEAD=0, BODY=1, TAIL=2, PROBE=3;
    static final int PARTS=36, MAX_PROBES=4;
    static final int WINDUP=18, BETWEEN_SHOTS=6, RECOVER=31;
    private static final double SPACING=1.52;
    private static final EntityDataAccessor<Integer> ROLE=SynchedEntityData.defineId(Destroyer.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> LAMP=SynchedEntityData.defineId(Destroyer.class,EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> CHARGE=SynchedEntityData.defineId(Destroyer.class,EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> YAW=SynchedEntityData.defineId(Destroyer.class,EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> PITCH=SynchedEntityData.defineId(Destroyer.class,EntityDataSerializers.FLOAT);
    private static final DustParticleOptions BEAM=new DustParticleOptions(new Vector3f(1f,.08f,.13f),1.15f);
    private static final DustParticleOptions PROBE_BEAM=new DustParticleOptions(new Vector3f(1f,.36f,.70f),.85f);
    private static final DustParticleOptions GUIDE=new DustParticleOptions(new Vector3f(1f,.47f,.2f),.55f);
    private static final RawAnimation DRIVE=RawAnimation.begin().thenLoop("drive");
    private static final RawAnimation AIM=RawAnimation.begin().thenLoop("aim");
    private static final RawAnimation DAMAGE=RawAnimation.begin().thenPlay("damage");
    private static final RawAnimation BREAK=RawAnimation.begin().thenPlay("break");
    private final AnimatableInstanceCache animation=GeckoLibUtil.createInstanceCache(this);
    private final Destroyer[] parts;
    private final List<Destroyer> probes;
    private final WormPath path;
    private final WormPath.Samples placement;
    private final Set<UUID> directHits;
    private final Set<DamageSource> environmentalHits;
    private ServerBossEvent bossBar;
    private Destroyer owner;
    private UUID ownerId;
    private int slot=-1, lost, strikeDelay, barrageDelay=60, volleyAge, probeTimer=45;
    private int quietTicks, shots;
    private boolean initialized, wasBuried;
    private long lastDamageTick=Long.MIN_VALUE, launchedMask;
    private Vec3 velocity=Vec3.ZERO, aim;
    private Destroyer emitter, nextEmitter;
    private List<PointSave> savedPath=List.of();
    private final List<DroneSave> savedProbes;
    private record PointSave(double x,double y,double z) {}
    private record DroneSave(UUID id,int slot,int timer,float health,double x,double y,double z) {}
    public float heading, oldHeading, lean, oldLean;

    public Destroyer(EntityType<? extends Destroyer> type,Level world) {
        super(type,world);
        setNoAi(true);
        setNoGravity(true);
        setPersistenceRequired();
        noPhysics=true;
        boolean main=root();
        parts=main?new Destroyer[PARTS]:null;
        probes=main?new ArrayList<>(MAX_PROBES):null;
        placement=main && !world.isClientSide ? new WormPath.Samples(PARTS) : null;
        path=main?new WormPath(PARTS*SPACING):null;
        directHits=main?new HashSet<>():null;
        environmentalHits=main?new HashSet<>():null;
        savedProbes=main?new ArrayList<>(MAX_PROBES):null;
        if(main) {
            bossBar=new ServerBossEvent(getDisplayName(),BossEvent.BossBarColor.RED,BossEvent.BossBarOverlay.PROGRESS);
            xpReward=115;
        } else xpReward=0;
    }

    static AttributeSupplier.Builder attributes(double health) {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH,health)
            .add(Attributes.KNOCKBACK_RESISTANCE,1).add(Attributes.FOLLOW_RANGE,48);
    }

    private boolean root() { return getType()==DestroyerContent.TYPE.get(); }
    public int role() { return entityData.get(ROLE); }
    public boolean lamp() { return entityData.get(LAMP); }
    public boolean charging() { return entityData.get(CHARGE); }
    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(ROLE,HEAD);
        entityData.define(LAMP,true);
        entityData.define(CHARGE,false);
        entityData.define(YAW,0f);
        entityData.define(PITCH,0f);
    }
    @Override protected boolean shouldDespawnInPeaceful() { return true; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean isInWall() { return false; }
    @Override public boolean isPushedByFluid() { return false; }
    @Override public void startSeenByPlayer(ServerPlayer p) { super.startSeenByPlayer(p); if(bossBar!=null) bossBar.addPlayer(p); }
    @Override public void stopSeenByPlayer(ServerPlayer p) { super.stopSeenByPlayer(p); if(bossBar!=null) bossBar.removePlayer(p); }

    private static WormPath.Point point(Vec3 v) { return new WormPath.Point(v.x,v.y,v.z); }
    private void orient(Vec3 direction) { orient(direction.x,direction.y,direction.z); }
    private void orient(double x,double y,double z) {
        if(x*x+y*y+z*z<1e-6) return;
        double horizontal=x*x+z*z;
        if(horizontal>.0001) entityData.set(YAW,(float)Math.toDegrees(Math.atan2(-x,z)));
        entityData.set(PITCH,(float)Math.atan2(y,Math.sqrt(horizontal)));
    }

    private Destroyer spawn(EntityType<Destroyer> type,Vec3 pos,int role,int index) {
        if(!level().hasChunkAt(BlockPos.containing(pos))) return null;
        Destroyer part=type.create(level());
        if(part==null) return null;
        part.owner=this; part.ownerId=getUUID(); part.slot=index;
        part.entityData.set(ROLE,role);
        if(role==PROBE) part.addTag("riftstrata_no_mana_leech");
        part.entityData.set(LAMP,role!=BODY || !launched(index));
        part.moveTo(pos.x,pos.y,pos.z,getYRot(),0);
        return part;
    }
    private boolean launched(int i) { return i>=0 && (launchedMask&(1L<<i))!=0; }
    private void initialize() {
        var points=new ArrayList<WormPath.Point>();
        points.add(point(position()));
        for(var p:savedPath) points.add(new WormPath.Point(p.x,p.y,p.z));
        if(points.size()<2) {
            // coil immediately under the spawn point, so a tail never starts several chunks away
            double radius=9.7, phase=Math.toRadians(getYRot());
            for(int i=1;i<=PARTS;i++) {
                double a=phase+.36+i*SPACING/radius;
                points.add(point(position().add(radius*(Math.cos(a)-Math.cos(phase+.36)),
                    -.10*i,radius*(Math.sin(a)-Math.sin(phase+.36)))));
            }
        }
        path.restore(points);
        savedPath=List.of();
        initialized=true;
    }

    private void updateParts() {
        path.sampleInto(SPACING,placement);
        for(int i=0;i<PARTS;i++) {
            double x=placement.x(i),y=placement.y(i),z=placement.z(i);
            Destroyer part=parts[i];
            if(!level().hasChunkAt(BlockPos.containing(x,y,z))) {
                if(part!=null) part.discard();
                parts[i]=null;
                continue;
            }
            if(part==null || part.isRemoved()) {
                part=spawn(DestroyerContent.PART.get(),new Vec3(x,y,z),i==PARTS-1?TAIL:BODY,i);
                if(part==null) continue;
                part.orient(placement.dx(i),placement.dy(i),placement.dz(i));
                if(!level().addFreshEntity(part)) { part.discard(); continue; }
                parts[i]=part;
            } else {
                part.setPos(x,y,z);
                part.orient(placement.dx(i),placement.dy(i),placement.dz(i));
            }
        }
    }

    private boolean liveOrUnloadedProbe(Destroyer probe) {
        return probe.getHealth()>0 && (!probe.isRemoved() || probe.getRemovalReason()==Entity.RemovalReason.UNLOADED_TO_CHUNK);
    }

    private void queueProbe(Destroyer probe) {
        if(liveOrUnloadedProbe(probe) && savedProbes.size()<MAX_PROBES &&
            savedProbes.stream().noneMatch(state->state.id.equals(probe.getUUID()) || state.slot==probe.slot))
            savedProbes.add(probe.snapshot());
    }

    private void pruneProbes(ServerLevel world) {
        var iterator=probes.iterator();
        while(iterator.hasNext()) {
            var probe=iterator.next();
            // Forge can bypass remove() when unloading; noSave children may just stop ticking.
            if(probe.isRemoved() || !probe.isAlive() || !world.isPositionEntityTicking(probe.blockPosition())) {
                queueProbe(probe);
                if(!probe.isRemoved() && probe.isAlive()) probe.discard();
                iterator.remove();
            }
        }
    }

    private void restoreProbes(ServerLevel world) {
        var iterator=savedProbes.iterator();
        while(iterator.hasNext() && probes.size()<MAX_PROBES) {
            var state=iterator.next();
            if(!launched(state.slot)) { iterator.remove(); continue; }
            Vec3 pos=new Vec3(state.x,state.y,state.z);
            if(distanceToSqr(pos)>75*75) { iterator.remove(); continue; }
            if(!world.isPositionEntityTicking(BlockPos.containing(pos))) continue;
            Entity existing=world.getEntity(state.id);
            if(existing!=null) {
                if(existing instanceof Destroyer run && run.owner==this && run.isAlive()) {
                    if(!probes.contains(run)) probes.add(run);
                } else if(existing instanceof Destroyer run && getUUID().equals(run.ownerId)) {
                    // A no-save orphan from the previous root may still be finishing unload.
                    continue;
                }
                iterator.remove();
                continue;
            }
            var probe=spawn(DestroyerContent.PROBE.get(),pos,PROBE,state.slot);
            if(probe==null) continue;
            probe.setUUID(state.id);
            probe.setHealth(Mth.clamp(state.health,.01f,probe.getMaxHealth()));
            probe.probeTimer=Mth.clamp(state.timer,18,70);
            if(world.addFreshEntity(probe)) { probes.add(probe); iterator.remove(); }
        }
    }

    private void releaseProbe(int from,Vec3 pos) {
        if(from<0 || from>=PARTS-1 || launched(from) || probes.size()+savedProbes.size()>=MAX_PROBES) return;
        Vec3 upper=pos.add(0,1,0);
        if(!(level() instanceof ServerLevel server) || !server.isPositionEntityTicking(BlockPos.containing(upper))) return;
        if(!clear(pos,upper,this) || !level().getBlockState(BlockPos.containing(upper)).getCollisionShape(
            level(),BlockPos.containing(upper)).isEmpty()) return;
        Destroyer probe=spawn(DestroyerContent.PROBE.get(),upper,PROBE,from);
        if(probe!=null && level().addFreshEntity(probe)) {
            launchedMask|=1L<<from;
            if(parts[from]!=null) parts[from].entityData.set(LAMP,false);
            probes.add(probe);
            probe.playSound(SoundEvents.IRON_GOLEM_DAMAGE,.9f,1.32f);
            if(level() instanceof ServerLevel world)
                world.sendParticles(ParticleTypes.ELECTRIC_SPARK,upper.x,upper.y,upper.z,8,.25,.25,.25,.04);
        }
    }

    @Override public boolean hurt(DamageSource src,float amount) {
        if(!root()) {
            if(getType()==DestroyerContent.PROBE.get()) return super.hurt(src,amount);
            return owner!=null && owner.isAlive() && owner.hitShared(src,amount,this);
        }
        return hitShared(src,amount,this);
    }

    private boolean hitShared(DamageSource src,float amount,Destroyer struck) {
        if(amount<=0 || isDeadOrDying() || src.getDirectEntity() instanceof Destroyer || src.getEntity() instanceof Destroyer ||
            (!src.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && src.getEntity()==null && !src.is(DamageTypeTags.IS_EXPLOSION))) return false;
        long tick=level().getGameTime();
        if(lastDamageTick!=tick) {
            directHits.clear(); environmentalHits.clear(); lastDamageTick=tick;
        }
        var direct=src.getDirectEntity();
        // Multiple hitboxes from one melee sweep, penetrating projectile, or explosion spend one hit.
        if(src.is(DamageTypeTags.IS_EXPLOSION) || direct==null) {
            if(!environmentalHits.add(src)) return false;
        } else if(!directHits.add(direct.getUUID())) return false;
        float before=getHealth();
        float multiplier=struck.role()==HEAD?1.15f:struck.role()==TAIL?.66f:.87f;
        boolean hit=super.hurt(src,amount*multiplier);
        if(hit && struck!=this) struck.hurtTime=5;
        if(hit && getHealth()<before && isAlive() && struck.role()==BODY &&
            (getHealth()<=before-7 || random.nextInt(level().getDifficulty()==Difficulty.HARD?7:12)==0))
            releaseProbe(struck.slot,struck.position());
        if(hit && struck!=this && level() instanceof ServerLevel world)
            world.sendParticles(ParticleTypes.CRIT,struck.getX(),struck.getY()+.5,struck.getZ(),4,.25,.2,.25,.02);
        return hit;
    }

    private static boolean targetable(Player p) { return p.isAlive() && !p.isSpectator() && !p.isCreative(); }
    static boolean loadedRay(Level level,Vec3 a,Vec3 b) {
        // A conservative rectangular footprint covers every voxel traversed by clip.
        return level.hasChunksAt(BlockPos.containing(Math.min(a.x,b.x),Math.min(a.y,b.y),Math.min(a.z,b.z)),
            BlockPos.containing(Math.max(a.x,b.x),Math.max(a.y,b.y),Math.max(a.z,b.z)));
    }
    private boolean clear(Vec3 a,Vec3 b,Entity from) {
        return loadedRay(level(),a,b) && level().clip(new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,from))
            .getType()==HitResult.Type.MISS;
    }
    private Vec3 lens() { return getBoundingBox().getCenter(); }
    private void burrow(ServerLevel world,Player target) {
        var base=target.position();
        var offset=base.subtract(position());
        double angle=tickCount*.036;
        double radial=offset.horizontalDistance();
        boolean close=radial<13;
        double climb=close && (tickCount%122)>73 ? 3.6 : -3.7;
        Vec3 goal=base.add(Math.cos(angle)*7,climb,Math.sin(angle)*7);
        double speed=(getHealth()<getMaxHealth()*.4?.85:.73)+(world.getDifficulty()==Difficulty.HARD?.08:0);
        if(entityData.get(CHARGE) || emitter!=null) speed*=.7;
        Vec3 wish=goal.subtract(position()).normalize().scale(speed);
        velocity=velocity.lerp(wish,.14);
        Vec3 next=position().add(velocity);
        if(next.y<world.getMinBuildHeight()+1 || next.y>=world.getMaxBuildHeight()-1 ||
            !world.hasChunkAt(BlockPos.containing(next))) { velocity=Vec3.ZERO; return; }
        setPos(next);
        orient(velocity);
        var occupied=world.getBlockState(blockPosition());
        boolean buried=!occupied.getCollisionShape(world,blockPosition()).isEmpty();
        if(wasBuried && !buried) {
            playSound(SoundEvents.IRON_GOLEM_STEP,.9f,.69f);
            world.sendParticles(ParticleTypes.POOF,getX(),getY()+.8,getZ(),8,.45,.25,.45,.03);
        }
        if(tickCount%8==0 && buried)
            world.sendParticles(ParticleTypes.SMOKE,getX(),getY()+1.2,getZ(),3,.35,.3,.35,.01);
        wasBuried=buried;
    }

    private void contact(Player p) {
        if(strikeDelay>0) { strikeDelay--; return; }
        if(contactFrom(this,p,10)) return;
        for(var part:parts) if(part!=null && !part.isRemoved() && contactFrom(part,p,part.role()==TAIL?3:6)) return;
    }
    private boolean contactFrom(Destroyer body,Player p,float amount) {
        if(!body.getBoundingBox().intersects(p.getBoundingBox()) || !clear(body.lens(),p.getEyePosition(),body)) return false;
        strikeDelay=16;
        p.hurt(damageSources().mobAttack(body),amount);
        return true;
    }

    private Destroyer selectEmitter(Vec3 lock,Destroyer skip) {
        int start=(tickCount/9)%PARTS;
        for(int i=0;i<PARTS;i++) {
            Destroyer piece=parts[(start+i)%PARTS];
            if(piece!=null && piece!=skip && piece.role()!=TAIL && !piece.isRemoved() &&
                piece.distanceToSqr(lock)<23*23 && piece.distanceToSqr(lock)>3*3 && clear(piece.lens(),lock,piece)) return piece;
        }
        return null;
    }

    private void beginBarrage(Player p) {
        aim=p.getEyePosition().add(0,-.24,0);
        emitter=selectEmitter(aim,null);
        if(emitter==null) { barrageDelay=11; aim=null; return; }
        nextEmitter=selectEmitter(aim,emitter);
        shots=0; volleyAge=0;
        emitter.entityData.set(CHARGE,true);
        if(nextEmitter!=null) nextEmitter.entityData.set(CHARGE,true);
        emitter.playSound(SoundEvents.NOTE_BLOCK_BIT.value(),.8f,.78f);
    }

    private void cancelBarrage() {
        if(emitter!=null) emitter.entityData.set(CHARGE,false);
        if(nextEmitter!=null) nextEmitter.entityData.set(CHARGE,false);
        emitter=null; nextEmitter=null; aim=null; volleyAge=0; shots=0;
    }
    private void barrage(ServerLevel world,Player p) {
        if(emitter==null) { if(--barrageDelay<=0) beginBarrage(p); return; }
        int since=++volleyAge;
        if(since<WINDUP && since%3==0) {
            if(shots==0) beam(world,emitter,aim,0,GUIDE);
            if(nextEmitter!=null) beam(world,nextEmitter,aim,0,GUIDE);
        }
        if(since==WINDUP || since==WINDUP+BETWEEN_SHOTS) {
            Destroyer firing=shots++==0?emitter:nextEmitter;
            if(firing!=null) {
                firing.entityData.set(CHARGE,false);
                if(!firing.isRemoved()) {
                    firing.playSound(SoundEvents.FIREWORK_ROCKET_BLAST,.9f,1.4f);
                    beam(world,firing,aim,6,BEAM);
                }
            }
        }
        if(since>=WINDUP+BETWEEN_SHOTS+RECOVER) {
            cancelBarrage(); barrageDelay=getHealth()<getMaxHealth()*.4?13:24;
        }
    }

    private static void beam(ServerLevel world,Destroyer source,Vec3 locked,float damage,DustParticleOptions color) {
        if(source.isRemoved()) return;
        Vec3 start=source.lens();
        Vec3 delta=locked.subtract(start);
        if(delta.lengthSqr()<.04) return;
        Vec3 end=start.add(delta.normalize().scale(Math.min(26,delta.length()+1.75)));
        if(!loadedRay(world,start,end)) return;
        var hit=world.clip(new ClipContext(start,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,source));
        Vec3 stop=hit.getLocation();
        double length=start.distanceTo(stop);
        int count=Math.min(30,(int)(length/(damage==0?1.9:.65)));
        for(int i=0;i<=count;i++) {
            Vec3 at=start.lerp(stop,(double)i/Math.max(1,count));
            world.sendParticles(color,at.x,at.y,at.z,1,0,0,0,0);
        }
        if(damage<=0 || length<=.02) return;
        Player first=null;
        double near=Double.MAX_VALUE;
        for(Player p:world.players()) if(targetable(p)) {
            var box=p.getBoundingBox();
            double d=box.contains(start)?0:box.clip(start,stop).map(start::distanceToSqr).orElse(Double.MAX_VALUE);
            if(d<near) { first=p; near=d; }
        }
        if(first!=null) first.hurt(source.damageSources().mobAttack(source),damage);
    }

    private void tickProbe(ServerLevel world) {
        Player p=world.getNearestPlayer(getX(),getY(),getZ(),35,x->x instanceof Player t && targetable(t));
        if(p==null) { if(++quietTicks>80) discard(); return; }
        quietTicks=0;
        double theta=(tickCount+slot*23)*.047;
        Vec3 goal=p.position().add(Math.cos(theta)*4.9,3.2+Math.sin(theta*.5),Math.sin(theta)*4.9);
        Vec3 next=position().add(velocity.lerp(goal.subtract(position()).normalize().scale(.31),.20));
        if(world.hasChunkAt(BlockPos.containing(next)) && clear(position(),next,this) &&
            world.noCollision(this,getBoundingBox().move(next.subtract(position())))) {
            velocity=next.subtract(position()); setPos(next);
        } else velocity=Vec3.ZERO;
        orient(p.getEyePosition().subtract(position()));
        if(--probeTimer==11 && clear(lens(),p.getEyePosition(),this)) {
            aim=p.getEyePosition().add(0,-.15,0);
            entityData.set(CHARGE,true);
            playSound(SoundEvents.NOTE_BLOCK_BIT.value(),.55f,1.34f);
        }
        if(aim!=null && probeTimer>0 && probeTimer%3==0) beam(world,this,aim,0,GUIDE);
        if(probeTimer<=0) {
            if(aim!=null) beam(world,this,aim,4,PROBE_BEAM);
            aim=null; entityData.set(CHARGE,false); probeTimer=48+random.nextInt(17);
        }
    }

    static boolean night(Level world) {
        long t=Math.floorMod(world.getDayTime(),24000L);
        return world.dimension()==Level.OVERWORLD && t>=13000 && t<23000;
    }
    @Override public void tick() {
        noPhysics=true;
        setDeltaMovement(Vec3.ZERO); super.tick(); setDeltaMovement(Vec3.ZERO);
        if(level().isClientSide) {
            oldHeading=heading; oldLean=lean;
            heading=Mth.approachDegrees(heading,entityData.get(YAW),42);
            lean=Mth.approach(lean,entityData.get(PITCH),.34f);
            return;
        }
        if(!(level() instanceof ServerLevel world) || !isAlive()) return;
        if(!root()) {
            if(owner==null || !owner.isAlive() || owner.isRemoved() || !owner.getUUID().equals(ownerId)) discard();
            else if(role()==PROBE) tickProbe(world);
            return;
        }
        if(!initialized) initialize();
        if(!night(world) || world.getDifficulty()==Difficulty.PEACEFUL) { discard(); return; }
        if (entrance!=0) {
            double dy=entrance<=14?.27:entrance<=28?-.10:0;
            setPos(getX(),getY()+dy,getZ());
            orient(new Vec3(0,dy,0.12));
            path.record(point(position()));
            updateParts();
            entrance=dev.riftstrata.Riftstrata.ENTER_MACHINE.advance(this,entrance);
            return;
        }
        pruneProbes(world);
        Player p=world.getNearestPlayer(getX(),getY(),getZ(),52,x->x instanceof Player t && targetable(t));
        if(p==null) {
            cancelBarrage();
            if(++lost>90) { discard(); return; }
            Vec3 down=position().add(0,-.25,0);
            if(down.y>world.getMinBuildHeight()+1) setPos(down);
        } else {
            lost=0; restoreProbes(world); burrow(world,p);
        }
        path.record(point(position()));
        updateParts();
        if(p!=null) { contact(p); barrage(world,p); }
        bossBar.setProgress(getHealth()/getMaxHealth());
    }

    private void clearOwned() {
        cancelBarrage();
        for(var p:parts) if(p!=null) p.discard();
        for(var p:probes) if(p!=null) p.discard();
        probes.clear();
        if(bossBar!=null) bossBar.removeAllPlayers();
    }
    @Override public void die(DamageSource source) {
        boolean firstDeath = !dead;
        super.die(source);
        if (!firstDeath || !dead) return;
        if(root()) clearOwned();
        else if(role()==PROBE && level() instanceof ServerLevel world)
            world.sendParticles(ParticleTypes.ELECTRIC_SPARK,getX(),getY()+.4,getZ(),12,.3,.3,.3,.05);
    }
    @Override public void remove(Entity.RemovalReason reason) {
        if(root()) {
            if(reason==Entity.RemovalReason.UNLOADED_TO_CHUNK)
                for(var probe:probes) queueProbe(probe);
            clearOwned();
        }
        super.remove(reason);
    }

    private DroneSave snapshot() { return new DroneSave(getUUID(),slot,probeTimer,getHealth(),getX(),getY(),getZ()); }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if(!root()) return;
        tag.putLong("ProbeSlots",launchedMask);
        tag.putInt("BarrageCooldown",Math.max(RECOVER,barrageDelay));
        ListTag body=new ListTag();
        List<PointSave> points=savedPath;
        if(initialized) points=path.snapshot().stream().map(p->new PointSave(p.x(),p.y(),p.z())).toList();
        for(var p:points) {
            CompoundTag t=new CompoundTag();
            t.putDouble("X",p.x); t.putDouble("Y",p.y); t.putDouble("Z",p.z); body.add(t);
        }
        tag.put("BodyPath",body);
        ListTag active=new ListTag();
        var snapshot=new ArrayList<>(savedProbes);
        for(var p:probes) if(liveOrUnloadedProbe(p)) snapshot.add(p.snapshot());
        var written=new HashSet<Integer>();
        for(var p:snapshot) {
            if(!written.add(p.slot)) continue;
            CompoundTag t=new CompoundTag();
            t.putUUID("Id",p.id); t.putInt("Slot",p.slot); t.putInt("Timer",p.timer); t.putFloat("HP",p.health);
            t.putDouble("X",p.x); t.putDouble("Y",p.y); t.putDouble("Z",p.z); active.add(t);
        }
        tag.put("SavedProbes",active);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if(!root()) return;
        savedProbes.clear();
        launchedMask=tag.getLong("ProbeSlots")&((1L<<(PARTS-1))-1);
        barrageDelay=Math.max(RECOVER,tag.getInt("BarrageCooldown"));
        var points=new ArrayList<PointSave>();
        for(Tag raw:tag.getList("BodyPath",Tag.TAG_COMPOUND)) {
            var t=(CompoundTag)raw;
            var p=new PointSave(t.getDouble("X"),t.getDouble("Y"),t.getDouble("Z"));
            if(Math.abs(p.x-getX())<=102 && Math.abs(p.y-getY())<=102 && Math.abs(p.z-getZ())<=102) points.add(p);
            if(points.size()==WormPath.MAX_POINTS) break;
        }
        savedPath=points;
        var ids=new HashSet<UUID>();
        var slots=new HashSet<Integer>();
        for(Tag raw:tag.getList("SavedProbes",Tag.TAG_COMPOUND)) {
            var t=(CompoundTag)raw; int index=t.getInt("Slot");
            var p=new Vec3(t.getDouble("X"),t.getDouble("Y"),t.getDouble("Z"));
            float hp=t.contains("HP",Tag.TAG_ANY_NUMERIC)?t.getFloat("HP"):16;
            if(t.hasUUID("Id") && hp>0 && Float.isFinite(hp) && index>=0 && index<PARTS-1 && launched(index) && distanceToSqr(p)<75*75 &&
                ids.add(t.getUUID("Id")) && slots.add(index))
                savedProbes.add(new DroneSave(t.getUUID("Id"),index,t.getInt("Timer"),Math.min(16,hp),p.x,p.y,p.z));
            if(savedProbes.size()==MAX_PROBES) break;
        }
        // No queued beam survives a load; only past probe releases and safe cooldowns do.
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return animation; }
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<Destroyer>(this,"drive",3,state->state.setAndContinue(
            isDeadOrDying()?BREAK:hurtTime>0?DAMAGE:charging()?AIM:DRIVE)));
        if (root()) controllers.add(dev.riftstrata.Riftstrata.ENTER_MACHINE.controller(this));
    }
}
