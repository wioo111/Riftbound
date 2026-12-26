package dev.riftstrata.world.abyss;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.SmoothSwimmingLookControl;
import net.minecraft.world.entity.ai.control.SmoothSwimmingMoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RandomSwimmingGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/** One lunge per encounter, then a mandatory retreat. Only open water is hunting ground. */
public final class AbyssStalker extends WaterAnimal implements Enemy, GeoEntity {
    private static final int SWIM = 0, CIRCLE = 1, WARNING = 2, RUSH = 3, RECOVER = 4;
    private static final int WARNING_TICKS = 18, RUSH_TICKS = 10, REST_TICKS = 75;
    private static final int CIRCLE_BASE_TICKS = 25, CIRCLE_MAX_TICKS = 45;
    private static final double CIRCLE_MIN_PROGRESS = .005;
    private static final double BOX_EPSILON = 1.0e-7;
    private static final int MAX_SWEEP_AXIS_CELLS = 4;
    private static final int[] REFUGE_XZ = {-3, 0, 3}, REFUGE_Y = {-1, 0, 5};
    private static final EntityDataAccessor<Integer> PHASE =
        SynchedEntityData.defineId(AbyssStalker.class, EntityDataSerializers.INT);
    private static final RawAnimation[] CLIPS = {
        RawAnimation.begin().thenLoop("swim"), RawAnimation.begin().thenLoop("circle"),
        RawAnimation.begin().thenPlayAndHold("warning"), RawAnimation.begin().thenPlayAndHold("rush"),
        RawAnimation.begin().thenPlayAndHold("recover")
    };
    private static final RawAnimation HURT = RawAnimation.begin().thenPlayAndHold("hurt");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlayAndHold("death");
    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);
    private int readyAt;
    private Vec3 rushVelocity = Vec3.ZERO;
    private final AbyssSharkEcology ecology=new AbyssSharkEcology();
    private Vec3 lastDeep;
    public int textureVariant(){return Math.floorMod(getUUID().hashCode(),3);}
    @Override protected SoundEvent getHurtSound(DamageSource ignored){return AbyssStalkerSounds.HURT.get();}
    @Override protected SoundEvent getDeathSound(){return AbyssStalkerSounds.DEATH.get();}
    public boolean isEcologyThreat(){
        return isAlive()&&!isNoAi()&&isInWater()&&level().getSeaLevel()-blockPosition().getY()>=14
            && (entityData.get(PHASE)==CIRCLE||entityData.get(PHASE)==WARNING||entityData.get(PHASE)==RUSH
                ||entityData.get(PHASE)==SWIM&&getDeltaMovement().lengthSqr()>.0001);
    }
    /** Read-only local relation for true Jelly and Hermit response goals. */
    public static boolean threatNear(LivingEntity observer,double radius){
        if(!(observer.level() instanceof ServerLevel level)||!observer.isAlive()||!observer.isInWater())return false;
        double r=Math.max(0,Math.min(8,radius));
        if(r<=0)return false;
        for(var shark:level.getEntitiesOfClass(AbyssStalker.class,observer.getBoundingBox().inflate(r),AbyssStalker::isEcologyThreat))
            if(shark.distanceToSqr(observer)<=r*r&&AbyssSharkEcology.waterLine(level,shark,observer))return true;
        return false;
    }
    @Override protected void customServerAiStep(){
        super.customServerAiStep();
        if(tickCount%12==0 && isInWater() && openWater(position()))lastDeep=position();
        ecology.tick(this);
    }
    @Override public void die(DamageSource damage) {
        boolean firstDeath = !dead;
        super.die(damage);
        if(firstDeath && dead && level() instanceof ServerLevel) ecology.clear();
    }
    @Override public void onRemovedFromWorld() {
        if(level() instanceof ServerLevel) ecology.clear();
        super.onRemovedFromWorld();
    }
    private final class ShallowTurn extends Goal {
        private Vec3 dest;
        private long deadline,next;
        ShallowTurn(){setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));}
        @Override public boolean canUse(){
            if(!(level() instanceof ServerLevel l)||!isInWater()||entityData.get(PHASE)!=SWIM
                    ||l.getGameTime()<next||openWater(position()))return false;
            next=l.getGameTime()+45;
            if(lastDeep!=null&&position().distanceToSqr(lastDeep)<=81&&openWater(lastDeep)){dest=lastDeep;return true;}
            for(int x:new int[]{0,-3,3})for(int z:new int[]{0,-3,3}){
                Vec3 at=position().add(x,-3,z);
                if(openWater(at)){dest=at;return true;}
            }
            return false;
        }
        @Override public void start(){
            deadline=level().getGameTime()+65;
            var path=getNavigation().createPath(BlockPos.containing(dest),0);
            if(path==null||!path.canReach()||path.getNodeCount()>24){deadline=0;return;}
            for(int i=0;i<path.getNodeCount();i++){
                var n=path.getNode(i);if(!level().hasChunkAt(new BlockPos(n.x,n.y,n.z))){deadline=0;return;}
            }
            if(!getNavigation().moveTo(path,.85))deadline=0;
            else playSound(AbyssStalkerSounds.TURN.get(),.38f,.97f);
        }
        @Override public boolean canContinueToUse(){
            return isInWater()&&entityData.get(PHASE)==SWIM&&dest!=null&&level().getGameTime()<deadline
                && !getNavigation().isDone()&&(tickCount%5!=0||!openWater(position()));
        }
        @Override public void stop(){dest=null;getNavigation().stop();}
    }

    public AbyssStalker(EntityType<? extends WaterAnimal> type, Level level) {
        super(type, level);
        moveControl = new SmoothSwimmingMoveControl(this, 45, 35, .55F, .05F, false);
        lookControl = new SmoothSwimmingLookControl(this, 10);
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, .24)
            .add(Attributes.ATTACK_DAMAGE, 7);
    }

    public static boolean canSpawn(EntityType<AbyssStalker> type, ServerLevelAccessor level,
                                   MobSpawnType reason, BlockPos pos, RandomSource random) {
        int depth = level.getSeaLevel() - pos.getY();
        return level.getDifficulty() != Difficulty.PEACEFUL && depth >= 18 && depth <= 39
            && wetAt(level, pos.above()) && openWater(level, pos);
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(PHASE, SWIM);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new Hunt());
        goalSelector.addGoal(1,new ShallowTurn());
        goalSelector.addGoal(2, new RandomSwimmingGoal(this, .85, 75) {
            @Override protected Vec3 getPosition() {
                Vec3 candidate = super.getPosition();
                return candidate != null && openWater(candidate) ? candidate : null;
            }
        });
    }

    @Override protected PathNavigation createNavigation(Level level) { return new WaterBoundPathNavigation(this, level); }
    @Override protected boolean shouldDespawnInPeaceful() { return true; }
    @Override public int getMaxSpawnClusterSize() { return 1; }

    private void phase(int value) { entityData.set(PHASE, value); }

    private static boolean wetAt(LevelReader level, BlockPos pos) {
        return level.hasChunkAt(pos) && level.getFluidState(pos).is(FluidTags.WATER);
    }

    private boolean openWater(Vec3 point) { return openWater(level(), BlockPos.containing(point)); }

    /** Fixed local sample to reject water near refuge geometry, walls and shallows. */
    private static boolean openWater(LevelReader level, BlockPos center) {
        if (level.getSeaLevel() - center.getY() < 14) return false;
        // At most 27 sampled cells per call. The upper plane rejects roofs above a flooded mouth.
        for (int x : REFUGE_XZ) for (int z : REFUGE_XZ) {
            for (int y : REFUGE_Y) {
                BlockPos probe = center.offset(x, y, z);
                if (!wetAt(level, probe) || level.getBlockState(probe).is(Blocks.BUBBLE_COLUMN))
                    return false;
            }
        }
        return true;
    }

    /** Conservative one-step envelope: covers both endpoints and any diagonal intermediate body position. */
    private boolean canRushThrough(AABB swept) {
        int minX = Mth.floor(swept.minX + BOX_EPSILON), maxX = Mth.floor(swept.maxX - BOX_EPSILON);
        int minY = Mth.floor(swept.minY + BOX_EPSILON), maxY = Mth.floor(swept.maxY - BOX_EPSILON);
        int minZ = Mth.floor(swept.minZ + BOX_EPSILON), maxZ = Mth.floor(swept.maxZ - BOX_EPSILON);
        if (minX > maxX || minY > maxY || minZ > maxZ
                || maxX - minX >= MAX_SWEEP_AXIS_CELLS || maxY - minY >= MAX_SWEEP_AXIS_CELLS
                || maxZ - minZ >= MAX_SWEEP_AXIS_CELLS) return false;
        Level level = level();
        BlockPos.MutableBlockPos cell = new BlockPos.MutableBlockPos();
        for (int x = minX; x <= maxX; x++) for (int z = minZ; z <= maxZ; z++) {
            for (int y = minY; y <= maxY; y++) {
                cell.set(x, y, z);
                if (!level.hasChunkAt(cell)) return false;
                var fluid = level.getFluidState(cell);
                // Like openWater, intentionally reject bubble columns even though their fluid is water.
                if (!fluid.is(FluidTags.WATER) || level.getBlockState(cell).is(Blocks.BUBBLE_COLUMN)
                        || y + fluid.getHeight(level, cell) + BOX_EPSILON < Math.min(y + 1.0, swept.maxY)) return false;
            }
        }
        return level.getWorldBorder().isWithinBounds(swept) && level.noCollision(this, swept);
    }

    @Override public void travel(Vec3 input) {
        if (isEffectiveAi() && entityData.get(PHASE) == RUSH) {
            if (!isInWater() || !canRushThrough(getBoundingBox().expandTowards(rushVelocity))) {
                rushVelocity = Vec3.ZERO;
                setDeltaMovement(Vec3.ZERO);
                return;
            }
            setDeltaMovement(rushVelocity);
            move(MoverType.SELF, rushVelocity);
            if (horizontalCollision || verticalCollision) rushVelocity = Vec3.ZERO;
            return;
        }
        if (isEffectiveAi() && isInWater()) {
            moveRelative(getSpeed(), input);
            move(MoverType.SELF, getDeltaMovement());
            setDeltaMovement(getDeltaMovement().scale(.86));
        } else super.travel(input);
    }

    /** A bounded continuation for an already advancing native side path. The
     * original 25-tick cutoff rejected actual visible/open-water circling
     * before arrival. Never extend stalled, reversing or unmeasurable motion. */
    static boolean continuingCircle(int elapsed,double previousDistance,double remainingDistance){
        return elapsed>=CIRCLE_BASE_TICKS&&elapsed<CIRCLE_MAX_TICKS
            &&Double.isFinite(previousDistance)&&Double.isFinite(remainingDistance)
            &&previousDistance-remainingDistance>CIRCLE_MIN_PROGRESS;
    }

    private final class Hunt extends Goal {
        private Player prey;
        private Vec3 origin;
        private Vec3 side;
        private int elapsed;
        private int sinceLastClear;
        private double lastCircleDistance;
        private long nextProbe=Long.MIN_VALUE;
        Hunt() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }

        @Override public boolean canUse() {
            if (!isInWater() || level().getDifficulty() == Difficulty.PEACEFUL || tickCount < readyAt) return false;
            // Native full goal admission can run on only one server-tick
            // parity. An entity's tickCount has independent phase after
            // load, so an even modulo gate can starve this hunt forever.
            long now=level().getGameTime();
            if(nextProbe==Long.MIN_VALUE)nextProbe=now+Math.floorMod(getId(),8);
            if(now<nextProbe)return false;
            nextProbe=now+8;
            prey = level().getNearestPlayer(getX(), getY(), getZ(), 11,
                entity -> entity instanceof Player p && targetable(p));
            if (prey == null || !hasLineOfSight(prey) || !openWater(position()) || !openWater(prey.position()))
                return false;
            origin = position();
            Vec3 toward = prey.position().subtract(origin).multiply(1, 0, 1).normalize();
            if (toward.lengthSqr() < .5) return false;
            Vec3 offset = new Vec3(-toward.z, 0, toward.x).scale(getRandom().nextBoolean() ? 3.5 : -3.5);
            side = origin.add(offset);
            if (!openWater(side)) side = origin.subtract(offset);
            return openWater(side);
        }

        private boolean targetable(Player p) {
            return p.isAlive() && p.isUnderWater() && !p.isCreative() && !p.isSpectator();
        }

        @Override public boolean canContinueToUse() {
            return isInWater() && level().getDifficulty() != Difficulty.PEACEFUL && entityData.get(PHASE) != SWIM;
        }

        @Override public boolean requiresUpdateEveryTick() { return true; }

        @Override public void start() {
            phase(CIRCLE);
            elapsed = 0;
            sinceLastClear = 0;
            lastCircleDistance = position().distanceTo(side);
            if (!getNavigation().moveTo(side.x, side.y, side.z, 1.15)) retreat();
        }

        @Override public void tick() {
            int current = entityData.get(PHASE);
            if (current == RECOVER) {
                if (++elapsed >= 22) phase(SWIM);
                return;
            }
            if (prey == null || !targetable(prey) || distanceToSqr(prey) > 14 * 14
                || position().distanceToSqr(origin) > 12 * 12) {
                retreat();
                return;
            }
            if (++sinceLastClear >= 4) {
                sinceLastClear = 0;
                if (!hasLineOfSight(prey) || !openWater(prey.position()) || !openWater(position())) {
                    retreat();
                    return;
                }
            }
            elapsed++;
            if (current == CIRCLE) {
                double previousDistance=lastCircleDistance;
                lastCircleDistance=position().distanceTo(side);
                if (!Double.isFinite(lastCircleDistance)) {retreat();return;}
                if (lastCircleDistance>1.0) {
                    if (elapsed<CIRCLE_BASE_TICKS) return;
                    // Preserve the original 3.5-block side and actual swimming
                    // path. Every extra tick must measurably approach that same
                    // side; no stationary timer extension, no teleport, no new
                    // search, and no circling into sealed refuges.
                    if (!continuingCircle(elapsed,previousDistance,lastCircleDistance)
                            || getNavigation().isDone() || !hasLineOfSight(prey)
                            || !openWater(side) || !openWater(position()) || !openWater(prey.position())) retreat();
                    return;
                }
                if (!openWater(position()) || !openWater(prey.position())
                        || elapsed>=CIRCLE_BASE_TICKS && (!hasLineOfSight(prey)||!openWater(side))) {
                    retreat();
                    return;
                }
                phase(WARNING);
                elapsed = 0;
                getNavigation().stop();
                setDeltaMovement(Vec3.ZERO);
                playSound(AbyssStalkerSounds.RUMBLE.get(), .8F, .92F);
                if (level() instanceof ServerLevel server)
                    server.sendParticles(ParticleTypes.BUBBLE, getX(), getY() + .45, getZ(), 7, .45, .15, .45, .1);
            } else if (current == WARNING) {
                getLookControl().setLookAt(prey, 35, 25);
                if (elapsed >= WARNING_TICKS) {
                    if (!hasLineOfSight(prey) || !openWater(prey.position()) || distanceToSqr(prey) > 7 * 7) {
                        retreat();
                        return;
                    }
                    Vec3 aim = prey.position().add(0, .3, 0).subtract(position());
                    if (!openWater(position().add(aim.normalize().scale(2.4)))) {
                        retreat();
                        return;
                    }
                    rushVelocity = aim.normalize().scale(.48);
                    setYRot((float) Math.toDegrees(Math.atan2(-aim.x, aim.z)));
                    yBodyRot = getYRot();
                    phase(RUSH);
                    playSound(AbyssStalkerSounds.RUSH.get(),.73F,1.0F);
                    elapsed = 0;
                }
            } else if (current == RUSH) {
                if (rushVelocity.lengthSqr() < .02 || elapsed >= RUSH_TICKS) {
                    retreat();
                } else if (getBoundingBox().inflate(.26).intersects(prey.getBoundingBox()) &&
                           hasLineOfSight(prey) && openWater(prey.position())) {
                    playSound(AbyssStalkerSounds.BITE.get(),.7F,.96F);
                    doHurtTarget(prey);
                    retreat();  // one attempt, including a blocked bite
                }
            }
        }

        private void retreat() {
            rushVelocity = Vec3.ZERO;
            setDeltaMovement(Vec3.ZERO);
            phase(RECOVER);
            playSound(AbyssStalkerSounds.TURN.get(),.45F,.92F);
            elapsed = 0;
            if (origin != null && openWater(origin)) getNavigation().moveTo(origin.x, origin.y, origin.z, .95);
            else getNavigation().stop();
        }

        @Override public void stop() {
            phase(SWIM);
            rushVelocity = Vec3.ZERO;
            getNavigation().stop();
            prey = null;
            readyAt = tickCount + REST_TICKS;
        }
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "body", 2, state -> state.setAndContinue(
            isDeadOrDying() ? DEATH : hurtTime > 0 && entityData.get(PHASE) < WARNING ? HURT : CLIPS[entityData.get(PHASE)])));
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return animationCache; }
}
