package dev.riftstrata.kingslime;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class KingSlime extends Monster implements GeoEntity, dev.riftstrata.Arrival.Summoned {
    private int entrance;
    @Override public void handleEntityEvent(byte event) {
        if (event == dev.riftstrata.Arrival.FLASH) dev.riftstrata.Riftstrata.ENTER_SLIME.show(this);
        else if (event == dev.riftstrata.Arrival.PREPARE) dev.riftstrata.Arrival.conceal(this);
        else super.handleEntityEvent(event);
    }

    @Override public void beginArrival() { entrance=dev.riftstrata.Arrival.prepare(this); }

    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(KingSlime.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> WIDTH = SynchedEntityData.defineId(KingSlime.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> HEAVY = SynchedEntityData.defineId(KingSlime.class, EntityDataSerializers.BOOLEAN);
    private static final String[] CLIPS = {"idle","ready","air","land","fade","return","death"};
    private static final RawAnimation[] ANIMATIONS = java.util.Arrays.stream(CLIPS)
        .map(s -> s.equals("idle") || s.equals("air") ? RawAnimation.begin().thenLoop(s) : RawAnimation.begin().thenPlayAndHold(s))
        .toArray(RawAnimation[]::new);
    private static final int IDLE=0, READY=1, AIR=2, LAND=3, FADE=4, RETURN=5, DEATH=6;
    private final ServerBossEvent healthBar = new ServerBossEvent(getDisplayName(), BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.PROGRESS);
    private final AnimatableInstanceCache animations = GeckoLibUtil.createInstanceCache(this);
    private final Set<UUID> leapHits = new HashSet<>();
    private Vec3 projected, relocate, jumpVelocity;
    private int timer, leapNumber, unreachable, ageInAir, nextBrood = 1;
    private boolean launched;

    public KingSlime(EntityType<? extends KingSlime> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        xpReward = 35;
    }

    public static AttributeSupplier.Builder attributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 140).add(Attributes.ARMOR, 2)
            .add(Attributes.FOLLOW_RANGE, 38).add(Attributes.KNOCKBACK_RESISTANCE, .9);
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(STATE, IDLE);
        entityData.define(WIDTH, 4.2f);
        entityData.define(HEAVY, false);
    }

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (key.equals(WIDTH)) refreshDimensions();
    }

    @Override public EntityDimensions getDimensions(Pose pose) {
        return EntityDimensions.scalable(width(), width() * .64f);
    }

    public float width() { return entityData.get(WIDTH); }
    public boolean heavy() { return entityData.get(HEAVY); }
    @Override protected void doPush(Entity other) {}
    @Override public boolean isPushable() { return false; }
    @Override public boolean causeFallDamage(float fall, float multiplier, DamageSource source) { return false; }

    @Override public void startSeenByPlayer(ServerPlayer p) {
        super.startSeenByPlayer(p);
        healthBar.addPlayer(p);
    }

    @Override public void stopSeenByPlayer(ServerPlayer p) {
        super.stopSeenByPlayer(p);
        healthBar.removePlayer(p);
    }

    private void state(int next) {
        entityData.set(STATE,next);
        timer=0;
    }

    private boolean targetable(Player p) {
        return p != null && p.isAlive() && !p.isCreative() && !p.isSpectator() && distanceToSqr(p)<38*38 && canAttack(p);
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (entrance!=0) {
            entrance=dev.riftstrata.Riftstrata.ENTER_SLIME.advance(this,entrance);
            return;
        }
        if (!(level() instanceof ServerLevel world)) return;
        healthBar.setProgress(getHealth()/getMaxHealth());
        float desired = KingSlimeRules.width(getHealth()/getMaxHealth());
        // Damage shrinks the collision footprint immediately. Healing may increase it only where it fits.
        if (desired<width()-.02f || desired>width()+.02f && world.noCollision(this,
                EntityDimensions.scalable(desired,desired*.64f).makeBoundingBox(position())))
            entityData.set(WIDTH,desired);
        if (tickCount%10==0)
            setTarget(world.getNearestPlayer(getX(),getY(),getZ(),38,e -> e instanceof Player p && targetable(p)));
        Player p=getTarget() instanceof Player player && targetable(player)?player:null;
        ++timer;
        int action=entityData.get(STATE);
        if (action==AIR) { airborne(world,p); return; }
        if (action==LAND) {
            if (timer >= KingSlimeRules.recovery(heavy(),getHealth()<42)) state(IDLE);
            return;
        }
        if (p==null) {
            unreachable=0;
            if (action!=IDLE) state(LAND);
            return;
        }
        if (action==FADE) { reposition(world,p); return; }
        if (action==RETURN) { if (timer>=11) state(LAND); return; }

        if (p.getY()-getY()>3.5 || !hasLineOfSight(p) || horizontalCollision) ++unreachable;
        else unreachable=Math.max(0,unreachable-3);
        Vec3 motion = getDeltaMovement();
        if (onGround()) setDeltaMovement(motion.x*.3,motion.y,motion.z*.3);

        if (action==IDLE && onGround()) {
            if (unreachable>=90) {
                relocate=findRelocation(world,p);
                unreachable=0;
                if (relocate!=null) {
                    state(FADE);
                    playSound(SoundEvents.SLIME_SQUISH,1,.55f);
                    mark(world,relocate,false);
                    return;
                }
            }
            if (timer>=3) {
                entityData.set(HEAVY,KingSlimeRules.heavy(leapNumber));
                aim(world,p);
                state(READY);
                playSound(SoundEvents.SLIME_SQUISH,1,heavy()?.6f:.9f);
            }
        } else if (action==READY) {
            int duration=KingSlimeRules.preparation(leapNumber,getHealth()<42);
            if (timer<duration-6) aim(world,p);
            if (timer%4==0 && projected!=null) mark(world,projected,heavy());
            if (timer>=duration) {
                leapNumber=(leapNumber+1)&3;
                Vec3 launch=jumpVelocity;
                leapHits.clear();
                ageInAir=0;
                launched=false;
                setDeltaMovement(launch);
                hasImpulse=true;
                state(AIR);
                playSound(SoundEvents.SLIME_JUMP,1.35f,heavy()?.54f:.72f);
            }
        }
    }

    private void aim(ServerLevel world,Player player) {
        Vec3 wish=player.position().subtract(position()).multiply(1,0,1);
        boolean water=isInWater();
        BlockPos footing=getBlockPosBelowThatAffectsMyMovement();
        double friction=world.hasChunkAt(footing)?world.getBlockState(footing).getFriction(world,footing,this):.6;
        double range=KingSlimeRules.expectedRange(leapNumber,water,friction,wish.length());
        Vec3 heading=wish.normalize();
        Vec3 horizontal=position().add(heading.scale(range));
        jumpVelocity=heading.scale(range/KingSlimeRules.expectedRangeFactor(leapNumber,water,friction))
            .add(0,KingSlimeRules.yImpulse(leapNumber,water),0);
        projected=null;
        // Query only the candidate vertical column, and only if the backing chunk is already loaded.
        if (world.hasChunkAt(BlockPos.containing(horizontal))) {
            var ray=world.clip(new ClipContext(horizontal.add(0,2,0),horizontal.add(0,-4,0),
                ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,this));
            projected=ray.getType()==HitResult.Type.BLOCK?ray.getLocation():horizontal;
        }
        if (wish.lengthSqr()>.01) {
            float yaw=(float)Math.toDegrees(Math.atan2(-wish.x,wish.z));
            setYRot(yaw);
            setYHeadRot(yaw);
            setYBodyRot(yaw);
        }
    }

    private void airborne(ServerLevel world, Player p) {
        ++ageInAir;
        launched |= !onGround();
        if (onGround() && (launched || ageInAir>=4) || ageInAir>52) {
            if (onGround()) {
                playSound(SoundEvents.SLIME_SQUISH,1.5f,heavy()?.46f:.69f);
                mark(world,position(),heavy());
                double reach=heavy()?.85:.06;
                for (Player near:world.getEntitiesOfClass(Player.class,getBoundingBox().inflate(reach,.42,reach),
                        this::targetable)) strike(near,heavy()?7:4);
            }
            state(LAND);
            return;
        }
        if (p!=null) for (Player near:world.getEntitiesOfClass(Player.class,getBoundingBox().inflate(.06),this::targetable))
            strike(near,4);
    }

    private void strike(Player target,int damage) {
        if (!hasLineOfSight(target) || !leapHits.add(target.getUUID())) return;
        target.hurt(damageSources().mobAttack(this),damage);
    }

    private void mark(ServerLevel world,Vec3 spot,boolean strong) {
        // Keep the lock marker within visible local cells. Actual collision decides the impact position.
        if (!world.hasChunkAt(BlockPos.containing(spot))) return;
        for (int i=0;i<12;i++) {
            double angle=i*Math.PI/6;
            double radius=width()*.55+(strong?.65:.14);
            world.sendParticles(strong?ParticleTypes.CRIT:ParticleTypes.ITEM_SLIME,
                spot.x+Math.sin(angle)*radius,spot.y+.12,spot.z+Math.cos(angle)*radius,1,0,0,0,0);
        }
    }

    private Vec3 findRelocation(ServerLevel world, Player p) {
        for (int offset=-1;offset>=-3;offset--) for (int i=0;i<8;i++) {
            double angle=i*Math.PI/4;
            BlockPos candidate=BlockPos.containing(p.getX()+4*Math.cos(angle),p.getY()+offset,p.getZ()+4*Math.sin(angle));
            Vec3 spot=Vec3.atBottomCenterOf(candidate.above());
            if (placement(world,this,spot)) return spot;
        }
        return null;
    }

    private void reposition(ServerLevel world, Player p) {
        if (timer%4==0 && relocate!=null) mark(world,relocate,true);
        if (timer<20) return;
        if (relocate==null || relocate.distanceToSqr(p.position())>8*8 || !placement(world,this,relocate)) {
            relocate=null;
            state(LAND);
            return;
        }
        teleportTo(relocate.x,relocate.y,relocate.z);
        setDeltaMovement(Vec3.ZERO);
        playSound(SoundEvents.SLIME_JUMP,1.2f,.5f);
        state(RETURN);
        relocate=null;
    }

    public static boolean placement(ServerLevel world, KingSlime boss, Vec3 p) {
        AABB box=boss.getDimensions(Pose.STANDING).makeBoundingBox(p);
        if (!world.hasChunksAt(BlockPos.containing(box.minX,box.minY-1,box.minZ),
                BlockPos.containing(box.maxX,box.maxY,box.maxZ)) || !world.getWorldBorder().isWithinBounds(box)
                || !world.noCollision(boss,box) || world.containsAnyLiquid(box)
                || !world.getEntities(boss,box,e -> e.isAlive() && !e.isSpectator()).isEmpty()) return false;
        double edge=boss.width()*.38;
        for (double dx:new double[]{-edge,0,edge}) for (double dz:new double[]{-edge,0,edge}) {
            BlockPos b=BlockPos.containing(p.x+dx,p.y-.05,p.z+dz);
            if (!world.getBlockState(b).isFaceSturdy(world,b,Direction.UP)) return false;
        }
        return true;
    }

    @Override public boolean hurt(DamageSource source,float amount) {
        boolean result=super.hurt(source,amount);
        if (result && isAlive() && level() instanceof ServerLevel w) {
            while (KingSlimeRules.releases(nextBrood,getHealth()/getMaxHealth())) {
                int wave=nextBrood++;
                // At most six chances and twelve total offspring, including attacks crossing multiple thresholds.
                child(w,wave,0);
                child(w,wave,1);
            }
        }
        return result;
    }

    private void child(ServerLevel world,int wave,int side) {
        CrownSlime child=KingSlimeContent.MINION.get().create(world);
        if (child==null) return;
        double degrees=(wave*133+side*180)*Math.PI/180;
        Vec3 start=position().add(Math.sin(degrees)*(width()*.62),.25,Math.cos(degrees)*(width()*.62));
        child.moveTo(start.x,start.y,start.z,getYRot(),0);
        if (!world.hasChunkAt(child.blockPosition()) || !world.noCollision(child) || world.containsAnyLiquid(child.getBoundingBox())) return;
        child.setParent(getUUID(),world.getDifficulty()==Difficulty.HARD && (wave+side)%4==0);
        child.setDeltaMovement(Math.sin(degrees)*.18,.20,Math.cos(degrees)*.18);
        world.addFreshEntity(child);
    }

    @Override public void die(DamageSource source) {
        boolean firstDeath = !dead;
        super.die(source);
        if (!firstDeath || !dead) return;
        state(DEATH);
        healthBar.removeAllPlayers();
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("CrownBroodWave",nextBrood);
        tag.putInt("CrownLeapNumber",leapNumber);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        nextBrood=Mth.clamp(tag.getInt("CrownBroodWave"),1,7);
        leapNumber=Math.max(0,tag.getInt("CrownLeapNumber"));
        entityData.set(HEAVY,false);
        entityData.set(WIDTH,KingSlimeRules.width(getHealth()/getMaxHealth()));
        state(LAND);
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar list) {
        list.add(new AnimationController<>(this,"slime",2,state -> state.setAndContinue(ANIMATIONS[entityData.get(STATE)])));
        list.add(dev.riftstrata.Riftstrata.ENTER_SLIME.controller(this));
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return animations; }
}
