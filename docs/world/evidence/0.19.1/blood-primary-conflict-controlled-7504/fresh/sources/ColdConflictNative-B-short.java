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
public final class ColdConflictNative {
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
                if(message instanceof ClientboundSetActionBarTextPacket action && action.getText().getContents() instanceof TranslatableContents t && (t.getKey().startsWith("riftstrata.world_event.cold_front")||t.getKey().startsWith("riftstrata.world_event.blood"))) {
                    cues.add(t.getKey());counts.merge(t.getKey(),1,Integer::sum);System.out.println("CONFLICT_NATIVE_ACTIONBAR "+t.getKey());
                }
                if(message instanceof ClientboundSystemChatPacket chat && chat.overlay() && chat.content().getContents() instanceof TranslatableContents t && (t.getKey().startsWith("riftstrata.world_event.cold_front")||t.getKey().startsWith("riftstrata.world_event.blood"))) {
                    cues.add(t.getKey());counts.merge(t.getKey(),1,Integer::sum);System.out.println("CONFLICT_NATIVE_ACTIONBAR "+t.getKey());
                }
                if(message instanceof net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket particles && particles.getParticle().getType()==net.minecraft.core.particles.ParticleTypes.SNOWFLAKE) snowPackets++;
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
    private static final java.util.Set<String> cues=new java.util.HashSet<>();
    private static final java.util.Map<String,Integer> counts=new java.util.HashMap<>();
    private static boolean b,transition,bloodSeen,preexisting,verdictSettled;
    private static long firstBlood=-1; private static int eligiblePolls;
    private static ServerLevel world;private static ServerPlayer actor;private static long begin,warnDue,endAt;private static int phase,snowPackets;private static boolean running;
    private static final BlockPos ICE=new BlockPos(5430,104,3655);
    private static BlockPos shelter,stand;
    // These 10 candidates are from already-full stored NBT chunks, not newly generated terrain.
    private static final java.util.List<BlockPos> OFFLINE_NATIVE=java.util.List.of(
        ICE,new BlockPos(5424,92,3643),new BlockPos(5424,94,3645),new BlockPos(5424,92,3642),
        new BlockPos(5424,91,3641),new BlockPos(5424,91,3638),new BlockPos(5424,92,3637),
        new BlockPos(5424,92,3636),new BlockPos(5469,116,3656),new BlockPos(5475,114,3668));
    static void need(boolean v,String reason){if(!v)throw new IllegalStateException(reason);}
    static BlockPos findShelter(BlockPos p)throws Exception{
        var m=Class.forName("dev.riftstrata.encounter.ColdFrontHint").getDeclaredMethod("find",ServerLevel.class,BlockPos.class);
        m.setAccessible(true);return (BlockPos)m.invoke(null,world,p);
    }
    private static CompoundTag eventState(){
        try{
            var t=Class.forName("dev.riftstrata.encounter.EncounterSavedData");
            var m=t.getDeclaredMethod("peek",ServerLevel.class,String.class);m.setAccessible(true);
            var slot=(net.minecraft.world.level.saveddata.SavedData)m.invoke(null,world,"riftstrata_world_events");
            return slot==null?new CompoundTag():slot.save(new CompoundTag());
        }catch(Exception e){throw new IllegalStateException(e);}
    }
    @SubscribeEvent public static void register(net.minecraftforge.event.RegisterCommandsEvent e){
        if(!Boolean.getBoolean("riftstrata.qa.worldevents"))return;
        e.getDispatcher().register(net.minecraft.commands.Commands.literal("conflictnativeqa").requires(c->c.hasPermission(4)).executes(c->{
            world=c.getSource().getServer().overworld();
            need(world.getServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().endsWith("ColdConflictNativeSynthetic"),"disposable save");
            need(world.players().isEmpty(),"no other players");
            var initial=eventState();need(!initial.hasUUID("Owner")&&initial.getLong("Next")<=world.getGameTime(),"event slot unavailable");
            String arm=System.getProperty("riftstrata.qa.conflict","invalid");
            need(java.util.Set.of("acquire-A","acquire-B","transition-A","transition-B").contains(arm),"exact private conflict arm");
            b=arm.endsWith("-B");transition=arm.startsWith("transition-");
            need(world.getSeed()==-50119,"frozen native cold donor seed");
            world.getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL,true);
            need(world.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING),"native mob spawning enabled for real Blood Night");
            world.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(false,world.getServer());
            // Initial staging only. Native time resumes after physics/cold-position preflight.
            long day=Long.getLong("riftstrata.qa.conflict.scheduledDay",1L);
            need(day==1||day==10,"bounded predeclared Blood Night days");
            need(day==10,"controlled day differs from immutable donor Blood Night");
            world.setDayTime(day*24000L+(transition?11040:12900));
            var chunk=world.getChunk(ICE);
            BlockPos point=new BlockPos(ICE.getX(),world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,ICE.getX(),ICE.getZ()),ICE.getZ());
            actor=join(world,new GameProfile(ID,"ColdConflictNativeActor"),point);
            actor.setGameMode(GameType.SURVIVAL);
            actor.connection.teleport(point.getX()+.5,point.getY(),point.getZ()+.5,0,0);
            phase=-1;begin=world.getGameTime();running=true;
            return 1;
        }));
    }
    private static void chooseSite() throws Exception{
        stand=ICE;
        var roof=new BlockPos(5439,104,3655);
        need(world.getChunkSource().getChunkNow(stand.getX()>>4,stand.getZ()>>4)!=null,"natural stand chunk not loaded");
        var biome=world.getBiome(stand);
        need(world.isRaining() && world.canSeeSky(stand)
                && biome.value().getPrecipitationAt(stand)==net.minecraft.world.level.biome.Biome.Precipitation.SNOW,
                "frozen donor weather or original biome fails: "+biome.unwrapKey()+" rain="+world.isRaining());
        need(world.getBlockState(stand).isAir()&&world.getBlockState(stand.above()).isAir()
                &&world.getBlockState(stand.below()).isFaceSturdy(world,stand.below(),Direction.UP),"exact unmodified stand is unsafe");
        shelter=findShelter(stand);
        need(roof.equals(shelter),"exact natural roof source failed: "+shelter);
        actor.connection.teleport(stand.getX()+.5,stand.getY(),stand.getZ()+.5,0,0);
        System.out.println("CONFLICT_NATIVE_SETUP seed="+world.getSeed()+" stand="+stand+" native shelter="+shelter+" rain="+world.isRaining()+" biome="+world.getBiome(stand).unwrapKey()+" initial controlled positioning/weather only");
        world.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(true,world.getServer());
        begin=world.getGameTime();phase=0;
        System.out.println("CONFLICT_NATIVE_ARM mode="+System.getProperty("riftstrata.qa.conflict")+" game="+begin+" initialDay="+world.getDayTime()+" inventory="+actor.getInventory().items.stream().filter(x->!x.isEmpty()).toList());
    }
    @SubscribeEvent public static void tickEvent(TickEvent.ServerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!running)return;
        try{
            long now=world.getGameTime();
            if(now%20!=0)return;
            if(phase==-1){if(now-begin>=320)chooseSite();return;}
            var state=eventState();boolean own=state.hasUUID("Owner")&&ID.equals(state.getUUID("Owner"));
            need(actor.isAlive()&&world.canSeeSky(actor.blockPosition())&&!actor.isCreative()&&world.isRaining()&&actor.blockPosition().equals(stand),"actor/weather/original cold site lost");
            need(shelter.equals(findShelter(stand)),"exact native shelf changed");
            need(actor.getInventory().items.stream().allMatch(ItemStack::isEmpty)&&actor.getInventory().offhand.stream().allMatch(ItemStack::isEmpty)&&actor.experienceLevel==0&&actor.totalExperience==0,"no unexpected reward or inventory change");
            var blood=dev.riftstrata.encounter.BloodNight.phase(world);long clock=world.getDayTime(); long dayPart=Math.floorMod(clock,24000L);
            if(!bloodSeen&&blood==dev.riftstrata.encounter.BloodNight.Phase.NONE&&own){
                if(!transition)throw new IllegalStateException("pre-event cooldown/owner would mask acquire control");
                if(!preexisting){
                    need(state.getInt("WorldEventKind")==2&&state.getLong("Expires")>now+40,"native pre-Blood Cold Front reserved");
                    preexisting=true;endAt=state.getLong("Expires");warnDue=state.getLong("Due");
                    System.out.println("CONFLICT_NATIVE_PREEXISTING clock="+clock+" game="+now+" owner="+ID+" state="+state);
                }
            }
            if(blood!=dev.riftstrata.encounter.BloodNight.Phase.NONE){
                if(!bloodSeen){bloodSeen=true;firstBlood=now;System.out.println("CONFLICT_NATIVE_BLOOD phase="+blood+" firstGame="+now+" clock="+clock+" state="+state);}
                if(now%200==0){
                    need(dev.riftstrata.encounter.EncounterScheduler.naturalCandidate(world,now,200)==actor,"native candidate must be current fixture actor");
                    eligiblePolls++;
                    if(!transition)System.out.println("CONFLICT_NATIVE_FRESH_OPPORTUNITY game="+now+" dayTime="+clock+" candidate="+ID+" state="+state);
                }
                if(transition&&preexisting&&now<endAt){
                    if(b){
                        need(!state.hasUUID("Owner")&&!state.contains("Site")&&state.getLong("Due")==0&&state.getLong("Expires")==0&&state.getLong("WorldEventDayTime")==0&&state.getLong("Next")==firstBlood+48000,"active owner did not finish via native cooldown at Blood onset "+state);
                        if(now>firstBlood){need(counts.getOrDefault("riftstrata.world_event.cold_front.end",0)==0&&counts.getOrDefault("riftstrata.world_event.blood.warn",0)==1,"obsolete local end suppressed; real Blood warning exactly once "+counts);verdictSettled=true;}
                    }else {
                        need(own&&state.getInt("WorldEventKind")==2&&state.getLong("Expires")==endAt,"original candidate did not demonstrate native live overlap "+state);
                        if(now>firstBlood){need(counts.getOrDefault("riftstrata.world_event.blood.warn",0)==1&&counts.getOrDefault("riftstrata.world_event.cold_front.end",0)==0,"baseline Blood warning and no premature cold end "+counts);verdictSettled=true;}
                    }
                }
                if(!transition){
                    if(b)need(!state.hasUUID("Owner")&&!state.contains("Site")&&state.getLong("Due")==0&&state.getLong("Expires")==0&&state.getLong("Next")==0,"fresh B must stay free without artificial pre-existing cooldown "+state);
                    else if(own&&state.getInt("WorldEventKind")==2&&blood.ordinal()>=2){need(counts.getOrDefault("riftstrata.world_event.blood.start",0)>=1,"actual Blood start overlay");verdictSettled=true;}
                    else if(own&&state.getInt("WorldEventKind")==2){System.out.println("CONFLICT_NATIVE_ACQUIRE_OMEN game="+now+" state="+state);}
                    if(b&&eligiblePolls>=2&&dayPart>=13300){need(counts.getOrDefault("riftstrata.world_event.blood.start",0)==1&&counts.keySet().stream().noneMatch(k->k.startsWith("riftstrata.world_event.cold_front")),"actual Blood start and zero Cold cues "+counts);verdictSettled=true;}
                }
            }
            if(transition && bloodSeen && !preexisting){
                System.out.println("CONFLICT_NATIVE_NO_SAMPLE true Blood=true native preexisting=false window has closed");
                running=false;leave(actor);return;
            }
            if(verdictSettled){
                System.out.println("CONFLICT_NATIVE_PASS mode="+System.getProperty("riftstrata.qa.conflict")+" blood="+blood+" now="+now+" clock="+clock+" polls="+eligiblePolls+" inventory=empty state="+state+" overlays="+counts);
                running=false;leave(actor);
            }else if(dayPart>=23480||now-begin>12800){System.out.println("CONFLICT_NATIVE_NO_SAMPLE true Blood="+bloodSeen+" native preexisting="+preexisting+" polls="+eligiblePolls);running=false;leave(actor);}
        }catch(Exception x){System.out.println("CONFLICT_NATIVE_HOLD "+x);x.printStackTrace();running=false;if(actor!=null)leave(actor);}
    }
}
