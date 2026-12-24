package dev.riftstrata.world.wildlife;

import java.util.EnumSet;
import dev.riftstrata.world.ancient.CopperSentinel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.function.BiConsumer;
import dev.riftstrata.world.stealth.InvestigateSoundGoal;
import dev.riftstrata.world.stealth.SoundMemory;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.DynamicGameEventListener;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.core.animation.RawAnimation;

public final class IronMaskPrisoner extends WildMonster {
    private static final EntityDataAccessor<Boolean> BANGING=SynchedEntityData.defineId(IronMaskPrisoner.class,EntityDataSerializers.BOOLEAN);
    private static final RawAnimation BANG=RawAnimation.begin().thenPlayAndHold("mask_bang");
    private static final RawAnimation HIDE=RawAnimation.begin().thenLoop("hide");
    private static final EntityDataAccessor<Boolean> RETREAT=SynchedEntityData.defineId(IronMaskPrisoner.class,EntityDataSerializers.BOOLEAN);
    private long guardUntil, warningStarted=-1, heardUntil, nextRetreat, previousStep=Long.MIN_VALUE, nextDrag;
    private int warnedTarget=-1;
    private Vec3 heardSource;
    private BoundingBox prison;
    private BlockPos prisonHome;

    @Override protected void defineSynchedData(){
        super.defineSynchedData();entityData.define(BANGING,false);entityData.define(RETREAT,false);
    }
    @Override RawAnimation movementAnimation(boolean moving){
        return entityData.get(BANGING)?BANG:entityData.get(RETREAT)&&!moving?HIDE:super.movementAnimation(moving);
    }
    private void stopWarning(){warningStarted=-1;entityData.set(BANGING,false);}
    /** Only the ordinary target's first approach is telegraphed; native attack damage and shield rules remain. */
    private final class BoundMelee extends net.minecraft.world.entity.ai.goal.MeleeAttackGoal {
        BoundMelee(){super(IronMaskPrisoner.this,1,false);}
        @Override public boolean canUse(){
            LivingEntity target=getTarget();
            if(target!=null&&target.isAlive()&&hasLineOfSight(target)&&target.getId()!=warnedTarget){
                warnedTarget=target.getId();warningStarted=level().getGameTime();entityData.set(BANGING,true);
                getNavigation().stop();return false;
            }
            return warningStarted<0&&super.canUse();
        }
        @Override public boolean canContinueToUse(){return warningStarted<0&&super.canContinueToUse();}
        @Override public void tick(){
            LivingEntity target=getTarget();
            if(target!=null&&target.getId()!=warnedTarget&&target.isAlive()&&hasLineOfSight(target)){
                warnedTarget=target.getId();warningStarted=level().getGameTime();entityData.set(BANGING,true);
                getNavigation().stop();return;
            }
            if(warningStarted<0)super.tick();
        }
    }
    private static BoundingBox realPrison(ServerLevel server,BlockPos feet){
        var chunks=server.getChunkSource();var local=chunks.getChunkNow(feet.getX()>>4,feet.getZ()>>4);
        if(local==null || !Level.OVERWORLD.equals(server.dimension()))return null;
        var structure=server.registryAccess().registryOrThrow(Registries.STRUCTURE)
                .get(new ResourceLocation("riftstrata","expansion_prison"));
        if(structure==null)return null;
        BoundingBox found=piece(local.getStartForStructure(structure),feet);
        if(found!=null)return found;
        var refs=local.getReferencesForStructure(structure);
        if(refs.size()>8)return null;
        for(var it=refs.iterator();it.hasNext();){
            long ref=it.nextLong();
            if(ref==local.getPos().toLong())continue;
            var root=chunks.getChunkNow(ChunkPos.getX(ref),ChunkPos.getZ(ref));
            if(root==null)continue;
            found=piece(root.getStartForStructure(structure),feet);
            if(found!=null)return found;
        }
        return null;
    }
    private static BoundingBox piece(StructureStart start,BlockPos p){
        if(start==null||!start.isValid()||start.getPieces().size()>16)return null;
        for(var piece:start.getPieces())if(piece.getBoundingBox().isInside(p))return piece.getBoundingBox();
        return null;
    }
    private boolean audible(ServerLevel server,Vec3 source){
        Vec3 delta=getEyePosition().subtract(source);
        double length=delta.length();
        if(length>9 || length<.01)return false;
        // Half-block samples in already loaded cells block dense stone and wool but allow open bars.
        int count=(int)Math.ceil(length*3);
        for(int i=1;i<count;i++){
            BlockPos at=BlockPos.containing(source.add(delta.scale(i/(double)count)));
            if(!server.hasChunkAt(at))return false;
            BlockState state=server.getBlockState(at);
            if(state.is(net.minecraft.tags.BlockTags.OCCLUDES_VIBRATION_SIGNALS)||state.isCollisionShapeFullBlock(server,at))return false;
        }
        return true;
    }
    private void listenForPatrol(ServerLevel server,long now){
        if(prison==null||!prison.isInside(blockPosition())||getTarget()!=null)return;
        for(CopperSentinel copper:server.getEntitiesOfClass(CopperSentinel.class,getBoundingBox().inflate(9,4,9),
                c->c.isAlive()&&prison.isInside(c.blockPosition()))){
            long time=copper.lastMechanicalStep();
            if(time==Long.MIN_VALUE||time>now||now-time>8||time<=previousStep)continue;
            Vec3 origin=copper.position().add(0,.5,0);
            if(!audible(server,origin))continue;
            previousStep=time;heardSource=origin;heardUntil=now+32;
            break;
        }
    }
    private boolean validPath(Path path){
        if(path==null||!path.canReach()||path.getNodeCount()>22||prison==null)return false;
        for(int i=0;i<path.getNodeCount();i++){
            BlockPos pos=path.getNode(i).asBlockPos();
            if(!level().hasChunkAt(pos)||!prison.isInside(pos))return false;
        }
        return true;
    }
    private boolean corner(BlockPos feet){
        if(!level().hasChunkAt(feet)||!prison.isInside(feet)
                ||!level().getBlockState(feet).isAir()||!level().getBlockState(feet.above()).isAir()
                ||!level().getBlockState(feet.below()).isFaceSturdy(level(),feet.below(),Direction.UP))return false;
        int walls=0;
        for(Direction dir:Direction.Plane.HORIZONTAL){
            BlockPos adjacent=feet.relative(dir);
            if(!level().hasChunkAt(adjacent))return false;
            BlockState block=level().getBlockState(adjacent);
            if(block.is(Blocks.IRON_BARS)||block.isFaceSturdy(level(),adjacent,dir.getOpposite()))walls++;
        }
        return walls>=2;
    }
    private final class PatrolRetreat extends Goal{
        private Path route;
        private boolean headingHome;
        PatrolRetreat(){setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));}
        @Override public boolean canUse(){
            long now=level().getGameTime();
            if(prison==null||getTarget()!=null||heardSource==null||now>=heardUntil||now<nextRetreat)return false;
            nextRetreat=now+90;headingHome=false;
            double base=heardSource.distanceToSqr(position()),best=base;
            route=null;
            // Eight cardinal/diagonal candidates; no global path scan.
            for(int radius:new int[]{2,4})for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++){
                if(dx==0&&dz==0)continue;
                BlockPos pos=blockPosition().offset(dx*radius,0,dz*radius);
                double score=heardSource.distanceToSqr(Vec3.atCenterOf(pos));
                if(score<=best||!corner(pos))continue;
                Path path=getNavigation().createPath(pos,0);
                if(validPath(path)){best=score;route=path;}
            }
            return route!=null;
        }
        @Override public void start(){
            prisonHome=blockPosition();entityData.set(RETREAT,true);getNavigation().moveTo(route,.7);
        }
        @Override public boolean canContinueToUse(){return getTarget()==null&&prison!=null&&entityData.get(RETREAT);}
        @Override public boolean requiresUpdateEveryTick(){return true;}
        @Override public void tick(){
            long now=level().getGameTime();
            if(!headingHome){
                if(heardSource!=null)getLookControl().setLookAt(heardSource.x,heardSource.y,heardSource.z,24,20);
                if(now>=heardUntil){
                    Path back=prisonHome==null?null:getNavigation().createPath(prisonHome,0);
                    if(!validPath(back)){stop();return;}
                    headingHome=true;getNavigation().moveTo(back,.66);
                }
            }else if(now<heardUntil){
                // A new real step during the return stops work; next eligible goal chooses a new safe corner.
                stop();nextRetreat=now+12;
            }else if(getNavigation().isDone())stop();
        }
        @Override public void stop(){entityData.set(RETREAT,false);getNavigation().stop();}
    }
    private final class PrisonStroll extends net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal{
        PrisonStroll(){super(IronMaskPrisoner.this,.72);}
        @Override protected Vec3 getPosition(){
            Vec3 next=super.getPosition();
            return next!=null && prison!=null && !prison.isInside(BlockPos.containing(next))?null:next;
        }
    }
    @Override protected void customServerAiStep(){
        super.customServerAiStep();
        if(!(level() instanceof ServerLevel server))return;
        long now=server.getGameTime();
        if(tickCount%60==Math.floorMod(getId(),60)||tickCount==1)prison=realPrison(server,blockPosition());
        if(tickCount%5==Math.floorMod(getId(),5))listenForPatrol(server,now);
        LivingEntity target=getTarget();
        if(target==null){warnedTarget=-1;if(warningStarted>=0)stopWarning();}
        else if(warningStarted>=0){
            if(target.getId()!=warnedTarget||!target.isAlive()||!hasLineOfSight(target)){stopWarning();return;}
            getNavigation().stop();getLookControl().setLookAt(target,35,30);
            long age=now-warningStarted;
            if(age==7)cue("action",.68F);
            if(age>=14)stopWarning();
        }
    }
    @Override protected void playStepSound(BlockPos pos,BlockState floor){
        if(!(level() instanceof ServerLevel server)||server.getGameTime()<nextDrag)return;
        nextDrag=server.getGameTime()+12;
        SoundEvent scrape=ForgeRegistries.SOUND_EVENTS.getValue(new ResourceLocation("riftstrata","wild.iron_mask_prisoner.drag"));
        if(scrape!=null)playSound(scrape,.46F,.92F+getRandom().nextFloat()*.12F);
        if(prison!=null&&prison.isInside(blockPosition())){
            Vec3 speed=getDeltaMovement();
            Vec3 tail=position().subtract(new Vec3(speed.x,0,speed.z).normalize().scale(.37));
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,floor),tail.x,tail.y+.03,tail.z,2,.05,.015,.05,.006);
            server.sendParticles(ParticleTypes.ASH,tail.x,tail.y+.04,tail.z,1,.05,.015,.05,.002);
        }
    }
    public IronMaskPrisoner(EntityType<? extends Monster> type, Level level) { super(type, level); }
    @Override public net.minecraft.world.entity.MobType getMobType() { return net.minecraft.world.entity.MobType.UNDEAD; }
    static AttributeSupplier.Builder attributes() { return basic(23, .23, 4, 11); }
    @Override protected void registerGoals() {
        commonGoals(false);visibleTargets();
        goalSelector.addGoal(1,new PatrolRetreat());
        goalSelector.addGoal(2,new BoundMelee());
        goalSelector.addGoal(7,new PrisonStroll());
    }
    @Override public boolean hurt(DamageSource source, float damage) {
        if (level().isClientSide) return super.hurt(source, damage);
        long now = level().getGameTime();
        if (source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.AbstractArrow arrow && now >= guardUntil
                && incomingWallFacing(arrow.getDeltaMovement())) {
            // AbstractArrow handles physical reversal and pickup on a rejected hit.
            cue("action", .73F);
            triggerAnim("body", "listen");
            return false;
        }
        boolean axeImpact = source.getEntity() instanceof LivingEntity attacker
                && attacker.getMainHandItem().getItem() instanceof net.minecraft.world.item.AxeItem
                && source.getDirectEntity() == attacker && damage >= 3;
        boolean heavyImpact = damage >= 6 && source.getDirectEntity() != null && source.getDirectEntity() == source.getEntity();
        float healthBefore = getHealth(), absorptionBefore = getAbsorptionAmount();
        boolean applied=super.hurt(source,damage);
        // Only genuine health or absorption damage opens the guard.
        if(applied && isAlive() && (getHealth() < healthBefore || getAbsorptionAmount() < absorptionBefore)) {
            if (axeImpact) {
                guardUntil = now + 45;
                cue("alert", .8F);
                triggerAnim("body", "action");
            }
            if (heavyImpact) {
                addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 22, 0));
                guardUntil = Math.max(guardUntil, now + 22);
            }
        }
        if(applied&&warningStarted>=0)stopWarning();
        return applied;
    }
    @Override public void registerControllers(software.bernie.geckolib.core.animation.AnimatableManager.ControllerRegistrar c){
        var controller=new software.bernie.geckolib.core.animation.AnimationController<WildMonster>(this,"body",3,state->{
            RawAnimation death=deathAnimation();
            if(death!=null){state.getController().transitionLength(0);return state.setAndContinue(death);}
            if(entityData.get(BANGING)){state.getController().transitionLength(0);return state.setAndContinue(BANG);}
            state.getController().transitionLength(3);
            if(state.getController().isPlayingTriggeredAnimation())return software.bernie.geckolib.core.object.PlayState.CONTINUE;
            return state.setAndContinue(movementAnimation(state.isMoving()));
        }).receiveTriggeredAnimations();
        for(String name:new String[]{"attack","hurt","listen","action"})
            controller.triggerableAnim(name,RawAnimation.begin().thenPlay(name));
        c.add(controller);
    }
    boolean guardExposed() { return level().getGameTime() < guardUntil; }
    private boolean incomingWallFacing(Vec3 travel) {
        Vec3 towardSource = new Vec3(-travel.x, 0, -travel.z).normalize();
        return Vec3.directionFromRotation(0, yBodyRot).dot(towardSource) > .46D;
    }
}
