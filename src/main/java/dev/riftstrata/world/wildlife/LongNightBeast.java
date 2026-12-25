package dev.riftstrata.world.wildlife;

import java.util.EnumSet;
import dev.riftstrata.world.stealth.SoundMemory;
import dev.riftstrata.world.stealth.LoadedDynamicListener;
import dev.riftstrata.encounter.BloodNight;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

abstract class LongNightBeast extends WildMonster {
    enum Profile {
        WENDIGO("wendigo", 34,.29,9,17, 24,36, 9),
        WRAITH("wraith", 24,.24,7,15, 22,30, 2.48),
        COFFIN("coffin_revenant", 32,.22,8,11, 16,28, 2.48),
        WOLF("werewolf", 34,.29,9,15, 17,34, 6),
        MIMIC("mimic", 23,.25,7,13, 22,34, 2.48),
        HAG("night_hag", 24,.22,5,14, 28,38, 7),
        DROWNER("drowner", 25,.23,7,13, 18,42, 2.8),
        SHRIEKER("shriek_wraith", 21,.23,5,14, 30,65, 8);
        final String id; final double health,speed,damage,range,reach; final int windup,recovery;
        Profile(String id,double health,double speed,double damage,double range,int windup,int recovery,double reach) {
            this.id=id; this.health=health; this.speed=speed; this.damage=damage; this.range=range;
            this.windup=windup; this.recovery=recovery; this.reach=reach;
        }
        static Profile of(String id) {
            for (var p:values()) if(p.id.equals(id)) return p;
            throw new IllegalArgumentException(id);
        }
    }
    private int windup, recovery;
    private LivingEntity committed;
    private Vec3 facing;
    LongNightBeast(EntityType<? extends Monster> type, Level level) { super(type,level); }
    abstract Profile profile();
    @Override protected void registerGoals() {
        commonGoals(true);
        visibleTargets();
        if (this instanceof Coffin || this instanceof Mimic || this instanceof Hag) {
            targetSelector.addGoal(3,new net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal<>(
                this,Villager.class,12,true,false,this::canPressVillager));
        }
        goalSelector.addGoal(6,new net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal(this,1.0));
        goalSelector.addGoal(2,new Hunt());
    }
    @Override SoundEvent creatureSound(String cue) { return LongNightCreatures.sound(getType(),cue); }
    protected final boolean visible(LivingEntity target, double range) {
        return target != null && target.isAlive() && (!(target instanceof Player p) || validPlayer(p))
            && canPursue(target) && distanceToSqr(target) <= range * range && hasLineOfSight(target);
    }
    private boolean canPressVillager(LivingEntity target) {
        return target.getHealth()>profile().damage+1 && BloodNight.isEventSpawn(this);
    }
    @Override protected boolean canPlayHurtAnimation() { return !preparing(); }
    private boolean canPursue(LivingEntity living) {
        if(living instanceof Villager && !canPressVillager(living)) return false;
        return !hasRestriction() || isWithinRestriction() && isWithinRestriction(living.blockPosition());
    }
    protected void announce(LivingEntity target) { triggerAnim("body","listen"); cue("alert",.8f); }
    protected void release(LivingEntity target, Vec3 direction) { hitNear(target,2.48); }
    protected void duringWindup(LivingEntity target) {}
    protected boolean wantsAttack() { return true; }
    protected double attackStartRange() { return profile().reach; }
    protected boolean continuousSight() { return true; }
    protected boolean toleratesGlass() { return false; }
    final boolean visibleForAction(LivingEntity target, double range) {
        if (visible(target,range)) return true;
        if (!toleratesGlass() || target == null || !target.isAlive() || !canPursue(target)
                || target instanceof Player p && !validPlayer(p) || distanceToSqr(target)>range*range) return false;
        // Use vanilla's exact voxel traversal, skipping only glass. Ordinary clear
        // panes are IronBarsBlock, not StainedGlassPaneBlock, and lack the
        // impermeable tag; recognize them without treating iron bars as glass.
        Vec3 a = getEyePosition(), b = target.getEyePosition();
        var collision = net.minecraft.world.phys.shapes.CollisionContext.of(this);
        return net.minecraft.world.level.BlockGetter.traverseBlocks(a, b, level(), (world, at) -> {
            if (!world.hasChunkAt(at)) return Boolean.FALSE;
            var state = world.getBlockState(at);
            if (state.is(net.minecraft.tags.BlockTags.IMPERMEABLE)
                    || state.is(net.minecraft.world.level.block.Blocks.GLASS_PANE)
                    || state.getBlock() instanceof net.minecraft.world.level.block.StainedGlassPaneBlock) return null;
            return state.getCollisionShape(world, at, collision).clip(a, b, at) != null ? Boolean.FALSE : null;
        }, world -> Boolean.TRUE);
    }
    protected final boolean preparing() { return windup > 0; }
    protected final boolean recovering() { return recovery > 0; }
    protected final void interrupt(int time) {
        windup=0; committed=null; recovery=Math.max(recovery,time);
        getNavigation().stop();
    }
    protected final boolean hitNear(LivingEntity target,double reach) {
        return visible(target,reach) && super.doHurtTarget(target);
    }
    protected void whileRecovering() {}
    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if(tickCount%20==0) BloodNight.maintainSpawn(this);
        var target=getTarget();
        if(target!=null && !canPursue(target)){
            setTarget(null);
            interrupt(22);
        }
        if(recovery>0){ recovery--; whileRecovering(); }
    }
    @Override public boolean doHurtTarget(Entity target) { return false; } // only the timed abilities can strike
    private final class Hunt extends Goal {
        Hunt(){setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));}
        @Override public boolean canUse() { var target=getTarget();
            return wantsAttack() && target!=null && target.isAlive() && canPursue(target); }
        @Override public boolean canContinueToUse() {return canUse();}
        @Override public boolean requiresUpdateEveryTick(){return true;}
        @Override public void stop(){if(preparing()) interrupt(20); getNavigation().stop();}
        @Override public void tick(){
            if(recovering()) {getNavigation().stop(); return;}
            var target=getTarget();
            if(preparing()){
                if(committed!=target || (continuousSight() && !visibleForAction(target,profile().reach+1))) {interrupt(24);return;}
                duringWindup(target);
                if (--windup==0){
                    var victim=committed;
                    committed=null;
                    recovery=profile().recovery;
                    triggerAnim("body","action");
                    cue("action",.7f);
                    release(victim,facing);
                }
            } else if (visibleForAction(target,attackStartRange())) {
                getNavigation().stop();
                getLookControl().setLookAt(target,35,25);
                committed=target;
                facing=target.position().subtract(position()).multiply(1,0,1).normalize();
                windup=profile().windup;
                announce(target);
            } else if(tickCount%10==0) {getNavigation().moveTo(target,1.0);}
        }
    }

    private abstract static class Charger extends LongNightBeast {
        private int active;
        private LivingEntity victim;
        private Vec3 direction;
        private Vec3 lastChargePosition;
        private double chargeMotion;
        Charger(EntityType<? extends Monster> type, Level level){super(type,level);}
        abstract int travelTicks();
        abstract double velocity();
        @Override protected boolean continuousSight(){return false;}
        @Override protected void release(LivingEntity target,Vec3 facing){
            victim=target; direction=facing; active=travelTicks();
            lastChargePosition=position(); chargeMotion=0;
            setDeltaMovement(facing.scale(velocity()).add(0,this instanceof Werewolf?.25:.03,0));
            hasImpulse=true;
        }
        @Override protected void whileRecovering(){
            if(active<=0)return;
            // Native position samples, never intended velocity. Reject a discontinuity
            // (teleport) rather than treat it as a ground scrape.
            if(lastChargePosition!=null) {
                double delta=position().subtract(lastChargePosition).horizontalDistanceSqr();
                if(delta>1.5*1.5) chargeMotion=0;
                else chargeMotion+=Math.sqrt(delta);
            }
            lastChargePosition=position();
            // Target identity and ordinary-player validity still apply to a committed
            // charge; losing sight alone must not suppress a genuine wall impact.
            if(!isAlive() || victim==null || !victim.isAlive() || victim!=getTarget()
                    || victim.level()!=level() || victim instanceof Player p && !validPlayer(p)
                    || !((LongNightBeast)this).canPursue(victim)){brake(false);return;}
            if(horizontalCollision){brake(true);return;}
            if(--active<=0){brake(false);return;}
            // hitNear triggers the attack clip on a real hit; a normal stop must not replace it.
            if(hitNear(victim,1.75)){brake(false);return;}
            setDeltaMovement(direction.x*velocity(),getDeltaMovement().y,direction.z*velocity());
        }
        private void brake(boolean wallImpact){
            active=0; victim=null;
            setDeltaMovement(0,getDeltaMovement().y,0);
            if(wallImpact) {triggerAnim("body","hurt"); onWallImpact();}
            onChargeEnd(chargeMotion>.10);
            lastChargePosition=null; chargeMotion=0;
        }
        protected void onWallImpact(){}
        protected void onChargeEnd(boolean actuallyMoved){}
    }
    static final class Wendigo extends Charger {
        private static final net.minecraft.network.syncher.EntityDataAccessor<java.util.Optional<BlockPos>> TREE =
                net.minecraft.network.syncher.SynchedEntityData.defineId(Wendigo.class,net.minecraft.network.syncher.EntityDataSerializers.OPTIONAL_BLOCK_POS);
        private static final net.minecraft.network.syncher.EntityDataAccessor<java.util.Optional<BlockPos>> BONES =
                net.minecraft.network.syncher.SynchedEntityData.defineId(Wendigo.class,net.minecraft.network.syncher.EntityDataSerializers.OPTIONAL_BLOCK_POS);
        private static final net.minecraft.network.syncher.EntityDataAccessor<Byte> TREE_FACE =
                net.minecraft.network.syncher.SynchedEntityData.defineId(Wendigo.class,net.minecraft.network.syncher.EntityDataSerializers.BYTE);
        private long traceUntil;
        private Vec3 completedEnd;
        private double completedHorizontalSq;
        private int completedTick=Integer.MIN_VALUE;
        private boolean completedGroundedNav;
        @Override public void tick(){
            if(level().isClientSide){super.tick();return;}
            Vec3 before=position();
            boolean groundedBefore=onGround()&&hurtTime==0, navBefore=!getNavigation().isDone();
            super.tick();
            completedEnd=position();
            completedHorizontalSq=completedEnd.subtract(before).horizontalDistanceSqr();
            completedTick=tickCount;
            completedGroundedNav=groundedBefore&&onGround()&&hurtTime==0&&(navBefore||!getNavigation().isDone())
                    &&Math.abs(completedEnd.y-before.y)<=1.25;
        }
        boolean walkedLastTick(){
            return completedEnd!=null&&completedTick==tickCount-1&&completedGroundedNav&&onGround()
                    &&!preparing()&&!isPassenger()&&hurtTime==0&&completedHorizontalSq>=.0025&&completedHorizontalSq<=1
                    &&position().distanceToSqr(completedEnd)<=1e-6;
        }
        @Override protected void defineSynchedData(){super.defineSynchedData();entityData.define(TREE,java.util.Optional.empty());entityData.define(BONES,java.util.Optional.empty());entityData.define(TREE_FACE,(byte)0);}
        java.util.Optional<BlockPos> treeTrace(){return entityData.get(TREE);}
        java.util.Optional<BlockPos> boneTrace(){return entityData.get(BONES);}
        net.minecraft.core.Direction treeFace(){return net.minecraft.core.Direction.from3DDataValue(entityData.get(TREE_FACE));}
        void markHuntTrace(BlockPos trunk, net.minecraft.core.Direction face, BlockPos ground){
            if(level().isClientSide)return;
            entityData.set(TREE_FACE,(byte)face.get3DDataValue());
            entityData.set(TREE,java.util.Optional.of(trunk.immutable()));
            entityData.set(BONES,ground==null?java.util.Optional.empty():java.util.Optional.of(ground.immutable()));
            traceUntil=level().getGameTime()+120;
        }
        Wendigo(EntityType<? extends Monster> type,Level level){super(type,level);}
        @Override Profile profile(){return Profile.WENDIGO;}
        @Override int travelTicks(){return 11;}
        @Override double velocity(){return .73;}
        @Override protected void announce(LivingEntity target){
            cue("branch", .65f);
            super.announce(target);
        }
        @Override protected void customServerAiStep(){
            super.customServerAiStep();
            if (visible(getTarget(), 14) && Math.floorMod(tickCount + getId(),80)==0)
                cue("breath", .48f);
            if (!recovering()) WendigoPresence.disturb(this);
            if (treeTrace().isPresent() && (level().getGameTime()>=traceUntil
                    || !treeTrace().filter(p->level().hasChunkAt(p) && p.closerToCenterThan(position(),12)
                        && level().getBlockState(p).is(net.minecraft.tags.BlockTags.LOGS)
                        && level().hasChunkAt(p.relative(treeFace()))
                        && level().getBlockState(p.relative(treeFace())).isAir()).isPresent())){
                entityData.set(TREE,java.util.Optional.empty());entityData.set(BONES,java.util.Optional.empty());
            }
        }
        @Override protected void onWallImpact(){cue("impact", .75f);}
        @Override protected float getStandingEyeHeight(net.minecraft.world.entity.Pose pose, net.minecraft.world.entity.EntityDimensions dimensions){
            return Math.min(2.67f, dimensions.height*.85f);
        }
    }
    static final class Werewolf extends Charger {
        private static final net.minecraft.network.syncher.EntityDataAccessor<java.util.Optional<BlockPos>> SCUFF =
                net.minecraft.network.syncher.SynchedEntityData.defineId(Werewolf.class,net.minecraft.network.syncher.EntityDataSerializers.OPTIONAL_BLOCK_POS);
        private long traceUntil;
        @Override protected void defineSynchedData(){super.defineSynchedData();entityData.define(SCUFF,java.util.Optional.empty());}
        java.util.Optional<BlockPos> scuffTrace(){return entityData.get(SCUFF);}
        void markScuff(BlockPos ground){if(!level().isClientSide){entityData.set(SCUFF,java.util.Optional.of(ground.immutable()));traceUntil=level().getGameTime()+100;}}
        Werewolf(EntityType<? extends Monster> type,Level level){super(type,level);}
        @Override Profile profile(){return Profile.WOLF;}
        @Override int travelTicks(){return 8;}
        @Override double velocity(){return .60;}
        @Override protected void announce(LivingEntity target) {
            cue("growl",.72f); super.announce(target);
        }
        private int landingScuff;
        private Vec3 landingAnchor;
        @Override protected void onChargeEnd(boolean actuallyMoved){
            landingScuff=actuallyMoved?12:0;
            landingAnchor=actuallyMoved?position():null;
            emitLandedScuff();
        }
        private void emitLandedScuff(){
            if(landingScuff<=0)return;
            if(!isAlive() || landingAnchor==null || landingAnchor.distanceToSqr(position())>2.5*2.5){landingScuff=0;landingAnchor=null;return;}
            if(onGround()){
                landingScuff=0;landingAnchor=null;
                if(WerewolfPresence.scuff(this))cue("scrape",.58f);
            }
        }
        @Override protected void customServerAiStep(){
            super.customServerAiStep();
            if(landingScuff>0){emitLandedScuff();if(landingScuff>0 && --landingScuff==0)landingAnchor=null;}
            if (level() instanceof net.minecraft.server.level.ServerLevel server && !preparing() && !recovering()
                    && WerewolfPresence.fullMoon(server) && Math.floorMod(tickCount+getId(),160)==0) {
                var player=server.getNearestPlayer(this,28);
                if (player!=null && validPlayer(player) && distanceToSqr(player)>=196) cue("howl",1.1f);
            }
            if (!recovering()) WerewolfPresence.hunting(this);
            if(scuffTrace().isPresent() && (level().getGameTime()>=traceUntil
                    || !scuffTrace().filter(p->level().hasChunkAt(p) && p.closerToCenterThan(position(),12)
                        && level().getBlockState(p).isFaceSturdy(level(),p,net.minecraft.core.Direction.UP)).isPresent()))
                entityData.set(SCUFF,java.util.Optional.empty());
        }
    }
    static final class Wraith extends LongNightBeast {
        private Vec3 fleeFrom;
        private int fleeTicks;
        // The actual manifest sample lasts .43s (at the existing pitch range
        // its longest playback fits inside 10t); avoid an overlapping alert.
        private long lastManifest=Long.MIN_VALUE;
        Wraith(EntityType<? extends Monster> type,Level level){super(type,level);}
        @Override Profile profile(){return Profile.WRAITH;}
        @Override public MobType getMobType(){return MobType.UNDEAD;}
        private void revealThreat(){
            boolean wasInvisible=isInvisible();
            setInvisible(false);
            if(wasInvisible){
                lastManifest=level().getGameTime();
                WraithPresence.manifested(this);
            }
        }
        @Override protected void announce(LivingEntity t){
            revealThreat();
            long now=level().getGameTime();
            if(lastManifest==Long.MIN_VALUE || now-lastManifest>=12)super.announce(t);
            else triggerAnim("body","listen"); // same real windup animation, no stacked audio
        }
        @Override public boolean hurt(DamageSource source,float value){
            if(source.getDirectEntity() instanceof dev.riftstrata.world.wildweapons.WildArrow arrow
                    && arrow.isSilverlight()){
                revealAndRetreat(arrow.position());
            }
            return super.hurt(source,value);
        }
        @Override protected boolean wantsAttack() { return fleeTicks <= 0; }
        void revealAndRetreat(Vec3 at){fleeFrom=at; fleeTicks=40; setInvisible(false); interrupt(60); setTarget(null); cue("alert",.7f);}
        @Override public void tick(){
            super.tick();
            // ServerLevel snapshots xo/zo before tick; sample completed native travel.
            if(!level().isClientSide)WraithPresence.tick(this);
        }
        @Override protected void customServerAiStep(){
            super.customServerAiStep();
            if(fleeTicks>0){
                if(--fleeTicks%9==0){
                    Vec3 offset=position().subtract(fleeFrom).multiply(1,0,1).normalize().scale(5);
                    if(offset.lengthSqr()<.01)offset=Vec3.directionFromRotation(0,getYRot()).scale(-5);
                    var at=BlockPos.containing(position().add(offset));
                    if(level().hasChunkAt(at))getNavigation().moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,1.15);
                }
                return;
            }
            if(tickCount%10==0){
                var target=getTarget();
                boolean hide=target!=null && !preparing() && !recovering() && distanceToSqr(target)>20;
                if(hide)setInvisible(true);
                else if(isInvisible()){
                    // A real near, visible threat may become apparent just
                    // before the original attack range; a lost or hidden
                    // target instead restores normal visibility silently.
                    if(visible(target,Math.sqrt(20)))revealThreat();
                    else setInvisible(false);
                }
            }
        }
    }
    static final class Coffin extends LongNightBeast {
        private final CoffinPresence presence=new CoffinPresence();
        Coffin(EntityType<? extends Monster> type,Level level){super(type,level);}
        @Override Profile profile(){return Profile.COFFIN;}
        @Override public MobType getMobType(){return MobType.UNDEAD;}
        @Override public boolean hurt(DamageSource source,float value){
            boolean axe=source.getDirectEntity() instanceof LivingEntity h && h.getMainHandItem().is(ItemTags.AXES);
            boolean fire=isOnFire() || source.is(net.minecraft.tags.DamageTypeTags.IS_FIRE);
            if(axe || fire) interrupt(44);
            else if(!recovering() && !preparing() && source.getSourcePosition()!=null){
                Vec3 relative=source.getSourcePosition().subtract(position()).multiply(1,0,1).normalize();
                if(Vec3.directionFromRotation(0,yBodyRot).dot(relative)>.45){presence.guardKnock(this);return false;}
            }
            boolean hit=super.hurt(source,value);
            if(axe||fire)presence.breakCue(this,fire);
            return hit;
        }
        @Override public void tick(){
            super.tick();
            // ServerLevel snapshots xo/zo before tick; native travel occurs after
            // customServerAiStep. Only the completed move can leave a trail.
            if(!level().isClientSide)presence.walk(this);
        }
    }
    static final class Mimic extends LongNightBeast {
        static final int MASK=0, LURE=1, TURN=2, EXPOSED=3;
        static final int TURN_TICKS=23, EXPOSURE_TICKS=104;
        private static final net.minecraft.network.syncher.EntityDataAccessor<Byte> FORM =
            net.minecraft.network.syncher.SynchedEntityData.defineId(Mimic.class,
                net.minecraft.network.syncher.EntityDataSerializers.BYTE);
        private static final software.bernie.geckolib.core.animation.RawAnimation
            IDLE=loop("idle"), WALK=loop("walk"), LEFT_IDLE=loop("idle_left"), LEFT_WALK=loop("walk_left"), LURE_POSE=loop("lure"),
            OPEN_IDLE=loop("exposed_idle"), CRAWL=loop("crawl"),
            DEATH_OPEN=software.bernie.geckolib.core.animation.RawAnimation.begin().thenPlayAndHold("death_exposed");
        // Door/animal samples are owned by MimicEcho; unrelated ACTION must not replace a real STEP.
        private final SoundMemory footfalls=new SoundMemory(this,true,SoundMemory.Category.STEP);
        private final LoadedDynamicListener<SoundMemory> ears = new LoadedDynamicListener<>(footfalls);
        private MimicEcho.Voice heard, opening;
        private int sourceId;
        private long heardUntil, heardAt, phaseAt, muteUntil;
        private double moved;
        private Vec3 lastFoot;
        private java.util.UUID witness;
        private float lockedYaw;
        private int stationary, priorMoving;
        // A true accepted player STEP must accompany the observed walk/stop.
        // Transient only: no additional listener, persistence or timing system.
        private long witnessStepAt=Long.MIN_VALUE, motionAfter;
        private boolean extraStep, sheepReply;

        Mimic(EntityType<? extends Monster> type,Level level){super(type,level);}
        private static software.bernie.geckolib.core.animation.RawAnimation loop(String clip) {
            return software.bernie.geckolib.core.animation.RawAnimation.begin().thenLoop(clip);
        }
        @Override Profile profile(){return Profile.MIMIC;}
        @Override protected void defineSynchedData(){
            super.defineSynchedData();
            entityData.define(FORM,(byte)MASK);
        }
        private int form(){return entityData.get(FORM);}
        private void form(int next,long now){
            entityData.set(FORM,(byte)next);
            phaseAt=now;
        }
        private boolean stableTurn(){return form()==LURE || form()==TURN;}
        @Override protected float tickHeadTurn(float yaw,float speed) {
            if (!level().isClientSide && stableTurn()) {
                setYBodyRot(lockedYaw); setYRot(lockedYaw); setYHeadRot(lockedYaw);
                return speed;
            }
            return super.tickHeadTurn(yaw,speed);
        }
        @Override public void tick(){
            super.tick();
            if(ears!=null&&level() instanceof net.minecraft.server.level.ServerLevel server)ears.refresh(server);
        }
        @Override public void updateDynamicGameEventListener(
                java.util.function.BiConsumer<net.minecraft.world.level.gameevent.DynamicGameEventListener<?>,net.minecraft.server.level.ServerLevel> change) {
            super.updateDynamicGameEventListener(change);
            if(ears!=null&&level() instanceof net.minecraft.server.level.ServerLevel server) change.accept(ears,server);
        }
        // Keep the baseline village pressure goal; native player combat now begins after the staged reveal.
        @Override void visibleTargets() {}
        boolean wantsAttack(LivingEntity prospective){return form()==EXPOSED || form()==MASK && prospective instanceof Villager;}
        @Override protected boolean wantsAttack(){return wantsAttack(getTarget());}
        @Override protected software.bernie.geckolib.core.animation.RawAnimation deathAnimation(){
            return isDeadOrDying() && form()==EXPOSED?DEATH_OPEN:super.deathAnimation();
        }
        private boolean validWitness(Player p,double range){
            return p!=null && validPlayer(p) && p.level()==level() && p.onGround()
                && distanceToSqr(p)<=range*range && hasLineOfSight(p);
        }
        private boolean quietWitness(Player p){
            return p.isCrouching() || dev.riftstrata.world.relics.WildRelics.movementNoiseMultiplier(p)<1;
        }
        private boolean realWitnessStep(@javax.annotation.Nullable SoundMemory.Cue step, Player p){
            return step!=null && step.category()==SoundMemory.Category.STEP && p.getUUID().equals(step.emitter());
        }
        private void resetObservedMotion(Player p,long now){
            lastFoot=p.position();
            moved=0; priorMoving=stationary=0;
            witnessStepAt=Long.MIN_VALUE;
            // Do not reuse a STEP accepted before quiet movement or a jump.
            motionAfter=now+1;
        }
        private boolean recentWitnessStep(long now,int ticks){
            return witnessStepAt!=Long.MIN_VALUE && witnessStepAt>=motionAfter
                    && now>=witnessStepAt && now-witnessStepAt<=ticks;
        }
        boolean hasMimicWitness(java.util.UUID player){return form()!=MASK && player.equals(witness);}
        boolean hearMimicSource(MimicEcho.Voice sample,int id,Vec3 at){
            if (form()!=MASK || isNoAi() || !isAlive()) return false;
            long now=level().getGameTime();
            if (now<muteUntil) return false;
            if (heard!=null && sourceId==id && now-heardAt<28) return true; // the same sound must not fan out
            if (heard==MimicEcho.Voice.SHEEP && now<heardUntil && sample!=heard) return false;
            if (level() instanceof net.minecraft.server.level.ServerLevel server
                    && SoundMemory.occludedByWool(server,at,getEyePosition())) return false;
            heard=sample; sourceId=id; heardAt=now; heardUntil=now+240;
            return true;
        }
        private void voice(String sample,float volume){
            var event=net.minecraftforge.registries.ForgeRegistries.SOUND_EVENTS.getValue(
                new net.minecraft.resources.ResourceLocation("riftstrata","night.mimic."+sample));
            if(event==null) event=creatureSound("alert"); // bootstrap before Integration merges the independent catalog
            playSound(event,volume,1.0f);
        }
        private void abort(long now,int cooloff){
            witness=null; lastFoot=null; heard=null; opening=null;
            witnessStepAt=Long.MIN_VALUE; motionAfter=now+1;
            muteUntil=now+cooloff;
            setTarget(null);
            form(MASK,now);
        }
        @Override protected void customServerAiStep(){
            super.customServerAiStep();
            if (!(level() instanceof net.minecraft.server.level.ServerLevel server) || isNoAi()) return;
            long now=level().getGameTime();
            int shape=form();
            if (isInWater() || isOnFire()) { if(shape!=MASK)abort(now,80);return; }
            if(shape==MASK){
                if (now<muteUntil || tickCount%8!=0 || !onGround())return;
                Player p=level().getNearestPlayer(this,12);
                if (!validWitness(p,12) || p.distanceToSqr(this)<2.0) return;
                var step=footfalls.current(now);
                boolean quiet=quietWitness(p);
                if(quiet)motionAfter=now+1;
                boolean trueFoot=realWitnessStep(step,p) && !quiet && step.time()>=motionAfter;
                // Only MimicEcho can record a door: its real vanilla open/close
                // sound is checked against the loaded door at emission. Generic ACTION
                // also covers impacts, anvil, broken blocks and containers, not door identity.
                opening=heard!=null && now<heardUntil?heard:trueFoot?MimicEcho.Voice.STEP:null;
                // Contact at close range may still expose a silent mimic; no invented ambient recording.
                if(opening==null && distanceToSqr(p)>4.5*4.5)return;
                if(MimicEcho.isWitnessBusy(server,this,p.getUUID()))return;
                witness=p.getUUID();
                lockedYaw=net.minecraft.util.Mth.wrapDegrees((float)Math.toDegrees(
                    Math.atan2(p.getZ()-getZ(),p.getX()-getX()))+90f);
                lastFoot=p.position(); moved=0; stationary=priorMoving=0;
                // The initial sound is a distinct lure. Only a fresh STEP
                // observed after entering LURE can qualify the later extra step.
                motionAfter=now+1;
                witnessStepAt=Long.MIN_VALUE;
                extraStep=sheepReply=false;
                setTarget(null);
                form(LURE,now);
                if (opening!=null) voice(opening.key,.63f);
            } else if (shape==LURE || shape==TURN) {
                Player p=witness==null?null:server.getPlayerByUUID(witness);
                if(!validWitness(p,13)){abort(now,94);return;}
                getNavigation().stop();
                setDeltaMovement(0,getDeltaMovement().y,0);
                setYBodyRot(lockedYaw);setYRot(lockedYaw);setYHeadRot(lockedYaw);
                long age=now-phaseAt;
                if(shape==TURN){
                    if(age>=TURN_TICKS){
                        form(EXPOSED,now);setTarget(p);
                    }
                    return;
                }
                boolean quiet=quietWitness(p);
                if(quiet)resetObservedMotion(p,now);
                else {
                    if(age>=3 && age%2==0) {
                        moved=p.position().subtract(lastFoot).horizontalDistanceSqr();
                        lastFoot=p.position();
                        // A discontinuity is not an ordinary observed two-tick walk.
                        if(moved>2.25)resetObservedMotion(p,now);
                        else if(moved>.011) {priorMoving=Math.min(12,priorMoving+1); stationary=0;}
                        else if(moved<.0025) stationary++;
                        else stationary=0;
                    }
                    var step=footfalls.current(now);
                    if(realWitnessStep(step,p) && step.time()>=motionAfter && step.time()<=now
                            && step.time()>witnessStepAt && now-step.time()<=20)
                        witnessStepAt=step.time();
                }
                if(!quiet && !extraStep && priorMoving>=2 && stationary>=2 && age>=8
                        && recentWitnessStep(now,20)){
                    extraStep=true;
                    voice(MimicEcho.Voice.STEP.key,.67f);
                }
                if (!quiet && extraStep && !sheepReply && stationary>=5 && opening==MimicEcho.Voice.SHEEP
                        && now<heardUntil && recentWitnessStep(now,30)) {
                    sheepReply=true;
                    voice(MimicEcho.Voice.SHEEP.key,.64f);
                }
                boolean close=distanceToSqr(p)<=4.5*4.5;
                if((extraStep && (opening!=MimicEcho.Voice.SHEEP || sheepReply || now>=heardUntil) && stationary>=8 && close)
                        || (close && age>=40)) {
                    boolean turned=(getUUID().getLeastSignificantBits()&1L)==0L;
                    form(TURN,now);
                    triggerAnim("body",turned?"turn_left":"turn_right");
                } else if(age>=74) abort(now,100);
            } else {
                if(witness==null && getTarget() instanceof Villager v && visible(v,14)) return;
                Player p=witness==null?null:server.getPlayerByUUID(witness);
                if(!validWitness(p,14) || now-phaseAt>=EXPOSURE_TICKS && !preparing() && !recovering()){
                    if(preparing())interrupt(24);
                    abort(now,120);
                }
            }
        }
        @Override protected void announce(LivingEntity target){
            if(target instanceof Villager && form()==MASK)form(EXPOSED,level().getGameTime());
            triggerAnim("body","listen");
            voice("voice_crack",.82f);
        }
        @Override protected software.bernie.geckolib.core.animation.RawAnimation movementAnimation(boolean moving){
            return switch(form()){
                case LURE,TURN -> LURE_POSE;
                case EXPOSED -> moving?CRAWL:OPEN_IDLE;
                default -> (getUUID().getLeastSignificantBits()&1L)==0L?(moving?LEFT_WALK:LEFT_IDLE):(moving?WALK:IDLE);
            };
        }
        @Override public void registerControllers(software.bernie.geckolib.core.animation.AnimatableManager.ControllerRegistrar c){
            var controller=new software.bernie.geckolib.core.animation.AnimationController<Mimic>(this,"body",2,state->{
                var death=deathAnimation();
                if(death!=null){state.getController().transitionLength(0);return state.setAndContinue(death);}
                if(state.getController().isPlayingTriggeredAnimation())
                    return software.bernie.geckolib.core.object.PlayState.CONTINUE;
                return state.setAndContinue(movementAnimation(state.isMoving()));
            }).receiveTriggeredAnimations();
            for(String clip:new String[]{"attack","hurt","listen","action","turn_left","turn_right"})
                controller.triggerableAnim(clip,software.bernie.geckolib.core.animation.RawAnimation.begin().thenPlay(clip));
            c.add(controller);
        }
        @Override protected boolean canPlayHurtAnimation(){return !preparing()&&!stableTurn();}
        @Override public boolean hurt(DamageSource s,float n){
            boolean hit=super.hurt(s,n);
            if(hit && isAlive() && !level().isClientSide && (preparing() || stableTurn())){
                interrupt(31);
                abort(level().getGameTime(),120);
                triggerAnim("body","hurt");
            }
            return hit;
        }
    }
    static final class Hag extends LongNightBeast {
        private NightHagImmersion immersion;
        private NightHagImmersion immersion(){if(immersion==null)immersion=new NightHagImmersion();return immersion;}
        private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> POSE =
                net.minecraft.network.syncher.SynchedEntityData.defineId(Hag.class,net.minecraft.network.syncher.EntityDataSerializers.INT);
        private static final net.minecraft.network.syncher.EntityDataAccessor<java.util.Optional<BlockPos>> BASKET =
                net.minecraft.network.syncher.SynchedEntityData.defineId(Hag.class,net.minecraft.network.syncher.EntityDataSerializers.OPTIONAL_BLOCK_POS);
        @Override protected void defineSynchedData(){super.defineSynchedData();entityData.define(POSE,0);entityData.define(BASKET,java.util.Optional.empty());}
        int immersionPose(){return entityData.get(POSE);}
        void setImmersionPose(int value){entityData.set(POSE,value);}
        java.util.Optional<BlockPos> immersionBasket(){return entityData.get(BASKET);}
        void setImmersionBasket(java.util.Optional<BlockPos> value){entityData.set(BASKET,value);}
        @Override protected void customServerAiStep(){super.customServerAiStep();immersion().tick(this);}
        @Override software.bernie.geckolib.core.animation.RawAnimation movementAnimation(boolean moving){return NightHagImmersion.movement(this,moving);}
        @Override protected void announce(LivingEntity target){super.announce(target);immersion().beginWindup();}
        @Override protected void duringWindup(LivingEntity target){immersion().windup(this);}
        Hag(EntityType<? extends Monster> type,Level level){super(type,level);}
        @Override Profile profile(){return Profile.HAG;}
        @Override protected boolean toleratesGlass(){return true;}
        @Override protected void registerGoals(){
            super.registerGoals();
            targetSelector.addGoal(1,new net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal<>(
                this,Player.class,12,false,false,p->visibleForHag(p)) {
                    // mustSee=false only disables the continuation sight timeout;
                    // vanilla still applies ordinary LOS during initial acquisition.
                    // Our predicate above performs the exact glass-only ray test.
                    { targetConditions.ignoreLineOfSight(); }
                    @Override public boolean canContinueToUse() {
                        return super.canContinueToUse() && visibleForHag(getTarget());
                    }
                });
            goalSelector.addGoal(1,immersion().sitGoal(this));
        }
        private boolean visibleForHag(LivingEntity p){ return visibleForAction(p,profile().reach); }
        @Override protected void release(LivingEntity t,Vec3 direction){
            if(visibleForHag(t) && t.hurt(damageSources().indirectMagic(this,this),(float)profile().damage))
                t.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN,30));
        }
    }
    static final class Drowner extends LongNightBeast {
        private final DrownerImmersion immersion = new DrownerImmersion();
        @Override protected void registerGoals(){
            super.registerGoals();
            goalSelector.addGoal(5, DrownerImmersion.swimIdleGoal(this));
        }
        @Override protected void customServerAiStep(){
            super.customServerAiStep();
            immersion.tick(this);
        }
        @Override software.bernie.geckolib.core.animation.RawAnimation movementAnimation(boolean moving){
            return DrownerImmersion.movement(this, moving);
        }
        Drowner(EntityType<? extends Monster> type,Level level){super(type,level);}
        @Override public void die(DamageSource source) {
            if(!level().isClientSide && immersion!=null)immersion.clearFlee();
            super.die(source);
        }
        @Override public void remove(Entity.RemovalReason reason) {
            if(!level().isClientSide && immersion!=null)immersion.clearFlee();
            super.remove(reason);
        }
        @Override Profile profile(){return Profile.DROWNER;}
        @Override public MobType getMobType(){return MobType.UNDEAD;}
        @Override protected void release(LivingEntity victim,Vec3 facing){
            if(victim==null || victim.isBlocking() || !visible(victim,2.8)) return;
            if (!(level() instanceof net.minecraft.server.level.ServerLevel server)) return;
            BlockPos wet=LongNightHabitat.nearbyShallowWater(server,blockPosition());
            if (!hitNear(victim,2.8)) return;
            if (wet != null) {
                Vec3 pull=Vec3.atCenterOf(wet).subtract(victim.position()).multiply(1,0,1).normalize().scale(.38);
                victim.push(pull.x,.03,pull.z);victim.hurtMarked=true;
            }
        }
    }
    static final class Shrieker extends LongNightBeast {
        private final ShriekerImmersion immersion=new ShriekerImmersion();
        private boolean closeAfterUnansweredCall;
        @Override protected double attackStartRange() {
            return closeAfterUnansweredCall ? 2.3 : super.attackStartRange();
        }
        @Override protected void announce(LivingEntity target){super.announce(target);immersion.begin(this);}
        @Override protected void duringWindup(LivingEntity target){immersion.during(this);}
        @Override protected void customServerAiStep(){super.customServerAiStep();immersion.tick(this);}
        @Override void cue(String cue,float volume){
            if(cue.equals("alert"))ShriekerImmersion.audio(this,cue,volume);
            else if(!cue.equals("action"))super.cue(cue,volume);
        }
        Shrieker(EntityType<? extends Monster> type,Level level){super(type,level);}
        @Override Profile profile(){return Profile.SHRIEKER;}
        @Override public MobType getMobType(){return MobType.UNDEAD;}
        @Override public boolean hurt(DamageSource s,float n){if(preparing() && s.getEntity()!=null)interrupt(50);return super.hurt(s,n);}
        @Override protected void release(LivingEntity victim,Vec3 direction){
            if(!(level() instanceof net.minecraft.server.level.ServerLevel server) || !visible(victim,9))return;
            // Keep its first distant rally. If no creature actually responds,
            // close on the player after recovery instead of screaming harmlessly forever.
            closeAfterUnansweredCall = immersion.recruit(this,victim) == 0;
            hitNear(victim,2.3);
        }
    }
}
