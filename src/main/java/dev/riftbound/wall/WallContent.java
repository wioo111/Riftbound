package dev.riftbound.wall;

import dev.riftbound.Riftbound;
import dev.riftbound.encounter.EncounterScheduler;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod.EventBusSubscriber(modid=Riftbound.ID)
public final class WallContent {
    private static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(ForgeRegistries.ENTITY_TYPES,Riftbound.ID);
    public static final RegistryObject<EntityType<WallOfFlesh>> WALL=TYPES.register("wall_of_flesh",()->
        EntityType.Builder.<WallOfFlesh>of(WallOfFlesh::new,MobCategory.MONSTER).sized(3.25f,6.6f).fireImmune()
            .clientTrackingRange(12).updateInterval(2).build("riftbound:wall_of_flesh"));
    private static final EncounterScheduler SCHEDULER=new EncounterScheduler("wall_of_flesh",new Rules(),2400);
    private WallContent(){}
    public static void register(IEventBus modBus){
        TYPES.register(modBus);
        modBus.addListener(WallContent::attributes);
    }
    private static void attributes(EntityAttributeCreationEvent event){event.put(WALL.get(),WallOfFlesh.attributes().build());}
    static void finished(ServerLevel level,UUID uuid){SCHEDULER.finish(level,uuid);}

    @SubscribeEvent public static void tick(TickEvent.LevelTickEvent e){
        if(e.phase==TickEvent.Phase.END && e.level instanceof ServerLevel s && s.dimension().equals(Level.NETHER)) SCHEDULER.tick(s);
    }
    @SubscribeEvent public static void interact(PlayerInteractEvent.RightClickBlock e) {
        if(e.getHand()!=InteractionHand.MAIN_HAND || !(e.getLevel() instanceof ServerLevel level)
            || !level.dimension().equals(Level.NETHER) || !e.getEntity().isShiftKeyDown()
            || !e.getItemStack().is(Items.GHAST_TEAR) || e.getFace()!=Direction.UP) return;
        BlockPos lip=e.getPos();
        BlockState rock=loadedBlock(level,lip);
        if(rock==null || !(rock.is(Blocks.NETHERRACK) || rock.is(Blocks.BASALT) || rock.is(Blocks.BLACKSTONE)))return;
        if(!lavaAdjacent(level,lip))return; // ordinary Nether interactions untouched
        Player player=e.getEntity();
        if(!player.onGround() || !player.isAlive() || player.isSpectator() || !SCHEDULER.request(level,player,true))
            player.displayClientMessage(Component.translatable("riftbound.wall.unavailable"),true);
        e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);
    }
    private static BlockState loadedBlock(ServerLevel level,BlockPos p) {
        if(level.isOutsideBuildHeight(p))return null;
        var chunk=level.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4);
        return chunk==null ? null : chunk.getBlockState(p);
    }
    private static boolean lavaAdjacent(ServerLevel level,BlockPos p) {
        for(Direction d:Direction.Plane.HORIZONTAL){
            BlockState s=loadedBlock(level,p.relative(d));
            if(s!=null && s.getFluidState().is(FluidTags.LAVA))return true;
        }
        return false;
    }
    private static AABB envelope(BlockPos p) {
        return new AABB(p.getX()-.125,p.getY(),p.getZ()-.125,p.getX()+1.125,p.getY()+6.60,p.getZ()+1.125).inflate(1,0,1);
    }
    private static int tearSlot(Player p) {
        var items=p.getInventory().items;
        for(int i=0;i<items.size();i++)if(items.get(i).is(Items.GHAST_TEAR))return i;
        return -1;
    }

    private static final class Rules implements EncounterScheduler.Rules {
        @Override public boolean canStart(ServerLevel level,Player p,boolean manual) {
            return manual && level.dimension().equals(Level.NETHER) && level.getDifficulty()!=Difficulty.PEACEFUL
                && p.isAlive() && !p.isSpectator() && !p.isCreative() && tearSlot(p)>=0;
        }
        @Override public BlockPos findSite(ServerLevel level,Player p) {
            var front=p.getDirection();
            BlockPos feet=p.blockPosition(), anchor=feet.relative(front.getOpposite(),12);
            for(int dy:new int[]{0,1,-1,2}) {
                BlockPos site=anchor.above(dy);
                boolean clear=true;
                for(int step=0;step<=8;step+=2) {
                    if(!WallOfFlesh.passage(level,envelope(site.relative(front,step)))){
                        clear=false;break;
                    }
                }
                if(clear)return site;
            }
            return null;
        }
        @Override public void warn(ServerLevel level,Player p,BlockPos site) {
            p.displayClientMessage(Component.translatable("riftbound.wall.warning"),true);
            level.playSound(null,site,SoundEvents.GHAST_WARN,SoundSource.HOSTILE,.85f,.62f);
        }
        @Override public Mob spawn(ServerLevel level,Player p,BlockPos site) {
            if(tearSlot(p)<0)return null;
            VecLane lane=VecLane.from(site,p.blockPosition());
            if(lane==null || p.blockPosition().distSqr(site)>24*24 || !WallOfFlesh.passage(level,envelope(site)))return null;
            for(int step=2;step<=8;step+=2)
                if(!WallOfFlesh.passage(level,envelope(site.relative(lane.heading(),step))))return null;
            WallOfFlesh mob=WALL.get().create(level);
            if(mob==null)return null;
            mob.moveTo(site.getX()+.5,site.getY(),site.getZ()+.5,lane.heading().toYRot(),0);
            mob.commitLane(lane.heading(),p.getUUID());
            return mob;
        }
        @Override public void started(ServerLevel level,Player p,BlockPos site) {
            int slot=tearSlot(p);
            if(slot>=0){
                p.getInventory().getItem(slot).shrink(1);
                p.getInventory().setChanged();
            }
        }
        @Override public void refund(Player p) {
            p.displayClientMessage(Component.translatable("riftbound.wall.unavailable"),true);
        }
        @Override public boolean needsOfflineRefund(){return false;} // the the key is only consumed after a successful spawn
    }
    private record VecLane(Direction heading) {
        static VecLane from(BlockPos origin,BlockPos p){
            int x=p.getX()-origin.getX(), z=p.getZ()-origin.getZ();
            if(Math.max(Math.abs(x),Math.abs(z))<4)return null;
            return new VecLane(Math.abs(x)>Math.abs(z)?(x>0?Direction.EAST:Direction.WEST)
                :(z>0?Direction.SOUTH:Direction.NORTH));
        }
    }
}
