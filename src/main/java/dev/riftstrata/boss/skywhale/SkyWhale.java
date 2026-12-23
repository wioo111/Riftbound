package dev.riftstrata.boss.skywhale;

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
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.LivingEntity;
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

public final class SkyWhale extends Monster implements GeoEntity {
    private static final int CRUISE=0, WIND=1, FIN=2, RECOVER=3, CLOUD=4, DIVE=5, RETREAT=6;
    private static final int WIND_TICKS=26, FIN_TICKS=12, RECOVER_TICKS=94, CLOUD_TICKS=32, DIVE_TICKS=16;
    private static final int GUST_TICK=16, FIN_HIT_TICK=6;
    static boolean gustWindow(int age, double distSqr, boolean crouching, boolean seen) {
        return age==GUST_TICK && distSqr<=25.0 && !crouching && seen;
    }
    static boolean finWindow(int age, double distSqr, double bodyOffsetSqr, boolean seen) {
        return age==FIN_HIT_TICK && distSqr<=4.2*4.2 && bodyOffsetSqr<25.0 && seen;
    }
    static boolean rearWindow(double horizontalDot, double relativeY) {
        return horizontalDot<-.36 && relativeY>=.8;
    }
    private static final EntityDataAccessor<Integer> PHASE=SynchedEntityData.defineId(SkyWhale.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> LOW=SynchedEntityData.defineId(SkyWhale.class,EntityDataSerializers.BOOLEAN);
    private static final RawAnimation[] ACTIONS={
        RawAnimation.begin().thenLoop("cruise"), RawAnimation.begin().thenPlayAndHold("wind"),
        RawAnimation.begin().thenPlayAndHold("fin"), RawAnimation.begin().thenLoop("recover"),
        RawAnimation.begin().thenPlayAndHold("cloud"), RawAnimation.begin().thenPlayAndHold("dive"),
        RawAnimation.begin().thenLoop("retreat")};
    private static final RawAnimation DEATH=RawAnimation.begin().thenPlayAndHold("death");
    private final ServerBossEvent bar=new ServerBossEvent(getDisplayName(),BossEvent.BossBarColor.BLUE,BossEvent.BossBarOverlay.PROGRESS);
    private final AnimatableInstanceCache cache=GeckoLibUtil.createInstanceCache(this);
    private BlockPos home;
    // Session-local scenery, never part of the saved encounter or player state.
    private boolean islandArcScouted;
    private Vec3 outerIsland;
    private int age, absent, cycles;
    private boolean attempted, managed;
    private float lockedYaw;
    private Vec3 diveStep=Vec3.ZERO;

    public SkyWhale(EntityType<? extends SkyWhale> type, Level level) {
        super(type,level);
        setNoGravity(true);
        setPersistenceRequired();
        xpReward=85;
    }
    static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH,200).add(Attributes.ARMOR,4)
            .add(Attributes.FOLLOW_RANGE,34).add(Attributes.KNOCKBACK_RESISTANCE,1);
    }
    void bind(BlockPos site) { home=site.immutable(); managed=true; }
    public boolean weakPointOpen() { return entityData.get(PHASE)==RECOVER; }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(PHASE,CRUISE);
        entityData.define(LOW,false);
    }
    @Override public void startSeenByPlayer(ServerPlayer p) { super.startSeenByPlayer(p); bar.addPlayer(p); }
    @Override public void stopSeenByPlayer(ServerPlayer p) { super.stopSeenByPlayer(p); bar.removePlayer(p); }
    @Override protected void doPush(Entity other) {}
    @Override public boolean isPushable() { return false; }

    @Override public boolean canChangeDimensions() {
        return allowsNativePortal(super.canChangeDimensions(), managed, SkyWhaleContent.inRealm(level()));
    }

    static boolean allowsNativePortal(boolean parentAllows, boolean managed, boolean inFarRift) {
        return parentAllows && !(managed && inFarRift);
    }
    @Override public boolean causeFallDamage(float distance,float scale,DamageSource source) { return false; }
    @Override public void travel(Vec3 input) { setDeltaMovement(Vec3.ZERO); }
    @Override protected boolean shouldDespawnInPeaceful() { return false; } // finish reservation before removal

    private void turn(Vec3 delta) {
        if (delta.horizontalDistanceSqr()<.01) return;
        float yaw=(float)(Math.toDegrees(Math.atan2(delta.z,delta.x))-90);
        setYRot(Mth.approachDegrees(getYRot(),yaw,9));
        setYHeadRot(getYRot());
        setYBodyRot(getYRot());
    }

    private boolean fly(Vec3 step) {
        if (step.lengthSqr()<.0001) return true;
        if (!RayFlight.clear(this,step)) return false;
        move(MoverType.SELF,step);
        return true;
    }
    private void toward(Vec3 p,double max) { fly(RayFlight.limit(p.subtract(position()),max)); }

    // Scan at most 120 height samples once, from already-FULL chunks only.
    // A gap must be at least four whole void columns, after the origin platform.
    private Vec3 outerIsland(ServerLevel level, Vec3 center) {
        final int[][] directions={{1,0},{0,1},{-1,0},{0,-1},{1,1},{-1,1},{-1,-1},{1,-1}};
        Vec3 start=center.add(0,6,0);
        for (var dir:directions) {
            int dx=dir[0], dz=dir[1], last=dx*dz==0?21:15, gap=0;
            for (int i=4;i<=last;i++) {
                int x=home.getX()+dx*i, z=home.getZ()+dz*i;
                var pos=new BlockPos(x,home.getY(),z);
                var chunk=level.getChunkSource().getChunkNow(x>>4,z>>4);
                if (chunk==null || !level.getWorldBorder().isWithinBounds(pos)) break;
                int top=chunk.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,x&15,z&15);
                if (top<level.getMinBuildHeight()) { gap++; continue; }
                if (gap>=4 && top>=home.getY()-4 && top<=home.getY()+2
                        && chunk.getBlockState(pos.atY(top)).isFaceSturdy(level,pos.atY(top),net.minecraft.core.Direction.UP)) {
                    var point=new Vec3(x+.5,start.y,z+.5);
                    // Prove inclusive hull sweeps from the entity's actual altitude to
                    // both waypoints. Dynamic obstructions are checked again every step.
                    if (RayFlight.clear(this,start.subtract(position()))
                            && RayFlight.clear(this,point.subtract(position()))) return point;
                }
                gap=0;
            }
        }
        return null;
    }

    private boolean islandCruise(ServerLevel level, Vec3 center) {
        if (!managed) return false;
        if (!islandArcScouted) {
            islandArcScouted=true;
            outerIsland=outerIsland(level,center);
        }
        if (outerIsland==null || age>120) return false;
        Vec3 dest=age<=60?outerIsland:center.add(0,6,0);
        var step=RayFlight.limit(dest.subtract(position()),.40);
        turn(step);
        if (fly(step)) return true;
        // No teleport, extra chunk ticket or attack delay if terrain changed.
        outerIsland=null;
        return false;
    }

    private void action(int phase) {
        entityData.set(PHASE,phase);
        age=0;
        attempted=false;
        if (phase==WIND || phase==CLOUD) playSound(SkyWhaleContent.CALL.get(),1.6F,phase==WIND?.59F:.42F);
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level)) return;
        if (home==null) home=blockPosition();
        var center=Vec3.atBottomCenterOf(home);
        if (level.getDifficulty()==Difficulty.PEACEFUL) { leave(level); return; }
        boolean low=entityData.get(LOW) || getHealth()<=getMaxHealth()*.5F;
        entityData.set(LOW,low);
        bar.setProgress(getHealth()/getMaxHealth());
        bar.setColor(low?BossEvent.BossBarColor.PURPLE:BossEvent.BossBarColor.BLUE);
        int phase=entityData.get(PHASE);
        Player p=level.getNearestPlayer(center.x,center.y,center.z,28,
            e->e instanceof Player q && q.isAlive() && !q.isSpectator() && !q.isCreative());
        ++age;
        if (phase==RETREAT) {
            toward(center.add(0,12,0),.42);
            if (age>=28) leave(level);
            return;
        }
        if (p==null) {
            if (++absent>120 && managed) action(RETREAT);
            else toward(center.add(0,6,0),.19);
            return;
        }
        absent=0;
        boolean close=p.distanceToSqr(center)<13*13;
        if (phase==CRUISE) {
            if (!islandCruise(level,center)) {
                double theta=age*.047+cycles*1.55;
                Vec3 dest=center.add(Math.cos(theta)*10,6+Math.sin(theta*2),Math.sin(theta)*10);
                turn(dest.subtract(position()));
                toward(dest,.40);
            }
            if (age>=125 && close) {
                cycles++;
                action(low && cycles%2==0 ? CLOUD : WIND);
            }
        } else if (phase==WIND) {
            var course=center.subtract(position());
            turn(course);
            toward(center.add(0,2,0),.34);
            if (age==1 || age==10) circle(level,center,4.2);
            // Shelter or crouching counters the wake. Never add horizontal velocity near a void edge.
            if (age==GUST_TICK && gustWindow(age,p.distanceToSqr(center),p.isCrouching(),hasLineOfSight(p)))
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,26,0));
            if (age>=WIND_TICKS) { lockedYaw=getYRot(); action(FIN); }
        } else if (phase==FIN) {
            setYRot(lockedYaw);
            if (age==FIN_HIT_TICK && !attempted
                    && finWindow(age,p.distanceToSqr(center),distanceToSqr(center),hasLineOfSight(p))) {
                attempted=true;
                if (p.hurt(damageSources().mobAttack(this),low?9:7))
                    p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,24,0));
            }
            if (age>=FIN_TICKS) action(RECOVER);
        } else if (phase==CLOUD) {
            toward(center.add(0,9,0),.45);
            if (age==2 || age==16) circle(level,center,4.2);
            if (age==10 || age==22)
                level.sendParticles(ParticleTypes.CLOUD,getX(),getY()+1,getZ(),12,1,.4,1,.05);
            if (age>=CLOUD_TICKS) {
                Vec3 goal=center.add(0,1.4,0);
                diveStep=RayFlight.limit(goal.subtract(position()).scale(1.0/DIVE_TICKS),.66);
                action(DIVE);
            }
        } else if (phase==DIVE) {
            if (!fly(diveStep) || getY()<home.getY()+1.25) { action(RECOVER); return; }
            if (!attempted && position().distanceToSqr(p.position())<3.9*3.9 && hasLineOfSight(p)) {
                attempted=true;
                p.hurt(damageSources().mobAttack(this),10);
            }
            if (age>=DIVE_TICKS) action(RECOVER);
        } else if (phase==RECOVER) {
            toward(center.add(0,.25,0),.34);
            if (age>=RECOVER_TICKS) action(CRUISE);
        }
    }
    private static void circle(ServerLevel level,Vec3 center,double radius) {
        for(int i=0;i<14;i++) {
            double a=i*2*Math.PI/14;
            level.sendParticles(ParticleTypes.CLOUD,center.x+Math.cos(a)*radius,center.y+.35,
                center.z+Math.sin(a)*radius,1,0,0,0,0);
        }
    }

    @Override public boolean hurt(DamageSource source,float amount) {
        Entity attacker=source.getDirectEntity();
        boolean rearHit=false;
        if (attacker!=null) {
            if (weakPointOpen()) {
                Vec3 from=(attacker instanceof LivingEntity living ? living.getEyePosition() : attacker.position())
                    .subtract(position());
                rearHit=rearWindow(from.multiply(1,0,1).normalize().dot(getLookAngle().multiply(1,0,1).normalize()),
                    from.y);
                if (rearHit) amount*=1.65F;
            } else if (entityData.get(PHASE)==CLOUD) amount*=.6F;
        }
        float before=getHealth();
        boolean applied=super.hurt(source,amount);
        if (rearHit && applied && getHealth()<before && level() instanceof ServerLevel server) {
            Vec3 flash=position().subtract(getLookAngle().multiply(1,0,1).normalize().scale(1.2))
                .add(0,getBbHeight()*.72,0);
            server.sendParticles(ParticleTypes.END_ROD,flash.x,flash.y,flash.z,6,.23,.18,.23,.022);
            playSound(SoundEvents.AMETHYST_BLOCK_CHIME,.85F,.7F);
        }
        return applied;
    }

    @Override public void die(DamageSource source) {
        boolean alreadyDying = getPose()==Pose.DYING;
        super.die(source);
        // Forge can cancel the death before vanilla changes pose; do not clear its scheduler slot then.
        if (!alreadyDying && getPose()==Pose.DYING && managed && level() instanceof ServerLevel server)
            SkyWhaleContent.ENCOUNTER.finish(server,getUUID());
    }
    private void leave(ServerLevel level) {
        if (managed) SkyWhaleContent.ENCOUNTER.finish(level,getUUID());
        discard();
    }
    @Override public void addAdditionalSaveData(CompoundTag t) {
        super.addAdditionalSaveData(t);
        if(home!=null) t.putLong("SkyHome",home.asLong());
        t.putBoolean("Managed",managed);
        t.putBoolean("Low",entityData.get(LOW));
        t.putInt("Cycles",cycles);
        t.putBoolean("Retreat",entityData.get(PHASE)==RETREAT);
    }
    @Override public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        if(t.contains("SkyHome")) home=BlockPos.of(t.getLong("SkyHome"));
        managed=t.getBoolean("Managed"); cycles=t.getInt("Cycles");
        entityData.set(LOW,t.getBoolean("Low"));
        // Never replay an armed hit when a chunk is reloaded.
        action(t.getBoolean("Retreat")?RETREAT:RECOVER);
    }
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar r) {
        r.add(new AnimationController<>(this,"sky_whale",4,state ->
            state.setAndContinue(isDeadOrDying()?DEATH:ACTIONS[entityData.get(PHASE)])));
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
