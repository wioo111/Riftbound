package dev.riftstrata.matriarch;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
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
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class CrystalMatriarch extends Monster implements GeoEntity {
    static final int IDLE=0, PULSE=1, REFLECT=2, SWEEP=3, OPEN=4, BROKEN=5, DEAD=6;
    private static final int PULSE_TICKS=24, REFLECT_TICKS=34, SWEEP_TICKS=18, OPEN_TICKS=52;
    private static final EntityDataAccessor<Integer> ACTION=SynchedEntityData.defineId(CrystalMatriarch.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> SHELL_BROKEN=SynchedEntityData.defineId(CrystalMatriarch.class,EntityDataSerializers.BOOLEAN);
    private static final RawAnimation[] CLIPS = java.util.stream.Stream.of("idle","pulse","reflect","sweep","open","broken","death")
            .map(name -> name.equals("idle") || name.equals("open") ? RawAnimation.begin().thenLoop(name) : RawAnimation.begin().thenPlayAndHold(name))
            .toArray(RawAnimation[]::new);
    private final ServerBossEvent bar = new ServerBossEvent(getDisplayName(),BossEvent.BossBarColor.PURPLE,BossEvent.BossBarOverlay.PROGRESS);
    private final AnimatableInstanceCache animations = GeckoLibUtil.createInstanceCache(this);
    private final List<BlockPos> columns = new ArrayList<>(3);
    private BlockPos nest;
    private Vec3 beamOrigin, facet, beamEnd, sweepDirection;
    private int age, idlePause, strikes, unattended;
    private boolean summoned;
    private record Beam(Vec3 origin, Vec3 knot, Vec3 end) {}

    public CrystalMatriarch(EntityType<? extends CrystalMatriarch> type, Level level) {
        super(type,level);
        setPersistenceRequired();
        xpReward=38;
    }

    static AttributeSupplier.Builder attributes() {
        return createMonsterAttributes().add(Attributes.MAX_HEALTH,172).add(Attributes.MOVEMENT_SPEED,.17)
                .add(Attributes.ARMOR,3).add(Attributes.FOLLOW_RANGE,20)
                .add(Attributes.KNOCKBACK_RESISTANCE,.84).add(Attributes.ATTACK_DAMAGE,7);
    }

    void bindNest(BlockPos pos) {
        nest=pos.immutable();
        summoned=true;
    }

    public boolean broken() { return entityData.get(SHELL_BROKEN); }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(ACTION, IDLE);
        entityData.define(SHELL_BROKEN, false);
    }

    @Override public void startSeenByPlayer(ServerPlayer p) { super.startSeenByPlayer(p); bar.addPlayer(p); }
    @Override public void stopSeenByPlayer(ServerPlayer p) { super.stopSeenByPlayer(p); bar.removePlayer(p); }

    private void enter(int next) {
        entityData.set(ACTION,next);
        age=0;
        getNavigation().stop();
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel world) || !isAlive()) return;
        if (nest==null) nest=blockPosition();
        bar.setProgress(getHealth()/getMaxHealth());
        if (tickCount<=1 || tickCount%8==0) setTarget(world.getNearestPlayer(getX(),getY(),getZ(),20,
                e -> e instanceof Player p && valid(p)));
        Player p=getTarget() instanceof Player player && valid(player) ? player : null;
        int action=entityData.get(ACTION);
        ++age;
        if (p==null || world.getDifficulty()==Difficulty.PEACEFUL) {
            clearAttack();
            if (action==OPEN || action==BROKEN) --age;
            else if (action!=IDLE) enter(IDLE);
            idlePause=24;
            if (summoned && ++unattended>=360) discard();
            return;
        }
        unattended=0;
        if (!broken() && getHealth() <= getMaxHealth()*.48F) {
            entityData.set(SHELL_BROKEN,true);
            clearAttack();
            enter(BROKEN);
            playSound(MatriarchContent.SHATTER.get(),1.95F,.57F);
            return;
        }
        if (action==BROKEN) {
            if (age==12) world.sendParticles(ParticleTypes.ELECTRIC_SPARK,getX(),getY()+1.5,getZ(),36,1.4,1,1.4,.1);
            if (age>=28) expose();
            return;
        }
        if (action==OPEN) {
            if (age>=OPEN_TICKS) { enter(IDLE); idlePause=broken()?10:16; }
            return;
        }
        if (action==PULSE) { pulse(world); return; }
        if (action==REFLECT) { reflect(world); return; }
        if (action==SWEEP) { sweep(world); return; }
        if (idlePause>0) { --idlePause; return; }
        double distance=distanceToSqr(p);
        if (!hasLineOfSight(p)) {
            if (tickCount%16==0 && distance>18 && world.hasChunkAt(p.blockPosition())) getNavigation().moveTo(p,.8);
            return;
        }
        Vec3 to=p.position().subtract(position());
        face(to);
        if (distance<=17 && Math.abs(to.y)<=1.6 && strikes++%2==0) {
            sweepDirection=to.multiply(1,0,1).normalize();
            enter(SWEEP);
            playSound(SoundEvents.AMETHYST_BLOCK_CHIME,1.4F,.6F);
            return;
        }
        if (distance>=11 && distance<=145 && strikes++%2==0 && chooseBeam(world,p,to)) {
            enter(REFLECT);
            playSound(MatriarchContent.WARN.get(),1.9F,.61F);
            return;
        }
        chooseColumns(world,p,to);
        if (!columns.isEmpty()) {
            enter(PULSE);
            playSound(MatriarchContent.WARN.get(),1.8F,.81F);
        } else if (tickCount%12==0 && distance>9) getNavigation().moveTo(p,.82);
    }

    private boolean valid(Player p) {
        BlockPos anchor=nest!=null?nest:blockPosition();
        return p!=null && p.isAlive() && !p.isCreative() && !p.isSpectator() && canAttack(p)
                && distanceToSqr(p)<400 && anchor.closerToCenterThan(p.position(),20);
    }

    private void face(Vec3 direction) {
        if (direction.horizontalDistanceSqr()<.001) return;
        float angle=(float)(Mth.atan2(direction.z,direction.x)*180/Math.PI)-90;
        setYRot(angle);
        setYBodyRot(angle);
        setYHeadRot(angle);
    }

    private void clearAttack() {
        columns.clear();
        beamOrigin=facet=beamEnd=sweepDirection=null;
    }

    private void expose() {
        clearAttack();
        enter(OPEN);
        playSound(SoundEvents.AMETHYST_BLOCK_CHIME,1.55F,1.4F);
    }

    private BlockPos floor(ServerLevel world,Vec3 candidate) {
        BlockPos feet=BlockPos.containing(candidate);
        if (!world.hasChunkAt(feet)) return null;
        for (int off:new int[]{0,-1,1,-2,2}) {
            BlockPos q=feet.offset(0,off,0);
            if (q.getY()<=world.getMinBuildHeight() || q.getY()+2>=world.getMaxBuildHeight()) continue;
            if (world.getBlockState(q).isAir() && world.getBlockState(q.above()).isAir()
                    && world.getBlockState(q.above(2)).isAir()
                    && world.getBlockState(q.below()).isFaceSturdy(world,q.below(),Direction.UP)) return q;
        }
        return null;
    }

    private void chooseColumns(ServerLevel world,Player p,Vec3 to) {
        clearAttack();
        Vec3 side=new Vec3(-to.z,0,to.x).normalize();
        for (double dx:new double[]{0,-2,2}) {
            BlockPos q=floor(world,p.position().add(side.scale(dx)));
            if (q!=null && !columns.contains(q)) columns.add(q);
        }
    }

    private void pulse(ServerLevel world) {
        if (age%4==1 && age<PULSE_TICKS) for (BlockPos q:columns) {
            if (!q.equals(floor(world,Vec3.atBottomCenterOf(q)))) continue;
            for (int i=0;i<8;i++) {
                double a=i*Math.PI/4;
                world.sendParticles(ParticleTypes.END_ROD,q.getX()+.5+1.09*Math.cos(a),
                        q.getY()+.13,q.getZ()+.5+1.09*Math.sin(a),1,0,0,0,0);
            }
            world.sendParticles(ParticleTypes.ELECTRIC_SPARK,q.getX()+.5,q.getY()+.2+2.1*age/PULSE_TICKS,q.getZ()+.5,4,.12,.27,.12,.025);
        }
        if (age<PULSE_TICKS) return;
        for (BlockPos q:columns) {
            if (!q.equals(floor(world,Vec3.atBottomCenterOf(q)))) continue;
            world.sendParticles(ParticleTypes.END_ROD,q.getX()+.5,q.getY()+1.3,q.getZ()+.5,21,.23,1.2,.23,.08);
        }
        for (ServerPlayer player:world.players()) {
            if (!valid(player)) continue;
            for (BlockPos q:columns) {
                Vec3 impact=Vec3.atBottomCenterOf(q);
                if (q.equals(floor(world,impact)) && player.position().subtract(impact).horizontalDistanceSqr()<=1.19
                        && Math.abs(player.getY()-q.getY())<1.25
                        && clip(world,impact.add(0,.7,0),player.getEyePosition()).distanceToSqr(player.getEyePosition())<.015) {
                    player.hurt(damageSources().mobAttack(this),broken()?11:9);
                    break;
                }
            }
        }
        playSound(MatriarchContent.RELEASE.get(),2,.65F);
        expose();
    }

    private boolean chooseBeam(ServerLevel world,Player p,Vec3 to) {
        clearAttack();
        Vec3 side=new Vec3(-to.z,0,to.x).normalize();
        Vec3 center=position().add(to.scale(.54));
        for (double width:new double[]{2.5,-2.5,1.6,-1.6}) {
            BlockPos q=floor(world,center.add(side.scale(width)));
            if (q==null) continue;
            Vec3 start=position().add(0,1.6,0), node=Vec3.atBottomCenterOf(q).add(0,1.15,0);
            Vec3 aim=p.position().add(0,.95,0);
            if (start.distanceToSqr(node)>121 || aim.distanceToSqr(node)>121 || clip(world,start,node).distanceToSqr(node)>.015
                    || clip(world,node,aim).distanceToSqr(aim)>.015) continue;
            PrismMath.Point outgoing = PrismMath.outgoing(point(start),point(node),point(aim));
            if (outgoing.lengthSq()<.8) continue;
            double length = Math.min(10,node.distanceTo(aim)+2.5);
            beamOrigin=start;
            facet=node;
            beamEnd=node.add(outgoing.x()*length,outgoing.y()*length,outgoing.z()*length);
            columns.add(q);
            return true;
        }
        return false;
    }

    private void reflect(ServerLevel world) {
        Beam b=path(world);
        if (b==null) { expose(); return; }
        if (age%5==1 && age<REFLECT_TICKS) {
            trace(world,b.origin,b.knot,false);
            if (b.end!=null) trace(world,b.knot,b.end,false);
            world.sendParticles(ParticleTypes.ELECTRIC_SPARK,facet.x,facet.y,facet.z,7,.16,.62,.16,.03);
        }
        if (age<REFLECT_TICKS) return;
        trace(world,b.origin,b.knot,true);
        if (b.end!=null) trace(world,b.knot,b.end,true);
        for (ServerPlayer player:world.players()) {
            if (valid(player) && (insideBeam(world,player,b.origin,b.knot) || b.end!=null && insideBeam(world,player,b.knot,b.end))) {
                player.hurt(damageSources().mobAttack(this),broken()?13:11);
            }
        }
        playSound(MatriarchContent.RELEASE.get(),2.2F,.96F);
        expose();
    }

    private Beam path(ServerLevel world) {
        if (columns.isEmpty() || !columns.get(0).equals(floor(world,Vec3.atBottomCenterOf(columns.get(0))))) return null;
        Vec3 first=clip(world,beamOrigin,facet);
        return first.distanceToSqr(facet)>.015
                ? new Beam(beamOrigin,first,null) : new Beam(beamOrigin,facet,clip(world,facet,beamEnd));
    }

    private boolean insideBeam(ServerLevel world,Player p,Vec3 a,Vec3 b) {
        if (a.distanceToSqr(b)<.03) return false;
        Vec3 mid=p.position().add(0,p.getBbHeight()*.52,0);
        var sample=PrismMath.incidentSample(point(mid),point(a),point(b),.66);
        if (sample==null) return false;
        // Unlike a distance-only test, voxel geometry blocks tolerance across thin panes or corners.
        Vec3 incident=new Vec3(sample.x(),sample.y(),sample.z());
        return clip(world,incident,mid).distanceToSqr(mid)<1e-7;
    }
    private static PrismMath.Point point(Vec3 p) { return new PrismMath.Point(p.x,p.y,p.z); }

    private void trace(ServerLevel world,Vec3 a,Vec3 b,boolean impact) {
        int steps=Math.min(22,(int)Math.ceil(a.distanceTo(b)*(impact?2.2:1.4)));
        for (int i=1;i<=steps;i++) {
            Vec3 pos=a.lerp(b,(double)i/steps);
            world.sendParticles(impact?ParticleTypes.END_ROD:ParticleTypes.ELECTRIC_SPARK,pos.x,pos.y,pos.z,1,0,0,0,0);
        }
    }

    private Vec3 clip(ServerLevel world,Vec3 from,Vec3 to) {
        // Bounded segment less than one chunk per axis; all of its footprint columns must be loaded.
        for (double x:new double[]{from.x,to.x}) for (double z:new double[]{from.z,to.z})
            if (!world.hasChunkAt(BlockPos.containing(x,from.y,z))) return from;
        return world.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,this)).getLocation();
    }

    private void sweep(ServerLevel world) {
        if (age<SWEEP_TICKS) return;
        for (ServerPlayer player:world.players()) {
            if (!valid(player) || !hasLineOfSight(player)) continue;
            Vec3 to=player.position().subtract(position());
            if (to.horizontalDistanceSqr()<4.25*4.25 && Math.abs(to.y)<1.75
                    && to.multiply(1,0,1).normalize().dot(sweepDirection)>.47 && doHurtTarget(player)) {
                player.knockback(.72,getX()-player.getX(),getZ()-player.getZ());
            }
        }
        playSound(SoundEvents.AMETHYST_BLOCK_HIT,1.6F,.67F);
        expose();
    }

    @Override public boolean hurt(DamageSource source,float amount) {
        int action=entityData.get(ACTION);
        if (source.getEntity() instanceof Player attacker) {
            boolean melee=source.getDirectEntity()==attacker && distanceToSqr(attacker)<=4.6*4.6;
            if (action==OPEN) amount*=1.25F;
            else if (!broken()) amount*=melee?.74F:.48F;
            else if (!melee) amount*=.84F;
            if (!level().isClientSide && melee && action==IDLE && valid(attacker)) idlePause=Math.min(idlePause,6);
        }
        return super.hurt(source,amount);
    }

    @Override public void die(DamageSource source) {
        boolean alreadyDying=getPose()==Pose.DYING;
        super.die(source);
        // Forge may cancel the death. Do not switch the live boss to terminal state until death commits.
        if (!alreadyDying && getPose()==Pose.DYING) {
            clearAttack();
            enter(DEAD);
            bar.setProgress(0);
        }
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (nest!=null) tag.putLong("MatriarchNest",nest.asLong());
        tag.putBoolean("MatriarchShellBroken",broken());
        tag.putBoolean("MatriarchSummoned",summoned);
        tag.putInt("MatriarchOpen",entityData.get(ACTION)==OPEN?Math.max(0,OPEN_TICKS-age):0);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("MatriarchNest",Tag.TAG_LONG)) nest=BlockPos.of(tag.getLong("MatriarchNest"));
        entityData.set(SHELL_BROKEN,tag.getBoolean("MatriarchShellBroken"));
        summoned=tag.getBoolean("MatriarchSummoned");
        clearAttack();
        // Vanilla has already restored Health and DeathTime. Keep the death
        // pose without invoking die() again or re-running any reward logic.
        if (isDeadOrDying()) {
            enter(DEAD);
            bar.setProgress(0);
            return;
        }
        int remaining=Mth.clamp(tag.getInt("MatriarchOpen"),0,OPEN_TICKS);
        enter(remaining>0?OPEN:IDLE);
        age=remaining>0?OPEN_TICKS-remaining:0;
        idlePause=24;
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar list) {
        list.add(new AnimationController<>(this,"body",2,state -> state.setAndContinue(CLIPS[entityData.get(ACTION)])));
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return animations; }
}
