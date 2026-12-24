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
public final class TremorNative {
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
                if(message instanceof ClientboundSetActionBarTextPacket action && action.getText().getContents() instanceof TranslatableContents t && t.getKey().startsWith("riftstrata.world_event.tremor")) {
                    cues.merge(t.getKey(),1,Integer::sum);System.out.println("TREMOR_NATIVE_ACTIONBAR "+t.getKey());
                }
                if(message instanceof ClientboundSystemChatPacket chat && chat.overlay() && chat.content().getContents() instanceof TranslatableContents t && t.getKey().startsWith("riftstrata.world_event.tremor")) {
                    cues.merge(t.getKey(),1,Integer::sum);System.out.println("TREMOR_NATIVE_ACTIONBAR "+t.getKey());
                }
                if(message instanceof net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket p && p.getParticle().getType()==net.minecraft.core.particles.ParticleTypes.POOF && p.getCount()==6 && running && !cold) {
                    var expected=actor.getEyePosition().add(Vec3.atCenterOf(TARGET).subtract(actor.getEyePosition()).normalize().scale(1.1));
                    if(expected.distanceTo(new Vec3(p.getX(),p.getY(),p.getZ()))<.1){dust++;System.out.println("TREMOR_NATIVE_DUST t="+world.getGameTime()+" count="+p.getCount()+" pos="+p.getX()+","+p.getY()+","+p.getZ());}
                }
                if(message instanceof net.minecraft.network.protocol.game.ClientboundSoundPacket a && running && !cold && a.getSource()==net.minecraft.sounds.SoundSource.AMBIENT &&
                   a.getSound().value().getLocation().equals(net.minecraft.sounds.SoundEvents.DEEPSLATE_BREAK.getLocation()) &&
                   Math.abs(a.getVolume()-1.75F)<.001F && Math.abs(a.getPitch()-.65F)<.001F &&
                   Vec3.atCenterOf(TARGET).distanceTo(new Vec3(a.getX(),a.getY(),a.getZ()))<1.0) {
                    sounds++;System.out.println("TREMOR_NATIVE_SOUND t="+world.getGameTime()+" pos="+a.getX()+","+a.getY()+","+a.getZ());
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
    private static final UUID ID=UUID.fromString("f9b9d491-4e60-423c-9611-000000000259");
    private static final BlockPos STAND=new BlockPos(1327,38,-1892), TARGET=new BlockPos(1327,38,-1888);
    private static final Map<String,Integer> cues=new HashMap<>();
    private static final Map<BlockPos,net.minecraft.world.level.block.state.BlockState> snapshot=new HashMap<>();
    private static ServerLevel world; private static ServerPlayer actor; private static long begin,warnDue,endAt,terminalNext,expectedNext;
    private static int phase,dust,sounds; private static boolean running,cold;
    private static void need(boolean yes,String why){if(!yes)throw new IllegalStateException(why);}
    private static CompoundTag eventState(){
        try{
            var t=Class.forName("dev.riftstrata.encounter.EncounterSavedData");
            var m=t.getDeclaredMethod("peek",ServerLevel.class,String.class);m.setAccessible(true);
            var slot=(net.minecraft.world.level.saveddata.SavedData)m.invoke(null,world,"riftstrata_world_events");
            return slot==null?new CompoundTag():slot.save(new CompoundTag());
        }catch(Exception e){throw new IllegalStateException(e);}
    }
    static BlockPos find()throws Exception{
        var m=Class.forName("dev.riftstrata.encounter.TremorHint").getDeclaredMethod("find",ServerLevel.class,net.minecraft.world.entity.player.Player.class);
        m.setAccessible(true);return (BlockPos)m.invoke(null,world,actor);
    }
    private static int received(String kind){return cues.getOrDefault("riftstrata.world_event.tremor."+kind,0);}
    @SubscribeEvent public static void register(net.minecraftforge.event.RegisterCommandsEvent e){
        if(!Boolean.getBoolean("riftstrata.qa.worldevents"))return;
        e.getDispatcher().register(net.minecraft.commands.Commands.literal("tremornativeqa").requires(c->c.hasPermission(4)).executes(c->{
            world=c.getSource().getServer().overworld();
            need(world.getServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().endsWith("TremorNativeSynthetic")&&world.getSeed()==2029,"disposable native seed only");
            need(world.players().isEmpty()&&world.getForcedChunks().isEmpty(),"no other players/forced chunks");
            cold=Boolean.getBoolean("riftstrata.qa.worldevents.cold");
            expectedNext=Long.getLong("riftstrata.qa.worldevents.expectedNext",0L);
            var s=eventState();need(!s.hasUUID("Owner")&&(cold?s.getLong("Next")==expectedNext&&expectedNext>world.getGameTime():s.getLong("Next")<=world.getGameTime()),"initial slot");
            if(!cold){
                world.getServer().setDifficulty(net.minecraft.world.Difficulty.PEACEFUL,true);
                world.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(false,world.getServer());
                world.setDayTime((Math.floorDiv(world.getDayTime(),24000)+1)*24000+3000);
            }
            actor=join(world,new GameProfile(ID,"TremorNativeActor"),STAND);
            if(!cold){actor.setGameMode(GameType.SURVIVAL);actor.connection.teleport(STAND.getX()+.5,STAND.getY(),STAND.getZ()+.5,0,0);}
            phase=-1;begin=world.getGameTime();running=true;return 1;
        }));
    }
    private static boolean loaded(){return world.getChunkSource().getChunkNow(STAND.getX()>>4,STAND.getZ()>>4)!=null&&world.getChunkSource().getChunkNow(TARGET.getX()>>4,TARGET.getZ()>>4)!=null&&world.isPositionEntityTicking(STAND);}
    private static void valid()throws Exception{
        need(loaded()&&actor.isAlive()&&actor.getHealth()>=9&&actor.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&actor.blockPosition().equals(STAND)&&!world.canSeeSky(STAND)&&world.getBlockState(STAND).isAir()&&world.getBlockState(STAND.above()).isAir()&&world.getBlockState(STAND.below()).isFaceSturdy(world,STAND.below(),Direction.UP)&&world.getForcedChunks().isEmpty(),"native cave and safety");
        need(TARGET.equals(find()),"actual nearest eligible original structure changed");
        need(actor.getInventory().items.stream().allMatch(ItemStack::isEmpty)&&actor.getInventory().offhand.stream().allMatch(ItemStack::isEmpty)&&actor.getInventory().armor.stream().allMatch(ItemStack::isEmpty)&&actor.totalExperience==0,"unexpected reward");
    }
    @SubscribeEvent public static void tickEvent(TickEvent.ServerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!running)return;
        try{
            long now=world.getGameTime();if(now%20!=0)return;
            if(phase==-1){
                if(!loaded()||now-begin<140){need(now-begin<600,"bounded ordinary actor residency");return;}
                valid();
                for(BlockPos center:java.util.List.of(STAND,TARGET))for(BlockPos p:BlockPos.betweenClosed(center.offset(-1,-1,-1),center.offset(1,2,1)))snapshot.put(p.immutable(),world.getBlockState(p));
                if(!cold)world.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(true,world.getServer());
                need(world.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DAYLIGHT),"native clock");
                System.out.println("TREMOR_NATIVE_SETUP seed="+world.getSeed()+" stand="+STAND+" target="+TARGET+" day="+world.getDayTime()+" cold="+cold+" source=natural old FULL; controlled one initial daylight/peaceful setup; no RNG control");
                begin=now;phase=0;return;
            }
            valid();need(snapshot.entrySet().stream().allMatch(x->world.getBlockState(x.getKey()).equals(x.getValue())),"terrain changed: no collapse");
            var state=eventState();boolean own=state.hasUUID("Owner")&&ID.equals(state.getUUID("Owner"));
            if(cold){
                need(!own&&state.getLong("Next")==expectedNext&&cues.isEmpty()&&!state.contains("Site"),"cold replay/deadline changed");
                if(now-begin>=240){System.out.println("TREMOR_NATIVE_PASS COLD next="+expectedNext+" inventory=0 noReplay=true");running=false;leave(actor);}return;
            }
            if(phase==0&&!own&&now-begin>=6400){System.out.println("TREMOR_NATIVE_NO_SAMPLE one bounded natural window complete");running=false;leave(actor);return;}
            need(now-begin<7200,"bounded lifecycle");
            if(phase==0&&own){
                need(state.getInt("WorldEventKind")==1&&state.contains("Site")&&BlockPos.of(state.getLong("Site")).equals(TARGET),"actual tremor site");
                warnDue=state.getLong("Due");endAt=state.getLong("Expires");need(warnDue-now==100&&endAt-warnDue==500,"deadlines");
                System.out.println("TREMOR_NATIVE_WARN now="+now+" state="+state);phase=1;
            }else if(phase==1&&own&&state.getLong("Due")==0){
                need(now==warnDue&&state.getLong("Expires")==endAt,"active deadline");System.out.println("TREMOR_NATIVE_BEGIN now="+now+" state="+state);phase=2;
            }else if(phase==2&&!own){
                need(now==endAt&&state.getLong("Next")==now+48000&&!state.contains("Site"),"terminal/cooldown");
                terminalNext=state.getLong("Next");System.out.println("TREMOR_NATIVE_TERMINAL now="+now+" state="+state);phase=3;
            }else if(phase==3){
                need(received("warn")==1&&received("start")==1&&received("end")==1&&dust==5&&sounds==5,"native cue cardinalities "+cues+" dust="+dust+" sounds="+sounds);
                System.out.println("TREMOR_NATIVE_PASS WARM next="+terminalNext+" inventory=0 dust="+dust+" sounds="+sounds+" unchangedBlocks="+snapshot.size());running=false;leave(actor);
            }
        }catch(Exception x){System.out.println("TREMOR_NATIVE_HOLD "+x);x.printStackTrace();running=false;if(actor!=null)leave(actor);}
    }
}
