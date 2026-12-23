package dev.riftstrata.world.ancient;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.player.EntityItemPickupEvent;
import dev.riftstrata.world.riftlife.LostSentinel;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/** An optional room resident that investigates scenery and never consumes it. */
@Mod.EventBusSubscriber(modid="riftstrata")
public final class RuinScavenger extends PathfinderMob implements GeoEntity {
    private static final byte CALM = 0, FORAGE = 1, FLEE = 2, CARRY = 3;
    private static final String PROVENANCE="RuinScavengerNaturalDebris";
    private static final int FLEE_TICKS = 40, SENSE_INTERVAL = 10, FORAGE_INTERVAL = 32;
    private static final double HOME_RADIUS = 9;
    private static final int[][] FOOD_OFFSETS = {{0, 0}, {2, 0}, {-2, 0}, {0, 2}, {0, -2},
        {2, 2}, {2, -2}, {-2, 2}, {-2, -2}};
    private static final EntityDataAccessor<Byte> POSE = SynchedEntityData.defineId(
        RuinScavenger.class, EntityDataSerializers.BYTE);
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("scavenger.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("scavenger.walk");
    private static final RawAnimation ROOTLE = RawAnimation.begin().thenLoop("scavenger.rootle");
    private static final RawAnimation BOLT = RawAnimation.begin().thenLoop("scavenger.bolt");
    private static final RawAnimation CARRY_CLIP=RawAnimation.begin().thenLoop("scavenger.carry");
    private static final RawAnimation CARRY_IDLE=RawAnimation.begin().thenLoop("scavenger.carry_idle");
    private static final RawAnimation HURT = RawAnimation.begin().thenPlay("scavenger.hurt");
    private static final RawAnimation REST = RawAnimation.begin().thenPlay("scavenger.death");

    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);
    private BlockPos home, interest;
    private Vec3 threat;
    private int fleeRemaining, forageRemaining;
    private UUID interestItem,heldItem;
    private int heldCount,carryRemaining;
    private Vec3 lastWatchThreat;
    private BlockPos recentPatrol;
    private long nextWatch, nextJunk, nextStep;
    private SoundEvent sound(String cue) {
        return ForgeRegistries.SOUND_EVENTS.getValue(new ResourceLocation("riftstrata","ruin_scavenger."+cue));
    }
    private void cue(String name,float volume) {
        SoundEvent e=sound(name);
        if(e!=null && !level().isClientSide)playSound(e,volume,.94F+random.nextFloat()*.12F);
    }
    @Override protected SoundEvent getHurtSound(DamageSource source){return sound("hurt");}
    @Override protected SoundEvent getDeathSound(){return sound("death");}
    @Override protected void playStepSound(BlockPos pos,BlockState state){
        super.playStepSound(pos,state);
        if(!level().isClientSide && level().getGameTime()>=nextStep){
            nextStep=level().getGameTime()+18;cue("rattle",.24F);
        }
    }

    private static boolean cheap(ItemStack stack){
        return !stack.hasTag() && stack.getCount()>0 && stack.getCount()<=4
            && (stack.is(Items.BONE)||stack.is(Items.STRING)||stack.is(Items.ROTTEN_FLESH)||stack.is(Items.FEATHER));
    }
    private static boolean unowned(ItemEntity item) {
        var nbt=item.saveWithoutId(new CompoundTag());
        return !nbt.contains("Owner")&&!nbt.contains("Thrower");
    }

    /** Provenance is positive, never inferred from an absent owner alone.
     * No player/block/container drop, pet kill, recent player-assisted kill or extra loot.
     */
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void naturalDebris(LivingDropsEvent event){
        var victim=event.getEntity();var cause=event.getSource().getEntity();
        if(event.isCanceled() || !(victim.level() instanceof ServerLevel world)
                || victim instanceof Player || victim instanceof OwnableEntity || event.isRecentlyHit()
                || cause instanceof Player || cause instanceof OwnableEntity) return;
        if(world.getEntitiesOfClass(RuinScavenger.class,victim.getBoundingBox().inflate(8,3,8),
                x->x.isAlive() && x.distanceToSqr(victim)<=64).isEmpty())return;
        for(ItemEntity item:event.getDrops()){
            if(!cheap(item.getItem()) || !unowned(item))continue;
            var proof=new CompoundTag();
            proof.putInt("Count",item.getItem().getCount());
            proof.putString("Id",ForgeRegistries.ITEMS.getKey(item.getItem().getItem()).toString());
            proof.putLong("Until",world.getGameTime()+100);
            item.getPersistentData().put(PROVENANCE,proof);
        }
    }

    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void playerPickup(EntityItemPickupEvent event) {
        // Even partial pickup or a cancelled pickup removes the positive evidence.
        // A later merge cannot turn the same surviving UUID into an eligible natural item again.
        event.getItem().getPersistentData().remove(PROVENANCE);
    }

