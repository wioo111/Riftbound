package dev.riftstrata.world.underground;

import java.util.EnumSet;
import dev.riftstrata.Riftstrata;
import dev.riftstrata.combat.RayFlight;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class CrimsonHunter extends Monster implements GeoEntity {
    private static final ResourceLocation BIOME = new ResourceLocation(Riftstrata.ID,"crimson");
    private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(CrimsonHunter.class,EntityDataSerializers.INT);
    private static final int REST=0, STALK=1, WARNING=2, POUNCE=3, RETREAT=4;
    private static final int WARN_TICKS=13, POUNCE_TICKS=5, RETREAT_TICKS=11;
    private static final RawAnimation IDLE=RawAnimation.begin().thenLoop("crimson_hunter.idle"),
        WALK=RawAnimation.begin().thenLoop("crimson_hunter.move"),
        CREEP=RawAnimation.begin().thenLoop("crimson_hunter.stalk"),
        WARN=RawAnimation.begin().thenPlayAndHold("crimson_hunter.warning"),
        JUMP=RawAnimation.begin().thenPlayAndHold("crimson_hunter.pounce"),
        BACK=RawAnimation.begin().thenPlayAndHold("crimson_hunter.retreat"),
        HURT=RawAnimation.begin().thenPlayAndHold("crimson_hunter.hurt"),
        DIE=RawAnimation.begin().thenPlayAndHold("crimson_hunter.death");
    private final AnimatableInstanceCache cache=GeckoLibUtil.createInstanceCache(this);
    private int nextPounce;

    public CrimsonHunter(EntityType<? extends CrimsonHunter> type,Level level) {
        super(type,level);
        xpReward=4;
    }
    public static AttributeSupplier.Builder attributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH,16)
            .add(Attributes.ATTACK_DAMAGE,4).add(Attributes.MOVEMENT_SPEED,.26).add(Attributes.FOLLOW_RANGE,11);
    }
    public static boolean canSpawn(EntityType<CrimsonHunter> type,ServerLevelAccessor world,
                                   MobSpawnType reason,BlockPos pos,RandomSource random) {
        if ((reason==MobSpawnType.NATURAL || reason==MobSpawnType.CHUNK_GENERATION)
            && (pos.getY()>35 || !world.getBiome(pos).is(BIOME) || world.canSeeSky(pos))) return false;
        return checkMonsterSpawnRules(type,world,reason,pos,random);
    }
    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(PHASE,REST);
    }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0,new FloatGoal(this));
        goalSelector.addGoal(2,new Hunt());
        goalSelector.addGoal(7,new WaterAvoidingRandomStrollGoal(this,.72));
        goalSelector.addGoal(8,new RandomLookAroundGoal(this));
        targetSelector.addGoal(1,new NearestAttackableTargetGoal<>(this,Player.class,true));
    }

    private boolean visible(Player p) {
        return p!=null && p.isAlive() && !p.isCreative() && !p.isSpectator()
            && distanceToSqr(p)<=100 && hasLineOfSight(p);
    }

    private void face(Vec3 dir) {
        if (dir.horizontalDistanceSqr()<1e-6) return;
        float yaw=(float)(Mth.atan2(dir.z,dir.x)*Mth.RAD_TO_DEG)-90;
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    private static final double FOOT_TOLERANCE = .055;

    private boolean safeStep(Vec3 step) {
        // Existing RayFlight check covers the complete swept hull, loaded chunks,
        // border, and block collision. Only horizontal pounces/retreat use this.
        if (step.horizontalDistanceSqr() < 1e-7 || !RayFlight.clear(this,step)) return false;
        double width = getBoundingBox().getXsize() * .5 - .04;
        double length = Math.sqrt(step.horizontalDistanceSqr());
        double sideX = -step.z / length * width, sideZ = step.x / length * width;
        double feet = getBoundingBox().minY;
        // Three positions (current, midpoint, endpoint), three contact points
        // across each footing. This also rejects starting from a narrow ledge.
        for (int sample=0; sample<=2; sample++) {
            double at = sample * .5;
            double x = getX() + step.x * at, z = getZ() + step.z * at;
            for (int side=-1; side<=1; side++) {
                if (!supportedFoot(x + sideX * side,feet,z + sideZ * side)) return false;
            }
        }
        Vec3 before=position();
        move(MoverType.SELF,step);
        return position().distanceToSqr(before.add(step)) < .0025;
    }

    private boolean supportedFoot(double x,double feet,double z) {
        BlockPos feetCell=BlockPos.containing(x,feet + .01,z);
        BlockPos floor=BlockPos.containing(x,feet - FOOT_TOLERANCE,z);
        if (!level().hasChunkAt(feetCell) || !level().hasChunkAt(floor)
            || !level().getFluidState(feetCell).isEmpty() || !level().getFluidState(floor).isEmpty()) return false;
        double localX=x-floor.getX(), localZ=z-floor.getZ();
        for (var shape : level().getBlockState(floor).getCollisionShape(level(),floor).toAabbs()) {
            double top=floor.getY()+shape.maxY;
            if (top <= feet + 1e-6 && feet - top <= FOOT_TOLERANCE
                && localX >= shape.minX && localX < shape.maxX
                && localZ >= shape.minZ && localZ < shape.maxZ) return true;
        }
        return false;
    }

    private final class Hunt extends Goal {
        private Player victim;
        private Vec3 locked=Vec3.ZERO, exit=Vec3.ZERO;
        private int left, routeDelay;
        private boolean hit;
        Hunt() {setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));}
        @Override public boolean canUse() {return !isInWater() && getTarget() instanceof Player p && visible(p);}
        @Override public boolean requiresUpdateEveryTick() {return true;}
        @Override public void start() {
            victim=(Player)getTarget();
            entityData.set(PHASE,STALK);
            routeDelay=0;
        }
        @Override public boolean canContinueToUse() {
            return !isInWater() && isAlive()
                && switch (entityData.get(PHASE)) {
                    case RETREAT -> left>0;
                    case WARNING, POUNCE -> true; // tick can cancel into local retreat
                    default -> visible(victim) && victim==getTarget();
                };
        }
        @Override public void stop() {
            getNavigation().stop();
            Vec3 v=getDeltaMovement();
            setDeltaMovement(0,v.y,0);
            if (victim!=null && getTarget()==victim && !visible(victim)) setTarget(null);
            victim=null;
            locked=Vec3.ZERO;
            exit=Vec3.ZERO;
            entityData.set(PHASE,REST);
        }

        private void retreat() {
            getNavigation().stop();
            // Retreat follows the *local* approach vector. No tracking of the old
            // target position, including when the player ducked behind cover.
            exit=locked.reverse().scale(.39);
            left=RETREAT_TICKS;
            nextPounce=tickCount+55;
            entityData.set(PHASE,RETREAT);
        }

        @Override public void tick() {
            int phase=entityData.get(PHASE);
            if (phase==RETREAT) {
                if (left>RETREAT_TICKS-5 && !safeStep(exit)) left=Math.min(left,RETREAT_TICKS-5);
                --left;
                return;
            }
            if (!visible(victim) || victim!=getTarget()) {
                if (getTarget()==victim) setTarget(null);
                victim=null;
                if (phase==WARNING || phase==POUNCE) retreat();
                else stop();
                return;
            }
            if (phase==WARNING) {
                if (--left<=0) {
                    entityData.set(PHASE,POUNCE);
                    left=POUNCE_TICKS;
                }
                return;
            }
            if (phase==POUNCE) {
                var hull=getBoundingBox();
                Vec3 before=position();
                if (!safeStep(locked)) {retreat();return;}
                if (!hit && RayFlight.intersects(hull,position().subtract(before),victim.getBoundingBox())) {
                    hit=RayFlight.strike(CrimsonHunter.this,victim,hull,position().subtract(before),
                        (float)getAttributeValue(Attributes.ATTACK_DAMAGE));
                    if (hit) {retreat();return;}
                }
                if (--left<=0) retreat();
                return;
            }
            Vec3 to=victim.position().subtract(position());
            if (tickCount>=nextPounce && onGround() && Math.abs(to.y)<.7
                && to.horizontalDistanceSqr()<=12.25 && to.horizontalDistanceSqr()>=.25) {
                locked=to.multiply(1,0,1).normalize().scale(.58);
                if (RayFlight.clear(CrimsonHunter.this,locked)) {
                    getNavigation().stop();
                    setDeltaMovement(Vec3.ZERO);
                    face(locked);
                    left=WARN_TICKS;
                    hit=false;
                    entityData.set(PHASE,WARNING);
                    playSound(SoundEvents.FOX_AGGRO,.68f,.63f);
                    return;
                }
            }
            if (--routeDelay>0) return;
            routeDelay=10;
            Vec3 horizontal=to.multiply(1,0,1).normalize();
            Vec3 direct=victim.getLookAngle().multiply(1,0,1).normalize();
            boolean watched=direct.dot(horizontal.reverse())>.56;
            if (!watched) {
                Vec3 advance=position().add(horizontal.scale(Math.min(2.0,Math.sqrt(to.horizontalDistanceSqr()))));
                if (level().hasChunkAt(BlockPos.containing(advance)))
                    getNavigation().moveTo(advance.x,advance.y,advance.z,.88);
                return;
            }
            // While watched, prefer one nearby flanking point beside cover.
            // Each candidate checks two blocks and the next step only.
            for (int s : new int[]{1,-1}) {
                Vec3 side=new Vec3(-horizontal.z*s,0,horizontal.x*s);
                Vec3 step=horizontal.scale(.9).add(side.scale(1.25));
                Vec3 flank=position().add(step);
                BlockPos edge=BlockPos.containing(flank.add(side));
                BlockPos foot=BlockPos.containing(flank.x,flank.y-.24,flank.z);
                if (level().hasChunkAt(edge) && level().hasChunkAt(foot)
                    && !level().getBlockState(edge).getCollisionShape(level(),edge).isEmpty()
                    && !level().getBlockState(foot).getCollisionShape(level(),foot).isEmpty()
                    && RayFlight.clear(CrimsonHunter.this,step)) {
                    getNavigation().moveTo(flank.x,flank.y,flank.z,.68);
                    return;
                }
            }
            getNavigation().stop();
        }
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() {return cache;}
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this,"hunter",0,state->state.setAndContinue(
            isDeadOrDying()?DIE:hurtTime>0?HURT:switch(entityData.get(PHASE)) {
                case STALK -> state.isMoving()?CREEP:IDLE;
                case WARNING -> WARN;
                case POUNCE -> JUMP;
                case RETREAT -> BACK;
                default -> state.isMoving()?WALK:IDLE;
            })));
    }
}
