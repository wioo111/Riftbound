package dev.riftstrata.wall;

import dev.riftstrata.Riftstrata;
import dev.riftstrata.encounter.EncounterScheduler;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.monster.MagmaCube;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityTravelToDimensionEvent;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingExperienceDropEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod.EventBusSubscriber(modid=Riftstrata.ID)
public final class WallContent {
    private static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(ForgeRegistries.ENTITY_TYPES,Riftstrata.ID);
    public static final RegistryObject<EntityType<WallOfFlesh>> WALL=TYPES.register("wall_of_flesh",()->
        EntityType.Builder.<WallOfFlesh>of(WallOfFlesh::new,MobCategory.MONSTER).sized(3.25f,6.1f).fireImmune()
            .clientTrackingRange(12).updateInterval(2).build("riftstrata:wall_of_flesh"));
    private static final DeferredRegister<SoundEvent> CUES=DeferredRegister.create(ForgeRegistries.SOUND_EVENTS,Riftstrata.ID);
    static final RegistryObject<SoundEvent> WARNING=cue("wall.warning");
    static final RegistryObject<SoundEvent> STRIKE=cue("wall.strike");
    static final RegistryObject<SoundEvent> FINISH=cue("wall.finish");
    private static RegistryObject<SoundEvent> cue(String id) {
        return CUES.register(id,()->SoundEvent.createVariableRangeEvent(new ResourceLocation(Riftstrata.ID,id)));
    }
    private static final EncounterScheduler SCHEDULER=new EncounterScheduler("wall_of_flesh",new Rules(),2400);
    static final String ASSIST_PARENT="riftstrata:wall_assist_parent", ASSIST_PLAYER="riftstrata:wall_assist_player";
    private WallContent(){}
    static boolean ownsEncounter(ServerLevel level,UUID id){ return SCHEDULER.owns(level,id); }
    static boolean isAssist(Entity e){
        return e instanceof MagmaCube cube&&e.getType()==EntityType.MAGMA_CUBE&&cube.getSize()==1
                &&e.getPersistentData().hasUUID(ASSIST_PARENT)&&e.getPersistentData().hasUUID(ASSIST_PLAYER);
    }
    static void markAssist(MagmaCube cube,UUID parent,UUID player){
        var tag=cube.getPersistentData();tag.putUUID(ASSIST_PARENT,parent);tag.putUUID(ASSIST_PLAYER,player);
    }
    // Ephemeral helper never survives disk admission, even if its parent chunk is still absent.
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void assistJoin(EntityJoinLevelEvent e){
        if(e.getLevel() instanceof ServerLevel && e.loadedFromDisk()&&isAssist(e.getEntity()))e.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void assistTarget(LivingChangeTargetEvent e){
        if(e.getEntity().level() instanceof ServerLevel&&isAssist(e.getEntity())&&e.getNewTarget()!=null
                &&!e.getNewTarget().getUUID().equals(e.getEntity().getPersistentData().getUUID(ASSIST_PLAYER)))e.setNewTarget(null);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void assistTravel(EntityTravelToDimensionEvent e){
        if(e.getEntity().level() instanceof ServerLevel&&isAssist(e.getEntity()))e.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void assistDrops(LivingDropsEvent e){
        if(e.getEntity().level() instanceof ServerLevel&&isAssist(e.getEntity()))e.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void assistExperience(LivingExperienceDropEvent e){
        if(e.getEntity().level() instanceof ServerLevel&&isAssist(e.getEntity()))e.setDroppedExperience(0);
    }
    public static void register(IEventBus modBus){
        TYPES.register(modBus);
        CUES.register(modBus);
        modBus.addListener(WallContent::attributes);
    }
    private static void attributes(EntityAttributeCreationEvent event){event.put(WALL.get(),WallOfFlesh.attributes().build());}
    @SubscribeEvent public static void end(EntityLeaveLevelEvent e){
        if(e.getLevel() instanceof ServerLevel server && e.getEntity() instanceof WallOfFlesh wall) {
            wall.clearAssist(server);
            var reason=wall.getRemovalReason();
            if(reason==Entity.RemovalReason.KILLED || reason==Entity.RemovalReason.DISCARDED)
                SCHEDULER.finish(server,wall.getUUID());
            if(reason==Entity.RemovalReason.KILLED)
                server.playSound(null,wall.blockPosition(),FINISH.get(),SoundSource.HOSTILE,1.0f,.94f);
        }
    }

    @SubscribeEvent public static void tick(TickEvent.LevelTickEvent e){
        if(e.phase==TickEvent.Phase.END && e.level instanceof ServerLevel s && s.dimension().equals(Level.NETHER)) SCHEDULER.tick(s);
    }
    @SubscribeEvent public static void interact(PlayerInteractEvent.RightClickBlock e) {
        if(e.getHand()!=InteractionHand.MAIN_HAND || !(e.getLevel() instanceof ServerLevel level)
            || !level.dimension().equals(Level.NETHER) || !e.getEntity().isShiftKeyDown()
            || !e.getItemStack().is(Items.GHAST_TEAR)) return;
        BlockPos lip=e.getPos();
        BlockState rock=loadedBlock(level,lip);
        Player player=e.getEntity();
        if(e.getFace()!=Direction.UP) {
            // Only a recognizable ritual click: crouched main-hand tear on an actual lava lip.
            if(shoreStone(rock) && lavaSide(level,lip)!=null) hint(player,"shore_face");
            return;
        }
        if(rock==null) { hint(player,"shore_unloaded"); return; }
        if(!shoreStone(rock)) {
            // Magma bordering lava resembles a ritual shore; unrelated blocks stay quiet.
            if(rock.is(Blocks.MAGMA_BLOCK) && lavaSide(level,lip)!=null) hint(player,"shore_block");
            return;
        }
        if(lavaSide(level,lip)==null) { hint(player,"shore_lava"); return; }
        if(!player.onGround() || !player.isAlive() || player.isSpectator() || lip.distSqr(player.blockPosition())>16)
            hint(player,"shore_stance");
        else if(plan(level,lip)==null)
            hint(player,"shore_clearance");
        else if(!SCHEDULER.requestAt(level,player,lip))
            hint(player,level.getDifficulty()==Difficulty.PEACEFUL?"shore_peaceful":player.isCreative()?"shore_mode":"shore_busy");
        e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);
    }
    private static void hint(Player player,String reason) {
        player.displayClientMessage(Component.translatable("riftstrata.wall."+reason),true);
    }
    private static BlockState loadedBlock(ServerLevel level,BlockPos p) {
        if(level.isOutsideBuildHeight(p))return null;
        var chunk=level.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4);
        return chunk==null ? null : chunk.getBlockState(p);
    }
    private static boolean shoreStone(BlockState state) {
        return state!=null && (state.is(Blocks.NETHERRACK) || state.is(Blocks.BASALT) || state.is(Blocks.BLACKSTONE));
    }
    private static Direction lavaSide(ServerLevel level,BlockPos p) {
        for(Direction d:Direction.Plane.HORIZONTAL){
            BlockState s=loadedBlock(level,p.relative(d));
            if(s!=null && s.getFluidState().is(FluidTags.LAVA))return d;
        }
        return null;
    }
    private static AABB envelope(BlockPos p) {
        double h=1.625;
        return new AABB(p.getX()+.5-h,p.getY(),p.getZ()+.5-h,p.getX()+.5+h,p.getY()+6.1,p.getZ()+.5+h);
    }
    private static boolean mainTear(Player p) { return p.getMainHandItem().is(Items.GHAST_TEAR); }
    private record Plan(BlockPos spawn,Direction heading){}
    private static Plan plan(ServerLevel level,BlockPos lip) {
        BlockState stone=loadedBlock(level,lip);
        if(!shoreStone(stone))return null;
        Direction lava=lavaSide(level,lip);
        if(lava==null)return null;
        Direction heading=lava.getOpposite();
        BlockPos edge=lip.relative(lava,12).above();
        for(int dy:new int[]{0,1,-1,2}){
            BlockPos start=edge.above(dy);
            boolean clear=true;
            for(int step=0;step<=8;step+=2)if(!WallOfFlesh.passage(level,envelope(start.relative(heading,step)))){clear=false;break;}
            if(clear)return new Plan(start,heading);
        }
        return null;
    }
    private static final class Rules implements EncounterScheduler.Rules {
        @Override public boolean canStart(ServerLevel level,Player p,boolean manual) {
            return manual && level.dimension().equals(Level.NETHER) && level.getDifficulty()!=Difficulty.PEACEFUL
                && p.isAlive() && !p.isSpectator() && !p.isCreative() && mainTear(p);
        }
        @Override public BlockPos findSite(ServerLevel level,Player p) { return null; } // requires an actual clicked lip
        @Override public void warn(ServerLevel level,Player p,BlockPos site) {
            p.displayClientMessage(Component.translatable("riftstrata.wall.warning"),true);
            level.playSound(null,site,WARNING.get(),SoundSource.HOSTILE,.85f,.62f);
        }
        @Override public Mob spawn(ServerLevel level,Player p,BlockPos lip) {
            if(!mainTear(p) || !p.onGround() || p.blockPosition().distSqr(lip)>16)return null;
            Plan plan=plan(level,lip); // same clicked natural lip, not a different old shoreline
            if(plan==null)return null;
            var site=plan.spawn();
            WallOfFlesh mob=WALL.get().create(level);
            if(mob==null)return null;
            mob.moveTo(site.getX()+.5,site.getY(),site.getZ()+.5,plan.heading().toYRot(),0);
            mob.commitLane(plan.heading(),p.getUUID());
            return mob;
        }
        @Override public void started(ServerLevel level,Player p,BlockPos lip) {
            if(mainTear(p)){
                p.getMainHandItem().shrink(1);
                p.getInventory().setChanged();
            }
        }
        @Override public void refund(Player p) {
            p.displayClientMessage(Component.translatable("riftstrata.wall.unavailable"),true);
        }
        @Override public boolean needsOfflineRefund(){return false;} // the the key is only consumed after a successful spawn
    }
}
