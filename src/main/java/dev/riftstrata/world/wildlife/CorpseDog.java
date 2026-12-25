package dev.riftstrata.world.wildlife;

import java.util.EnumSet;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.*;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.player.EntityItemPickupEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import dev.riftstrata.world.underground.CrimsonHunter;
import java.util.function.BiConsumer;
import dev.riftstrata.world.stealth.InvestigateSoundGoal;
import dev.riftstrata.world.stealth.SoundMemory;
import dev.riftstrata.world.stealth.LoadedDynamicListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.DynamicGameEventListener;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.core.animation.RawAnimation;

@Mod.EventBusSubscriber(modid="riftstrata")
public final class CorpseDog extends WildMonster {
    private static final int NORMAL=0, SNIFF=1, FEED=2, FLEE=3, BITE_WINDUP=4, BITE=5, RECOIL=6;
    private static final EntityDataAccessor<Integer> POSE=SynchedEntityData.defineId(CorpseDog.class,EntityDataSerializers.INT);
    private static final String NATURAL_MORSEL="CorpseDogNaturalCarrion";
    private static final RawAnimation LOW=RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation LIMP=RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation NOSE=RawAnimation.begin().thenLoop("sniff");
    private static final RawAnimation EAT=RawAnimation.begin().thenPlayAndHold("feed");
    private static final RawAnimation BOLT=RawAnimation.begin().thenLoop("retreat");
    private static final RawAnimation WINDUP=RawAnimation.begin().thenPlayAndHold("windup");
    private static final RawAnimation STRIKE=RawAnimation.begin().thenPlayAndHold("attack");
    private static final RawAnimation STAGGER=RawAnimation.begin().thenPlayAndHold("stagger");
    private Bite bite;
    private long nextPant;
    private UUID lastCarrion;
    private final SoundMemory memory = new SoundMemory(this, SoundMemory.Category.FIGHT, SoundMemory.Category.BELL);
    private final LoadedDynamicListener<SoundMemory> ears = new LoadedDynamicListener<>(memory);
    public CorpseDog(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        goalSelector.addGoal(3, new InvestigateSoundGoal(this, memory, 1.04, phase -> {
            if (phase == InvestigateSoundGoal.Phase.LISTEN) { cue("alert", .65F); triggerAnim("body", "listen"); }
        }));
        goalSelector.addGoal(4,new Carrion());
        goalSelector.addGoal(5,new FollowHunter());
    }
    @Override public net.minecraft.world.entity.MobType getMobType() { return net.minecraft.world.entity.MobType.UNDEAD; }
    static AttributeSupplier.Builder attributes() { return basic(18, .29, 6, 10); }
    @Override protected void registerGoals() {
        commonGoals(true); visibleTargets();goalSelector.addGoal(1,new YieldStitcher());goalSelector.addGoal(2,bite=new Bite());
    }
    @Override protected void defineSynchedData(){super.defineSynchedData();entityData.define(POSE,NORMAL);}
    @Override RawAnimation movementAnimation(boolean moving) {
        return switch(entityData.get(POSE)){
            case SNIFF -> moving?LIMP:NOSE;
            case FEED -> EAT;
            case FLEE -> moving?BOLT:LOW;
            case BITE_WINDUP -> WINDUP;
            case BITE -> STRIKE;
            case RECOIL -> STAGGER;
            default -> moving?LIMP:LOW;
        };
    }
    @Override protected void playStepSound(BlockPos pos,BlockState state){
        super.playStepSound(pos,state);
        if(!level().isClientSide&&level().getGameTime()>=nextPant){nextPant=level().getGameTime()+24;cue("pant",.26F);}
    }
    @Override public boolean hurt(DamageSource source,float amount){
        boolean applied=super.hurt(source,amount);
        if(applied&&!level().isClientSide&&bite!=null)bite.interrupt();
        return applied;
    }
    private boolean visiblePlayer(LivingEntity e){
        return e instanceof Player p&&validPlayer(p)&&distanceToSqr(p)<=100&&hasLineOfSight(p);
    }
    private static boolean cheap(ItemStack s){
        return !s.hasTag()&&s.getCount()>0&&s.getCount()<=4&&(s.is(Items.ROTTEN_FLESH)||s.is(Items.BONE)
            ||s.is(Items.RABBIT)||s.is(Items.CHICKEN));
    }
    private static boolean unowned(ItemEntity item){
        var tag=item.saveWithoutId(new CompoundTag());
        return !tag.contains("Owner")&&!tag.contains("Thrower");
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void observeNaturalDrops(LivingDropsEvent e){
        var victim=e.getEntity();var cause=e.getSource().getEntity();
        if(e.isCanceled()||!(victim.level() instanceof ServerLevel server)||victim instanceof Player
            ||victim instanceof OwnableEntity||e.isRecentlyHit()||!(cause instanceof Mob)
            ||cause instanceof Player||cause instanceof OwnableEntity||cause instanceof CrimsonHunter)return; // Shared hunter clue is observation-only, never generic food.
        if(server.getEntitiesOfClass(CorpseDog.class,victim.getBoundingBox().inflate(8,3,8),
            d->d.isAlive()&&d.distanceToSqr(victim)<=64).isEmpty())return;
        for(ItemEntity item:e.getDrops()){
            if(!cheap(item.getItem())||!unowned(item))continue;
            var proof=new CompoundTag();
            proof.putString("Id",ForgeRegistries.ITEMS.getKey(item.getItem().getItem()).toString());
            proof.putUUID("Item",item.getUUID());proof.putString("Dimension",server.dimension().location().toString());
            proof.putInt("Count",item.getItem().getCount());proof.putLong("Until",server.getGameTime()+140);
            item.getPersistentData().put(NATURAL_MORSEL,proof);
        }
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void playerPickup(EntityItemPickupEvent e){if(!e.isCanceled())e.getItem().getPersistentData().remove(NATURAL_MORSEL);}
    private boolean admissible(ItemEntity item,ServerLevel world){
        if(!item.getPersistentData().contains(NATURAL_MORSEL,Tag.TAG_COMPOUND))return false;
        var tag=item.getPersistentData().getCompound(NATURAL_MORSEL);
        if(!item.isAlive()||!cheap(item.getItem())||!unowned(item)
            ||!tag.hasUUID("Item")||!tag.getUUID("Item").equals(item.getUUID())
            ||!tag.getString("Dimension").equals(world.dimension().location().toString())
            ||tag.getInt("Count")!=item.getItem().getCount()||tag.getLong("Until")<=world.getGameTime()
            ||tag.getLong("Until")>world.getGameTime()+140
            ||!tag.getString("Id").equals(ForgeRegistries.ITEMS.getKey(item.getItem().getItem()).toString())){
            item.getPersistentData().remove(NATURAL_MORSEL);return false;
        }
        return !item.hasPickUpDelay()&&!item.isPassenger()&&distanceToSqr(item)<=49&&hasLineOfSight(item)
            &&world.getEntitiesOfClass(ItemEntity.class,item.getBoundingBox().inflate(.8),
                other->other!=item&&other.isAlive()).isEmpty();
    }

    private boolean localPath(ServerLevel world,BlockPos at,double speed,double range){
        if(!at.closerToCenterThan(position(),range)||world.getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4)==null)return false;
        var path=getNavigation().createPath(at,0);
        if(path==null||!path.canReach()||path.getNodeCount()>32)return false;
        for(int i=0;i<path.getNodeCount();i++){
            var node=path.getNode(i).asBlockPos();
            if(world.getChunkSource().getChunkNow(node.getX()>>4,node.getZ()>>4)==null||!node.closerToCenterThan(position(),range+1))return false;
        }
        return getNavigation().moveTo(path,speed);
    }
    private boolean hunterNear(ServerLevel world,Entity residue){
        return !world.getEntitiesOfClass(CrimsonHunter.class,residue.getBoundingBox().inflate(4,2,4),
            h->h.isAlive()&&h.distanceToSqr(residue)<=16).isEmpty();
    }
    @Override protected PathNavigation createNavigation(Level level) {
        return new GroundPathNavigation(this, level) {
            @Override protected void followThePath() {
                var route = getPath();
                int index = route == null ? -1 : route.getNextNodeIndex();
                super.followThePath();
                // Forge 1.20.1 uses a fractional width offset to judge waypoint arrival,
                // while vanilla MoveControl targets the integer-rounded entity center.
                // For this 0.91F-wide mob the former can miss by float rounding even
                // when the original movement controller has reached the exact center.
                // Let normal navigation (including stuck detection) run first. Correct
                // only an unchanged, genuinely reached waypoint in its native dead zone.
                if (route == null || getPath() != route || route.isDone()
                        || route.getNextNodeIndex() != index || !CorpseDog.this.onGround()) return;
                Vec3 waypoint = route.getNextEntityPos(CorpseDog.this);
                if (CorpseDog.this.position().distanceToSqr(waypoint) > 1.0e-6
                        || !level.noCollision(CorpseDog.this, CorpseDog.this.getBoundingBox())) return;
                route.advance(); // At the final node this is vanilla Path.isDone().
            }
        };
    }
    @Override public void tick(){
        super.tick();
        if(level() instanceof ServerLevel server){
            if(ears!=null)ears.refresh(server);
        }
    }
    @Override public void updateDynamicGameEventListener(BiConsumer<DynamicGameEventListener<?>, ServerLevel> change) {
        if (ears != null && level() instanceof ServerLevel server) change.accept(ears, server);
    }
    @Override public void addAdditionalSaveData(CompoundTag tag){
        super.addAdditionalSaveData(tag);
        if(lastCarrion!=null)tag.putUUID("CorpseDogLastCarrion",lastCarrion);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag){
        super.readAdditionalSaveData(tag);
        lastCarrion=tag.hasUUID("CorpseDogLastCarrion")?tag.getUUID("CorpseDogLastCarrion"):null;
        entityData.set(POSE,NORMAL);
    }
    private final class Carrion extends Goal {
        private Entity carrion;
        private long check,until,nextPath;
        private int feeding;
        private boolean hunterClue;
        Carrion(){setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));}
        private boolean corpse(Entity e){
            return e instanceof LivingEntity l && !(l instanceof Player) && !(l instanceof OwnableEntity)
                && l.isDeadOrDying()&&!l.isRemoved()&&distanceToSqr(l)<=36&&hasLineOfSight(l);
        }
        private boolean linkedEligible(ItemEntity item){
            return item.isAlive() && !item.hasPickUpDelay() && !item.isPassenger() && cheap(item.getItem())
                && unowned(item) && distanceToSqr(item)<=49 && hasLineOfSight(item);
        }
        @Override public boolean canUse(){
            if(!(level() instanceof ServerLevel world)||getTarget()!=null||world.getGameTime()<check)return false;
            check=world.getGameTime()+50+random.nextInt(20);
            hunterClue=false;
            var linked=CrimsonHunter.findCarrion(CorpseDog.this);
            if(linked.isPresent()){
                var clue=linked.get();
                if(linkedEligible(clue.item())&&!clue.item().getUUID().equals(lastCarrion)){
                    if(clue.waitForHunter())return false;
                    carrion=clue.item();hunterClue=true;return true;
                }
            }
            var item=world.getEntitiesOfClass(ItemEntity.class,getBoundingBox().inflate(6,2.5,6),
                e->!e.getUUID().equals(lastCarrion)&&admissible(e,world)&&!hunterNear(world,e))
                .stream().min(java.util.Comparator.comparingDouble(CorpseDog.this::distanceToSqr)).orElse(null);
            if(item!=null)carrion=item;
            else carrion=world.getEntitiesOfClass(LivingEntity.class,getBoundingBox().inflate(6,2.5,6),
                e->!e.getUUID().equals(lastCarrion)&&corpse(e)&&!hunterNear(world,e)).stream()
                .min(java.util.Comparator.comparingDouble(CorpseDog.this::distanceToSqr)).orElse(null);
            return carrion!=null;
        }
        @Override public void start(){
            until=level().getGameTime()+45;feeding=0;nextPath=0;entityData.set(POSE,SNIFF);cue("pant",.45F);
        }
        @Override public boolean canContinueToUse(){
            if(!(level() instanceof ServerLevel world)||getTarget()!=null||carrion==null||world.getGameTime()>=until)return false;
            if(hunterNear(world,carrion))return false;
            if(hunterClue)return carrion instanceof ItemEntity item&&linkedEligible(item)
                && CrimsonHunter.inspectCarrion(CorpseDog.this,item).filter(c->!c.waitForHunter()).isPresent();
            return carrion instanceof ItemEntity item?admissible(item,world):corpse(carrion);
        }
        @Override public boolean requiresUpdateEveryTick(){return true;}
        @Override public void tick(){
            if(!(level() instanceof ServerLevel world)||!canContinueToUse())return;
            getLookControl().setLookAt(carrion,25,30);
            if(distanceToSqr(carrion)>1.44){
                if(feeding>0){until=0;return;}
                if(world.getGameTime()>=nextPath){
                    nextPath=world.getGameTime()+10;
                    if(!localPath(world,carrion.blockPosition(),.9,7))until=0;
                }
                return;
            }
            getNavigation().stop();
            if(feeding==0){entityData.set(POSE,FEED);cue("pant",.40F);}
            if(feeding==8)cue("growl",.38F);
            if(feeding++==12){
                // Actual natural ItemEntity only: consume one proven unit, never spawn or copy.
                // A real corpse is inspected/gnawed visually; never remove it or duplicate loot.
                boolean bone=false;
                if(carrion instanceof ItemEntity item){
                    // The hunter's linked original remains is a shared, still-recoverable clue.
                    // Do not consume, move or replace this stack. Generic unrelated natural food
                    // can lose one truly proven unit, never a player-owned drop.
                    if(!hunterClue){
                        bone=item.getItem().is(Items.BONE);
                        if(!admissible(item,world)||hunterNear(world,item)){until=0;return;}
                        item.getPersistentData().remove(NATURAL_MORSEL);
                        var stack=item.getItem();
                        stack.shrink(1);
                        if(stack.isEmpty())item.discard();else item.setItem(stack);
                    }
                }else if(!corpse(carrion)){until=0;return;}
                cue("gnaw",.56F);
                if(bone)world.sendParticles(new net.minecraft.core.particles.ItemParticleOption(ParticleTypes.ITEM,new ItemStack(Items.BONE)),
                    carrion.getX(),carrion.getY()+.1,carrion.getZ(),4,.1,.05,.1,.006);
                else world.sendParticles(ParticleTypes.POOF,carrion.getX(),carrion.getY()+.1,carrion.getZ(),3,.1,.05,.1,.006);
                lastCarrion=carrion.getUUID();until=0;
            }
        }
        @Override public void stop(){getNavigation().stop();carrion=null;hunterClue=false;feeding=0;entityData.set(POSE,NORMAL);}
    }

    private final class FollowHunter extends Goal {
        private CrimsonHunter hunter;
        private long until,nextPath,nextCheck;
        FollowHunter(){setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));}
        @Override public boolean canUse(){
            if(getTarget()!=null||level().getGameTime()<nextCheck)return false;
            nextCheck=level().getGameTime()+30;
            var linked=CrimsonHunter.findCarrion(CorpseDog.this);
            if(linked.isPresent()&&linked.get().waitForHunter()&&hasLineOfSight(linked.get().hunter())){
                hunter=linked.get().hunter();return true;
            }
            hunter=level().getEntitiesOfClass(CrimsonHunter.class,getBoundingBox().inflate(8,3,8),
                h->h.isAlive()&&distanceToSqr(h)<=64&&hasLineOfSight(h)
                    && (h.getTarget()!=null||h.getDeltaMovement().horizontalDistanceSqr()>.01))
                .stream().min(java.util.Comparator.comparingDouble(CorpseDog.this::distanceToSqr)).orElse(null);
            return hunter!=null;
        }
        @Override public void start(){until=level().getGameTime()+100;entityData.set(POSE,SNIFF);nextPath=0;}
        @Override public boolean canContinueToUse(){
            return hunter!=null&&hunter.isAlive()&&getTarget()==null&&level().getGameTime()<until
                &&distanceToSqr(hunter)<=64&&hasLineOfSight(hunter);
        }
        @Override public boolean requiresUpdateEveryTick(){return true;}
        @Override public void tick(){
            if(!(level() instanceof ServerLevel world)||!canContinueToUse())return;
            getLookControl().setLookAt(hunter,20,20);
            if(distanceToSqr(hunter)<=16){getNavigation().stop();return;}
            if(world.getGameTime()>=nextPath){
                nextPath=world.getGameTime()+12;
                Vec3 behind=hunter.position().add(position().subtract(hunter.position()).multiply(1,0,1).normalize().scale(3.5));
                if(!localPath(world,BlockPos.containing(behind),.82,6))until=0;
            }
        }
        @Override public void stop(){getNavigation().stop();hunter=null;entityData.set(POSE,NORMAL);}
    }

    private final class YieldStitcher extends Goal {
        private BoneStitcher other;
        private long nextCheck,until,nextPath;
        YieldStitcher(){setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));}
        @Override public boolean canUse(){
            if(level().getGameTime()<nextCheck)return false;
            nextCheck=level().getGameTime()+16;
            other=level().getEntitiesOfClass(BoneStitcher.class,getBoundingBox().inflate(4,2,4),
                b->distanceToSqr(b)<=16&&b.threatensCorpseDog(CorpseDog.this)&&hasLineOfSight(b))
                .stream().min(java.util.Comparator.comparingDouble(CorpseDog.this::distanceToSqr)).orElse(null);
            return other!=null;
        }
        @Override public void start(){until=level().getGameTime()+40;nextPath=0;entityData.set(POSE,FLEE);cue("growl",.65F);}
        @Override public boolean canContinueToUse(){return other!=null&&other.threatensCorpseDog(CorpseDog.this)&&hasLineOfSight(other)
            &&distanceToSqr(other)<=36&&level().getGameTime()<until;}
        @Override public boolean requiresUpdateEveryTick(){return true;}
        @Override public void tick(){
            if(!(level() instanceof ServerLevel world)||other==null||world.getGameTime()<nextPath)return;
            nextPath=world.getGameTime()+12;
            Vec3 away=DefaultRandomPos.getPosAway(CorpseDog.this,5,1,other.position());
            if(away==null||away.distanceToSqr(other.position())<=distanceToSqr(other)
                ||!localPath(world,BlockPos.containing(away),1.05,6))getNavigation().stop();
        }
        @Override public void stop(){other=null;getNavigation().stop();entityData.set(POSE,NORMAL);}
    }

    private final class Bite extends Goal {
        private LivingEntity committed;
        private int windup,recovery,nextPath;
        Bite(){setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));}
        @Override public boolean canUse(){return visiblePlayer(getTarget());}
        @Override public boolean canContinueToUse(){return windup>0||recovery>0||canUse();}
        @Override public boolean requiresUpdateEveryTick(){return true;}
        private boolean reach(LivingEntity p){float w=getBbWidth()*2;return distanceToSqr(p)<=w*w+p.getBbWidth();}
        @Override public void tick(){
            var target=getTarget();
            if(recovery>0){if(--recovery>0)return;entityData.set(POSE,NORMAL);}
            if(windup>0){
                if(--windup==0){
                    if(target==committed&&visiblePlayer(target)&&reach(target))doHurtTarget(target);
                    cue("action",.58F);entityData.set(POSE,BITE);committed=null;recovery=12;
                }return;
            }
            if(!visiblePlayer(target))return;
            getLookControl().setLookAt(target);
            if(reach(target)){getNavigation().stop();committed=target;windup=8;entityData.set(POSE,BITE_WINDUP);cue("growl",.7F);}
            else if(--nextPath<=0){nextPath=10;getNavigation().moveTo(target,1);}
        }
        void interrupt(){if(windup>0){windup=0;committed=null;recovery=20;entityData.set(POSE,RECOIL);}}
        @Override public void stop(){windup=recovery=nextPath=0;committed=null;getNavigation().stop();entityData.set(POSE,NORMAL);}
    }
}
