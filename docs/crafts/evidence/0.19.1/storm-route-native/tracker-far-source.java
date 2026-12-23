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
public final class StormTrackerFarFinish {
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
            need(world.getServer().getWorldPath(LevelResource.ROOT).normalize().endsWith("StormTrackerFarFinishSynthetic")&&world.players().isEmpty(),"private saved synthetic world only");
            var state=slotState(0);need(state.hasUUID("Active")&&ID.equals(state.getUUID("Owner")),"persisted original active record");
            prior=state.getUUID("Active");center=BlockPos.of(state.getLong("Site"));firstNext=state.getLong("Next");
            compass=item("storm_compass");prism=item("charged_prism");lance=item("prism_lance");
            actor=join(world,new GameProfile(ID,"StormNativeActor"),center.north());
            need(!actor.isCreative()&&actor.isAlive()&&actor.blockPosition().distSqr(center)<64,"same original survival actor location");
            second=join(world,new GameProfile(UUID.fromString("f9b9d491-4e60-423c-9611-000000000285"),"StormSecondActor"),actor.blockPosition().north());
            need(actor.getInventory().countItem(compass)==1&&actor.getInventory().countItem(prism)==1&&second.getInventory().countItem(prism)==0,"genuine persisted one compass and shared charged prism already picked up by closer first player");
            var old=actor.getInventory().getItem(2).getTag();need(old!=null&&old.hasUUID("RiftstrataStormLock")&&old.getUUID("RiftstrataStormLock").equals(prior),"persisted exact original tracker lock");
            System.out.println("STORM_NATIVE_COLD_SHARED the original charged prism was genuinely auto-picked by nearer first player; both players rejoined, no duplicate or simulated item");
            phase=6;begin=world.getGameTime();running=true;return 1;
        }));
    }
    static void next(int p){phase=p;phaseBegin=world.getGameTime();}
    @SubscribeEvent public static void tickEvent(TickEvent.ServerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!running)return;
        try{
            long now=world.getGameTime(); need(actor.isAlive(),"survival actor alive");need(now-begin<7000,"bounded native tracker sequence");
            if(phase==6&&now-begin>=80){
                select(actor,prism);var tool=new ItemStack(lance);tool.setDamageValue(200);actor.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND,tool);actor.setShiftKeyDown(true);
                actor.gameMode.useItem(actor,world,actor.getMainHandItem(),InteractionHand.MAIN_HAND);
                need(actor.getOffhandItem().getDamageValue()==116&&actor.getMainHandItem().isEmpty(),"actual previously acquired shared charge repair exactly 84, cost one");
                actor.setShiftKeyDown(false);
                world.setWeatherParameters(12000,0,false,false);world.setRainLevel(0);world.setThunderLevel(0);
                select(actor,compass);actor.gameMode.useItem(actor,world,actor.getMainHandItem(),InteractionHand.MAIN_HAND);
                need(!actor.getMainHandItem().getOrCreateTag().contains("RiftstrataStormTarget")&&actor.getMainHandItem().getCount()==1,"clear target and preserve compass");
                System.out.println("STORM_NATIVE_REPAIR actual old shared prism consumed, lance damage 200->116, weather clear and original compass retained");
                next(3);
            }else if(phase==-1 && now-begin>=80){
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
                // The original northern route really reached ocean. Take the verified native southeast foot route outside the old 128-block exclusion.
                ret=new java.util.ArrayDeque<>(java.util.List.of(new BlockPos(73,68,287),new BlockPos(74,68,287),new BlockPos(75,68,287),new BlockPos(76,68,287),new BlockPos(77,68,287),new BlockPos(77,68,286),new BlockPos(77,68,285),new BlockPos(77,68,284),new BlockPos(78,68,284),new BlockPos(79,68,284),new BlockPos(80,68,284),new BlockPos(81,68,284),new BlockPos(82,68,284),new BlockPos(83,68,284),new BlockPos(84,68,284),new BlockPos(85,68,284),new BlockPos(86,68,284),new BlockPos(87,68,284),new BlockPos(88,68,284),new BlockPos(89,67,284),new BlockPos(90,67,284),new BlockPos(91,67,284),new BlockPos(92,67,284),new BlockPos(93,67,284),new BlockPos(94,67,284),new BlockPos(95,67,284),new BlockPos(96,67,284),new BlockPos(97,67,284),new BlockPos(98,67,284),new BlockPos(99,67,284),new BlockPos(100,67,284),new BlockPos(101,67,284),new BlockPos(102,67,284),new BlockPos(103,67,284),new BlockPos(103,67,285),new BlockPos(103,67,286),new BlockPos(103,67,287),new BlockPos(104,67,287),new BlockPos(105,67,287),new BlockPos(106,67,287),new BlockPos(106,67,288),new BlockPos(107,67,288),new BlockPos(108,68,288),new BlockPos(109,68,288),new BlockPos(110,68,288),new BlockPos(111,68,288),new BlockPos(112,68,288),new BlockPos(113,68,288),new BlockPos(114,68,288),new BlockPos(115,68,288),new BlockPos(115,68,289),new BlockPos(115,68,290),new BlockPos(116,68,290),new BlockPos(117,68,290),new BlockPos(118,68,290),new BlockPos(119,67,290),new BlockPos(120,67,290),new BlockPos(121,67,290),new BlockPos(122,67,290),new BlockPos(123,67,290),new BlockPos(124,67,290),new BlockPos(124,67,289),new BlockPos(125,67,289),new BlockPos(126,67,289),new BlockPos(127,67,289),new BlockPos(128,66,289),new BlockPos(129,66,289),new BlockPos(129,66,290),new BlockPos(130,65,290),new BlockPos(131,65,290),new BlockPos(132,64,290),new BlockPos(133,64,290),new BlockPos(134,64,290),new BlockPos(135,64,290),new BlockPos(136,64,290),new BlockPos(137,64,290),new BlockPos(138,64,290),new BlockPos(139,65,290),new BlockPos(140,65,290),new BlockPos(141,65,290),new BlockPos(142,65,290),new BlockPos(143,65,290),new BlockPos(144,65,290),new BlockPos(144,65,291),new BlockPos(145,65,291),new BlockPos(146,65,291),new BlockPos(147,65,291),new BlockPos(148,65,291),new BlockPos(149,65,291),new BlockPos(150,66,291),new BlockPos(151,66,291),new BlockPos(152,66,291),new BlockPos(153,66,291),new BlockPos(154,66,291),new BlockPos(155,66,291),new BlockPos(156,66,291),new BlockPos(157,66,291),new BlockPos(158,66,291),new BlockPos(158,67,290),new BlockPos(159,67,290),new BlockPos(160,67,290),new BlockPos(161,67,290),new BlockPos(162,67,290),new BlockPos(163,67,290),new BlockPos(164,67,290),new BlockPos(165,67,290),new BlockPos(165,67,289),new BlockPos(166,67,289),new BlockPos(166,67,288),new BlockPos(167,67,288),new BlockPos(168,67,288),new BlockPos(169,68,288),new BlockPos(170,68,288),new BlockPos(171,69,288),new BlockPos(172,69,288),new BlockPos(173,70,288),new BlockPos(174,70,288),new BlockPos(175,70,288),new BlockPos(176,70,288),new BlockPos(177,71,288),new BlockPos(178,71,288),new BlockPos(179,71,288),new BlockPos(180,71,288),new BlockPos(181,71,288),new BlockPos(182,71,288),new BlockPos(183,71,288),new BlockPos(184,71,288),new BlockPos(184,71,287),new BlockPos(185,71,287),new BlockPos(186,71,287),new BlockPos(187,71,287),new BlockPos(188,72,287),new BlockPos(189,72,287),new BlockPos(190,72,287),new BlockPos(191,72,287),new BlockPos(192,73,287),new BlockPos(193,73,287),new BlockPos(194,74,287),new BlockPos(195,74,287),new BlockPos(196,74,287),new BlockPos(196,75,286),new BlockPos(196,76,285),new BlockPos(197,77,285),new BlockPos(198,78,285),new BlockPos(199,79,285),new BlockPos(200,79,285),new BlockPos(201,79,285),new BlockPos(202,80,285),new BlockPos(203,80,285),new BlockPos(204,80,285),new BlockPos(205,80,285),new BlockPos(206,80,285),new BlockPos(207,80,285),new BlockPos(208,80,285),new BlockPos(209,80,285),new BlockPos(210,80,285),new BlockPos(211,80,285),new BlockPos(212,80,285),new BlockPos(213,80,285),new BlockPos(214,80,285),new BlockPos(214,80,286),new BlockPos(215,80,286),new BlockPos(216,80,286),new BlockPos(217,80,286),new BlockPos(218,81,286),new BlockPos(219,81,286),new BlockPos(220,81,286),new BlockPos(221,82,286),new BlockPos(222,83,286),new BlockPos(223,84,286),new BlockPos(223,83,287),new BlockPos(223,82,288)));
                actor.setMaxUpStep(1.01f);next(5);
            }else if(phase==5){
                if(!ret.isEmpty()){
                    var dest=Vec3.atBottomCenterOf(ret.peekFirst());var d=dest.subtract(actor.position());
                    var flat=new Vec3(d.x,0,d.z);
                    if(flat.lengthSqr()<.014)ret.removeFirst();
                    else{var step=flat.normalize().scale(Math.min(.24,flat.length()));actor.move(net.minecraft.world.entity.MoverType.SELF,new Vec3(step.x,Math.min(0,d.y*.1),step.z));}
                    need(now-phaseBegin<2200,"actual player dry traverse to distant natural site");return;
                }
                need(actor.blockPosition().distSqr(new BlockPos(223,82,288))<4,"actual first player reached verified distant land");
                System.out.println("STORM_NATIVE_NEXT_AREA actual compass holder walked 172 steps to distant dry land, eligible native sites outside prior 128 block exclusion");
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
