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
public final class StormTrackerCold {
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
    private static ServerLevel world;private static ServerPlayer actor;private static ServerPlayer second;
    private static BlockPos center,frameAt;private static UUID prior;private static long begin,phaseBegin,firstNext;
    private static int phase;private static boolean running;private static java.util.ArrayDeque<BlockPos> ret;
    private static net.minecraft.world.entity.decoration.ItemFrame frame;
    private static net.minecraft.world.item.Item compass,prism,lance;
    private static void need(boolean b,String s){if(!b)throw new IllegalStateException(s);}
    static void capture(Component c){
        if(c.getContents() instanceof TranslatableContents tc){
            String key=tc.getKey();
            if(key.startsWith("riftstrata.storm.")&&cues.add(key))System.out.println("STORM_NATIVE_CUE "+key);
            for(var a:tc.getArgs())if(a instanceof Component child)capture(child);
        }
        for(var child:c.getSiblings())capture(child);
    }
    static CompoundTag slotState(int i){
        try{
            var t=Class.forName("dev.riftstrata.encounter.EncounterSavedData");
            var m=t.getDeclaredMethod("peek",ServerLevel.class,String.class);m.setAccessible(true);
            var slot=(net.minecraft.world.level.saveddata.SavedData)m.invoke(null,world,"riftstrata_local_storm_"+i);
            return slot==null?new CompoundTag():slot.save(new CompoundTag());
        }catch(Exception e){throw new IllegalStateException(e);}
    }
    static net.minecraft.world.item.Item item(String id){
        return net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation("riftstrata",id));
    }
    static boolean getDrop(ServerPlayer p,net.minecraft.world.item.Item item){
        for(var drop:world.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new net.minecraft.world.phys.AABB(frameAt).inflate(4),i->i.getItem().is(item))) drop.playerTouch(p);
        return p.getInventory().countItem(item)>0;
    }
    static void select(ServerPlayer p,net.minecraft.world.item.Item i){
        for(int k=0;k<9;k++)if(p.getInventory().getItem(k).is(i)){p.getInventory().selected=k;return;}
        throw new IllegalStateException("item not found on hotbar "+i);
    }
    @SubscribeEvent public static void register(net.minecraftforge.event.RegisterCommandsEvent e){
        if(!Boolean.getBoolean("riftstrata.qa.worldevents"))return;
        e.getDispatcher().register(net.minecraft.commands.Commands.literal("stormresumeqa").requires(c->c.hasPermission(4)).executes(c->{
            world=c.getSource().getServer().overworld();
            need(world.getServer().getWorldPath(LevelResource.ROOT).normalize().endsWith("StormTrackerColdSynthetic")&&world.players().isEmpty(),"private saved synthetic world only");
            var state=slotState(0);need(state.hasUUID("Active")&&ID.equals(state.getUUID("Owner")),"persisted original active record");
            prior=state.getUUID("Active");center=BlockPos.of(state.getLong("Site"));firstNext=state.getLong("Next");
            compass=item("storm_compass");prism=item("charged_prism");lance=item("prism_lance");
            actor=join(world,new GameProfile(ID,"StormNativeActor"),center.north());
            need(!actor.isCreative()&&actor.isAlive()&&actor.blockPosition().distSqr(center)<64,"same original survival actor location");
            phase=-1;begin=world.getGameTime();running=true;return 1;
        }));
    }
    static void next(int p){phase=p;phaseBegin=world.getGameTime();}
    @SubscribeEvent public static void tickEvent(TickEvent.ServerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!running)return;
        try{
            long now=world.getGameTime(); need(actor.isAlive(),"survival actor alive");need(now-begin<7000,"bounded native tracker sequence");
            if(phase==-1 && now-begin>=80){
                frame=world.getEntitiesOfClass(net.minecraft.world.entity.decoration.ItemFrame.class,new net.minecraft.world.phys.AABB(center).inflate(5),f->f.getItem().is(compass)).stream().findFirst().orElseThrow();
                frameAt=frame.getPos();
                need(frame.getItem().getCount()==1,"cold exact converted compass frame");
                actor.getInventory().selected=0;actor.attack(frame);
                next(0);
                System.out.println("STORM_NATIVE_COLD_FRAME uuid="+frame.getUUID()+" original="+prior+" next="+firstNext);
            }else if(phase==0 && now-phaseBegin>=10){
                if(!getDrop(actor,compass)){need(now-phaseBegin<100,"real compass pickup");return;}
                select(actor,compass);
                actor.gameMode.useItem(actor,world,actor.getMainHandItem(),InteractionHand.MAIN_HAND);
                var n=actor.getMainHandItem().getTag();
                need(n!=null&&n.hasUUID("RiftstrataStormLock")&&prior.equals(n.getUUID("RiftstrataStormLock"))&&n.getLong("RiftstrataStormTarget")==center.asLong(),"real compass pins same persisted storm");
                need(frame.isAlive()&&frame.getItem().isEmpty(),"same original frame remains and original compass only removed once");
                // Ordinary materials supplied to controlled survival pair, no change to weather/event state.
                second=join(world,new GameProfile(UUID.fromString("f9b9d491-4e60-423c-9611-000000000285"),"StormSecondActor"),actor.blockPosition().north());
                second.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));
                second.getInventory().setItem(0,new ItemStack(Items.AMETHYST_SHARD));
                second.getInventory().selected=0;
                second.interactOn(frame,InteractionHand.MAIN_HAND);
                need(frame.getItem().is(Items.AMETHYST_SHARD)&&second.getMainHandItem().isEmpty(),"second player inserts shard and pays once");
                next(1);
            }else if(phase==1){
                if(!frame.isAlive())throw new IllegalStateException("real frame lost");
                if(!frame.getItem().is(prism)){need(now-phaseBegin<800,"next native pulse");return;}
                need(frame.getItem().getCount()==1&&actor.getInventory().countItem(compass)==1,"only one converted output, original compass preserved");
                second.getInventory().selected=0;second.attack(frame);next(2);
            }else if(phase==2&&now-phaseBegin>=10){
                if(!getDrop(second,prism)){need(now-phaseBegin<100,"real charged prism pickup");return;}
                select(second,prism);var tool=new ItemStack(lance);tool.setDamageValue(200);
                second.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND,tool);second.setShiftKeyDown(true);
                second.gameMode.useItem(second,world,second.getMainHandItem(),InteractionHand.MAIN_HAND);
                need(second.getOffhandItem().getDamageValue()==116&&second.getMainHandItem().isEmpty(),"actual charge repair exactly84 cost1");
                // Controlled normal weather clear to exercise expiry; do not seed or mutate event storage.
                world.setWeatherParameters(12000,0,false,false);world.setRainLevel(0);world.setThunderLevel(0);
                select(actor,compass);actor.gameMode.useItem(actor,world,actor.getMainHandItem(),InteractionHand.MAIN_HAND);
                need(!actor.getMainHandItem().getOrCreateTag().contains("RiftstrataStormTarget")&&actor.getMainHandItem().getCount()==1,"clear target and preserve compass");
                next(3);
            }else if(phase==3&&now-phaseBegin>=80){
                need(!slotState(0).hasUUID("Active"),"prior active event cleared only by ticking");
                // Walk the same terrain back to the original departure, outside the old 128-block exclusion for prospective sites.
                ret=new java.util.ArrayDeque<>(java.util.List.of(new BlockPos(72,68,285),new BlockPos(72,68,284),new BlockPos(72,68,283),new BlockPos(72,68,282),new BlockPos(72,68,281),new BlockPos(72,68,280),new BlockPos(72,68,279),new BlockPos(72,68,278),new BlockPos(72,68,277),new BlockPos(72,68,276),new BlockPos(72,68,275),new BlockPos(72,68,274),new BlockPos(72,68,273),new BlockPos(72,68,272),new BlockPos(72,68,271),new BlockPos(72,68,270),new BlockPos(72,68,269),new BlockPos(72,68,268),new BlockPos(72,68,267),new BlockPos(72,68,266),new BlockPos(72,68,265),new BlockPos(72,67,264),new BlockPos(72,68,263),new BlockPos(72,68,262),new BlockPos(72,68,261),new BlockPos(72,68,260),new BlockPos(72,68,259),new BlockPos(72,68,258),new BlockPos(72,68,257),new BlockPos(73,68,257),new BlockPos(73,68,256),new BlockPos(73,68,255),new BlockPos(73,68,254),new BlockPos(73,68,253),new BlockPos(73,68,252),new BlockPos(73,68,251),new BlockPos(73,68,250),new BlockPos(73,68,249),new BlockPos(73,68,248),new BlockPos(73,68,247),new BlockPos(73,68,246),new BlockPos(73,68,245),new BlockPos(73,68,244),new BlockPos(74,68,244),new BlockPos(74,67,243),new BlockPos(74,67,242),new BlockPos(74,67,241),new BlockPos(74,67,240),new BlockPos(74,67,239),new BlockPos(74,67,238),new BlockPos(74,67,237),new BlockPos(74,67,236),new BlockPos(74,67,235),new BlockPos(74,67,234),new BlockPos(74,67,233),new BlockPos(74,67,232),new BlockPos(74,67,231),new BlockPos(74,67,230),new BlockPos(74,67,229),new BlockPos(74,67,228),new BlockPos(73,67,228),new BlockPos(72,66,228),new BlockPos(72,65,227),new BlockPos(71,65,227),new BlockPos(71,65,226),new BlockPos(71,64,225),new BlockPos(71,64,224),new BlockPos(71,65,223),new BlockPos(71,66,222),new BlockPos(71,67,221),new BlockPos(71,67,220),new BlockPos(71,66,219),new BlockPos(71,66,218),new BlockPos(71,66,217),new BlockPos(71,66,216),new BlockPos(71,66,215),new BlockPos(71,66,214),new BlockPos(71,66,213),new BlockPos(71,66,212),new BlockPos(71,66,211),new BlockPos(72,66,211),new BlockPos(72,66,210),new BlockPos(72,66,209),new BlockPos(72,66,208),new BlockPos(72,66,207),new BlockPos(72,66,206),new BlockPos(72,66,205),new BlockPos(73,66,205),new BlockPos(73,65,204),new BlockPos(73,66,203),new BlockPos(73,66,202),new BlockPos(73,66,201),new BlockPos(73,66,200),new BlockPos(72,66,200)));
                second.setMaxUpStep(1.01f);next(5);
            }else if(phase==5){
                if(!ret.isEmpty()){
                    var dest=Vec3.atBottomCenterOf(ret.peekFirst());var d=dest.subtract(second.position());
                    var flat=new Vec3(d.x,0,d.z);
                    if(flat.lengthSqr()<.014)ret.removeFirst();
                    else{var step=flat.normalize().scale(Math.min(.24,flat.length()));second.move(net.minecraft.world.entity.MoverType.SELF,new Vec3(step.x,Math.min(0,d.y*.1),step.z));}
                    need(now-phaseBegin<1500,"second actual dry return route");return;
                }
                need(second.blockPosition().distSqr(new BlockPos(72,66,200))<4,"second actual return to opening");
                System.out.println("STORM_NATIVE_SECOND_RETURN natural dry 95-step route reversed by second player");
                // Exact independent controlled new weather input; original scheduler selects site, never inserted by QA.
                world.setWeatherParameters(0,18000,true,true);world.setRainLevel(1);world.setThunderLevel(1);
                next(4);
            }else if(phase==4){
                select(actor,compass);
                var n=actor.getMainHandItem().getTag();
                if(n!=null&&n.hasUUID("RiftstrataStormLock")&&!prior.equals(n.getUUID("RiftstrataStormLock"))){
                    var id=n.getUUID("RiftstrataStormLock");
                    boolean known=false;
                    for(int i=0;i<4;i++){var slot=slotState(i);known|=slot.hasUUID("Active")&&id.equals(slot.getUUID("Active"))&&slot.getLong("Site")==n.getLong("RiftstrataStormTarget");}
                    need(known&&actor.getMainHandItem().getCount()==1,"same actual compass automatically rebinds to true new storm");
                    System.out.println("STORM_NATIVE_PASS cold original frame compass+second player actual shard repair, clear and automatic new event="+id);
                    running=false;leave(second);leave(actor);
                }else need(now-phaseBegin<1900,"actual second natural event with eligible distant site");
            }
        }catch(Exception x){System.out.println("STORM_NATIVE_HOLD "+x);x.printStackTrace();running=false;if(second!=null)leave(second);if(actor!=null)leave(actor);}
    }
}
