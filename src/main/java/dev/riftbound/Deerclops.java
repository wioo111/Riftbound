package dev.riftbound;

import java.util.UUID;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.ForgeEventFactory;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class Deerclops extends Monster implements GeoEntity {
    enum Move {
        IDLE("idle",0,0,0,0,0), ROAR("roar",0,0,38,0,0),
        SWIPE("swipe",10,20,44,4.8,8), POUND("pound",16,32,60,6.5,12),
        BREAK("break",18,36,64,5.5,10);
        final String clip;
        final int lock,impact,end,damage;
        final double reach;
        final RawAnimation animation;
        Move(String clip,int lock,int impact,int end,double reach,int damage) {
            this.clip=clip; this.lock=lock; this.impact=impact; this.end=end;
            this.reach=reach; this.damage=damage;
            animation=RawAnimation.begin().thenPlayAndHold(clip);
        }
    }
    private static final EntityDataAccessor<Integer> ACTION=SynchedEntityData.defineId(Deerclops.class,EntityDataSerializers.INT),
        AGE=SynchedEntityData.defineId(Deerclops.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> CORPSE=SynchedEntityData.defineId(Deerclops.class,EntityDataSerializers.BOOLEAN);
    private final AnimatableInstanceCache cache=GeckoLibUtil.createInstanceCache(this);
    private final ServerBossEvent bar=new ServerBossEvent(getDisplayName(),BossEvent.BossBarColor.WHITE,BossEvent.BossBarOverlay.PROGRESS);
    private BlockPos camp;
    private boolean event,opened,enraged,revived;
    private long corpseUntil;
    private int cooldown,absent,anger,stalled;
    private float facing;
    private UUID attacker;
    private Vec3 aim;
    public Deerclops(EntityType<? extends Deerclops> type,Level l) {
        super(type,l);
        setPersistenceRequired();
        setMaxUpStep(1.2f);
        xpReward=55;
    }
    static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH,220)
            .add(Attributes.MOVEMENT_SPEED,.235).add(Attributes.FOLLOW_RANGE,56)
            .add(Attributes.ARMOR,4).add(Attributes.KNOCKBACK_RESISTANCE,1);
    }
    @Override protected void registerGoals(){
        goalSelector.addGoal(0,new FloatGoal(this));
        targetSelector.addGoal(1,new HurtByTargetGoal(this));
        targetSelector.addGoal(2,new NearestAttackableTargetGoal<>(this,Player.class,false));
    }
    @Override protected void defineSynchedData(){
        super.defineSynchedData();
        entityData.define(ACTION,0);
        entityData.define(AGE,0);
        entityData.define(CORPSE,false);
    }
    void arrive(BlockPos target) { event=true; camp=target; }
    @Override public void startSeenByPlayer(ServerPlayer p){super.startSeenByPlayer(p);bar.addPlayer(p);}
    @Override public void stopSeenByPlayer(ServerPlayer p){super.stopSeenByPlayer(p);bar.removePlayer(p);}
    @Override public boolean canChangeDimensions() { return !event && !isCorpse() && super.canChangeDimensions(); }
    @Override public void remove(RemovalReason reason) {
        if (event && reason.shouldDestroy() && level() instanceof ServerLevel level)
            DeerEncounter.SCHEDULER.finish(level,getUUID());
        super.remove(reason);
    }
    @Override public void die(DamageSource source) {
        boolean firstDeath = !dead;
        super.die(source);
        if (!firstDeath || !dead || !(level() instanceof ServerLevel level)) return;
        if (event) DeerEncounter.SCHEDULER.finish(level,getUUID());
        if (revived) return;
        Deerclops body = Riftbound.DEER.get().create(level);
        if (body == null) return;
        body.moveTo(getX(),getY(),getZ(),getYRot(),0);
        body.entityData.set(CORPSE,true);
        body.corpseUntil = level.getGameTime() + 72000;
        body.bar.setVisible(false);
        body.setNoAi(true);
        level.addFreshEntity(body);
    }
    boolean isCorpse() { return entityData.get(CORPSE); }
    @Override protected boolean shouldDropLoot() { return !revived && !isCorpse(); }
    @Override public boolean shouldDropExperience() { return !revived && !isCorpse(); }
    @Override public void tick() {
        super.tick();
        if (!level().isClientSide && isCorpse() && level().getGameTime() >= corpseUntil) discard();
    }
    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        var crystal = player.getItemInHand(hand);
        if (!isCorpse() || !crystal.is(Items.AMETHYST_SHARD)) return super.mobInteract(player,hand);
        if (level().getDifficulty()==Difficulty.PEACEFUL) return InteractionResult.FAIL;
        if (level() instanceof ServerLevel level) {
            if (!level.getEntitiesOfClass(Deerclops.class,getBoundingBox().inflate(80),
                    deer -> deer.isAlive() && !deer.isCorpse()).isEmpty()) return InteractionResult.FAIL;
            if (!player.getAbilities().instabuild) crystal.shrink(1);
            entityData.set(CORPSE,false);
            revived = true;
            setNoAi(false);
            setHealth(getMaxHealth());
            bar.setVisible(true);
            setTarget(player);
            playSound(SoundEvents.AMETHYST_BLOCK_CHIME,2,.65f);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
    @Override public boolean hurt(DamageSource source,float damage) {
        if (isCorpse()) return false;
        boolean hit=super.hurt(source,damage);
        if(hit && source.getEntity() instanceof Player p) {
            anger=240;
            attacker=p.getUUID();
            if(move()==Move.BREAK && age()<Move.BREAK.lock) {
                start(Move.IDLE);
                cooldown=10;
            }
        }
        return hit;
    }
    private Move move(){return Move.values()[entityData.get(ACTION)];}
    private int age(){return entityData.get(AGE);}
    private void start(Move m) {
        entityData.set(ACTION,m.ordinal());
        entityData.set(AGE,0);
        if(m==Move.IDLE) return;
        getNavigation().stop();
        playSound(m==Move.ROAR?SoundEvents.WARDEN_ROAR:SoundEvents.RAVAGER_AMBIENT,2,.68f);
        cooldown=switch(level().getDifficulty()){case HARD->70;case EASY->92;default->80;};
        if(enraged) cooldown-=18;
        if(m==Move.ROAR && getTarget() instanceof Player p && distanceToSqr(p)<256)
            p.addEffect(new MobEffectInstance(MobEffects.DARKNESS,55,0,false,false));
    }
    private void face(Vec3 goal) {
        facing=(float)Math.toDegrees(Math.atan2(getX()-goal.x,goal.z-getZ()));
    }
    private void orient(){setYRot(facing);setYBodyRot(facing);setYHeadRot(facing);}
    private boolean clear(Vec3 v) {
        return level().clip(new ClipContext(position().add(0,1.45,0),v,
            ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,this)).getType()==HitResult.Type.MISS;
    }
    private boolean canBreak(ServerLevel l) {
        return l.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)
            && ForgeEventFactory.getMobGriefingEvent(l,this);
    }
    private boolean inside(Vec3 p,Move m) {
        Vec3 delta=p.subtract(position());
        double r=delta.horizontalDistance();
        return Math.abs(delta.y)<3.4 && r<=m.reach &&
            delta.dot(Vec3.directionFromRotation(0,facing))>=r*(m==Move.SWIPE?.32:.78);
    }
    private void impact(ServerLevel l,Move m) {
        playSound(SoundEvents.RAVAGER_ATTACK,2,.56f);
        playSound(SoundEvents.GLASS_BREAK,2,.55f);
        for(LivingEntity v:l.getEntitiesOfClass(LivingEntity.class,getBoundingBox().inflate(m.reach,3,m.reach))) {
            if(v==this||!v.isAlive()||v.isSpectator()||v instanceof Deerclops||!inside(v.position(),m)
                ||!clear(v.getBoundingBox().getCenter())) continue;
            if(!v.hurt(damageSources().mobAttack(this),v instanceof Player?m.damage:m.damage*2)) continue;
            v.knockback(.6,getX()-v.getX(),getZ()-v.getZ());
            if(!DeerEncounter.warm(v))
                v.setTicksFrozen(Math.max(v.getTicksFrozen(),enraged?200:150));
        }
        if(!canBreak(l)) return;
        int collateral=0;
        for(BlockPos b:BlockPos.betweenClosed(blockPosition().offset(-7,0,-7),blockPosition().offset(7,4,7))) {
            Vec3 c=Vec3.atCenterOf(b);
            if(!inside(c,m)||!l.hasChunkAt(b)) continue;
            var s=l.getBlockState(b);
            boolean target=m==Move.BREAK && b.equals(camp);
            boolean incidental=collateral<8 && (s.is(BlockTags.LOGS)||s.is(BlockTags.LEAVES));
            if ((!target&&!incidental) || !s.is(DeerEncounter.BREAKABLE) || s.hasBlockEntity()
                    || !s.getFluidState().isEmpty() || s.getDestroySpeed(l,b)<0) continue;
            var ray=l.clip(new ClipContext(position().add(0,1.45,0),c,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,this));
            if(ray.getType()!=HitResult.Type.MISS&&!ray.getBlockPos().equals(b)) continue;
            // Avoid dislodging attached blocks or equipment.
            boolean safe=true;
            for(Direction dir:Direction.values()) {
                BlockPos n=b.relative(dir);
                if(!l.hasChunkAt(n)) {safe=false;break;}
                var adjacent=l.getBlockState(n);
                if(adjacent.hasBlockEntity()||(dir!=Direction.DOWN && !adjacent.isAir() && !(adjacent.getBlock() instanceof net.minecraft.world.level.block.FenceBlock) && !adjacent.is(BlockTags.LEAVES) && !adjacent.isSolidRender(l,n))) safe=false;
            }
            if(safe && s.canEntityDestroy(l,b,this) && ForgeEventFactory.onEntityDestroyBlock(this,b,s)
                && l.destroyBlock(b.immutable(),true,this)) {
                if(target) camp=null; else collateral++;
            }
        }
    }
    private void signal(ServerLevel l,Move m,int t) {
        if(t==m.lock) playSound(SoundEvents.GLASS_HIT,2,.7f);
        if(t==m.impact) impact(l,m);
        if(t>m.impact||t%2!=0) return;
        double half=Math.toDegrees(Math.acos(m==Move.SWIPE?.32:.78));
        for(int i=-12;i<=12;i++) {
            Vec3 dir=Vec3.directionFromRotation(0,(float)(facing+i*half/12));
            for(double r=1;r<=m.reach+.01;r+=1) {
                if(Math.abs(i)<12 && r+1<=m.reach && t!=m.impact) continue;
                Vec3 p=position().add(dir.scale(r+1>m.reach?m.reach:r));
                l.sendParticles(t<m.lock?ParticleTypes.SNOWFLAKE:t<m.impact?ParticleTypes.FLAME:ParticleTypes.CLOUD,
                    p.x,p.y+.17,p.z,t==m.impact?3:1,.03,.08,.03,.01);
            }
        }
    }
    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel l=(ServerLevel)level();
        bar.setProgress(getHealth()/getMaxHealth());
        if(event&&!DeerEncounter.SCHEDULER.owns(l,getUUID())) {discard();return;}
        LivingEntity p=anger>0&&attacker!=null?l.getPlayerByUUID(attacker):null;
        if(p==null||!p.isAlive()||p.isSpectator()||distanceToSqr(p)>3600) p=getTarget();
        if(p!=null&&(p instanceof Player player&&player.isCreative()||p.isSpectator()||!p.isAlive())) p=null;
        if(anger>0) anger--;
        if(cooldown>0) cooldown--;
        if(p==null) {
            getNavigation().stop();
            start(Move.IDLE);
            if(event && ++absent>600) {DeerEncounter.SCHEDULER.finish(l,getUUID());discard();}
            return;
        }
        absent=0;
        if(!opened) {
            opened=true;
            face(p.position());
            start(Move.ROAR);
        }
        Move m=move();
        if(m==Move.IDLE && !enraged && getHealth()<=getMaxHealth()*.30f) {
            enraged=true;
            bar.setColor(BossEvent.BossBarColor.RED);
            face(p.position());
            start(Move.ROAR);
            m=move();
        }
        if(m!=Move.IDLE) {
            int t=age()+1;
            entityData.set(AGE,t);
            if(m!=Move.ROAR) {
                if(t<=m.lock) face(m==Move.BREAK?aim:p.position());
                signal(l,m,t);
            }
            orient();
            if(t>=m.end) start(Move.IDLE);
            return;
        }
        if(camp!=null && (!l.hasChunkAt(camp)||!l.getBlockState(camp).is(DeerEncounter.BREAKABLE)
                ||!camp.closerToCenterThan(position(),55))) camp=null;
        boolean raid=camp!=null&&anger==0&&p instanceof Player&&distanceToSqr(p)>16&&canBreak(l);
        aim=raid?Vec3.atCenterOf(camp):p.position();
        face(aim);
        double r=aim.subtract(position()).horizontalDistance();
        Move choice=raid?Move.BREAK:r<=4.4?Move.SWIPE:Move.POUND;
        if(r<=choice.reach-.25 && Math.abs(aim.y-getY())<3 &&
            (raid||clear(p.getBoundingBox().getCenter()))) {
            getNavigation().stop();
            orient();
            if(cooldown==0) start(choice);
        } else if(tickCount%12==0) {
            boolean path=getNavigation().moveTo(aim.x,aim.y,aim.z,enraged?1.25:1.0);
            if(!path || getNavigation().isDone()) {
                if(++stalled>=5) {camp=null;anger=120;stalled=0;}
            } else stalled=0;
        }
    }
    @Override public void addAdditionalSaveData(CompoundTag n) {
        super.addAdditionalSaveData(n);
        n.putString("DeerMove",move().clip);
        n.putInt("DeerTick",age());
        n.putBoolean("WinterEvent",event);
        n.putBoolean("Roared",opened);
        n.putInt("Recovery",cooldown);
        n.putInt("Anger",anger);
        n.putBoolean("Enraged",enraged);
        n.putBoolean("Revived",revived);
        n.putBoolean("Corpse",isCorpse());
        n.putLong("CorpseUntil",corpseUntil);
        if(attacker!=null)n.putUUID("Lure",attacker);
        if(camp!=null)n.putLong("Camp",camp.asLong());
    }
    @Override public void readAdditionalSaveData(CompoundTag n) {
        super.readAdditionalSaveData(n);
        event=n.getBoolean("WinterEvent");
        opened=n.getBoolean("Roared");
        cooldown=Math.max(30,n.getInt("Recovery"));
        anger=n.getInt("Anger");
        enraged=n.getBoolean("Enraged");
        revived=n.getBoolean("Revived");
        entityData.set(CORPSE,n.getBoolean("Corpse"));
        corpseUntil=n.getLong("CorpseUntil");
        bar.setVisible(!isCorpse());
        if(enraged) bar.setColor(BossEvent.BossBarColor.RED);
        attacker=n.hasUUID("Lure")?n.getUUID("Lure"):null;
        camp=n.contains("Camp")?BlockPos.of(n.getLong("Camp")):null;
    }
    private static RawAnimation loop(String s){return RawAnimation.begin().thenLoop(s);}
    private static final RawAnimation IDLE=loop("idle"), WALK=loop("walk"), TURN=loop("turn"),
        DIE=RawAnimation.begin().thenPlayAndHold("death"), HURT=RawAnimation.begin().thenPlayAndHold("hurt");
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar c) {
        c.add(new AnimationController<Deerclops>(this,"body",0,s->s.setAndContinue(
            isCorpse()||isDeadOrDying()?DIE:move()!=Move.IDLE?move().animation:hurtTime>0?HURT:
            Math.abs(Mth.wrapDegrees(yBodyRot-yBodyRotO))>8?TURN:s.isMoving()?WALK:IDLE)) {
            @Override protected double adjustTick(double tick) {
                double normal=super.adjustTick(tick);
                return getAnimationState()==State.RUNNING&&!isDeadOrDying()&&move()!=Move.IDLE
                    ?age()+tick-Math.floor(tick):normal;
            }
        });
        for(String name:new String[]{"blink","breathe","watch"}) {
            RawAnimation clip=loop(name);
            c.add(new AnimationController<Deerclops>(this,name,1,s->isCorpse()||isDeadOrDying()
                ?software.bernie.geckolib.core.object.PlayState.STOP:s.setAndContinue(clip)));
        }
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache(){return cache;}
}
