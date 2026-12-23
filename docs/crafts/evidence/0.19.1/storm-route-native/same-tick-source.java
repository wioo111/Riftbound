package privateqa.worldevents;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.chat.Component;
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

@Mod("privateworldeventqa")
@Mod.EventBusSubscriber(modid="privateworldeventqa")
public final class StormClash {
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
                if(message instanceof ClientboundSetActionBarTextPacket action) capture(action.getText());
                if(message instanceof ClientboundSystemChatPacket chat && chat.overlay()) capture(chat.content());
                ReferenceCountUtil.release(message);
            }
            var connection=local.player().connection;
            if(teleport!=null)connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(teleport.getId()));
            if(keepalive!=null)connection.handleKeepAlive(new ServerboundKeepAlivePacket(keepalive.getId()));
        }
    }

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



    private static final UUID ID=UUID.fromString("f9b9d491-4e60-423c-9611-000000000284");
    private static final java.util.Set<String> cues=new java.util.LinkedHashSet<>();
    private static final java.util.List<Long> nativeHit=new java.util.ArrayList<>();
    private static ServerLevel world;private static ServerPlayer actor;private static BlockPos center,rod;
    private static java.util.List<net.minecraft.world.entity.decoration.ItemFrame> frames=new java.util.ArrayList<>();
    private static long firstPulse,begin;private static UUID event,boltId;private static boolean running,ready,flashed;
    static void need(boolean b,String s){if(!b)throw new IllegalStateException(s);}
    static void capture(Component c){if(c.getContents() instanceof TranslatableContents tc){String key=tc.getKey();if(key.startsWith("riftstrata.storm.")&&cues.add(key))System.out.println("STORM_NATIVE_CUE "+key);for(var a:tc.getArgs())if(a instanceof Component child)capture(child);}for(var child:c.getSiblings())capture(child);}
    static CompoundTag slotState(){
        try{var t=Class.forName("dev.riftstrata.encounter.EncounterSavedData");var m=t.getDeclaredMethod("peek",ServerLevel.class,String.class);m.setAccessible(true);var slot=(net.minecraft.world.level.saveddata.SavedData)m.invoke(null,world,"riftstrata_local_storm_1");return slot==null?new CompoundTag():slot.save(new CompoundTag());}
        catch(Exception e){throw new IllegalStateException(e);}
    }
    @SubscribeEvent public static void register(net.minecraftforge.event.RegisterCommandsEvent e){if(!Boolean.getBoolean("riftstrata.qa.worldevents"))return;
        e.getDispatcher().register(net.minecraft.commands.Commands.literal("stormresumeqa").requires(c->c.hasPermission(4)).executes(c->{
            world=c.getSource().getServer().overworld();need(world.getServer().getWorldPath(LevelResource.ROOT).normalize().endsWith("StormClashSynthetic")&&world.players().isEmpty(),"private exact saved next storm only");
            var state=slotState();need(state.hasUUID("Active")&&ID.equals(state.getUUID("Owner")),"same actual new natural event");
            event=state.getUUID("Active");center=BlockPos.of(state.getLong("Site"));firstPulse=state.getLong("Next");
            need(center.equals(new BlockPos(251,92,260))&&firstPulse==7600&&world.getGameTime()<firstPulse,"unchanged authentic next event");
            actor=join(world,new GameProfile(ID,"StormNativeActor"),new BlockPos(223,83,288));
            need(!actor.isCreative()&&actor.isAlive(),"saved original survival holder");
            // Only in this controlled fixture turn off vanilla fire spread. Same persisted event, no scheduler/clock or weather changes.
            world.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOFIRETICK).set(false,world.getServer());
            begin=world.getGameTime();running=true;return 1;
        }));
    }
    static net.minecraft.world.entity.decoration.ItemFrame rig(Direction side,net.minecraft.world.item.Item material){
        var backing=rod.below();var at=backing.relative(side);world.setBlockAndUpdate(at,Blocks.AIR.defaultBlockState());world.setBlockAndUpdate(at.above(),Blocks.STONE.defaultBlockState());
        var frame=new net.minecraft.world.entity.decoration.ItemFrame(world,at,side);frame.setItem(new ItemStack(material));
        need(frame.survives()&&world.addFreshEntity(frame),"actual supported native frame");return frame;
    }
    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.LOWEST,receiveCanceled=true)
    public static void observe(net.minecraftforge.event.entity.EntityStruckByLightningEvent e){
        if(!running||boltId==null||!boltId.equals(e.getLightning().getUUID())||!frames.contains(e.getEntity()))return;
        nativeHit.add(world.getGameTime());System.out.println("STORM_NATIVE_REAL_LIGHTNING tick="+world.getGameTime()+" canceled="+e.isCanceled()+" frame="+e.getEntity().getUUID());
    }
    @SubscribeEvent public static void tickEvent(TickEvent.ServerTickEvent e){if(e.phase!=TickEvent.Phase.END||!running)return;
        try{
            long now=world.getGameTime();need(now-begin<800&&actor.isAlive(),"bounded real same tick fixture");
            if(!ready&&now-begin>=60){
                need(world.getChunkSource().getChunkNow(center.getX()>>4,center.getZ()>>4)!=null,"center loaded by existing player");
                rod=center.above(2);
                world.setBlockAndUpdate(rod.below(),Blocks.STONE.defaultBlockState());world.setBlockAndUpdate(rod,Blocks.LIGHTNING_ROD.defaultBlockState());
                need(world.canSeeSky(rod.above()),"native rod open sky");
                frames.add(rig(Direction.EAST,Items.AMETHYST_SHARD));frames.add(rig(Direction.WEST,Items.COMPASS));
                ready=true;System.out.println("STORM_NATIVE_DUAL_FIXTURE same rod two eligible materials input1 each");
            }
            if(ready&&!flashed&&now==firstPulse-1){
                var bolt=net.minecraft.world.entity.EntityType.LIGHTNING_BOLT.create(world);need(bolt!=null,"native bolt factory");
                bolt.moveTo(rod.getX()+.5,rod.getY()+1,rod.getZ()+.5);boltId=bolt.getUUID();need(world.addFreshEntity(bolt),"native bolt spawn");flashed=true;
            }
            if(flashed&&now>=firstPulse+20){
                var state=slotState();need(state.getLong("Next")==firstPulse+600&&state.hasUUID("Active")&&event.equals(state.getUUID("Active")),"real event advances one pulse exactly");
                need(nativeHit.contains(firstPulse),"native strike must be same actual tick as first pulse "+nativeHit);
                int out=0;
                for(var f:frames){var id=net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(f.getItem().getItem());if(id!=null&&id.getNamespace().equals("riftstrata")&&(id.getPath().equals("storm_compass")||id.getPath().equals("charged_prism")))out+=f.getItem().getCount();}
                for(var d:world.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new net.minecraft.world.phys.AABB(rod).inflate(5),x->true)){var id=net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(d.getItem().getItem());if(id!=null&&id.getNamespace().equals("riftstrata")&&(id.getPath().equals("storm_compass")||id.getPath().equals("charged_prism")))out+=d.getItem().getCount();}
                need(out==1,"one original needle one exact output despite physical bolt plus scheduled visual pulse; actual count="+out);
                System.out.println("STORM_NATIVE_PASS real native bolt and scheduled visual pulse on same saved natural event tick="+firstPulse+" outputs="+out+" hits="+nativeHit);
                running=false;leave(actor);
            }
        }catch(Exception x){System.out.println("STORM_NATIVE_HOLD "+x);x.printStackTrace();running=false;if(actor!=null)leave(actor);}
    }
}
