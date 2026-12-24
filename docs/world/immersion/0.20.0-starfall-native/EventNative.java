package privateqa.worldevents;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.network.chat.contents.TranslatableContents;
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
public final class EventNative {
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
                if(message instanceof ClientboundSetActionBarTextPacket action && action.getText().getContents() instanceof TranslatableContents t && t.getKey().startsWith("riftstrata.world_event.starfall")) {
                    cues.merge(t.getKey(),1,Integer::sum);System.out.println("STAR_NATIVE_ACTIONBAR "+t.getKey());
                }
                if(message instanceof ClientboundSystemChatPacket chat && chat.overlay() && chat.content().getContents() instanceof TranslatableContents t && t.getKey().startsWith("riftstrata.world_event.starfall")) {
                    cues.merge(t.getKey(),1,Integer::sum);System.out.println("STAR_NATIVE_ACTIONBAR "+t.getKey());
                }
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
    private static final UUID ID=UUID.fromString("f9b9d491-4e60-423c-9611-000000000059");
    private static final Map<String,Integer> cues=new HashMap<>();
    private static final Map<UUID,dev.riftstrata.progression.FallingStar> observed=new java.util.LinkedHashMap<>();
    private static final java.util.Set<UUID> activeBorn=new java.util.HashSet<>();
    private static final java.util.Set<UUID> landed=new java.util.HashSet<>();
    private static boolean cold; private static long expectedNext,terminalNext; private static int expectedInventory;
    @SubscribeEvent public static void nativeStar(net.minecraftforge.event.entity.EntityJoinLevelEvent e){
        if(running&&!cold&&!e.loadedFromDisk()&&e.getLevel()==world
            &&e.getEntity() instanceof dev.riftstrata.progression.FallingStar q
            &&observed.size()<32&&actor.distanceToSqr(q)<96*96){
            observed.put(q.getUUID(),q);
            var slot=eventState(); boolean active=slot.hasUUID("Owner")&&ID.equals(slot.getUUID("Owner"))&&slot.getInt("WorldEventKind")==0&&slot.getLong("Due")==0&&world.getGameTime()<slot.getLong("Expires"); if(active)activeBorn.add(q.getUUID());
            System.out.println("STAR_NATIVE_JOIN uuid="+q.getUUID()+" t="+world.getGameTime()+" pos="+q.position()+" actualActive="+active);
        }
    }
    private static ServerLevel world;private static ServerPlayer actor;private static long begin,warnDue,endAt;private static int phase;private static boolean running, picked; private static int startCount; private static UUID chasing; private static java.util.ArrayDeque<BlockPos> path=new java.util.ArrayDeque<>(); private static long lastPlan;
    static void need(boolean v,String reason){if(!v)throw new IllegalStateException(reason);}
    @SubscribeEvent public static void register(net.minecraftforge.event.RegisterCommandsEvent e){
        if(!Boolean.getBoolean("riftstrata.qa.worldevents"))return;
        e.getDispatcher().register(net.minecraft.commands.Commands.literal("starfallnativeqa").requires(c->c.hasPermission(4)).executes(c->{
            world=c.getSource().getServer().overworld();
            need(world.getServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().endsWith("StarfallNativeSynthetic"),"disposable test save only");
            need(world.players().isEmpty(),"no other players allowed");
            cold=Boolean.getBoolean("riftstrata.qa.worldevents.cold");
            expectedNext=Long.getLong("riftstrata.qa.worldevents.expectedNext",0L);
            expectedInventory=Integer.getInteger("riftstrata.qa.worldevents.expectedInventory",0);
            var initial=eventState();
            need(!initial.hasUUID("Owner")&&(cold?initial.getLong("Next")==expectedNext&&expectedNext>world.getGameTime()
                :initial.getLong("Next")<=world.getGameTime()),"initial ready/cold slot and deadline");
            var point=new BlockPos(72,66,200);
            need(world.getChunkSource().getChunkNow(4,12)!=null&&point.equals(dryStand(72,200)),"existing native open sky at archived point");
            if(!cold){
                // One pre-cue fixture setup. The native random input is never replaced.
                world.getServer().setDifficulty(net.minecraft.world.Difficulty.PEACEFUL,true);
                world.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(true,world.getServer());
                world.setDayTime((Math.floorDiv(world.getDayTime(),24000)+1)*24000+13000);
                world.setWeatherParameters(20000,0,false,false);
            }
            actor=join(world,new GameProfile(ID,"StarNativeActor"),point);
            if(!cold)actor.connection.teleport(point.getX()+.5,point.getY(),point.getZ()+.5,0,0);
            need(actor.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&actor.blockPosition().equals(point)&&world.getForcedChunks().isEmpty(),
                "native allowed actor and unforced archived point");
            System.out.println("STAR_NATIVE_SETUP seed="+world.getSeed()+" sky="+world.canSeeSky(point)+" point="+point+" day="+world.getDayTime()+" cold="+cold);
            phase=0;running=true;begin=world.getGameTime();
            startCount=actor.getInventory().countItem(dev.riftstrata.progression.ProgressionContent.FALLEN_STAR.get());
            if(cold)need(startCount==expectedInventory,"same saved inventory on native login");
            return 1;
        }));
    }
    private static CompoundTag eventState(){
        try{
            var type=Class.forName("dev.riftstrata.encounter.EncounterSavedData");
            var peek=type.getDeclaredMethod("peek",ServerLevel.class,String.class);peek.setAccessible(true);
            var slot=(net.minecraft.world.level.saveddata.SavedData)peek.invoke(null,world,"riftstrata_world_events");
            return slot==null?new CompoundTag():slot.save(new CompoundTag());
        }catch(Exception e){throw new IllegalStateException(e);}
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
    static int received(String phase) {return cues.getOrDefault("riftstrata.world_event.starfall."+phase,0);}
    static int starsHeld(){return actor.getInventory().countItem(dev.riftstrata.progression.ProgressionContent.FALLEN_STAR.get());}
    @SubscribeEvent public static void tickEvent(TickEvent.ServerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!running)return;
        try {
            long now=world.getGameTime();
            if(now%20!=0)return;
            var state=eventState();
            boolean own=state.hasUUID("Owner")&&ID.equals(state.getUUID("Owner"));
            need(actor.isAlive()&&world.canSeeSky(actor.blockPosition())&&!actor.isCreative()&&!actor.isSleeping(),"actor eligibility lost");
            if(cold){
                need(!own&&state.getLong("Next")==expectedNext&&starsHeld()==startCount
                    &&received("warn")+received("start")+received("end")==0,"cold login replayed event, altered deadline or duplicated reward");
                if(now-begin>=240){
                    System.out.println("STAR_NATIVE_PASS COLD next="+expectedNext+" inventory="+starsHeld()+" noReplay=true");
                    running=false;leave(actor);
                }
                return;
            }
            if(phase==0&&!own&&Math.floorMod(world.getDayTime(),24000)>19300) {
                System.out.println("STAR_NATIVE_NO_SAMPLE native night window exhausted t="+now);
                running=false;leave(actor);return;
            }
            need(now-begin<8400,"bounded lifecycle timeout");
            for(var q:observed.values())if(q.isAlive()&&q.saveWithoutId(new CompoundTag()).getBoolean("Landed")&&landed.add(q.getUUID()))
                System.out.println("STAR_NATIVE_LANDED id="+q.getUUID()+" pos="+q.position()+" activePhase="+phase);
            if(phase==0&&own){
                need(state.getInt("WorldEventKind")==0,"route was not starfall");
                warnDue=state.getLong("Due");endAt=state.getLong("Expires");
                need(warnDue-now==200&&endAt-warnDue==1600,"warning/active deadlines");
                System.out.println("STAR_NATIVE_WARN now="+now+" day="+world.getDayTime()+" state="+state);phase=1;
            }else if(phase==1&&state.getLong("Due")==0&&own){
                need(now==warnDue&&state.getLong("Expires")==endAt,"active deadline changed");
                System.out.println("STAR_NATIVE_BEGIN now="+now+" state="+state);phase=2;
            }else if(phase==2&&!own){
                need(now==endAt&&state.getLong("Next")==now+48000&&!state.hasUUID("Owner"),"event did not end at real deadline");
                terminalNext=state.getLong("Next");
                System.out.println("STAR_NATIVE_TERMINAL now="+now+" state="+state);phase=3;
            }else if(phase==3){
                need(received("warn")==1&&received("start")==1&&received("end")==1,"exact native cue count "+cues);
                System.out.println("STAR_NATIVE_PASS WARM next="+terminalNext+" inventory="+starsHeld()+" initial="+startCount
                    +" actualTrajectories="+observed.size()+" actualActiveBirths="+activeBorn.size()+" landings="+landed.size()+" activeBornLanded="+landed.stream().filter(activeBorn::contains).count()+" noPickupClaim=true");
                running=false;leave(actor);
            }
        }catch(Exception x){System.out.println("STAR_NATIVE_HOLD "+x);x.printStackTrace();running=false;if(actor!=null)leave(actor);}
    }
}
