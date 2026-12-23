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
public final class StormResume {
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
    private static ServerLevel world;private static ServerPlayer actor;private static BlockPos start,center;private static long begin,due,until;private static UUID stormId;private static boolean running;private static int phase,slot;private static java.util.ArrayDeque<BlockPos> path=new java.util.ArrayDeque<>();
    private static net.minecraft.world.entity.decoration.ItemFrame frame;private static final Vec3 ZERO=Vec3.ZERO;
    static void need(boolean v,String reason){if(!v)throw new IllegalStateException(reason);}
    static void capture(Component c){
        if(c.getContents() instanceof TranslatableContents tc){
            String key=tc.getKey();
            if(key.startsWith("riftstrata.storm.")&&cues.add(key))System.out.println("STORM_NATIVE_CUE "+key);
            for(var arg:tc.getArgs())if(arg instanceof Component child)capture(child);
        }
        for(var sibling:c.getSiblings())capture(sibling);
    }
    static CompoundTag slotState(int i){
        try{
            var t=Class.forName("dev.riftstrata.encounter.EncounterSavedData");
            var m=t.getDeclaredMethod("peek",ServerLevel.class,String.class);m.setAccessible(true);
            var slot=(net.minecraft.world.level.saveddata.SavedData)m.invoke(null,world,"riftstrata_local_storm_"+i);
            return slot==null?new CompoundTag():slot.save(new CompoundTag());
        }catch(Exception e){throw new IllegalStateException(e);}
    }
    @SubscribeEvent public static void register(net.minecraftforge.event.RegisterCommandsEvent e){
        if(!Boolean.getBoolean("riftstrata.qa.worldevents"))return;
        e.getDispatcher().register(net.minecraft.commands.Commands.literal("stormresumeqa").requires(c->c.hasPermission(4)).executes(c->{
            world=c.getSource().getServer().overworld();
            need(world.getServer().getWorldPath(LevelResource.ROOT).normalize().endsWith("StormResumeSynthetic"),"disposable saved storm copy only");
            need(world.players().isEmpty(),"no other players");
            var state=slotState(0);
            need(state.hasUUID("Active")&&state.hasUUID("Owner")&&ID.equals(state.getUUID("Owner")),"previous actual saved event missing");
            stormId=state.getUUID("Active");slot=0;center=BlockPos.of(state.getLong("Site"));due=state.getLong("Due");until=state.getLong("Expires");
            need(center.equals(new BlockPos(72,68,288))&&due==4200&&until==6601,"actual persisted storm identity/due changed");
            need(world.getGameTime()<due&&world.getLevelData().isRaining()&&world.getLevelData().isThundering(),"cold warning no longer eligible");
            start=new BlockPos(72,66,200);
            actor=join(world,new GameProfile(ID,"StormNativeActor"),start);
            need(actor.getInventory().getItem(1).is(Items.COBBLESTONE)&&actor.getInventory().getItem(2).is(Items.LIGHTNING_ROD)
                 &&actor.getInventory().getItem(3).is(Items.ITEM_FRAME)&&actor.getInventory().getItem(4).is(Items.COMPASS)
                 &&actor.getMainHandItem().isEmpty()&&!actor.isCreative(),"same genuine saved survival inventory");
            need(actor.blockPosition().equals(start),"same saved starting position");
            // Controlled ordinary survival equipment only: prior unarmed route was killed by a real spider.
            actor.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));
            actor.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));
            actor.setItemSlot(net.minecraft.world.entity.EquipmentSlot.LEGS,new ItemStack(Items.IRON_LEGGINGS));
            actor.setItemSlot(net.minecraft.world.entity.EquipmentSlot.FEET,new ItemStack(Items.IRON_BOOTS));
            actor.getInventory().setItem(5,new ItemStack(Items.IRON_SWORD));
            actor.getInventory().setItem(6,new ItemStack(Items.BREAD,8));
            System.out.println("STORM_NATIVE_EQUIPPED controlled iron survival kit, no weather/mob/game-rule edits; original failed unarmed route retained");
            path=new java.util.ArrayDeque<>(java.util.List.of(
                new BlockPos(73,66,200),
                new BlockPos(73,66,201),
                new BlockPos(73,66,202),
                new BlockPos(73,66,203),
                new BlockPos(73,65,204),
                new BlockPos(73,66,205),
                new BlockPos(72,66,205),
                new BlockPos(72,66,206),
                new BlockPos(72,66,207),
                new BlockPos(72,66,208),
                new BlockPos(72,66,209),
                new BlockPos(72,66,210),
                new BlockPos(72,66,211),
                new BlockPos(71,66,211),
                new BlockPos(71,66,212),
                new BlockPos(71,66,213),
                new BlockPos(71,66,214),
                new BlockPos(71,66,215),
                new BlockPos(71,66,216),
                new BlockPos(71,66,217),
                new BlockPos(71,66,218),
                new BlockPos(71,66,219),
                new BlockPos(71,67,220),
                new BlockPos(71,67,221),
                new BlockPos(71,66,222),
                new BlockPos(71,65,223),
                new BlockPos(71,64,224),
                new BlockPos(71,64,225),
                new BlockPos(71,65,226),
                new BlockPos(71,65,227),
                new BlockPos(72,65,227),
                new BlockPos(72,66,228),
                new BlockPos(73,67,228),
                new BlockPos(74,67,228),
                new BlockPos(74,67,229),
                new BlockPos(74,67,230),
                new BlockPos(74,67,231),
                new BlockPos(74,67,232),
                new BlockPos(74,67,233),
                new BlockPos(74,67,234),
                new BlockPos(74,67,235),
                new BlockPos(74,67,236),
                new BlockPos(74,67,237),
                new BlockPos(74,67,238),
                new BlockPos(74,67,239),
                new BlockPos(74,67,240),
                new BlockPos(74,67,241),
                new BlockPos(74,67,242),
                new BlockPos(74,67,243),
                new BlockPos(74,68,244),
                new BlockPos(73,68,244),
                new BlockPos(73,68,245),
                new BlockPos(73,68,246),
                new BlockPos(73,68,247),
                new BlockPos(73,68,248),
                new BlockPos(73,68,249),
                new BlockPos(73,68,250),
                new BlockPos(73,68,251),
                new BlockPos(73,68,252),
                new BlockPos(73,68,253),
                new BlockPos(73,68,254),
                new BlockPos(73,68,255),
                new BlockPos(73,68,256),
                new BlockPos(73,68,257),
                new BlockPos(72,68,257),
                new BlockPos(72,68,258),
                new BlockPos(72,68,259),
                new BlockPos(72,68,260),
                new BlockPos(72,68,261),
                new BlockPos(72,68,262),
                new BlockPos(72,68,263),
                new BlockPos(72,67,264),
                new BlockPos(72,68,265),
                new BlockPos(72,68,266),
                new BlockPos(72,68,267),
                new BlockPos(72,68,268),
                new BlockPos(72,68,269),
                new BlockPos(72,68,270),
                new BlockPos(72,68,271),
                new BlockPos(72,68,272),
                new BlockPos(72,68,273),
                new BlockPos(72,68,274),
                new BlockPos(72,68,275),
                new BlockPos(72,68,276),
                new BlockPos(72,68,277),
                new BlockPos(72,68,278),
                new BlockPos(72,68,279),
                new BlockPos(72,68,280),
                new BlockPos(72,68,281),
                new BlockPos(72,68,282),
                new BlockPos(72,68,283),
                new BlockPos(72,68,284),
                new BlockPos(72,68,285),
                new BlockPos(72,68,286),
                new BlockPos(72,68,287)));
            begin=world.getGameTime();phase=-1;running=true;
            System.out.println("STORM_NATIVE_RESUME actual saved id="+stormId+" original omen in previous log, gameTime="+begin+" due="+due+" expires="+until+", explicit assisted 95-step route from saved FULL terrain; no weather/clock/position edits");
            return 1;
        }));
    }
    private static BlockPos dryStand(int x,int z){
        if(world.getChunkSource().getChunkNow(x>>4,z>>4)==null)return null;
        int y=world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z);
        var p=new BlockPos(x,y,z);
        if(!world.canSeeSky(p)||!world.getBlockState(p).isAir()||!world.getBlockState(p.above()).isAir()
            ||!world.getBlockState(p.below()).getFluidState().isEmpty()
            ||!world.getBlockState(p.below()).isFaceSturdy(world,p.below(),Direction.UP))return null;
        return p;
    }
    private static java.util.ArrayDeque<BlockPos> route(BlockPos goal){
        var origin=dryStand(actor.blockPosition().getX(),actor.blockPosition().getZ());
        var target=dryStand(goal.getX(),goal.getZ());
        if(origin==null||target==null||Math.abs(target.getY()-goal.getY())>1)return null;
        var search=new java.util.ArrayDeque<BlockPos>();var prev=new HashMap<BlockPos,BlockPos>();
        search.add(origin);prev.put(origin,origin);
        while(!search.isEmpty()&&prev.size()<12000){
            var p=search.removeFirst();
            if(p.equals(target)){
                var result=new java.util.ArrayDeque<BlockPos>();
                for(var q=p;!q.equals(origin);q=prev.get(q))result.addFirst(q);
                return result;
            }
            for(var d:Direction.Plane.HORIZONTAL){
                var next=p.relative(d);var q=dryStand(next.getX(),next.getZ());
                if(q==null||Math.abs(q.getY()-p.getY())>1||prev.containsKey(q)
                    ||Math.abs(q.getX()-origin.getX())>96||Math.abs(q.getZ()-origin.getZ())>96)continue;
                if(q.getY()>p.getY()&&!world.getBlockState(p.above(2)).isAir())continue;
                prev.put(q,p);search.addLast(q);
            }
        }
        return null;
    }

    static boolean walk(){
        if(path.isEmpty())return true;
        var end=Vec3.atBottomCenterOf(path.peekFirst());
        var diff=end.subtract(actor.position());var flat=new Vec3(diff.x,0,diff.z);
        if(flat.lengthSqr()<.014){path.removeFirst();return path.isEmpty();}
        var step=flat.normalize().scale(Math.min(.18,flat.length()));
        actor.setMaxUpStep(1.01f);actor.move(net.minecraft.world.entity.MoverType.SELF,new Vec3(step.x,Math.min(0,diff.y*.1),step.z));
        return false;
    }
    static net.minecraft.world.InteractionResult place(int inv,BlockPos hit,Direction face){
        actor.getInventory().selected=inv;
        var v=Vec3.atCenterOf(hit).add(face.getStepX()*.5,face.getStepY()*.5,face.getStepZ()*.5);
        return actor.gameMode.useItemOn(actor,world,actor.getMainHandItem(),InteractionHand.MAIN_HAND,new BlockHitResult(v,face,hit,false));
    }
    static void build(){
        // Choose an accessible location within the active site's radius, not a remote or existing player structure.
        BlockPos p=center;Direction side=Direction.EAST;
        if(actor.position().distanceToSqr(Vec3.atCenterOf(p))>16)throw new IllegalStateException("not at actual native center");
        need(world.getBlockState(p).isAir()&&world.getBlockState(p.above()).isAir()
            &&world.getBlockState(p.above(2)).isAir()&&world.getBlockState(p.east()).isAir()
            &&world.getBlockState(p.above().east()).isAir()&&world.getBlockState(p.above(2).east()).isAir(),"no empty natural construction volume");
        // Actor may be standing on marker; place the pillar adjacent using a different suitable empty column.
        if(actor.getBoundingBox().intersects(new net.minecraft.world.phys.AABB(p))){p=p.south(2);need(world.getBlockState(p.below()).isFaceSturdy(world,p.below(),Direction.UP),"alternate natural floor");}
        place(1,p.below(),Direction.UP);need(world.getBlockState(p).is(Blocks.COBBLESTONE),"native base placement");
        place(1,p,Direction.UP);need(world.getBlockState(p.above()).is(Blocks.COBBLESTONE),"native pillar placement");
        place(2,p.above(),Direction.UP);need(world.getBlockState(p.above(2)).is(Blocks.LIGHTNING_ROD),"native rod placement");
        place(1,p.above(2),Direction.EAST);need(world.getBlockState(p.above(2).east()).is(Blocks.COBBLESTONE),"native frame roof placement");
        place(3,p.above(),Direction.EAST);
        frame=world.getEntitiesOfClass(net.minecraft.world.entity.decoration.ItemFrame.class,new net.minecraft.world.phys.AABB(p).inflate(3),f->f.isAlive()).stream().findFirst().orElse(null);
        need(frame!=null,"native hanging entity did not place");
        actor.getInventory().selected=4;
        actor.interactOn(frame,InteractionHand.MAIN_HAND);
        need(frame.getItem().is(Items.COMPASS)&&actor.getMainHandItem().isEmpty(),"native original compass insertion/consumption");
        System.out.println("STORM_NATIVE_BUILD actual rod="+p.above(2)+" frame="+frame.getUUID()+" at "+frame.position());
    }
    @SubscribeEvent public static void tickEvent(TickEvent.ServerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!running)return;
        try{
            long now=world.getGameTime();
            need(actor.isAlive()&&!actor.isCreative(),"actor lost survival");
            need(now-begin<5000,"bounded natural storm route timeout");
            if(phase==-1){if(now-begin<60)return;phase=1;}
            if(phase==1){
                if(actor.getAttackStrengthScale(.5f)>=.92f){
                    var hostile=world.getEntitiesOfClass(net.minecraft.world.entity.monster.Monster.class,actor.getBoundingBox().inflate(2.8),m->m.isAlive()&&actor.hasLineOfSight(m))
                       .stream().min(java.util.Comparator.comparingDouble(actor::distanceToSqr)).orElse(null);
                    if(hostile!=null){actor.getInventory().selected=5;actor.attack(hostile);}
                }
                if(actor.getFoodData().getFoodLevel()<=16 && !actor.isUsingItem()){
                    actor.getInventory().selected=6;actor.gameMode.useItem(actor,world,actor.getMainHandItem(),InteractionHand.MAIN_HAND);
                }
                if(now%100==0)System.out.println("STORM_NATIVE_ROUTE remaining="+path.size()+" hp="+actor.getHealth()+" at="+actor.blockPosition());
                if(walk()){build();phase=2;}
                return;
            }
            if(now%20!=0)return;
            if(phase==0){
                for(int i=0;i<4;i++){var n=slotState(i);if(n.hasUUID("Active")&&n.hasUUID("Owner")&&ID.equals(n.getUUID("Owner"))){
                    stormId=n.getUUID("Active");slot=i;center=BlockPos.of(n.getLong("Site"));due=n.getLong("Due");until=n.getLong("Expires");
                    need(due-now==400&&until-due==2401,"native original deadlines");
                    need(actor.getMainHandItem().isEmpty(),"first discovery without held tool");
                    // Stop adjacent to the intended construction volume, with actual ground-level movement.
                    var best=(java.util.ArrayDeque<BlockPos>)null;
                    for(var d:Direction.Plane.HORIZONTAL){
                        var p=center.relative(d,2);var candidate=route(p);
                        if(candidate!=null&&(best==null||candidate.size()<best.size()))best=candidate;
                    }
                    need(best!=null,"no dry natural route within already loaded chunks");path=best;
                    System.out.println("STORM_NATIVE_FIRST id="+stormId+" slot="+slot+" center="+center+" due="+due+" until="+until+" steps="+path.size());
                    phase=1;break;
                }}
            }else if(phase==2){
                if(new net.minecraft.resources.ResourceLocation("riftstrata","storm_compass").equals(net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(frame.getItem().getItem()))){
                    need(cues.contains("riftstrata.storm.active")&&cues.contains("riftstrata.storm.pulse"),"original actual player cues missing "+cues);
                    System.out.println("STORM_NATIVE_PASS same persisted natural event after cold startup, actual 95-step movement and wire setup, production pulse created tracker "+frame.getItem()+" cues="+cues);
                    running=false;leave(actor);
                }else{need(now<until,"native storm expired before actual compass transition");need(frame.getItem().is(Items.COMPASS),"unexpected frame change");}
            }
        }catch(Exception x){System.out.println("STORM_NATIVE_HOLD "+x);x.printStackTrace();running=false;if(actor!=null)leave(actor);}
    }
}