    private boolean admissible(ItemEntity item,ServerLevel world){
        if(!item.getPersistentData().contains(PROVENANCE,Tag.TAG_COMPOUND))return false;
        var proof=item.getPersistentData().getCompound(PROVENANCE);
        if(!item.isAlive() || !cheap(item.getItem()) || !unowned(item)
            || proof.getLong("Until")<world.getGameTime()
            || proof.getInt("Count")!=item.getItem().getCount()
            || !proof.getString("Id").equals(ForgeRegistries.ITEMS.getKey(item.getItem().getItem()).toString())){
            item.getPersistentData().remove(PROVENANCE);return false;
        }
        return !item.isPassenger() && !item.hasPickUpDelay() && withinHome(item.position()) && hasLineOfSight(item)
            && world.getEntitiesOfClass(ItemEntity.class,item.getBoundingBox().inflate(1),
                other->other!=item&&other.isAlive()).isEmpty();
    }

    private boolean carryOriginal(ItemEntity item,ServerLevel world){
        if(heldItem!=null||!getPassengers().isEmpty()||!admissible(item,world)
                ||distanceToSqr(item)>1.1*1.1)return false;
        if(!item.startRiding(this,true))return false;
        // Exact ItemEntity (same stack/UUID/pickup delay/age) rides; no copy or spit-out spawn.
        item.getPersistentData().remove(PROVENANCE);
        heldItem=item.getUUID();heldCount=item.getItem().getCount();carryRemaining=40;
        interestItem=null;interest=null;forageRemaining=0;
        cue("grip",.52F);entityData.set(POSE,CARRY);
        Vec3 from=item.position().add(getLookAngle().scale(.8));
        threat=from;
        escapePath(world);
        return true;
    }
    private void releaseOriginal(){
        for(Entity e:getPassengers())if(e instanceof ItemEntity item)item.stopRiding();
        heldItem=null;heldCount=0;carryRemaining=0;
    }
    @Override protected void positionRider(Entity passenger,Entity.MoveFunction move){
        if(passenger instanceof ItemEntity && hasPassenger(passenger)){
            Vec3 forward=Vec3.directionFromRotation(0,getYRot());
            move.accept(passenger,getX()+forward.x*.46,getY()+.23,getZ()+forward.z*.46);
        }else super.positionRider(passenger,move);
    }
    @Override public void die(DamageSource source){
        releaseOriginal();
        super.die(source);
    }

    public RuinScavenger(EntityType<? extends RuinScavenger> type, Level level) {
        super(type, level);
        setCanPickUpLoot(false);
        xpReward = 0;
    }

    public static AttributeSupplier.Builder attributes() {
        return createMobAttributes().add(Attributes.MAX_HEALTH, 8)
            .add(Attributes.MOVEMENT_SPEED, .27).add(Attributes.FOLLOW_RANGE, 8);
    }

    @Override protected void registerGoals() {
        // All activity is specified below; no item temptation or combat goals.
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(POSE, CALM);
    }

    @Override public boolean canPickUpLoot() {
        return false;
    }

