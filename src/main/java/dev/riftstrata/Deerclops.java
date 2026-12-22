package dev.riftstrata;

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

public final class Deerclops extends Monster implements GeoEntity, dev.riftstrata.Arrival.Summoned {
    private int entrance;
    @Override public void handleEntityEvent(byte event) {
        if (event == dev.riftstrata.Arrival.FLASH) dev.riftstrata.Riftstrata.ENTER_DEER.show(this);
        else if (event == dev.riftstrata.Arrival.PREPARE) dev.riftstrata.Arrival.conceal(this);
        else super.handleEntityEvent(event);
    }

    @Override public void beginArrival() { entrance=dev.riftstrata.Arrival.prepare(this); }

    enum Move {
        IDLE("idle",0,0,0,0,0), ROAR("roar",0,0,38,0,0),
        SWIPE("swipe",10,20,44,4.8,8), POUND("pound",16,32,60,6.5,12),
        BREAK("break",18,36,64,5.5,10),
        THROW("throw",12,38,58,15,11), RISE("rise",0,0,44,0,0),
        FISSURE("fissure",12,28,49,12,10), RAKE("rake",10,26,50,5.25,11);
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
    private static final EntityDataAccessor<Boolean> CRYSTAL=SynchedEntityData.defineId(Deerclops.class,EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> SHARDS=SynchedEntityData.defineId(Deerclops.class,EntityDataSerializers.INT);
    private boolean counter;
    private Move followUp=Move.IDLE;
    private Vec3 origin;
    private int standing, regrow, broken;
    private Vec3 anchor;
    public boolean crystal(){return entityData.get(CRYSTAL);}
    public int shards(){return entityData.get(SHARDS);}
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
        entityData.define(CRYSTAL,false);
        entityData.define(SHARDS,2);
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
        if (!firstDeath || !isDeadOrDying() || !(level() instanceof ServerLevel level)) return;
        if (event) DeerEncounter.SCHEDULER.finish(level,getUUID());
        if (revived) {
            if(source.getEntity() instanceof Player) spawnAtLocation(Items.ECHO_SHARD);
            return;
        }
        Deerclops body = Riftstrata.DEER.get().create(level);
        if (body == null) return;
        body.moveTo(getX(),getY(),getZ(),getYRot(),0);
        body.entityData.set(CORPSE,true);
        body.corpseUntil = level.getGameTime() + 72000;
        body.bar.setVisible(false);
        body.setNoAi(true);
        if(source.getEntity() instanceof Player player)
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("riftstrata.deer.revive"),true);
        level.addFreshEntity(body);
    }
    public boolean isCorpse() { return entityData.get(CORPSE); }
    @Override protected boolean shouldDropLoot() { return !revived && !isCorpse(); }
    /** Collection rewards share the ordinary death loot contract, including revivals. */
    public boolean allowsCraftPatternLoot() { return shouldDropLoot(); }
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
            entityData.set(CRYSTAL,true);
            getAttribute(Attributes.MAX_HEALTH).setBaseValue(330);
            bar.setColor(BossEvent.BossBarColor.PURPLE);
            opened=true;
            face(player.position());
            start(Move.RISE);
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
        // Punish trading into raised claws. Flanking and recovery retain full damage.
        Move active=move();
        if (source.getEntity() instanceof Player p && active.impact>0 && age()<active.impact
                && inside(p.position(),active)) damage*=.45f;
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
    private static final Move[] MOVES=Move.values();
    private Move move(){return MOVES[entityData.get(ACTION)];}
    private int age(){return entityData.get(AGE);}
    boolean isSwipeImpactFrame() { return move()==Move.SWIPE && age()==Move.SWIPE.impact; }
    private void start(Move m) {
        entityData.set(ACTION,m.ordinal());
        entityData.set(AGE,0);
        if(m==Move.IDLE) return;
        getNavigation().stop();
        playSound(m==Move.ROAR?SoundEvents.WARDEN_ROAR:SoundEvents.RAVAGER_AMBIENT,2,.68f);
        cooldown=switch(level().getDifficulty()){case HARD->70;case EASY->92;default->80;};
        if(enraged) cooldown-=18;
        if(revived) cooldown-=8;
        if(m==Move.FISSURE||m==Move.RAKE) {
            cooldown=Math.max(m.end+4,cooldown-16);
            standing=0;
            playSound(m==Move.FISSURE?SoundEvents.GLASS_PLACE:SoundEvents.RAVAGER_ROAR,2,.7f);
            if(getTarget() instanceof Player target)
                target.displayClientMessage(net.minecraft.network.chat.Component.translatable("riftstrata.deer."+m.clip),true);
        }
        if(m==Move.POUND||m==Move.THROW) {
            playSound(SoundEvents.POWDER_SNOW_BREAK,2,.5f);
            counter=false;
            standing=0;
            if(getTarget() instanceof Player target)
                target.displayClientMessage(net.minecraft.network.chat.Component.translatable("riftstrata.deer.move"),true);
        }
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
            boolean guard=v instanceof Player && v.isBlocking();
            if(!v.hurt(damageSources().mobAttack(this),v instanceof Player?m.damage:m.damage*2)) {
                if(guard && m==Move.SWIPE && v.getViewVector(1).dot(position().subtract(v.position()))>0) {
                    counter=true;
                    cooldown=Math.min(cooldown,28);
                    playSound(SoundEvents.RAVAGER_ROAR,2,.8f);
                }
                continue;
            }
            v.knockback(.6,getX()-v.getX(),getZ()-v.getZ());
            chill(l,v,revived||enraged);
        }
        if(revived||!canBreak(l)) return;
        int collateral=0;
        for(BlockPos b:BlockPos.betweenClosed(blockPosition().offset(-7,0,-7),blockPosition().offset(7,4,7))) {
            Vec3 c=Vec3.atCenterOf(b);
            if(!inside(c,m)||!l.hasChunkAt(b)) continue;
            var s=l.getBlockState(b);
            boolean target=m==Move.BREAK && b.equals(camp);
            boolean incidental=collateral<8 && s.is(BlockTags.LEAVES);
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
                if(adjacent.hasBlockEntity()||(dir!=Direction.DOWN && !adjacent.isAir() && !adjacent.is(net.minecraft.world.level.block.Blocks.SNOW) && !(adjacent.getBlock() instanceof net.minecraft.world.level.block.FenceBlock) && !adjacent.is(BlockTags.LEAVES) && !adjacent.isSolidRender(l,n))) safe=false;
            }
            if(safe && s.canEntityDestroy(l,b,this) && ForgeEventFactory.onEntityDestroyBlock(this,b,s)
                && l.destroyBlock(b.immutable(),true,this)) {
                if(target) {camp=null;broken++;} else collateral++;
            }
        }
    }
    private void chill(ServerLevel l,LivingEntity v,boolean hard) {
        if(DeerEncounter.warm(v)) return;
        var tag=v.getPersistentData();
        long until=tag.getLong("RiftstrataChillUntil");
        hard |= until>l.getGameTime() && until<=l.getGameTime()+110;
        tag.putLong("RiftstrataChillUntil",hard?0:l.getGameTime()+110);
        v.setTicksFrozen(hard?200:135);
        v.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,hard?34:90,hard?4:0));
    }
    // Both attacks use the same immutable landing point for warning and resolution.
    private void ground(ServerLevel l,Move m,int t) {
        double radius=m==Move.THROW?2.6:enraged?2.65:2.35;
        if(t==m.lock) playSound(SoundEvents.GLASS_HIT,2,.62f);
        if(t>m.impact) return;
        if(m==Move.THROW && t>=m.lock) {
            if(t==m.lock) {
                entityData.set(SHARDS,shards()-1);
                if(regrow==0) regrow=132;
            }
            double u=(t-m.lock)/(double)(m.impact-m.lock);
            Vec3 from=position().add(0,4,0);
            Vec3 tip=from.lerp(aim,u).add(0,9*u*(1-u),0);
            l.sendParticles(ParticleTypes.END_ROD,tip.x,tip.y,tip.z,10,.15,.25,.15,.02);
        }
        if(t%2==0) ring(l,aim,radius,t>=m.lock);
        if(t!=m.impact) return;
        playSound(SoundEvents.RAVAGER_ATTACK,2,.55f);
        l.playSound(null,BlockPos.containing(aim),SoundEvents.GLASS_BREAK,SoundSource.HOSTILE,2,.65f);
        l.sendParticles(ParticleTypes.CLOUD,aim.x,aim.y+.12,aim.z,64,.92,.25,.92,.08);
        if(m==Move.POUND) followUp=Move.FISSURE;
        if(!clear(aim.add(0,.7,0))) return;
        for(LivingEntity v:l.getEntitiesOfClass(LivingEntity.class,new AABB(aim,aim).inflate(radius,2,radius))) {
            if(v instanceof Deerclops||!v.isAlive()||v.isSpectator()||v instanceof Player p && p.isCreative()
                || Math.abs(v.getY()-aim.y)>1.65 || v.position().subtract(aim).horizontalDistance()>radius
                || !clear(v.getBoundingBox().getCenter())) continue;
            breakGuard(l,v,m);
        }
    }
    private void breakGuard(ServerLevel l,LivingEntity v,Move m) {
        if(v instanceof Player p && p.isBlocking()) {
            p.getCooldowns().addCooldown(p.getUseItem().getItem(),70);
            p.stopUsingItem();
            l.broadcastEntityEvent(p,(byte)30);
        }
        if(v.hurt(damageSources().mobAttack(this),m.damage+(enraged?2:0))) {
            chill(l,v,m!=Move.RAKE);
            v.push(0,.36,0);
            v.hurtMarked=true;
        }
    }
    private static final double HALF_WIDTH=1.55;
    private void punish(ServerLevel l,Move m,int t) {
        if(t>m.impact) return;
        if(t<=m.lock) origin=position();
        if(t==m.lock) playSound(SoundEvents.GLASS_HIT,2,1.35f);
        Vec3 forward=Vec3.directionFromRotation(0,facing);
        Vec3 side=new Vec3(-forward.z,0,forward.x);
        if(t%2==0) {
            if(m==Move.RAKE) ring(l,origin,m.reach,t>=m.lock);
            else for(int i=0;i<=24;i++) for(int sign:new int[]{-1,1}) {
                Vec3 point=origin.add(forward.scale(i*.5)).add(side.scale(sign*HALF_WIDTH));
                l.sendParticles(t<m.lock?ParticleTypes.SNOWFLAKE:ParticleTypes.FLAME,
                    point.x,point.y+.18,point.z,1,0,0,0,0);
            }
        }
        if(t!=m.impact) return;
        followUp=m==Move.FISSURE?Move.RAKE:Move.IDLE;
        playSound(m==Move.RAKE?SoundEvents.PLAYER_ATTACK_SWEEP:SoundEvents.GLASS_BREAK,2,.5f);
        for(int i=0;i<36;i++) {
            double angle=i*Math.PI/18;
            Vec3 point=origin.add(m==Move.RAKE?new Vec3(Math.cos(angle),0,Math.sin(angle)).scale(m.reach)
                :forward.scale(m.reach*i/35));
            l.sendParticles(ParticleTypes.CLOUD,point.x,point.y+.4,point.z,4,.2,.4,.2,.04);
        }
        for(LivingEntity v:l.getEntitiesOfClass(LivingEntity.class,new AABB(origin,origin).inflate(m.reach+1,3,m.reach+1))) {
            if(v instanceof Deerclops||!v.isAlive()||v.isSpectator()||v instanceof Player p && p.isCreative()) continue;
            Vec3 offset=v.position().subtract(origin);
            if(Math.abs(offset.y)>1.65) continue;
            if(m==Move.RAKE ? offset.horizontalDistance()>m.reach :
                offset.dot(forward)<0 || offset.dot(forward)>m.reach || Math.abs(offset.dot(side))>HALF_WIDTH) continue;
            if(clear(v.getBoundingBox().getCenter())) breakGuard(l,v,m);
        }
    }
    private void ring(ServerLevel l,Vec3 center,double r,boolean locked) {
        for(int i=0;i<28;i++){
            double a=i*Math.PI/14;
            l.sendParticles(locked?ParticleTypes.FLAME:ParticleTypes.SNOWFLAKE,
                center.x+r*Math.cos(a),center.y+.14,center.z+r*Math.sin(a),1,.01,.02,.01,0);
        }
    }
    private void signal(ServerLevel l,Move m,int t) {
        if(m==Move.FISSURE||m==Move.RAKE) {punish(l,m,t);return;}
        if(m==Move.POUND||m==Move.THROW) {ground(l,m,t);return;}
        if(t==m.lock) {
            if(m==Move.SWIPE) playSound(SoundEvents.IRON_TRAPDOOR_CLOSE,1.1f,1.28f);
            else playSound(SoundEvents.GLASS_HIT,2,.7f);
        }
        if(t==m.impact) {
            impact(l,m);
            if(m==Move.SWIPE) {
                Vec3 arc=position().add(Vec3.directionFromRotation(0,facing).scale(2.9)).add(0,1.12,0);
                if(LoadedSwipeSight.visible(l,this,position().add(0,1.45,0),arc))
                    l.sendParticles(ParticleTypes.SWEEP_ATTACK,arc.x,arc.y,arc.z,1,0,0,0,0);
            }
        }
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
        if (entrance!=0) {
            entrance=dev.riftstrata.Riftstrata.ENTER_DEER.advance(this,entrance);
            return;
        }
        ServerLevel l=(ServerLevel)level();
        bar.setProgress(getHealth()/getMaxHealth());
        if(event&&!DeerEncounter.SCHEDULER.owns(l,getUUID())) {discard();return;}
        LivingEntity p=anger>0&&attacker!=null?l.getPlayerByUUID(attacker):null;
        if(p==null||!p.isAlive()||p.isSpectator()||distanceToSqr(p)>3600) p=getTarget();
        if(p==null && event) p=l.getNearestPlayer(getX(),getY(),getZ(),54,true);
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
        if(anchor==null||anchor.distanceToSqr(p.position())>2.25) {
            anchor=p.position();
            standing=0;
        } else if(standing<100) standing++;
        if(revived && regrow>0 && --regrow==0) {
            entityData.set(SHARDS,Math.min(2,shards()+1));
            if(shards()<2) regrow=132;
        }
        if(tickCount%20==0 && p instanceof Player player && distanceToSqr(p)<625
            && l.canSeeSky(p.blockPosition())) {
            l.sendParticles(ParticleTypes.SNOWFLAKE,p.getX(),p.getY()+5,p.getZ(),50,5,2,5,.03);
            if(!DeerEncounter.warm(player) && player.getTicksFrozen()<38)
                player.setTicksFrozen(Math.min(38,player.getTicksFrozen()+24));
        }
        if(revived && tickCount%10==0 && move()!=Move.RISE) {
            ring(l,position(),4,false);
            if(distanceToSqr(p)<=16&&hasLineOfSight(p)&&!DeerEncounter.warm(p)) {
                p.setTicksFrozen(Math.min(200,p.getTicksFrozen()+32));
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,15,1));
                if(tickCount%40==0)p.hurt(damageSources().freeze(),2);
            }
        }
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
            if(m.impact>0) {
                if(t<=m.lock) {
                    if(m!=Move.BREAK) {
                        Vec3 delta=p.position().subtract(position());
                        aim=delta.horizontalDistance()<=m.reach?p.position():position().add(delta.normalize().scale(m.reach));
                    }
                    face(aim);
                }
                signal(l,m,t);
            }
            orient();
            if(t>=m.end) start(Move.IDLE);
            return;
        }
        if(camp!=null && (!l.hasChunkAt(camp)||!l.getBlockState(camp).is(DeerEncounter.BREAKABLE)
                ||!camp.closerToCenterThan(position(),55))) camp=null;
        if(!revived && camp==null && anger==0 && broken<5 && tickCount%100==0)
            camp=DeerEncounter.findStructure(l,blockPosition());
        boolean raid=!revived&&camp!=null&&anger==0&&p instanceof Player&&distanceToSqr(p)>16&&canBreak(l);
        aim=raid?Vec3.atCenterOf(camp):p.position();
        face(aim);
        double r=aim.subtract(position()).horizontalDistance();
        Move choice=raid?Move.BREAK:revived&&shards()>0&&r>=6?Move.THROW:
            followUp==Move.FISSURE?Move.FISSURE:
            followUp==Move.RAKE&&r<=5?Move.RAKE:
            counter||standing>=56||r>4.4?Move.POUND:Move.SWIPE;
        if(r<=choice.reach-.25 && Math.abs(aim.y-getY())<3 &&
            (raid||clear(p.getBoundingBox().getCenter()))) {
            getNavigation().stop();
            orient();
            if(cooldown==0) {
                if(choice==Move.POUND) anchor=p.position();
                if(choice==Move.FISSURE||choice==Move.RAKE) followUp=Move.IDLE;
                start(choice);
            }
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
        n.putBoolean("Counter",counter);
        n.putString("FollowUp",followUp.clip);
        n.putInt("Broken",broken);
        n.putInt("Shards",shards());
        n.putInt("Regrow",regrow);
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
        counter=n.getBoolean("Counter");
        followUp=switch(n.getString("FollowUp")) {
            case "fissure" -> Move.FISSURE;
            case "rake" -> Move.RAKE;
            default -> Move.IDLE;
        };
        broken=n.getInt("Broken");
        entityData.set(SHARDS,n.contains("Shards")?Mth.clamp(n.getInt("Shards"),0,2):2);
        regrow=n.getInt("Regrow");
        cooldown=Math.max(30,n.getInt("Recovery"));
        anger=n.getInt("Anger");
        enraged=n.getBoolean("Enraged");
        revived=n.getBoolean("Revived");
        entityData.set(CRYSTAL,revived);
        if(revived) bar.setColor(BossEvent.BossBarColor.PURPLE);
        entityData.set(CORPSE,n.getBoolean("Corpse"));
        corpseUntil=n.getLong("CorpseUntil");
        bar.setVisible(!isCorpse());
        if(enraged) bar.setColor(BossEvent.BossBarColor.RED);
        attacker=n.hasUUID("Lure")?n.getUUID("Lure"):null;
        camp=n.contains("Camp")?BlockPos.of(n.getLong("Camp")):null;
    }
    private static RawAnimation loop(String s){return RawAnimation.begin().thenLoop(s);}
    private static final RawAnimation IDLE=loop("idle"), WALK=loop("walk"), TURN=loop("turn"),
        CORPSE_CLIP=loop("corpse"), DIE=RawAnimation.begin().thenPlayAndHold("death"), HURT=RawAnimation.begin().thenPlayAndHold("hurt");
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar c) {
        c.add(new AnimationController<Deerclops>(this,"body",0,s->s.setAndContinue(
            isCorpse()?CORPSE_CLIP:isDeadOrDying()?DIE:move()!=Move.IDLE?move().animation:hurtTime>0?HURT:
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
        c.add(dev.riftstrata.Riftstrata.ENTER_DEER.controller(this));
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache(){return cache;}
}
