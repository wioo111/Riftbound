package dev.riftstrata.world.wildlife;

import java.util.EnumSet;
import dev.riftstrata.world.stealth.SoundMemory;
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
        WENDIGO("wendigo", 26,.29,6,17, 24,36, 9),
        WRAITH("wraith", 18,.24,4,15, 22,30, 4),
        COFFIN("coffin_revenant", 25,.22,5,11, 16,28, 2.7),
        WOLF("werewolf", 27,.29,6,15, 17,34, 6),
        MIMIC("mimic", 17,.25,4,13, 22,34, 4.5),
        HAG("night_hag", 19,.22,4,14, 28,38, 7),
        DROWNER("drowner", 20,.23,4,13, 18,42, 3.0),
        SHRIEKER("shriek_wraith", 17,.23,3,14, 30,65, 8);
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
            } else if (visibleForAction(target,profile().reach)) {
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
        Charger(EntityType<? extends Monster> type, Level level){super(type,level);}
        abstract int travelTicks();
        abstract double velocity();
        @Override protected boolean continuousSight(){return false;}
        @Override protected void release(LivingEntity target,Vec3 facing){
            victim=target; direction=facing; active=travelTicks();
            setDeltaMovement(facing.scale(velocity()).add(0,this instanceof Werewolf?.25:.03,0));
            hasImpulse=true;
        }
        @Override protected void whileRecovering(){
            if(active<=0)return;
            if(horizontalCollision){brake(true);return;}
            if(!isAlive() || victim==null || !victim.isAlive()
                    || !((LongNightBeast)this).canPursue(victim) || --active<=0){brake(false);return;}
            // hitNear triggers the attack clip on a real hit; a normal stop must not replace it.
            if(hitNear(victim,1.75)){brake(false);return;}
            setDeltaMovement(direction.x*velocity(),getDeltaMovement().y,direction.z*velocity());
        }
        private void brake(boolean wallImpact){
            active=0; victim=null;
            setDeltaMovement(0,getDeltaMovement().y,0);
            if(wallImpact) triggerAnim("body","hurt");
        }
    }
    static final class Wendigo extends Charger {
        Wendigo(EntityType<? extends Monster> type,Level level){super(type,level);}
        @Override Profile profile(){return Profile.WENDIGO;}
        @Override int travelTicks(){return 11;}
        @Override double velocity(){return .73;}
    }
    static final class Werewolf extends Charger {
        Werewolf(EntityType<? extends Monster> type,Level level){super(type,level);}
        @Override Profile profile(){return Profile.WOLF;}
        @Override int travelTicks(){return 8;}
        @Override double velocity(){return .60;}
    }
    static final class Wraith extends LongNightBeast {
        private Vec3 fleeFrom;
        private int fleeTicks;
        Wraith(EntityType<? extends Monster> type,Level level){super(type,level);}
        @Override Profile profile(){return Profile.WRAITH;}
        @Override public MobType getMobType(){return MobType.UNDEAD;}
        @Override protected void announce(LivingEntity t){
            setInvisible(false); super.announce(t);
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
                setInvisible(target!=null && !preparing() && !recovering() && distanceToSqr(target)>20);
            }
        }
    }
    static final class Coffin extends LongNightBeast {
        Coffin(EntityType<? extends Monster> type,Level level){super(type,level);}
        @Override Profile profile(){return Profile.COFFIN;}
        @Override public MobType getMobType(){return MobType.UNDEAD;}
        @Override public boolean hurt(DamageSource source,float value){
            boolean axe=source.getDirectEntity() instanceof LivingEntity h && h.getMainHandItem().is(ItemTags.AXES);
            if(axe || isOnFire() || source.is(net.minecraft.tags.DamageTypeTags.IS_FIRE)) {interrupt(44);triggerAnim("body","hurt");}
            else if(!recovering() && !preparing() && source.getSourcePosition()!=null){
                Vec3 relative=source.getSourcePosition().subtract(position()).multiply(1,0,1).normalize();
                if(Vec3.directionFromRotation(0,yBodyRot).dot(relative)>.45){cue("action",.6f);return false;}
            }
            return super.hurt(source,value);
        }
    }
    static final class Mimic extends LongNightBeast {
        Mimic(EntityType<? extends Monster> type,Level level){super(type,level);}
        @Override Profile profile(){return Profile.MIMIC;}
        @Override protected void customServerAiStep(){
            super.customServerAiStep();
            if(tickCount%89==0 && !preparing() && !recovering()
                    && level().getNearestPlayer(this,11)!=null)
                playSound(random.nextBoolean()?SoundEvents.WOODEN_DOOR_OPEN:SoundEvents.WOOD_STEP,.64f,.96f);
        }
        @Override public boolean hurt(DamageSource s,float n){if(preparing())interrupt(31);return super.hurt(s,n);}
    }
    static final class Hag extends LongNightBeast {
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
        }
        private boolean visibleForHag(LivingEntity p){ return visibleForAction(p,profile().reach); }
        @Override protected void release(LivingEntity t,Vec3 direction){
            if(visibleForHag(t) && t.hurt(damageSources().indirectMagic(this,this),4f))
                t.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN,30));
        }
    }
    static final class Drowner extends LongNightBeast {
        Drowner(EntityType<? extends Monster> type,Level level){super(type,level);}
        @Override Profile profile(){return Profile.DROWNER;}
        @Override public MobType getMobType(){return MobType.UNDEAD;}
        @Override protected void release(LivingEntity victim,Vec3 facing){
            if(victim==null || victim.isBlocking() || !visible(victim,2.8)) return;
            if (!(level() instanceof net.minecraft.server.level.ServerLevel server)) return;
            BlockPos wet=LongNightHabitat.nearbyShallowWater(server,blockPosition());
            if(wet==null)return;
            Vec3 pull=Vec3.atCenterOf(wet).subtract(victim.position()).multiply(1,0,1).normalize().scale(.38);
            if(hitNear(victim,2.8)){victim.push(pull.x,.03,pull.z);victim.hurtMarked=true;}
        }
    }
    static final class Shrieker extends LongNightBeast {
        Shrieker(EntityType<? extends Monster> type,Level level){super(type,level);}
        @Override Profile profile(){return Profile.SHRIEKER;}
        @Override public MobType getMobType(){return MobType.UNDEAD;}
        @Override public boolean hurt(DamageSource s,float n){if(preparing() && s.getEntity()!=null)interrupt(50);return super.hurt(s,n);}
        @Override protected void release(LivingEntity victim,Vec3 direction){
            if(!(level() instanceof net.minecraft.server.level.ServerLevel server) || !visible(victim,9))return;
            int called=0;
            for(var mob:server.getEntitiesOfClass(Monster.class,getBoundingBox().inflate(10),
                    m->m!=this && !(m instanceof Shrieker) && m.isAlive() && m.getTarget()==null
                        && m.hasLineOfSight(victim) && distanceToSqr(m)<100 && ordinary(m))){
                if(SoundMemory.occludedByWool(server,getEyePosition(),mob.getEyePosition()))continue;
                mob.setTarget(victim);
                if(++called==3)break;
            }
            hitNear(victim,2.3);
        }
        private boolean ordinary(Monster mob){
            var key=net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getKey(mob.getType());
            return mob instanceof WildMonster || key!=null && "minecraft".equals(key.getNamespace())
                    && mob.getType()!=EntityType.WITHER && mob.getType()!=EntityType.ELDER_GUARDIAN;
        }
    }
}