    @Override protected boolean shouldDropLoot() {
        return false;
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        boolean accepted = super.hurt(source, amount);
        if (accepted && isAlive() && level() instanceof ServerLevel world) {
            releaseOriginal();
            if (home == null) home = blockPosition();
            if (source.getEntity() != null) {
                startFlee(world, source.getEntity().position());
            } else {
                startFlee(world, position().add(-getLookAngle().x, 0, -getLookAngle().z));
            }
        }
        return accepted;
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel world) || !isAlive()) return;
        if (home == null) home = blockPosition();

        // Saved passengers are loaded after our own NBT. Cold load always dismounts the
        // existing item rather than resuming or creating a second carried stack.
        if(heldItem==null && getPassengers().stream().anyMatch(e->e instanceof ItemEntity)) releaseOriginal();

        if(world.getGameTime()>=nextWatch){
            nextWatch=world.getGameTime()+10;
            LostSentinel guard=world.getEntitiesOfClass(LostSentinel.class,getBoundingBox().inflate(5,2,5),
                x->x.isAlive()&&distanceToSqr(x)<=25&&hasLineOfSight(x))
                .stream().min(java.util.Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
            if(guard!=null&&guard.isKeepingWatch()){
                lastWatchThreat=guard.position();recentPatrol=null;
                if(fleeRemaining==0)startFlee(world,lastWatchThreat);
            }else {
                lastWatchThreat=null;
                recentPatrol=guard==null?null:guard.blockPosition();
            }
        }
        if(heldItem!=null){
            var carried=getPassengers().stream().filter(e->e.getUUID().equals(heldItem)).findFirst().orElse(null);
            if(!(carried instanceof ItemEntity item)||!item.isAlive()||item.getItem().getCount()!=heldCount
                || !unowned(item) || !world.getEntitiesOfClass(ItemEntity.class,item.getBoundingBox().inflate(.8),
                    e->e!=item&&e.isAlive()).isEmpty() || --carryRemaining<=0){
                releaseOriginal();if(fleeRemaining==0)entityData.set(POSE,CALM);
            }else if(fleeRemaining==0){
                entityData.set(POSE,CARRY);
                if(getNavigation().isDone()&&carryRemaining%10==0)escapePath(world);
                return;
            }
        }

        if (fleeRemaining > 0) {
            if (--fleeRemaining == 0) {
                if(lastWatchThreat!=null) {
                    threat=lastWatchThreat;fleeRemaining=20;escapePath(world);
                }else{
                    threat=null;getNavigation().stop();entityData.set(POSE,CALM);
                }
            } else if (fleeRemaining % 10 == 0 && getNavigation().isDone()) {
                escapePath(world);
            }
            return;
        }

        if (tickCount % SENSE_INTERVAL == 0) {
            Player closest = null;
            double best = 12.25;
            for (Player player : world.getEntitiesOfClass(Player.class, getBoundingBox().inflate(3.5, 1.5, 3.5),
                    p -> p.isAlive() && !p.isSpectator() && !p.isCreative() && !p.isCrouching())) {
                double distance = distanceToSqr(player);
                if (distance < best && hasLineOfSight(player)) {
                    best = distance;
                    closest = player;
                }
            }
            if (closest != null) {
                startFlee(world, closest.position());
                return;
            }
        }

        if(interestItem!=null){
            var found=world.getEntity(interestItem);
            if(!(found instanceof ItemEntity item)||!admissible(item,world)){interestItem=null;getNavigation().stop();}
            else if(carryOriginal(item,world))return;
            else if(getNavigation().isDone())interestItem=null;
            else return;
        }
        if(forageRemaining==0 && world.getGameTime()>=nextJunk){
            nextJunk=world.getGameTime()+40;
            var junk=world.getEntitiesOfClass(ItemEntity.class,getBoundingBox().inflate(3,1,3),
                e->distanceToSqr(e)<=9&&admissible(e,world)).stream()
                .min(java.util.Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
            if(junk!=null){
                if(carryOriginal(junk,world))return;
                if(followLocalPath(world,junk.blockPosition(),.78)){interestItem=junk.getUUID();interest=null;return;}
            }
        }
        if (forageRemaining > 0 && --forageRemaining == 0) entityData.set(POSE, CALM);
        if (interest != null) {
            if (interest.closerToCenterThan(position(), 1.65)) {
                getNavigation().stop();
                if (foodHint(world, interest)) {
                    getLookControl().setLookAt(interest.getX() + .5, interest.getY() + .1, interest.getZ() + .5);
                    forageRemaining = 17;
                    entityData.set(POSE, FORAGE);
                    cue("sniff",.45F);cue("rootle",.35F);
                    world.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,world.getBlockState(interest)),
                        interest.getX()+.5,interest.getY()+1.1,interest.getZ()+.5,4,.18,.05,.18,.01);
                }
                interest = null;
            } else if (getNavigation().isDone()) {
                interest = null;
            }
        }
        if (forageRemaining > 0 || interest != null || tickCount % FORAGE_INTERVAL != 0) return;
        if (!withinHome(position()) && world.hasChunkAt(home)) {
            followLocalPath(world, home, .7);
            return;
        }
        BlockPos here = blockPosition();
        // A visible patrol just passed nearby: inspect actual debris near that route,
        // not the body of the sentinel. Still bounded by original home/path checks.
        if(recentPatrol!=null && withinHome(Vec3.atBottomCenterOf(recentPatrol)) && recentPatrol.distSqr(here)<=9)
            here=recentPatrol;
        int offsetStart = random.nextInt(FOOD_OFFSETS.length);
        for (int i = 0; i < FOOD_OFFSETS.length; i++) {
            int[] offset = FOOD_OFFSETS[(offsetStart + i) % FOOD_OFFSETS.length];
            BlockPos feet = here.offset(offset[0], 0, offset[1]);
            BlockPos food = feet.below();
            if(recentPatrol!=null && feet.distSqr(recentPatrol)<2) continue;
            if (!foodHint(world, food) || !withinHome(Vec3.atBottomCenterOf(feet))) continue;
            if (food.closerToCenterThan(position(), 1.65)
                || followLocalPath(world, feet, .72)) {
                interest = food;
                break;
            }
        }
    }

    private static boolean foodHint(ServerLevel world, BlockPos soil) {
        if (!world.hasChunkAt(soil)) return false;
        var below = world.getBlockState(soil);
        var above = world.getBlockState(soil.above());
        return below.is(Blocks.MOSS_BLOCK) || above.is(Blocks.BROWN_MUSHROOM)
            || above.is(Blocks.RED_MUSHROOM) || below.is(Blocks.GRAVEL) || below.is(Blocks.TUFF)
            || below.is(Blocks.CRACKED_DEEPSLATE_BRICKS) || below.is(Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS);
    }

    private void startFlee(ServerLevel world, Vec3 from) {
        boolean newlyStartled = fleeRemaining == 0;
        threat = from;
        fleeRemaining = FLEE_TICKS;
        forageRemaining = 0;
        interest = null;
        interestItem=null;
        entityData.set(POSE, FLEE);
        getNavigation().stop();
        if (newlyStartled) {
            cue("grip",.35F);
            world.sendParticles(ParticleTypes.POOF, getX(), getY() + .3, getZ(), 3, .13, .06, .13, .03);
        }
        escapePath(world);
    }

    private void escapePath(ServerLevel world) {
        Vec3 safe = DefaultRandomPos.getPosAway(this, 6, 2, threat);
        if (safe != null && withinHome(safe) && world.hasChunkAt(BlockPos.containing(safe))
                && safe.distanceToSqr(threat) > position().distanceToSqr(threat)) {
            followLocalPath(world, BlockPos.containing(safe), 1.34);
        }
    }

    private boolean followLocalPath(ServerLevel world, BlockPos destination, double speed) {
        if (!world.hasChunkAt(destination) || !withinHome(Vec3.atBottomCenterOf(destination))) return false;
        var path = getNavigation().createPath(destination, 0);
        if (path == null || !path.canReach() || path.getNodeCount() > 36) return false;
        // A reachable endpoint alone does not rule out a path that detours
        // through a different room or into a not-yet-loaded chunk.
        boolean returning = !withinHome(position());
        double previousDistance = home.distToCenterSqr(getX(), getY(), getZ());
        for (int i = 0; i < path.getNodeCount(); i++) {
            BlockPos node = path.getNode(i).asBlockPos();
            if (!world.hasChunkAt(node)) return false;
            Vec3 here = Vec3.atBottomCenterOf(node);
            double distance = home.distToCenterSqr(here.x, here.y, here.z);
            if (!withinHome(here) && (!returning || distance > previousDistance + .25)) return false;
            if (withinHome(here)) returning = false;
            previousDistance = distance;
        }
        return getNavigation().moveTo(path, speed);
    }

    private boolean withinHome(Vec3 position) {
        return home.closerToCenterThan(position, HOME_RADIUS);
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (home != null) tag.putLong("RuinScavengerHome", home.asLong());
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setCanPickUpLoot(false);
        if (tag.contains("RuinScavengerHome", Tag.TAG_LONG)) home = BlockPos.of(tag.getLong("RuinScavengerHome"));
    }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animationCache;
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "scavenger", 2, state -> {
            if (isDeadOrDying()) return state.setAndContinue(REST);
            if (hurtTime > 0) return state.setAndContinue(HURT);
            byte pose = entityData.get(POSE);
            if (pose == FLEE && state.isMoving()) return state.setAndContinue(BOLT);
            if (pose == CARRY) return state.setAndContinue(state.isMoving()?CARRY_CLIP:CARRY_IDLE);
            if (pose == FORAGE) return state.setAndContinue(ROOTLE);
            return state.setAndContinue(state.isMoving() ? WALK : IDLE);
        }));
    }
}
