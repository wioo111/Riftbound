package dev.riftstrata.world.wildlife;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.util.RandomSource;
import org.joml.Vector3f;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.core.animation.RawAnimation;

public final class RedCladGhost extends WildMonster {
    private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> VEILED =
            net.minecraft.network.syncher.SynchedEntityData.defineId(RedCladGhost.class,
                    net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);
    private static final net.minecraft.network.syncher.EntityDataAccessor<java.util.Optional<BlockPos>> TRACE =
            net.minecraft.network.syncher.SynchedEntityData.defineId(RedCladGhost.class,
                    net.minecraft.network.syncher.EntityDataSerializers.OPTIONAL_BLOCK_POS);
    private static final RawAnimation VEIL = RawAnimation.begin().thenLoop("veil");
    private long unveilAt, nextVeil;
    private boolean nightApparition;
    private long nextShift, nextCloth, nextTrace, traceUntil, quietUntil, nextQuiet;
    private Vec3 lastObserved;
    private static final DustParticleOptions CLOTH = new DustParticleOptions(new Vector3f(.46F, .18F, .19F), .7F);

    public java.util.Optional<BlockPos> clothTrace() { return entityData.get(TRACE); }
    public int textureVariant() { return Math.floorMod(getUUID().hashCode(), 3); }

    public static boolean canAppear(EntityType<RedCladGhost> type, ServerLevelAccessor world, MobSpawnType reason,
                                    BlockPos pos, RandomSource random) {
        if (reason != MobSpawnType.NATURAL && reason != MobSpawnType.CHUNK_GENERATION) return true;
        if (reason == MobSpawnType.CHUNK_GENERATION) return false;
        ServerLevel level = world.getLevel();
        long t = Math.floorMod(level.getDayTime(), 24000L);
        if (!Level.OVERWORLD.equals(level.dimension()) || level.getDifficulty() == Difficulty.PEACEFUL
                || t < 14000 || t >= 22000 || !level.canSeeSky(pos)
                || !Monster.checkMonsterSpawnRules(type, world, reason, pos, random)) return false;
        return branch(level, pos, 4) != null;
    }

