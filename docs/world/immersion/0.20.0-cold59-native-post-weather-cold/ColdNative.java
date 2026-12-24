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
public final class ColdNative {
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
                if(message instanceof ClientboundSetActionBarTextPacket action && action.getText().getContents() instanceof TranslatableContents t && t.getKey().startsWith("riftstrata.world_event.cold_front")) {
                    cues.merge(t.getKey(),1,Integer::sum);System.out.println("COLD_NATIVE_ACTIONBAR "+t.getKey());
                }
                if(message instanceof ClientboundSystemChatPacket chat && chat.overlay() && chat.content().getContents() instanceof TranslatableContents t && t.getKey().startsWith("riftstrata.world_event.cold_front")) {
                    cues.merge(t.getKey(),1,Integer::sum);System.out.println("COLD_NATIVE_ACTIONBAR "+t.getKey());
                }
                if(message instanceof net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket p && p.getParticle().getType()==net.minecraft.core.particles.ParticleTypes.SNOWFLAKE && (p.getCount()==3||p.getCount()==4) && running && !cold) {
                    var expected=actor.getEyePosition().add(Vec3.atCenterOf(TARGET).subtract(actor.getEyePosition()).multiply(1,.45,1).normalize().scale(p.getCount()==3?.85:2.35));
                    if(expected.distanceTo(new Vec3(p.getX(),p.getY(),p.getZ()))<.1){dust++;System.out.println("COLD_NATIVE_DUST t="+world.getGameTime()+" count="+p.getCount()+" pos="+p.getX()+","+p.getY()+","+p.getZ());}
                }
                if(message instanceof net.minecraft.network.protocol.game.ClientboundSoundPacket a && running && !cold && a.getSource()==net.minecraft.sounds.SoundSource.AMBIENT &&
                   a.getSound().value().getLocation().equals(net.minecraft.sounds.SoundEvents.SNOW_STEP.getLocation()) &&
                   Math.abs(a.getVolume()-.8F)<.001F && Math.abs(a.getPitch()-.6F)<.001F &&
                   actor.getEyePosition().distanceTo(new Vec3(a.getX(),a.getY(),a.getZ()))<4.0) {
                    sounds++;System.out.println("COLD_NATIVE_SOUND t="+world.getGameTime()+" pos="+a.getX()+","+a.getY()+","+a.getZ());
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
    private static final UUID ID=UUID.fromString("f9b9d491-4e60-423c-9611-000000000159");
    private static final BlockPos STAND=new BlockPos(5430,104,3655), TARGET=new BlockPos(5439,104,3655);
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
        var m=Class.forName("dev.riftstrata.encounter.ColdFrontHint").getDeclaredMethod("find",ServerLevel.class,BlockPos.class);
        m.setAccessible(true);return (BlockPos)m.invoke(null,world,STAND);
    }
    private static int received(String kind){return cues.getOrDefault("riftstrata.world_event.cold_front."+kind,0);}
    @SubscribeEvent public static void register(net.minecraftforge.event.RegisterCommandsEvent e){
        if(!Boolean.getBoolean("riftstrata.qa.worldevents"))return;
        e.getDispatcher().register(net.minecraft.commands.Commands.literal("coldnativeqa").requires(c->c.hasPermission(4)).executes(c->{
            world=c.getSource().getServer().overworld();
            need(world.getServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().endsWith("ColdNativeSynthetic")&&world.getSeed()==-50119,"disposable native seed only");
            need(world.players().isEmpty()&&world.getForcedChunks().isEmpty(),"no other players/forced chunks");
            cold=Boolean.getBoolean("riftstrata.qa.worldevents.cold");
            expectedNext=Long.getLong("riftstrata.qa.worldevents.expectedNext",0L);
            var s=eventState();need(!s.hasUUID("Owner")&&(cold?s.getLong("Next")==expectedNext&&expectedNext>world.getGameTime():s.getLong("Next")<=world.getGameTime()),"initial slot");
            if(!cold){
                need(world.getDifficulty()==net.minecraft.world.Difficulty.EASY&&world.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DAYLIGHT),"ordinary original Easy daylight");
                // Real vanilla weather initialization only, once. No time/RNG/event forcing.
                world.getServer().getCommands().performPrefixedCommand(world.getServer().createCommandSourceStack(),"weather rain 900");
            }
            actor=join(world,new GameProfile(ID,"ColdNativeActor"),STAND);
            if(!cold){actor.setGameMode(GameType.SPECTATOR);actor.connection.teleport(STAND.getX()+.5,STAND.getY(),STAND.getZ()+.5,0,0);}
            phase=-1;begin=world.getGameTime();running=true;return 1;
        }));
    }
    private static boolean loaded(){return world.getChunkSource().getChunkNow(STAND.getX()>>4,STAND.getZ()>>4)!=null&&world.getChunkSource().getChunkNow(TARGET.getX()>>4,TARGET.getZ()>>4)!=null&&world.isPositionEntityTicking(STAND);}
    private static void valid()throws Exception{
        need(loaded()&&actor.isAlive()&&actor.getHealth()>=9&&actor.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&actor.blockPosition().equals(STAND)&&world.canSeeSky(STAND)&&(cold||world.isRaining())&&world.getBiome(STAND).value().getPrecipitationAt(STAND)==net.minecraft.world.level.biome.Biome.Precipitation.SNOW&&world.noCollision(actor,actor.getBoundingBox())&&world.getBlockState(STAND.below()).isFaceSturdy(world,STAND.below(),Direction.UP)&&world.getForcedChunks().isEmpty(),"actual natural snow stand and survival safety");
        need(TARGET.equals(find()),"actual nearest eligible original structure changed");
        need(actor.getInventory().items.stream().allMatch(ItemStack::isEmpty)&&actor.getInventory().offhand.stream().allMatch(ItemStack::isEmpty)&&actor.getInventory().armor.stream().allMatch(ItemStack::isEmpty)&&actor.totalExperience==0,"unexpected reward");
    }
    @SubscribeEvent public static void tickEvent(TickEvent.ServerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!running)return;
        try{
            long now=world.getGameTime();if(now%20!=0)return;
            if(phase==-1){
                if(!loaded()||now-begin<140){need(now-begin<600,"bounded ordinary actor residency");return;}
                if(!cold)actor.setGameMode(GameType.SURVIVAL);
                valid();
                for(BlockPos center:java.util.List.of(STAND,TARGET))for(BlockPos p:BlockPos.betweenClosed(center.offset(-1,-1,-1),center.offset(1,2,1)))snapshot.put(p.immutable(),world.getBlockState(p));
                need(world.getDifficulty()==net.minecraft.world.Difficulty.EASY,"ordinary Easy difficulty unchanged");
                need(world.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DAYLIGHT),"native clock");
                System.out.println("COLD_NATIVE_SETUP seed="+world.getSeed()+" stand="+STAND+" target="+TARGET+" day="+world.getDayTime()+" cold="+cold+" source=natural old FULL; controlled one initial vanilla weather/placement, spectator-only residency before Survival sample, uninterrupted original world clock; no RNG control");
                begin=now;phase=0;var opening=eventState();if(!cold)need(!opening.hasUUID("Owner")&&opening.getLong("Next")<=now,"actual scheduler opening after residency");return;
            }
            valid();need(world.getBlockState(STAND.below()).equals(snapshot.get(STAND.below()))&&world.getBlockState(TARGET.below()).equals(snapshot.get(TARGET.below()))&&world.getBlockState(TARGET).isAir()&&world.getBlockState(TARGET.above()).isAir(),"native support/shelter unchanged");
            var state=eventState();boolean own=state.hasUUID("Owner")&&ID.equals(state.getUUID("Owner"));
            if(cold){
                need(!world.isRaining(),"original stopped-rain cold continuation");
                need(!own&&state.getLong("Next")==expectedNext&&cues.isEmpty()&&!state.contains("Site"),"cold replay/deadline changed");
                if(now-begin>=240){System.out.println("COLD_NATIVE_PASS COLD next="+expectedNext+" inventory=0 noReplay=true");running=false;leave(actor);}return;
            }
            if(phase==0&&!own&&now-begin>=5400){System.out.println("COLD_NATIVE_NO_SAMPLE one bounded natural window complete");running=false;leave(actor);return;}
            need(now-begin<6400,"bounded lifecycle");
            if(phase==0&&own){
                need(state.getInt("WorldEventKind")==2&&state.contains("Site")&&BlockPos.of(state.getLong("Site")).equals(TARGET),"actual cold-front shelter");
                warnDue=state.getLong("Due");endAt=state.getLong("Expires");need(warnDue-now==100&&endAt-warnDue==700,"deadlines");
                System.out.println("COLD_NATIVE_WARN now="+now+" state="+state);phase=1;
            }else if(phase==1&&own&&state.getLong("Due")==0){
                need(now==warnDue&&state.getLong("Expires")==endAt,"active deadline");System.out.println("COLD_NATIVE_BEGIN now="+now+" state="+state);phase=2;
            }else if(phase==2&&!own){
                need(now==endAt&&state.getLong("Next")==now+48000&&!state.contains("Site"),"terminal/cooldown");
                terminalNext=state.getLong("Next");System.out.println("COLD_NATIVE_TERMINAL now="+now+" state="+state);phase=3;
            }else if(phase==3){
                need(received("warn")==1&&received("start")==1&&received("end")==1&&dust>=7&&dust<=14&&sounds==7,"native cue cardinalities "+cues+" dust="+dust+" sounds="+sounds);
                System.out.println("COLD_NATIVE_PASS WARM next="+terminalNext+" inventory=0 dust="+dust+" sounds="+sounds+" nativeShelterUnchanged=true");running=false;leave(actor);
            }
        }catch(Exception x){System.out.println("COLD_NATIVE_HOLD "+x);x.printStackTrace();running=false;if(actor!=null)leave(actor);}
    }
}
