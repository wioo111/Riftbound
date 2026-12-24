package dev.riftstrata.wyrm;

import dev.riftstrata.combat.WormPath;
import dev.riftstrata.wyrm.WyrmFight.Act;
import java.util.List;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class EidolonWyrm extends Monster implements GeoEntity, dev.riftstrata.Arrival.Summoned {
    private int entrance;
    @Override public void handleEntityEvent(byte event) {
        if (event == dev.riftstrata.Arrival.FLASH) dev.riftstrata.Riftstrata.ENTER_ABYSS.show(this);
        else if (event == dev.riftstrata.Arrival.PREPARE) dev.riftstrata.Arrival.conceal(this);
        else super.handleEntityEvent(event);
    }

    @Override public void beginArrival() { entrance=dev.riftstrata.Arrival.prepare(this); }

    public static final int PARTS=16;
    public static final double SPACING=1.52;
    private static final EntityDataAccessor<Integer> MOVE=SynchedEntityData.defineId(EidolonWyrm.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> PHASE=SynchedEntityData.defineId(EidolonWyrm.class,EntityDataSerializers.INT);
    private static final DustParticleOptions CYAN=new DustParticleOptions(new Vector3f(.12f,.78f,1),1.16f);
    private static final DustParticleOptions AMBER=new DustParticleOptions(new Vector3f(1,.44f,.07f),1.27f);
    private static final RawAnimation SWIM=loop("swim"), COIL=loop("coil"), BITE=clip("bite"), CAST=clip("cast"),
        SHED=clip("shed"), FALL=clip("fall"), FLINCH=clip("flinch");

    private final AnimatableInstanceCache animations=GeckoLibUtil.createInstanceCache(this);
    private final ServerBossEvent bar=new ServerBossEvent(getDisplayName(),BossEvent.BossBarColor.BLUE,BossEvent.BossBarOverlay.PROGRESS);
    private final WormPath path=new WormPath(PARTS*SPACING);
    private boolean initialized;
    private Vec3 previousHead;
    private WormPath.Samples currentTrail,previousTrail,renderTrail;
    private Vec3 velocity=Vec3.ZERO, locked=Vec3.ZERO, strikeLine=Vec3.ZERO;
    private List<Vec3> marks=List.of();
    private int age, wait=38, cycle, idle, losDelay, direction=1;
    private long childUntil, expires;
    private UUID caller, owner, child;
    private final Set<UUID> hit = new HashSet<>();

    public EidolonWyrm(EntityType<? extends EidolonWyrm> type, Level level) {
        super(type,level);
        setNoGravity(true);
        xpReward=juvenile()?0:100;
    }

    public static AttributeSupplier.Builder attributes(boolean young) {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH,young?26:280)
            .add(Attributes.ARMOR,young?0:6).add(Attributes.MOVEMENT_SPEED,.25)
            .add(Attributes.FOLLOW_RANGE,64).add(Attributes.ATTACK_DAMAGE,young?4:10)
            .add(Attributes.KNOCKBACK_RESISTANCE,1);
    }

    public boolean juvenile() { return getType()==WyrmContent.YOUNG.get(); }
    public double spacing() { return juvenile()?SPACING*.52:SPACING; }
    public int parts() { return juvenile()?9:PARTS; }
    private static final Act[] ACTIONS=Act.values();
    public Act action() { return ACTIONS[entityData.get(MOVE)]; }
    public int phase() { return entityData.get(PHASE); }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(MOVE,Act.STALK.ordinal());
        entityData.define(PHASE,1);
    }
    @Override public boolean canBreatheUnderwater() { return true; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public boolean isPersistenceRequired() { return true; }
    @Override public boolean fireImmune() { return false; }
    @Override public boolean causeFallDamage(float distance,float multiplier,DamageSource source) { return false; }
    @Override public void travel(Vec3 input) {
        // Server movement goes through bounded water/collision checks; the client interpolates the tracked head.
        setDeltaMovement(Vec3.ZERO);
        calculateEntityAnimation(false);
    }
    @Override public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        if(!juvenile()) bar.addPlayer(player);
    }
    @Override public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bar.removePlayer(player);
    }
    @Override public boolean hurt(DamageSource damage,float amount) {
        if (damage.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(damage,amount);
        if (damage.getEntity() instanceof EidolonWyrm || damage.getDirectEntity() instanceof EidolonWyrm) return false;
        if (action()==Act.RETREAT && damage.getEntity() instanceof Player p && !p.isInWater()) return false;
        return super.hurt(damage,amount);
    }
    @Override public void die(DamageSource source) {
        boolean firstDeath = !dead;
        super.die(source);
        if (!firstDeath || !dead) return;
        if (level() instanceof ServerLevel sea && child!=null && sea.getEntity(child) instanceof EidolonWyrm minion) {
            minion.discard();
        }
        bar.setProgress(0);
        bar.removeAllPlayers();
    }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.GUARDIAN_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ELDER_GUARDIAN_DEATH; }

    void calledBy(Player player) { caller=player.getUUID(); }
    private void begin(Act next) {
        entityData.set(MOVE,next.ordinal());
        age=0; marks=List.of(); hit.clear();
    }
    private void rest(int length) { begin(Act.RECOVER); wait=length; }
    private static RawAnimation loop(String name) { return RawAnimation.begin().thenLoop("animation.eidolon."+name); }
    private static RawAnimation clip(String name) { return RawAnimation.begin().thenPlay("animation.eidolon."+name); }
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this,"swim",3,s->s.setAndContinue(
            isDeadOrDying()?FALL:action()==Act.SHED?SHED:
            hurtTime>7?FLINCH:switch(action()) {
                case DIVE,CROSS -> BITE;
                case RISE,MIST,CALL,VORTEX -> CAST;
                case RECOVER -> COIL;
                default -> SWIM;
            })));
        if (!juvenile()) controllers.add(dev.riftstrata.Riftstrata.ENTER_ABYSS.controller(this));
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return animations; }

    @Override public void tick() {
        super.tick();
        if (isDeadOrDying()) return;
        ensureTrail();
        if (!(level() instanceof ServerLevel sea)) {
            recordTrail();
            return;
        }
        if (entrance!=0) {
            entrance=dev.riftstrata.Riftstrata.ENTER_ABYSS.advance(this,entrance);
            return;
        }
        if (juvenile()) {
            int state=minionState(sea);
            if (state==0) { discard(); return; }
            if (state==1) { if (action()!=Act.RECOVER) rest(12); return; }
        }
        if (!juvenile()) bar.setProgress(getHealth()/getMaxHealth());
        if (sea.getDifficulty()==Difficulty.PEACEFUL) { discard(); return; }

        Player prey=findPrey(sea);
        if (!eligiblePrey(sea,prey)) {
            if (action()!=Act.RETREAT) begin(Act.RETREAT);
            retreat(sea);
            if (++idle>(juvenile()?55:460)) discard();
            return;
        }
        idle=0;
        if (action()==Act.RETREAT) rest(42);
        boolean hard=sea.getDifficulty()==Difficulty.HARD;
        boolean shallow=sea.getSeaLevel()-prey.getY()<10;
        int next=juvenile()?1:WyrmFight.phase(getHealth(),getMaxHealth());
        if (next>phase() && action()!=Act.SHED) {
            entityData.set(PHASE,next);
            cycle=0;
            begin(Act.SHED);
            tone(SoundEvents.ELDER_GUARDIAN_CURSE,1.5f,.85f);
        }
        if (action()==Act.RECOVER || action()==Act.STALK) {
            orbit(sea,prey,action()==Act.RECOVER?(juvenile()?2.7:4.2):11,action()==Act.RECOVER?.18:.31);
            if ((--wait)<=0) {
                Act nextAct=WyrmFight.pick(phase(),cycle++,juvenile());
                if (nextAct==Act.CALL && childUntil>sea.getGameTime()) nextAct=Act.MIST;
                begin(nextAct);
                locked=prey.position().add(0,.65,0);
                if(nextAct==Act.DIVE || nextAct==Act.CROSS) tone(SoundEvents.DROWNED_SHOOT,1.6f,.66f);
                else tone(SoundEvents.CONDUIT_AMBIENT_SHORT,1.6f,nextAct==Act.VORTEX?.64f:.9f);
            }
            return;
        }
        Act act=action();
        age++;
        if (act==Act.SHED) {
            orbit(sea,prey,9,.26);
            if(age%4==0) flecks(sea,center(),14,AMBER);
        } else if (act==Act.DIVE || act==Act.CROSS) {
            charge(sea,prey,act,hard,shallow);
        } else {
            cast(sea,prey,act);
        }
        if (age>=act.duration) {
            if (cycle%2==0) direction=-direction;
            rest(WyrmFight.recover(act,hard,shallow));
        }
    }

    private Player findPrey(ServerLevel sea) {
        Player original=caller==null?null:sea.getPlayerByUUID(caller);
        if (eligiblePrey(sea,original) && original.isUnderWater() && distanceToSqr(original)<48*48) return original;
        // Narrow local search; flooded players are preferred to spectators on shore.
        return sea.getNearestPlayer(getX(),getY(),getZ(),48,e->e instanceof Player p && eligiblePrey(sea,p));
    }
    private boolean eligiblePrey(ServerLevel sea,Player p) {
        return p!=null && valid(p) && p.isInWater() && (!p.isPassenger() || p.isUnderWater())
            && sea.getSeaLevel()-p.getY()>=3 && distanceToSqr(p)<=54*54;
    }
    private static boolean valid(Player player) {
        return player.isAlive() && !player.isSpectator() && !player.getAbilities().invulnerable;
    }

    private void orbit(ServerLevel sea, Player prey,double radius,double speed) {
        Vec3 offset=position().subtract(prey.position());
        Vec3 away=new Vec3(offset.x,0,offset.z).normalize();
        if (away.lengthSqr()<.1) away=new Vec3(0,0,1);
        double approach=Mth.clamp((radius-offset.horizontalDistance())*.32,-1,1);
        Vec3 tangent=new Vec3(-away.z*direction,0,away.x*direction);
        double below=action()==Act.STALK?3:action()==Act.SHED?2:0;
        double height=Mth.clamp((prey.getY()-below-getY())*.24,-.64,.64);
        Vec3 heading=tangent.scale(.64).add(away.scale(approach)).add(0,height,0);
        swim(sea,heading,speed,.18);
    }

    private void retreat(ServerLevel sea) {
        // Trace back only over the local water volume. If trapped, stop; never burrow, teleport or force-load.
        swim(sea,new Vec3(velocity.x*.38,-.78,velocity.z*.38),.25,.18);
        if(tickCount%12==0 && water(sea,BlockPos.containing(center()))) flecks(sea,center(),4,CYAN);
    }

    private void charge(ServerLevel sea,Player prey,Act act,boolean hard,boolean shallow) {
        if (age<act.lock) {
            if (age<act.lock-6) locked=prey.position().add(prey.getDeltaMovement().scale(3)).add(0,.65,0);
            // Rise above the victim for dive, or slip sideways to cross the swimming lane.
            Vec3 gap=locked.subtract(center());
            Vec3 away=new Vec3(-gap.x,0,-gap.z).normalize();
            Vec3 approach=act==Act.DIVE?away.scale(.45).add(0,.82,0):
                new Vec3(-away.z*direction,.15,away.x*direction);
            if(gap.length()>12) approach=gap.scale(.25).add(approach);
            swim(sea,age>=act.lock-6?locked.subtract(center()):approach,age>=act.lock-6?.08:.24,.22);
            if (age%3==0) pulseLine(sea,center(),locked,act==Act.CROSS?AMBER:CYAN);
            return;
        }
        if (age==act.lock) {
            strikeLine=locked.subtract(center()).normalize();
            if(strikeLine.lengthSqr()<.1) strikeLine=getLookAngle();
            tone(SoundEvents.ELDER_GUARDIAN_AMBIENT,1.75f,.82f);
        }
        Vec3 from=center();
        double speed=juvenile()?.67:act==Act.CROSS?1.18:1.04;
        speed*=hard?1.12:1;
        if(shallow) speed*=1.07;
        boolean advanced=swim(sea,strikeLine,speed,.58);
        if (age%2==0) flecks(sea,center(),8,act==Act.CROSS?AMBER:CYAN);
        if (advanced && WyrmFight.strike(act,age)) {
            Vec3 to=center();
            AABB zone=new AABB(from,to).inflate(juvenile()?.86:1.32);
            for (Player p:sea.getEntitiesOfClass(Player.class,zone,q->valid(q)&&q.isUnderWater())) {
                Vec3 at=p.position().add(0,.7,0);
                if (distanceToSegment(at,from,to)> (juvenile()?.9:1.38) || !clear(sea,to,at)) continue;
                if (!hit.add(p.getUUID())) continue;
                p.hurt(damageSources().mobAttack(this),juvenile()?4:phase()>=3?12:10);
            }
        }
        if(!advanced) rest(36);
    }

    private void cast(ServerLevel sea, Player prey, Act action) {
        if (age < action.lock-12) locked=prey.position().add(0,.45,0);
        if (age==action.lock-12) {
            Vec3 facing=prey.getLookAngle();
            Vec3 across=new Vec3(-facing.z,0,facing.x).normalize();
            if(across.lengthSqr()<.1) across=new Vec3(1,0,0);
            marks=switch(action) {
                case RISE -> List.of(locked,locked.add(across.scale(3)).add(0,.65,0),
                    locked.add(across.scale(-3)).add(0,.65,0));
                case MIST -> List.of(locked.add(0,-.9,0),locked.add(across.scale(2.9)).add(0,-1.4,0),
                    locked.add(across.scale(-2.9)).add(0,-1.4,0));
                case VORTEX -> List.of(locked.add(across.scale(2.8)),locked.add(across.scale(-2.8)),
                    locked.add(0,2.8,0),locked.add(0,-2.8,0),locked);
                case CALL -> List.of(center().add(across.scale(2.8)).add(0,-.6,0));
                default -> List.of();
            };
        }
        orbit(sea,prey,action==Act.CALL?9:7,.20);
        if (age<action.lock && age%2==0) for(Vec3 mark:marks)
            if (water(sea,BlockPos.containing(mark))) mark(sea,mark,action==Act.MIST?CYAN:AMBER);
        if (!WyrmFight.strike(action,age)) return;
        if (action==Act.CALL) { summonYoung(sea); return; }
        tone(action==Act.RISE?SoundEvents.CONDUIT_ATTACK_TARGET:SoundEvents.GUARDIAN_ATTACK,1.45f,
             action==Act.VORTEX?.61f:1.12f);
        for(Vec3 mark:marks) {
            if (!water(sea,BlockPos.containing(mark))) continue;
            double radius=action==Act.VORTEX?1.22:1.27;
            flecks(sea,mark,24,action==Act.MIST?CYAN:AMBER);
            for(Player p:sea.getEntitiesOfClass(Player.class,AABB.ofSize(mark,2*radius,2.8,2*radius),q->
                    valid(q)&&q.isUnderWater()&&q.position().add(0,.6,0).distanceTo(mark)<=radius+.12)) {
                if (hit.contains(p.getUUID()) || !clear(sea,center(),mark) || !clear(sea,mark,p.position().add(0,.5,0))) continue;
                if (!hit.add(p.getUUID())) continue;
                if(p.hurt(damageSources().mobAttack(this),action==Act.MIST?5:action==Act.VORTEX?10:8)) {
                    if(action==Act.MIST) p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,66,1));
                    else if(action==Act.VORTEX) {
                        Vec3 impulse=mark.subtract(p.position()).normalize().scale(.41);
                        p.setDeltaMovement(p.getDeltaMovement().add(impulse));
                        p.hurtMarked=true;
                    } else { p.setDeltaMovement(p.getDeltaMovement().add(0,.40,0)); p.hurtMarked=true; }
                }
            }
        }
    }

    private void summonYoung(ServerLevel sea) {
        if (juvenile() || childUntil>sea.getGameTime() || marks.isEmpty()) return;
        Vec3 at=marks.get(0);
        if (!fullyWet(sea,at,1) || !loaded(sea,AABB.ofSize(at,1.16,1.1,1.16))) return;
        EidolonWyrm minion=WyrmContent.YOUNG.get().create(sea);
        if (minion==null) return;
        minion.moveTo(at.x,at.y,at.z,getYRot(),0);
        if (!sea.noCollision(minion,minion.getBoundingBox())) return;
        minion.owner=getUUID();
        minion.caller=caller;
        minion.expires=sea.getGameTime()+230;
        minion.wait=8;
        if (!sea.addFreshEntity(minion)) return;
        child=minion.getUUID();
        childUntil=minion.expires;
        tone(SoundEvents.GUARDIAN_AMBIENT,1.9f,1.38f);
        flecks(sea,at,33,CYAN);
    }

    private int minionState(ServerLevel sea) {
        if (expires<=sea.getGameTime() || owner==null) return 0;
        Entity parent=sea.getEntity(owner);
        if(parent instanceof EidolonWyrm adult && adult.isAlive() && !adult.juvenile()
            && adult.distanceToSqr(this)<56*56 && getUUID().equals(adult.child)) {
            losDelay=0;
            return 2;
        }
        return parent==null && ++losDelay<=32?1:0;
    }

    private boolean swim(ServerLevel sea,Vec3 wish,double speed,double turn) {
        Vec3 desired=wish.normalize().scale(speed);
        Vec3 step=velocity.lerp(desired,turn);
        if (step.lengthSqr()<1e-6) step=desired.scale(.25);
        if (step.lengthSqr()<1e-6) return false;
        if (!canSwim(sea,step)) {
            if ((action()==Act.DIVE || action()==Act.CROSS) && age>=action().lock) {
                velocity=Vec3.ZERO;
                return false; // Locked charge hits terrain instead of silently redirecting.
            }
            Vec3 across=new Vec3(-step.z*direction,.12,step.x*direction).normalize().scale(Math.min(speed,.29));
            Vec3[] escapes={step.scale(.50),across,across.scale(-1),new Vec3(0,-.25,0),new Vec3(0,.22,0),
                new Vec3(-step.x,0,-step.z).normalize().scale(.19)};
            boolean found=false;
            for(Vec3 option:escapes) if(option.lengthSqr()>1e-6 && canSwim(sea,option)) {
                step=option; found=true; break;
            }
            if(!found) { velocity=Vec3.ZERO; return false; }
        }
        Vec3 was=position();
        move(MoverType.SELF,step);
        velocity=position().subtract(was);
        if(velocity.horizontalDistance()>.018) {
            setYRot((float)Math.toDegrees(Math.atan2(-velocity.x,velocity.z)));
            setYBodyRot(getYRot());
            setYHeadRot(getYRot());
        }
        if(velocity.lengthSqr()>1e-6) setXRot((float)Math.toDegrees(-Math.atan2(velocity.y,velocity.horizontalDistance())));
        recordTrail();
        return velocity.lengthSqr()>1e-5;
    }
    private boolean canSwim(ServerLevel sea,Vec3 step) {
        AABB swept=getBoundingBox().expandTowards(step);
        if (!loaded(sea,swept) || !sea.getWorldBorder().isWithinBounds(swept)
            || !sea.noCollision(this,getBoundingBox().move(step))) return false;
        boolean wet=fullyWet(sea,position().add(step),getBbHeight());
        if(wet) return true;
        // Retreat may descend into water from an administrative dry spawn, with no attack above water.
        Vec3 next=position().add(step);
        if(action()!=Act.RETREAT || step.y>=0 || next.y<sea.getMinBuildHeight()+1 || isInWater()) return false;
        for(int i=0;i<=4;i++) if(water(sea,BlockPos.containing(next.add(0,-i,0)))) return true;
        return false;
    }
    private boolean clear(Level world,Vec3 from,Vec3 to) {
        return loaded(world,new AABB(from,to)) && world.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,
            this)).getType()==HitResult.Type.MISS;
    }
    private static double distanceToSegment(Vec3 test,Vec3 a,Vec3 b) {
        Vec3 delta=b.subtract(a);
        double alpha=delta.lengthSqr()<1e-8?0:Mth.clamp(test.subtract(a).dot(delta)/delta.lengthSqr(),0,1);
        return test.distanceTo(a.add(delta.scale(alpha)));
    }
    static boolean loaded(Level level,AABB bounds) {
        return level.hasChunksAt(Mth.floor(bounds.minX),Mth.floor(bounds.minZ),Mth.floor(bounds.maxX),Mth.floor(bounds.maxZ));
    }
    static boolean water(Level level,BlockPos at) {
        return level.hasChunkAt(at) && level.getFluidState(at).is(FluidTags.WATER);
    }
    static boolean fullyWet(Level level,Vec3 feet,double height) {
        return water(level,BlockPos.containing(feet.add(0,.18,0)))
            && water(level,BlockPos.containing(feet.add(0,Math.max(.28,height-.15),0)));
    }
    static boolean deep(Level level,BlockPos at) {
        if(level.dimension()!=Level.OVERWORLD || level.getSeaLevel()-at.getY()<10
            || !water(level,at) || !water(level,at.above(6))) return false;
        var biome=level.getBiome(at);
        return biome.is(Biomes.DEEP_OCEAN)||biome.is(Biomes.DEEP_COLD_OCEAN)
            ||biome.is(Biomes.DEEP_FROZEN_OCEAN)||biome.is(Biomes.DEEP_LUKEWARM_OCEAN);
    }
    private Vec3 center() { return position().add(0,getBbHeight()*.5,0); }
    private static WormPath.Point point(Vec3 p) { return new WormPath.Point(p.x,p.y,p.z); }
    private void ensureTrail() {
        if (initialized) return;
        path.reset(point(position()),point(getLookAngle()));
        previousHead=position();
        initialized=true;
    }
    private void recordTrail() {
        Vec3 p=position();
        boolean discontinuity=previousHead.distanceToSqr(p)>64;
        if(discontinuity) path.reset(point(p),point(getLookAngle()));
        else path.record(point(p));
        previousHead=p;
        if(level().isClientSide) {
            if(currentTrail==null) initClientTrail();
            var swap=previousTrail;
            previousTrail=currentTrail;
            currentTrail=swap;
            path.sampleInto(spacing(),currentTrail);
            if(discontinuity) path.sampleInto(spacing(),previousTrail);
        }
    }
    private void initClientTrail() {
        currentTrail=new WormPath.Samples(parts());
        previousTrail=new WormPath.Samples(parts());
        renderTrail=new WormPath.Samples(parts());
        path.sampleInto(spacing(),currentTrail);
        path.sampleInto(spacing(),previousTrail);
    }
    /** Consumed synchronously during this draw only. */
    public WormPath.Samples renderTrail(float partial) {
        ensureTrail();
        if(currentTrail==null) initClientTrail();
        renderTrail.interpolate(previousTrail,currentTrail,partial);
        return renderTrail;
    }
    public List<WormPath.Pose> lerpedTrail(float partial) { return renderTrail(partial).snapshot(); }
    private void tone(SoundEvent sound,float volume,float pitch) { playSound(sound,volume,pitch); }
    private static void pulseLine(ServerLevel sea,Vec3 from,Vec3 to,DustParticleOptions color) {
        for(int i=1;i<=8;i++) {
            Vec3 p=from.lerp(to,i/9.);
            if (water(sea,BlockPos.containing(p))) sea.sendParticles(color,p.x,p.y,p.z,1,.09,.09,.09,0);
        }
    }
    private static void mark(ServerLevel sea,Vec3 at,DustParticleOptions color) {
        for(int i=0;i<4;i++) {
            double a=i*Math.PI/2;
            sea.sendParticles(color,at.x+Math.cos(a)*.83,at.y,at.z+Math.sin(a)*.83,1,0,0,0,0);
        }
        sea.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP,at.x,at.y,at.z,4,.18,.42,.18,.02);
    }
    private static void flecks(ServerLevel sea,Vec3 at,int count,DustParticleOptions color) {
        sea.sendParticles(color,at.x,at.y,at.z,count,.58,.56,.58,.03);
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("EidolonPhase",phase());
        tag.putInt("EidolonCycle",Math.floorMod(cycle,60));
        tag.putInt("EidolonTurn",direction);
        if (caller!=null) tag.putUUID("EidolonCaller",caller);
        if (owner!=null) tag.putUUID("EidolonOwner",owner);
        if (child!=null) tag.putUUID("EidolonChild",child);
        tag.putLong("EidolonChildUntil",childUntil);
        tag.putLong("EidolonExpires",expires);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(PHASE,Mth.clamp(tag.getInt("EidolonPhase"),1,3));
        cycle=Math.floorMod(tag.getInt("EidolonCycle"),60);
        direction=tag.getInt("EidolonTurn")<0?-1:1;
        caller=tag.hasUUID("EidolonCaller")?tag.getUUID("EidolonCaller"):null;
        owner=tag.hasUUID("EidolonOwner")?tag.getUUID("EidolonOwner"):null;
        child=tag.hasUUID("EidolonChild")?tag.getUUID("EidolonChild"):null;
        childUntil=tag.getLong("EidolonChildUntil");
        expires=tag.getLong("EidolonExpires");
        initialized=false;
        rest(46); // Cancel in-flight hits and rebuild the visual tail from this head only.
    }
}
