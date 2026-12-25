package dev.riftstrata.world.underground;

import java.util.EnumSet;
import dev.riftstrata.Riftstrata;
import dev.riftstrata.combat.RayFlight;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.*;
import net.minecraft.resources.ResourceLocation;
import java.util.UUID;
import java.util.Optional;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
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
        CROUCH=RawAnimation.begin().thenLoop("crimson_hunter.stalk_idle"),
        WARN=RawAnimation.begin().thenPlayAndHold("crimson_hunter.warning"),
        JUMP=RawAnimation.begin().thenPlayAndHold("crimson_hunter.pounce"),
        BACK=RawAnimation.begin().thenPlayAndHold("crimson_hunter.retreat"),
        HURT=RawAnimation.begin().thenPlayAndHold("crimson_hunter.hurt"),
        DIE=RawAnimation.begin().thenPlayAndHold("crimson_hunter.death");
    private final AnimatableInstanceCache cache=GeckoLibUtil.createInstanceCache(this);
    private int nextPounce, nextPreyPounce;
    private long nextPrey, preyUntil;
    private UUID activePrey;
    // One episode across repeated pounce/recovery and target changes; intentionally transient.
    private Vec3 playerChaseOrigin;
    private long playerChaseUntil, playerRestUntil;
    private static final int PLAYER_PURSUIT_TICKS=240, PLAYER_REST_TICKS=80;
    private static final double PLAYER_PURSUIT_RADIUS_SQR=144;
    private boolean playerBudgetSpent(){
        return playerChaseOrigin!=null && (level().getGameTime()>=playerChaseUntil
                || position().subtract(playerChaseOrigin).horizontalDistanceSqr()>=PLAYER_PURSUIT_RADIUS_SQR);
    }
    private boolean playerReady(){return level().getGameTime()>=playerRestUntil && !playerBudgetSpent();}
    private void endPlayerEpisode(){
        playerChaseOrigin=null;playerChaseUntil=0;
        playerRestUntil=level().getGameTime()+PLAYER_REST_TICKS;
        // Never cancel a separately admitted zombie pursuit.
        if(getTarget() instanceof Player){setTarget(null);getNavigation().stop();}
    }
    @Override protected void customServerAiStep(){
        super.customServerAiStep();
        // GoalSelector continuation can retain a target despite a changed acquisition
        // predicate. Expiry must also be honored when Hunt is between runs or preempted.
        if(playerBudgetSpent())endPlayerEpisode();
        else if(level().getGameTime()<playerRestUntil && getTarget() instanceof Player){setTarget(null);getNavigation().stop();}
    }
    public record CarrionClue(CrimsonHunter hunter,ItemEntity item,boolean waitForHunter){}
    UUID currentPrey(){return activePrey;}
    public int textureVariant(){return Math.floorMod(getUUID().hashCode(),3);}
    /** Validate the exact original, currently loaded residue without choosing another item or scanning the area. */
    public static Optional<CarrionClue> inspectCarrion(Mob seeker,ItemEntity item){
        if(!(seeker.level() instanceof ServerLevel level)||seeker.getTarget()!=null
                ||item==null||item.level()!=level||!item.isAlive()||item.isRemoved()
                ||seeker.distanceToSqr(item)>144||!level.hasChunkAt(item.blockPosition())
                ||level.getEntity(item.getUUID())!=item)return Optional.empty();
        var proof=CrimsonHunterCarrion.validProof(item,level);
        if(proof==null)return Optional.empty();
        CrimsonHunter hunter=level.getEntity(proof.getUUID("Hunter")) instanceof CrimsonHunter h && h.isAlive()?h:null;
        boolean waiting=hunter!=null && (hunter.distanceToSqr(item)<=16
                || hunter.getTarget()!=null&&hunter.distanceToSqr(item)<=144);
        return Optional.of(new CarrionClue(hunter,item,waiting));
    }

    public static Optional<CarrionClue> findCarrion(Mob seeker){
        if(!(seeker.level() instanceof ServerLevel level)||seeker.getTarget()!=null)return Optional.empty();
        CarrionClue best=null;double bestDistance=144;
        var items=new java.util.ArrayList<ItemEntity>(8);
        level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(ItemEntity.class),
                seeker.getBoundingBox().inflate(12,4,12),CrimsonHunterCarrion::marked,items,8);
        for(ItemEntity item:items){
            double distance=seeker.distanceToSqr(item);if(distance>bestDistance)continue;
            var clue=inspectCarrion(seeker,item);
            if(clue.isEmpty())continue;
            bestDistance=distance;best=clue.get();
        }
        return Optional.ofNullable(best);
    }
    @Override protected SoundEvent getHurtSound(DamageSource ignored){return CrimsonHunterSounds.HURT.get();}
    @Override protected SoundEvent getDeathSound(){return CrimsonHunterSounds.DEATH.get();}
    @Override protected void playStepSound(BlockPos pos,net.minecraft.world.level.block.state.BlockState state){
        super.playStepSound(pos,state);
        if(tickCount%3==0)playSound(CrimsonHunterSounds.STEP.get(),.24f,.91f+random.nextFloat()*.12f);
    }
    private void clawMarks(Vec3 from,Vec3 to){
        if(!(level() instanceof ServerLevel l))return;
        Vec3 d=to.subtract(from).multiply(1,0,1);
        if(d.horizontalDistanceSqr()<.0225)return;
        Vec3 side=new Vec3(-d.z,0,d.x).normalize().scale(.32);
        for(int sign:new int[]{1,-1})for(double fraction:new double[]{.28,.82}){
            Vec3 p=from.add(d.scale(fraction)).add(side.scale(sign*(fraction<.5?1:.53)));
            BlockPos foot=BlockPos.containing(p.x,p.y-.04,p.z);
            if(!l.hasChunkAt(foot))continue;
            var state=l.getBlockState(foot);
            if(state.isAir()||state.getCollisionShape(l,foot).isEmpty())continue;
            l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,state),p.x,p.y+.05,p.z,1,.025,.035,.025,.01);
        }
    }
    private boolean ordinaryPrey(LivingEntity t){
        if(!(t instanceof Zombie z)||z.getType()!=EntityType.ZOMBIE||z.isBaby()||z.isNoAi()
            ||z.hasCustomName()||z.isLeashed()||z.isPassenger()||z.isVehicle()||!z.isAlive()
            ||(z.getTarget()!=null&&z.getTarget()!=this)||z.getY()>35||getY()>35
            ||!level().getBiome(z.blockPosition()).is(BIOME)||!level().getBiome(blockPosition()).is(BIOME))return false;
        return level().getNearestPlayer(getX(),getY(),getZ(),12,e->e instanceof Player p&&p.isAlive()&&!p.isCreative()&&!p.isSpectator())==null;
    }

    public CrimsonHunter(EntityType<? extends CrimsonHunter> type,Level level) {
        super(type,level);
        xpReward=4;
    }
    public static AttributeSupplier.Builder attributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH,23)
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
        targetSelector.addGoal(1,new NearestAttackableTargetGoal<Player>(this,Player.class,10,true,false,
            target->playerReady()) {
                @Override public boolean canContinueToUse(){return playerReady()&&super.canContinueToUse();}
            });
        targetSelector.addGoal(3,new NearestAttackableTargetGoal<>(this,Zombie.class,36,true,false,
            target->level().getGameTime()>=nextPrey&&ordinaryPrey(target)));
    }

    private boolean visible(LivingEntity target) {
        return target!=null && target.level()==level() && target.isAlive() && (target instanceof Player p
            ?!p.isCreative()&&!p.isSpectator():ordinaryPrey(target))
            && distanceToSqr(target)<=100 && hasLineOfSight(target);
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
        private LivingEntity victim;

        private Vec3 locked=Vec3.ZERO, exit=Vec3.ZERO;
        private int left, routeDelay;
        private boolean hit, preyHunt;
        Hunt() {setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));}
        @Override public boolean canUse() {return !isInWater() && visible(getTarget()) && (getTarget() instanceof Player ? playerReady() : activePrey!=null || level().getGameTime()>=nextPrey);}
        @Override public boolean requiresUpdateEveryTick() {return true;}
        @Override public void start() {
            victim=getTarget();
            preyHunt=victim instanceof Zombie;
            if(preyHunt){
                if(!victim.getUUID().equals(activePrey)){
                    activePrey=victim.getUUID();
                    preyUntil=level().getGameTime()+360;
                }
            }else if(activePrey!=null){
                activePrey=null;nextPrey=level().getGameTime()+220;
            }
            if(victim instanceof Player && playerChaseOrigin==null){
                playerChaseOrigin=position();playerChaseUntil=level().getGameTime()+PLAYER_PURSUIT_TICKS;
            }
            entityData.set(PHASE,STALK);
            routeDelay=0;
        }
        @Override public boolean canContinueToUse() {
            return !isInWater() && isAlive() && !(preyHunt&&getTarget() instanceof Player)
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
            if(activePrey!=null && (getTarget()==null || !activePrey.equals(getTarget().getUUID())
                    || !visible(getTarget()) || level().getGameTime()>=preyUntil)){
                activePrey=null;nextPrey=level().getGameTime()+220;
            }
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
            if(preyHunt)nextPreyPounce=tickCount+55;else nextPounce=tickCount+55;
            entityData.set(PHASE,RETREAT);
            playSound(CrimsonHunterSounds.RECOVER.get(),.43f,.95f);
        }

        @Override public void tick() {
            int phase=entityData.get(PHASE);
            if(!preyHunt && playerBudgetSpent()){
                endPlayerEpisode();
                // Keep the original missed-strike counter window, never deal a late hit.
                if(phase==WARNING||phase==POUNCE){victim=null;retreat();return;}
                if(phase!=RETREAT){stop();return;}
            }
            if (phase==RETREAT) {
                if (left>RETREAT_TICKS-5 && !safeStep(exit)) left=Math.min(left,RETREAT_TICKS-5);
                --left;
                return;
            }
            if(activePrey!=null&&level().getGameTime()>=preyUntil){
                if(getTarget()==victim)setTarget(null);
                if(phase==WARNING||phase==POUNCE)retreat();else stop();
                activePrey=null;nextPrey=level().getGameTime()+220;return;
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
                    playSound(CrimsonHunterSounds.PUSH.get(),.72f,.96f);
                    left=POUNCE_TICKS;
                }
                return;
            }
            if (phase==POUNCE) {
                var hull=getBoundingBox();
                Vec3 before=position();
                if (!safeStep(locked)) {retreat();return;}
                clawMarks(before,position());
                if (!hit && RayFlight.intersects(hull,position().subtract(before),victim.getBoundingBox())) {
                    if(victim instanceof Player player) {
                        // Exactly the original player contact, shield and damage contract.
                        hit=RayFlight.strike(CrimsonHunter.this,player,hull,position().subtract(before),
                            (float)getAttributeValue(Attributes.ATTACK_DAMAGE)+3F);
                    } else if(ordinaryPrey(victim) && hasLineOfSight(victim)) {
                        // Same original swept contact and native damage source, no fake prey drops.
                        victim.hurt(damageSources().mobAttack(CrimsonHunter.this),(float)getAttributeValue(Attributes.ATTACK_DAMAGE));
                        hit=true;
                    }
                    if (hit) {retreat();return;}
                }
                if (--left<=0) retreat();
                return;
            }
            Vec3 to=victim.position().subtract(position());
            if (tickCount>=(preyHunt?nextPreyPounce:nextPounce) && onGround() && Math.abs(to.y)<.7
                && to.horizontalDistanceSqr()<=12.25 && to.horizontalDistanceSqr()>=.25) {
                locked=to.multiply(1,0,1).normalize().scale(.58);
                if (RayFlight.clear(CrimsonHunter.this,locked)) {
                    getNavigation().stop();
                    setDeltaMovement(Vec3.ZERO);
                    face(locked);
                    left=WARN_TICKS;
                    hit=false;
                    entityData.set(PHASE,WARNING);
                    playSound(CrimsonHunterSounds.SCRAPE.get(),.68f,.93f);
                    return;
                }
            }
            if (--routeDelay>0) return;
            routeDelay=10;
            Vec3 horizontal=to.multiply(1,0,1).normalize();
            Vec3 direct=victim.getLookAngle().multiply(1,0,1).normalize();
            boolean watched=victim instanceof Player && direct.dot(horizontal.reverse())>.56;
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
            isDeadOrDying()?DIE:switch(entityData.get(PHASE)) {
                case STALK -> hurtTime>0?HURT:state.isMoving()?CREEP:CROUCH;
                case WARNING -> WARN;
                case POUNCE -> JUMP;
                case RETREAT -> BACK;
                default -> hurtTime>0?HURT:state.isMoving()?WALK:IDLE;
            })));
    }
}
