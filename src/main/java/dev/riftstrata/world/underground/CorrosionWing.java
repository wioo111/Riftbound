package dev.riftstrata.world.underground;

import dev.riftstrata.Riftstrata;
import dev.riftstrata.combat.RayFlight;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

/** A local cave flier. The warning locks one line; it never homes during a strike. */
public final class CorrosionWing extends Monster implements GeoEntity {
    private static final ResourceLocation BIOME = new ResourceLocation(Riftstrata.ID, "corruption");
    private static final int ORBIT=0, WARNING=1, DIVE=2, RECOVERY=3, APPROACH=4, PERCHED=5, UNFOLD=6;
    private static final int WINDUP_TICKS=12, DIVE_TICKS=8, RECOVERY_TICKS=18;
    private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(CorrosionWing.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> LEFT = SynchedEntityData.defineId(CorrosionWing.class, EntityDataSerializers.BOOLEAN);
    private static final RawAnimation PERCH = RawAnimation.begin().thenLoop("corrosion_wing.perched");
    private static final RawAnimation OPEN_WINGS = RawAnimation.begin().thenPlayAndHold("corrosion_wing.unfold");
    private static final RawAnimation FLY = RawAnimation.begin().thenLoop("corrosion_wing.fly");
    private static final RawAnimation WARN_LEFT = RawAnimation.begin().thenPlayAndHold("corrosion_wing.warn_left");
    private static final RawAnimation WARN_RIGHT = RawAnimation.begin().thenPlayAndHold("corrosion_wing.warn_right");
    private static final RawAnimation DIVE_LEFT = RawAnimation.begin().thenPlayAndHold("corrosion_wing.dive_left");
    private static final RawAnimation DIVE_RIGHT = RawAnimation.begin().thenPlayAndHold("corrosion_wing.dive_right");
    private static final RawAnimation RECOVER = RawAnimation.begin().thenPlayAndHold("corrosion_wing.recover");
    private static final RawAnimation HURT = RawAnimation.begin().thenPlayAndHold("corrosion_wing.hurt");
    private static final RawAnimation DIE = RawAnimation.begin().thenPlayAndHold("corrosion_wing.death");
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private Vec3 home, cruise, locked = Vec3.ZERO;
    private int remaining, cooldown=30, search, turn;
    private int roostSearch=35;
    private BlockPos roof;
    private boolean contacted;

    public CorrosionWing(EntityType<? extends CorrosionWing> type, Level level) {
        super(type, level);
        setNoGravity(true);
        xpReward = 3;
    }

    public static AttributeSupplier.Builder attributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH, 17)
            .add(Attributes.ATTACK_DAMAGE, 6).add(Attributes.FOLLOW_RANGE, 12);
    }

    public static boolean canSpawn(EntityType<CorrosionWing> type, ServerLevelAccessor world,
                                   MobSpawnType reason, BlockPos p, RandomSource random) {
        if (reason == MobSpawnType.NATURAL || reason == MobSpawnType.CHUNK_GENERATION) {
            if (p.getY() > 36 || !world.getBiome(p).is(BIOME) || world.canSeeSky(p)) return false;
            boolean caveRoof = false;
            for (int dy=1; dy<=7; dy++) {
                var cell = p.above(dy);
                var state = world.getBlockState(cell);
                if (!state.getFluidState().isEmpty()) return false;
                if (!state.getCollisionShape(world, cell).isEmpty()) {
                    caveRoof = dy>=3;
                    break;
                }
            }
            if (!caveRoof) return false;
        }
        return Monster.checkMonsterSpawnRules(type, world, reason, p, random);
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(PHASE, ORBIT);
        entityData.define(LEFT, false);
    }

    @Override protected void registerGoals() {
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    private Player marked() {
        if (getTarget() instanceof Player p && p.isAlive() && !p.isCreative() && !p.isSpectator()
            && distanceToSqr(p) <= 81 && home.distanceToSqr(p.position()) <= 100) return p;
        return null;
    }

    private void face(Vec3 d) {
        if (d.horizontalDistanceSqr() < 1e-6) return;
        float yaw=(float)(Mth.atan2(d.z,d.x)*Mth.RAD_TO_DEG)-90;
        setYRot(yaw);
        setYHeadRot(yaw);
        setYBodyRot(yaw);
    }

    private boolean moveChecked(Vec3 d) {
        if (d.lengthSqr() < 1e-8 || !RayFlight.clear(this, d)) return false;
        face(d);
        Vec3 before=position();
        move(MoverType.SELF,d);
        return position().distanceToSqr(before.add(d)) < .0025;
    }

    boolean reservesRoost(BlockPos at){
        int phase=entityData.get(PHASE);
        return isAlive()&&!isRemoved()&&!isNoAi()&&at.equals(roof)&&(phase==APPROACH||phase==PERCHED);
    }

    @Override public boolean hurt(net.minecraft.world.damagesource.DamageSource source,float amount){
        boolean accepted=super.hurt(source,amount);
        if(accepted&&isAlive()&&level() instanceof ServerLevel){
            int phase=entityData.get(PHASE);
            if(phase==APPROACH||phase==PERCHED){
                roof=null;roostSearch=80;remaining=8;
                entityData.set(PHASE,phase==PERCHED?UNFOLD:ORBIT);search=0;
                if(phase==PERCHED)playSound(CorrosionWingSounds.MEMBRANE.get(),.63f,1f);
            }
        }
        return accepted;
    }

    private void recover() {
        roof=null;
        roostSearch=60;
        remaining=RECOVERY_TICKS;
        cooldown=40;
        entityData.set(PHASE,RECOVERY);
    }

    /** Keep the original local 2.6-block orbit and ceiling cap. Only an already
     * marked and actually visible player can bias the same cruise points to a
     * reachable diving altitude; no new targeting or movement bypass. */
    static Vec3 localCruise(Vec3 home,double rise,int turn,Vec3 visiblePlayerFeet){
        double theta=turn*Math.PI/3;
        if(visiblePlayerFeet==null)return home.add(2.6*Math.cos(theta),rise,2.6*Math.sin(theta));
        var toward=visiblePlayerFeet.subtract(home);
        if(toward.horizontalDistanceSqr()>.04)
            theta=Math.atan2(toward.z,toward.x)+((turn&1)==0?1:-1)*Math.PI/3;
        double altitude=Mth.clamp(visiblePlayerFeet.y+2.35,home.y-4,home.y+rise);
        return new Vec3(home.x+2.6*Math.cos(theta),altitude,home.z+2.6*Math.sin(theta));
    }
    private void chooseCruise(Player target) {
        // At most seven same-column checks every 16 ticks; moveChecked
        // independently checks the tiny swept hull in already loaded chunks.
        int y=0;
        for (int dy=1;dy<=7;dy++) {
            var p=BlockPos.containing(home.x,home.y,home.z).above(dy);
            if (!level().hasChunkAt(p)) break;
            var state=level().getBlockState(p);
            if (!state.getFluidState().isEmpty() || !state.getCollisionShape(level(),p).isEmpty()) break;
            y=dy;
        }
        cruise=localCruise(home,Math.max(.35,y-.75),++turn,
            target!=null && hasLineOfSight(target)?target.position():null);
        search=16;
    }

    @Override public void tick() {
        setDeltaMovement(Vec3.ZERO);
        super.tick();
        if (!(level() instanceof ServerLevel) || !isAlive()) return;
        setDeltaMovement(Vec3.ZERO);
        if (home==null) home=position();
        if (isInWater()) {
            if (entityData.get(PHASE)!=RECOVERY) recover();
            moveChecked(new Vec3(0,.19,0));
            return;
        }
        if (cooldown>0) cooldown--;
        Player target=marked();
        switch (entityData.get(PHASE)) {
            case APPROACH -> {
                if(target!=null || roof==null || --remaining<=0 || !CorrosionRoost.support(this,roof) || (tickCount%8==0 && !CorrosionRoost.suitable(this,roof))) {
                    roof=null;roostSearch=70;entityData.set(PHASE,ORBIT);break;
                }
                Vec3 wanted=CorrosionRoost.hanging(this,roof);
                Vec3 offset=wanted.subtract(position());
                if(offset.lengthSqr()<=.0004 && CorrosionRoost.suitable(this,roof)) {
                    // Validate actual contact; no position snap or teleport.
                    entityData.set(PHASE,PERCHED);remaining=0;
                } else if(!moveChecked(RayFlight.limit(offset,.23))) {
                    roof=null;roostSearch=70;entityData.set(PHASE,ORBIT);
                }
            }
            case PERCHED -> {
                if(roof==null || !CorrosionRoost.support(this,roof) || (tickCount%10==0 && !CorrosionRoost.suitable(this,roof))
                       || position().distanceToSqr(CorrosionRoost.hanging(this,roof))>.0016 || target!=null) {
                    roof=null;roostSearch=80;remaining=8;entityData.set(PHASE,UNFOLD);
                    playSound(CorrosionWingSounds.MEMBRANE.get(),.63f,1f);
                } else if(Math.floorMod(tickCount+getId(),70)==0) CorrosionRoost.drip(this);
            }
            case UNFOLD -> {
                // Drop from ceiling via real collision-checked displacement.
                // No damage, no new lock, no shortcut to DIVE.
                if(!moveChecked(new Vec3(0,-.13,0)) || --remaining<=0){
                    entityData.set(PHASE,ORBIT);search=0;
                }
            }
            case WARNING -> {
                if (target==null || !hasLineOfSight(target)) recover();
                else if (--remaining==0) {
                    remaining=DIVE_TICKS;
                    entityData.set(PHASE,DIVE);
                }
            }
            case DIVE -> {
                if (target==null || remaining <= 0) { recover(); break; }
                var hull=getBoundingBox();
                var before=position();
                if (!moveChecked(locked)) { recover(); break; }
                if (!contacted && RayFlight.intersects(hull,position().subtract(before),target.getBoundingBox())) {
                    contacted=RayFlight.strike(this,target,hull,position().subtract(before),
                        (float)getAttributeValue(Attributes.ATTACK_DAMAGE));
                    if (contacted) recover();
                }
                if (entityData.get(PHASE)==DIVE && --remaining==0) recover();
            }
            case RECOVERY -> {
                moveChecked(RayFlight.limit(home.add(0,2,0).subtract(position()).scale(.15),.24));
                if (--remaining<=0) { entityData.set(PHASE,ORBIT); search=0; }
            }
            default -> {
                if (cooldown==0 && target!=null && getY()-target.getY()>=1.3 && hasLineOfSight(target)) {
                    var d=target.getBoundingBox().getCenter().subtract(getBoundingBox().getCenter());
                    if (d.lengthSqr()<=31 && d.horizontalDistanceSqr()>=1) {
                        locked=d.normalize().scale(.59);
                        if (RayFlight.clear(this,locked)) {
                            contacted=false;
                            entityData.set(LEFT, !entityData.get(LEFT));
                            entityData.set(PHASE,WARNING);
                            remaining=WINDUP_TICKS;
                            face(locked);
                            playSound(SoundEvents.BAT_HURT,.7f,.7f);
                            return;
                        }
                    }
                }
                if(target==null && --roostSearch<=0){
                    roostSearch=90+Math.floorMod(getId(),20);
                    roof=CorrosionRoost.select(this,home);
                    if(roof!=null){remaining=60;entityData.set(PHASE,APPROACH);return;}
                }
                if(Math.floorMod(tickCount+getId(),24)==0)
                    playSound(CorrosionWingSounds.MEMBRANE.get(),.36f,.9f);
                if (cruise==null || --search<=0) chooseCruise(target);
                moveChecked(RayFlight.limit(cruise.subtract(position()).scale(.16),.30));
            }
        }
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this,"wing",0,state->state.setAndContinue(
            isDeadOrDying() ? DIE : hurtTime>0 ? HURT : switch (entityData.get(PHASE)) {
                case WARNING -> entityData.get(LEFT) ? WARN_LEFT : WARN_RIGHT;
                case DIVE -> entityData.get(LEFT) ? DIVE_LEFT : DIVE_RIGHT;
                case RECOVERY -> RECOVER;
                case PERCHED -> PERCH;
                case UNFOLD -> OPEN_WINGS;
                default -> FLY;
            })));
    }
}