    private static BlockPos branch(ServerLevel level, BlockPos base, int radius) {
        // Fixed bounded loaded-region inspection, only at natural placement or occasional actual movement.
        for (int y=3; y<=5; y++) for (int x=-radius; x<=radius; x++) for (int z=-radius; z<=radius; z++) {
            BlockPos p = base.offset(x,y,z);
            if (level.hasChunkAt(p) && level.getBlockState(p).is(BlockTags.LEAVES)
                    && level.getBlockState(p.below()).isAir()) return p;
        }
        return null;
    }

    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
            MobSpawnType reason, SpawnGroupData group, CompoundTag tag) {
        SpawnGroupData result = super.finalizeSpawn(level,difficulty,reason,group,tag);
        nightApparition = reason == MobSpawnType.NATURAL;
        return result;
    }
    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag); tag.putBoolean("RiftNightApparition", nightApparition);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag); nightApparition = tag.getBoolean("RiftNightApparition");
        nextShift = level().getGameTime()+100; quietUntil=0;
    }
    private boolean activeNight() { long t=Math.floorMod(level().getDayTime(),24000L); return t>=14000 && t<22000; }
    private boolean deliberateCombat() {
        if (!nightApparition) return true;
        LivingEntity target = getTarget();
        return target instanceof Player p && validPlayer(p) && distanceToSqr(p)<=25 && facing(p);
    }
    private boolean facing(Player p) {
        Vec3 delta = getEyePosition().subtract(p.getEyePosition());
        return delta.lengthSqr() < .3 || p.getViewVector(1F).dot(delta.normalize()) > .70 && p.hasLineOfSight(this);
    }
    private Player observer() {
        return level().getNearestPlayer(getX(),getY(),getZ(),36,e -> e instanceof Player p && validPlayer(p));
    }
    public boolean quietNearby() {
        return nightApparition && isAlive() && !isNoAi() && getTarget()==null && level().getGameTime()<quietUntil;
    }
    private void stopShift() {
        getNavigation().stop();
        setDeltaMovement(0,getDeltaMovement().y,0);
    }
    private boolean safeRoute(Path path, Player p) {
        if (path == null || !path.canReach() || path.getNodeCount() < 2 || path.getNodeCount() > 18) return false;
        var observers=level().players().stream().filter(other->validPlayer(other)
                && other.level()==level() && distanceToSqr(other)<=36*36).toList();
        if(!observers.contains(p))return false;
        for (int i=0;i<path.getNodeCount();i++) {
            Node n=path.getNode(i);
            BlockPos pos=new BlockPos(n.x,n.y,n.z);
            if (!level().hasChunkAt(pos) || Math.abs(n.y-getY())>2) return false;
            for(Player other:observers) {
                double minSq=Math.min(100,distanceToSqr(other));
                if(other.distanceToSqr(n.x+.5,n.y,n.z+.5)<minSq)return false;
            }
        }
        return true;
    }
    private boolean anyWatching() {
        for (Player p:level().players())
            if (validPlayer(p) && distanceToSqr(p)<=36*36 && facing(p)) return true;
        return false;
    }
    private final class UnwatchedShift extends Goal {
        private Player seen;
        private boolean shifting;
        UnwatchedShift() { setFlags(EnumSet.of(Flag.MOVE)); }
        @Override public boolean canUse() {
            if (!nightApparition || deliberateCombat()) return false;
            return true; // own MOVE even when watching; ordinary idle wander cannot sneak forward
        }
        @Override public boolean canContinueToUse() {return canUse();}
        @Override public void stop() {stopShift();shifting=false;}
        @Override public boolean requiresUpdateEveryTick() {return true;}
        @Override public void tick() {
            long now=level().getGameTime();
            if (now%5==0 || seen==null || !validPlayer(seen) || seen.level()!=level()
                    || distanceToSqr(seen)>36*36) seen=observer();
            Player close=level().getNearestPlayer(getX(),getY(),getZ(),8,e->e instanceof Player p&&validPlayer(p));
            if (!activeNight() || seen==null || close!=null || anyWatching()) {
                if (shifting || !getNavigation().isDone()) {
                    // Cancel our own last-node inertia, never cancel unrelated external knockback.
                    stopShift();shifting=false;nextShift=now+80;
                }
                return;
            }
            if (!getNavigation().isDone()) return;
            shifting=false;
            if(now<nextShift)return;
            nextShift=now+120+random.nextInt(80);
            if (!(level() instanceof ServerLevel l))return;
            Vec3 radial=position().subtract(seen.position()).multiply(1,0,1).normalize();
            for (int sign:new int[]{1,-1}) {
                Vec3 side=new Vec3(-radial.z*sign,0,radial.x*sign);
                BlockPos dst=BlockPos.containing(position().add(side.scale(5)).add(radial.scale(2)));
                if (!l.hasChunkAt(dst)) continue;
                Path path=getNavigation().createPath(dst,0);
                if (!safeRoute(path,seen)) continue;
                if (getNavigation().moveTo(path,.65)) {
                    shifting=true;
                    quietUntil=now+60;nextQuiet=now+200; cue("appear",.45F); break;
                }
            }
        }
    }
    public RedCladGhost(EntityType<? extends Monster> type, Level level) { super(type, level); }
    @Override public net.minecraft.world.entity.MobType getMobType() { return net.minecraft.world.entity.MobType.UNDEAD; }
    static AttributeSupplier.Builder attributes() { return basic(23, .25, 7, 10); }
    @Override protected void defineSynchedData() { super.defineSynchedData(); entityData.define(VEILED, false); entityData.define(TRACE, java.util.Optional.empty()); }
    @Override protected void registerGoals() {
        commonGoals(true);
        goalSelector.addGoal(1,new UnwatchedShift());
        targetSelector.addGoal(2,new NearestAttackableTargetGoal<>(this,Player.class,10,true,false,
                candidate -> !nightApparition || candidate instanceof Player p && distanceToSqr(p)<=25 && facing(p)));
        goalSelector.addGoal(2,new MeleeAttackGoal(this,1,false) {
            @Override public boolean canUse() { return deliberateCombat() && super.canUse(); }
            @Override public boolean canContinueToUse() { return deliberateCombat() && super.canContinueToUse(); }
        });
    }
    @Override RawAnimation movementAnimation(boolean moving) { return entityData.get(VEILED) ? VEIL : super.movementAnimation(moving); }
    @Override public boolean hurt(DamageSource source, float amount) {
        if (entityData.get(VEILED) && source.getEntity() instanceof LivingEntity) return false;
        return super.hurt(source, amount);
    }
    @Override public boolean doHurtTarget(Entity target) {
        if (!deliberateCombat() || entityData.get(VEILED) || level().getGameTime() < unveilAt + 12) return false;
        return super.doHurtTarget(target);
    }
    void revealFor(int ticks) {
        if (entityData.get(VEILED)) { entityData.set(VEILED, false); unveilAt = level().getGameTime(); }
        nextVeil = Math.max(nextVeil, level().getGameTime() + ticks);
    }
    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        long now = level().getGameTime();
        Vec3 current=position(), motion=lastObserved==null?Vec3.ZERO:current.subtract(lastObserved);
        lastObserved=current;
        double motionSq=motion.horizontalDistanceSqr();
        boolean actualMovement=motionSq>.001 && motionSq<=1;
        LivingEntity target = getTarget();
        if (nightApparition) {
            if (target != null && !deliberateCombat()) {setTarget(null); target=null;}
            Player nearby=activeNight()?observer():null;
            if (nearby!=null && getTarget()==null && now>=nextQuiet) {quietUntil=now+60;nextQuiet=now+200;}
            if (nearby==null || getTarget()!=null) {
                quietUntil=0;
                entityData.set(TRACE,java.util.Optional.empty());
            } else if (actualMovement && level() instanceof ServerLevel l && now>=nextTrace) {
                nextTrace=now+120;
                BlockPos b=branch(l,blockPosition(),3);
                entityData.set(TRACE,java.util.Optional.ofNullable(b));traceUntil=now+120;
                if (b!=null) for(int i=0;i<5;i++) l.sendParticles(CLOTH,b.getX()+.5,b.getY()-.07-i*.13,b.getZ()+.5,1,.02,0,.025,0);
            }
            if (level() instanceof ServerLevel l && clothTrace().isPresent()) {
                BlockPos b=clothTrace().get();
                if (now>=traceUntil || !l.hasChunkAt(b) || !l.getBlockState(b).is(BlockTags.LEAVES)
                        || !l.getBlockState(b.below()).isAir() || !b.closerToCenterThan(position(),12))
                    entityData.set(TRACE,java.util.Optional.empty());
            }
        }
        if (actualMovement && now>=nextCloth) {
            nextCloth=now+24; cue("cloth",.38F);
        }
        if (entityData.get(VEILED) && (now >= unveilAt || target == null || !hasLineOfSight(target))) {
            entityData.set(VEILED, false);
            unveilAt = now;
            nextVeil = now + 105;
            triggerAnim("body", "listen"); cue("alert", .72F);
        } else if (!entityData.get(VEILED) && now >= nextVeil && target != null
                && distanceToSqr(target) > 9 && distanceToSqr(target) < 40 && hasLineOfSight(target)) {
            entityData.set(VEILED, true);
            unveilAt = now + 17;
        } else if (!entityData.get(VEILED) && now == unveilAt + 12 && target != null && hasLineOfSight(target)
                && distanceToSqr(target) < 30) {
            Vec3 v = target.position().subtract(position()).multiply(1, 0, 1).normalize().scale(.46);
            setDeltaMovement(v.x, .1, v.z); hasImpulse = true;
        }
    }
}
