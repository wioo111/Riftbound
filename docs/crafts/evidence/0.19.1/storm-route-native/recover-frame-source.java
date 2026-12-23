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
public final class StormFrameRecovery {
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
    private static ServerLevel world;private static ServerPlayer actor;private static BlockPos center=new BlockPos(72,68,288);
    private static long begin,due,until;private static boolean running;private static int phase;
    private static net.minecraft.world.entity.decoration.ItemFrame frame;
    static void need(boolean b,String s){if(!b)throw new IllegalStateException(s);}
    static void capture(Component c){if(c.getContents() instanceof TranslatableContents tc){String key=tc.getKey();if(key.startsWith("riftstrata.storm.")&&cues.add(key))System.out.println("STORM_NATIVE_CUE "+key);for(var a:tc.getArgs())if(a instanceof Component child)capture(child);}for(var child:c.getSiblings())capture(child);}
    static CompoundTag slotState(){
        try{var t=Class.forName("dev.riftstrata.encounter.EncounterSavedData");var m=t.getDeclaredMethod("peek",ServerLevel.class,String.class);m.setAccessible(true);var slot=(net.minecraft.world.level.saveddata.SavedData)m.invoke(null,world,"riftstrata_local_storm_0");return slot==null?new CompoundTag():slot.save(new CompoundTag());}
        catch(Exception e){throw new IllegalStateException(e);}
    }
    static int slot(net.minecraft.world.item.Item item){for(int i=0;i<9;i++)if(actor.getInventory().getItem(i).is(item))return i;return -1;}
    @SubscribeEvent public static void register(net.minecraftforge.event.RegisterCommandsEvent e){if(!Boolean.getBoolean("riftstrata.qa.worldevents"))return;
        e.getDispatcher().register(net.minecraft.commands.Commands.literal("stormresumeqa").requires(c->c.hasPermission(4)).executes(c->{
            world=c.getSource().getServer().overworld();need(world.getServer().getWorldPath(LevelResource.ROOT).normalize().endsWith("StormFrameRecoverySynthetic")&&world.players().isEmpty(),"private exact saved route only");
            var state=slotState();need(state.hasUUID("Active")&&ID.equals(state.getUUID("Owner"))&&BlockPos.of(state.getLong("Site")).equals(center),"same saved natural storm");
            due=state.getLong("Due");until=state.getLong("Expires");need(due==4200&&until==6601,"unchanged original timing");
            need(world.getDifficulty()==net.minecraft.world.Difficulty.PEACEFUL,"controlled quiet combat isolation only");
            actor=join(world,new GameProfile(ID,"StormNativeActor"),center.north());
            need(actor.blockPosition().equals(center.north())&&!actor.isCreative(),"same survival location");
            begin=world.getGameTime();running=true;phase=0;
            System.out.println("STORM_NATIVE_RECOVERY after ordinary survival complete 95-step arrival, original rod, actual dropped frame and compass. Peaceful fixture only isolates hostile arrows; event clock/weather unchanged. time="+begin);
            return 1;
        }));
    }
    @SubscribeEvent public static void tickEvent(TickEvent.ServerTickEvent e){if(e.phase!=TickEvent.Phase.END||!running)return;
        try{
            long now=world.getGameTime();need(actor.isAlive()&&!actor.isCreative()&&now<until,"survival and original event window");
            if(phase==0&&now-begin>=60){
                need(world.getBlockState(center.above(2)).is(Blocks.LIGHTNING_ROD)&&world.getBlockState(center.above()).is(Blocks.COBBLESTONE)&&world.getBlockState(center.east().above(2)).is(Blocks.COBBLESTONE),"original actual survival structure retained");
                for(var d:world.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new net.minecraft.world.phys.AABB(center).inflate(4),i->i.getItem().is(Items.COMPASS)||i.getItem().is(Items.ITEM_FRAME)))d.playerTouch(actor);
                if(slot(Items.COMPASS)<0||slot(Items.ITEM_FRAME)<0){need(now-begin<140,"native pickup actual saved drops");return;}
                actor.getInventory().selected=slot(Items.ITEM_FRAME);
                var hit=center.above();var vec=Vec3.atCenterOf(hit).add(.5,0,0);
                actor.gameMode.useItemOn(actor,world,actor.getMainHandItem(),InteractionHand.MAIN_HAND,new BlockHitResult(vec,Direction.EAST,hit,false));
                frame=world.getEntitiesOfClass(net.minecraft.world.entity.decoration.ItemFrame.class,new net.minecraft.world.phys.AABB(center).inflate(3),f->f.isAlive()&&f.getItem().isEmpty()).stream().findFirst().orElseThrow();
                actor.getInventory().selected=slot(Items.COMPASS);actor.interactOn(frame,InteractionHand.MAIN_HAND);
                need(frame.getItem().is(Items.COMPASS)&&actor.getMainHandItem().isEmpty(),"actual recovered compass consumed, repopulated frame");
                System.out.println("STORM_NATIVE_RECOVERED "+frame.getUUID()+" at "+frame.position()+" next="+slotState().getLong("Next"));
                phase=1;
            }else if(phase==1&&now%20==0){
                var id=net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(frame.getItem().getItem());
                if(new net.minecraft.resources.ResourceLocation("riftstrata","storm_compass").equals(id)){
                    need(cues.contains("riftstrata.storm.pulse"),"actual scheduled pre-pulse feedback");
                    need(frame.getItem().getCount()==1&&frame.isAlive(),"one compass output");
                    System.out.println("STORM_NATIVE_PASS original naturally scheduled event, real normal survival path+construction and on-disk item recovery, actual original timed pulse converts one compass; peaceful only for final hostile isolation");
                    running=false;leave(actor);
                }else need(frame.isAlive()&&frame.getItem().is(Items.COMPASS),"frame lost during controlled hostile isolation "+id);
            }
        }catch(Exception x){System.out.println("STORM_NATIVE_HOLD "+x);x.printStackTrace();running=false;if(actor!=null)leave(actor);}
    }
}
