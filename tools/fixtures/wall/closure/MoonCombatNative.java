package privatemoonqa;

import net.minecraft.core.BlockPos;
import dev.riftstrata.wall.*;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.level.storage.LevelResource;
import java.io.IOException;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ClientboundKeepAlivePacket;
import net.minecraft.network.protocol.game.ServerboundKeepAlivePacket;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import io.netty.util.ReferenceCountUtil;
import java.util.HashMap;
import java.util.Map;
import io.netty.channel.embedded.EmbeddedChannel;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

@Mod("privatemoonqa")
@Mod.EventBusSubscriber(modid="privatemoonqa")
public final class MoonCombatNative {
    private record LocalClient(ServerPlayer player, EmbeddedChannel channel) {}
    private static final Map<UUID,LocalClient> LOCAL_CLIENTS=new HashMap<>();
    /** Consume actual outbound packets and acknowledge the real teleport packet on the owning server thread. */
    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent event) {
        if(event.phase!=TickEvent.Phase.END)return;
        for(var local:LOCAL_CLIENTS.values()) {
            local.channel().runPendingTasks();
            ClientboundPlayerPositionPacket teleport=null;
            ClientboundKeepAlivePacket keepalive=null;
            Object message;
            while((message=local.channel().readOutbound())!=null) {
                if(message instanceof ClientboundPlayerPositionPacket pos)teleport=pos;
                if(message instanceof ClientboundKeepAlivePacket keep)keepalive=keep;
                ReferenceCountUtil.release(message);
            }
            var connection=local.player().connection;
            if(teleport!=null)connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(teleport.getId()));
            if(keepalive!=null)connection.handleKeepAlive(new ServerboundKeepAlivePacket(keepalive.getId()));
        }
    }
    private static final String ROOT = "riftstrata_far_rift";

    /** In-process server connection: no socket, client authentication or fake teleport implementation. */
    private static ServerPlayer join(ServerLevel spawn, GameProfile profile, BlockPos physicalStand) {
        var server=spawn.getServer();
        var p=new ServerPlayer(server,spawn,profile);
        p.moveTo(physicalStand.getX()+.5,physicalStand.getY(),physicalStand.getZ()+.5,0,0);
        var wire=new Connection(PacketFlow.SERVERBOUND);
        var ch=new EmbeddedChannel(wire);
        wire.setProtocol(ConnectionProtocol.PLAY);
        ch.runPendingTasks();
        server.getPlayerList().placeNewPlayer(wire,p);
        LOCAL_CLIENTS.put(profile.getId(),new LocalClient(p,ch));
        server.getConnection().getConnections().add(wire); // native packet-listener and player tick scheduling
        return p;
    }
    private static void leave(ServerPlayer p) {
        var ch=(EmbeddedChannel)p.connection.connection.channel();
        LOCAL_CLIENTS.remove(p.getUUID());
        var server=p.serverLevel().getServer();
        server.getConnection().getConnections().remove(p.connection.connection);
        server.getPlayerList().remove(p);
        ch.finishAndReleaseAll();
    }
    private static final UUID ID=UUID.fromString("c312ec92-895e-4a95-9609-4a7c2a6b8e2d");
    private static final BlockPos LIP=new BlockPos(-220,31,23);
    private static ServerLevel world;private static ServerPlayer actor;private static WallOfFlesh boss;
    private static boolean active,resume,used;private static long start,request;private static int phase;
    private static final java.util.Set<net.minecraft.world.level.ChunkPos> HELD=new java.util.HashSet<>();
    private static final java.lang.reflect.Field SCHEDULER,RHYTHM;
    static{try{SCHEDULER=WallContent.class.getDeclaredField("SCHEDULER");SCHEDULER.setAccessible(true);RHYTHM=WallOfFlesh.class.getDeclaredField("rhythm");RHYTHM.setAccessible(true);}catch(Exception e){throw new RuntimeException(e);}}
    private static boolean owned(){try{return ((dev.riftstrata.encounter.EncounterScheduler)SCHEDULER.get(null)).owns(world,boss.getUUID());}catch(Exception e){throw new RuntimeException(e);}}
    private static Object rhythm(){try{return RHYTHM.get(boss);}catch(Exception e){throw new RuntimeException(e);}}
    private static void need(boolean v,String why){if(!v)throw new IllegalStateException(why);}
    private static java.nio.file.Path checkpoint(){return world.getServer().getWorldPath(LevelResource.ROOT).resolve("wall-cold-checkpoint.properties");}
    private static java.util.Properties saved()throws IOException{var p=new java.util.Properties();try(var in=java.nio.file.Files.newInputStream(checkpoint())){p.load(in);}return p;}
    private static void savePoint()throws IOException{var p=new java.util.Properties();var tag=boss.saveWithoutId(new CompoundTag());p.setProperty("uuid",boss.getUUID().toString());p.setProperty("owner",tag.getUUID("WallOwner").toString());p.setProperty("heading",Integer.toString(tag.getInt("WallHeading")));p.setProperty("hp",Float.toString(boss.getHealth()));p.setProperty("x",Double.toString(boss.getX()));p.setProperty("y",Double.toString(boss.getY()));p.setProperty("z",Double.toString(boss.getZ()));p.setProperty("tears",Integer.toString(carried(Items.GHAST_TEAR)));try(var out=java.nio.file.Files.newOutputStream(checkpoint())){p.store(out,"QA comparison only; never restored into entity data");}}
    private static int carried(net.minecraft.world.item.Item what){int n=0;var inv=actor.getInventory();for(int i=0;i<inv.getContainerSize();i++){var st=inv.getItem(i);if(st.is(what))n+=st.getCount();}return n;}
    private static void holdArea(BlockPos at,int radius){var c=new net.minecraft.world.level.ChunkPos(at);for(int x=c.x-radius;x<=c.x+radius;x++)for(int z=c.z-radius;z<=c.z+radius;z++){if(world.setChunkForced(x,z,true))HELD.add(new net.minecraft.world.level.ChunkPos(x,z));else if(world.getForcedChunks().contains(net.minecraft.world.level.ChunkPos.asLong(x,z)))HELD.add(new net.minecraft.world.level.ChunkPos(x,z));}}
    @SubscribeEvent public static void register(net.minecraftforge.event.RegisterCommandsEvent e){
      e.getDispatcher().register(net.minecraft.commands.Commands.literal("wallcoldqa").requires(x->x.hasPermission(4)).executes(c->{
       if(used)return 0;world=c.getSource().getServer().getLevel(net.minecraft.world.level.Level.NETHER);need(world!=null&&world.getSeed()==12001,"wrong seed/world");
       resume=java.nio.file.Files.exists(checkpoint());used=active=true;start=world.getGameTime();phase=1; holdArea(LIP,2);System.out.println("WALL_COLD_BEGIN resume="+resume+" seed="+world.getSeed()+" lip="+LIP+" assistingOnlyChunkLoads=true");return 1;
      }));
    }
    private static void potion(){actor.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE,2200,3));actor.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.REGENERATION,2200,1));actor.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE,2200));}
    private static void fail(Exception ex){active=false;System.out.println("WALL_COLD_HOLD "+ex);ex.printStackTrace();}
    private static boolean attack(long tick){
      var tag=boss.saveWithoutId(new CompoundTag());var dir=Direction.from2DDataValue(tag.getInt("WallHeading"));var target=boss.position().add(dir.getStepX()*2.5,0,dir.getStepZ()*2.5);
      if(actor.position().distanceToSqr(target)>.4){actor.connection.teleport(target.x,target.y,target.z,0,0);return false;}if(actor.getAttackStrengthScale(0)<.95)return false;
      float hp=boss.getHealth();actor.attack(boss);if(boss.getHealth()>=hp)return false;System.out.println("WALL_COLD_NATIVE_HIT "+hp+"->"+boss.getHealth()+" tick="+tick);return true;
    }
    @SubscribeEvent public static void cold(TickEvent.ServerTickEvent event){if(event.phase!=TickEvent.Phase.END||!active)return;try{
      long tick=world.getGameTime();need(tick-start<1700,"bounded timeout phase="+phase);
      if(phase==1){
       for(var c:HELD)if(world.getChunkSource().getChunkNow(c.x,c.z)==null)return;
       if(!world.isPositionEntityTicking(LIP))return;
       if(resume){var r=saved();var pos=new BlockPos((int)Math.floor(Double.parseDouble(r.getProperty("x"))),(int)Math.floor(Double.parseDouble(r.getProperty("y"))),(int)Math.floor(Double.parseDouble(r.getProperty("z"))));holdArea(pos,1);actor=join(world.getServer().overworld(),new GameProfile(ID,"WallColdActor"),new BlockPos(8,200,8));actor.setGameMode(GameType.SURVIVAL);actor.teleportTo(world,pos.getX()+.5,pos.getY()+1,pos.getZ()+.5,0,0);potion();request=tick;phase=6;return;}
       need(world.getBlockState(LIP).is(Blocks.NETHERRACK)||world.getBlockState(LIP).is(Blocks.BLACKSTONE)||world.getBlockState(LIP).is(Blocks.BASALT),"natural lip ground not provided");boolean lava=false;for(Direction d:Direction.Plane.HORIZONTAL)lava|=world.getFluidState(LIP.relative(d)).is(net.minecraft.tags.FluidTags.LAVA);need(lava,"natural lip has no neighboring lava");
       System.out.println("WALL_COLD_NATURAL_LIP block="+world.getBlockState(LIP)+" lava="+lava+" no terrain modifications");
       actor=join(world.getServer().overworld(),new GameProfile(ID,"WallColdActor"),new BlockPos(8,200,8));actor.setGameMode(GameType.SURVIVAL);actor.teleportTo(world,LIP.getX()+.5,LIP.getY()+1,LIP.getZ()+.5,0,0);actor.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.GHAST_TEAR,2));potion();request=tick;phase=2;return;
      }
      if(phase==2&&tick-request>=8){
       actor.setOnGround(true);actor.setShiftKeyDown(true);var result=actor.gameMode.useItemOn(actor,world,actor.getMainHandItem(),InteractionHand.MAIN_HAND,new BlockHitResult(new Vec3(LIP.getX()+.5,LIP.getY()+1,LIP.getZ()+.5),Direction.UP,LIP,false));need(result.consumesAction()&&carried(Items.GHAST_TEAR)==2,"native click/escrow");request=tick;phase=3;return;
      }
      if(phase==3){var found=world.getEntitiesOfClass(WallOfFlesh.class,new net.minecraft.world.phys.AABB(LIP).inflate(32),v->v.isAlive());need(tick-request<210,"scheduled Wall absent");if(found.isEmpty())return;need(found.size()==1&&carried(Items.GHAST_TEAR)==1,"spawn or tear count");boss=found.get(0);need(owned(),"not managed");actor.getInventory().setItem(1,new ItemStack(Items.GHAST_TEAR,1));actor.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.NETHERITE_SWORD));actor.setShiftKeyDown(false);request=tick;phase=4;System.out.println("WALL_COLD_SPAWN uuid="+boss.getUUID()+" pos="+boss.position()+" managed="+owned());return;}
      if(phase==4){need(boss.isAlive()&&owned(),"boss disappeared before managed damage");if(tick-request<20||!attack(tick))return;need(boss.getHealth()>0&&boss.getHealth()<boss.getMaxHealth(),"damage failed");savePoint();active=false;var nbt=boss.saveWithoutId(new CompoundTag());System.out.println("WALL_COLD_FIRST hp="+boss.getHealth()+" owner="+nbt.getUUID("WallOwner")+" heading="+nbt.getInt("WallHeading")+" id="+boss.getUUID()+" managed="+owned()+" tears="+carried(Items.GHAST_TEAR)+" rhythm="+rhythm());return;}
      if(phase==6){var r=saved();var entity=world.getEntity(UUID.fromString(r.getProperty("uuid")));if(entity==null){need(tick-request<400,"same UUID not loaded after cold start");return;}need(entity instanceof WallOfFlesh,"wrong type");boss=(WallOfFlesh)entity;var tag=boss.saveWithoutId(new CompoundTag());float expected=Float.parseFloat(r.getProperty("hp"));need(boss.isAlive()&&boss.getHealth()<boss.getMaxHealth()&&Math.abs(boss.getHealth()-expected)<.001,"health recovered/changed");need(tag.getUUID("WallOwner").toString().equals(r.getProperty("owner"))&&tag.getInt("WallHeading")==Integer.parseInt(r.getProperty("heading"))&&owned(),"owner/heading/scheduler reservation lost");need(carried(Items.GHAST_TEAR)==Integer.parseInt(r.getProperty("tears")),"inventory changed");System.out.println("WALL_COLD_RESUME id="+boss.getUUID()+" hp="+boss.getHealth()+" owner="+tag.getUUID("WallOwner")+" heading="+tag.getInt("WallHeading")+" managed="+owned()+" tears="+carried(Items.GHAST_TEAR)+" rhythm="+rhythm());actor.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.NETHERITE_SWORD));request=tick;phase=7;return;}
      if(phase==7){need(boss.isAlive()&&owned(),"resumed wall disappeared");if(tick-request<20||!attack(tick))return;System.out.println("WALL_COLD_PASS hp="+boss.getHealth()+" owned="+owned()+" sameUUID="+boss.getUUID());active=false;leave(actor);for(var c:HELD)world.setChunkForced(c.x,c.z,false);return;}
    }catch(Exception ex){fail(ex);}}
}
