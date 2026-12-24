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
public final class TideNative {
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
                if(message instanceof ClientboundSetActionBarTextPacket action && action.getText().getContents() instanceof TranslatableContents t && t.getKey().startsWith("riftstrata.world_event.tide")) {
                    cues.merge(t.getKey(),1,Integer::sum);System.out.println("TIDE_NATIVE_ACTIONBAR "+t.getKey());
                }
                if(message instanceof ClientboundSystemChatPacket chat && chat.overlay() && chat.content().getContents() instanceof TranslatableContents t && t.getKey().startsWith("riftstrata.world_event.tide")) {
                    cues.merge(t.getKey(),1,Integer::sum);System.out.println("TIDE_NATIVE_ACTIONBAR "+t.getKey());
                }
                if(message instanceof net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket p && p.getParticle().getType()==net.minecraft.core.particles.ParticleTypes.BUBBLE && p.getCount()==7 && running && !cold) {
                    var expected=actor.getEyePosition().add(Vec3.atCenterOf(TARGET).subtract(actor.getEyePosition()).normalize().scale(1.2));
                    if(expected.distanceTo(new Vec3(p.getX(),p.getY(),p.getZ()))<.1){dust++;System.out.println("TIDE_NATIVE_DUST t="+world.getGameTime()+" count="+p.getCount()+" pos="+p.getX()+","+p.getY()+","+p.getZ());}
                }
                if(message instanceof net.minecraft.network.protocol.game.ClientboundSoundPacket a && running && !cold && a.getSource()==net.minecraft.sounds.SoundSource.AMBIENT &&
                   a.getSound().value().getLocation().equals(net.minecraft.sounds.SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT.getLocation()) &&
                   Math.abs(a.getVolume()-.85F)<.001F && Math.abs(a.getPitch()-.7F)<.001F &&
                   Vec3.atCenterOf(TARGET).distanceTo(new Vec3(a.getX(),a.getY(),a.getZ()))<1.0) {
                    sounds++;System.out.println("TIDE_NATIVE_SOUND t="+world.getGameTime()+" pos="+a.getX()+","+a.getY()+","+a.getZ());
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
    private static final UUID ID=UUID.fromString("f9b9d491-4e60-423c-9611-000000000359");
    private static final BlockPos STAND=new BlockPos(363,39,-535), TARGET=new BlockPos(359,42,-535), CHEST=new BlockPos(358,43,-534);
    static final int[][] BELLS={{349,53,-536},{357,41,-536},{364,33,-536},{371,26,-536}};
    static boolean drinking; static long drinkStart;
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
        var m=Class.forName("dev.riftstrata.encounter.TideHint").getDeclaredMethod("find",ServerLevel.class,net.minecraft.world.entity.player.Player.class);
        m.setAccessible(true);var target=m.invoke(null,world,actor);if(target==null)return null;
        var c=target.getClass().getDeclaredMethod("chest");c.setAccessible(true);need(CHEST.equals(c.invoke(target)),"actual exact natural original trench chest provenance");
        var e=target.getClass().getDeclaredMethod("entrance");e.setAccessible(true);return (BlockPos)e.invoke(target);
    }
    private static int received(String kind){return cues.getOrDefault("riftstrata.world_event.tide."+kind,0);}
    @SubscribeEvent public static void register(net.minecraftforge.event.RegisterCommandsEvent e){
        if(!Boolean.getBoolean("riftstrata.qa.worldevents"))return;
        e.getDispatcher().register(net.minecraft.commands.Commands.literal("tidenativeqa").requires(c->c.hasPermission(4)).executes(c->{
            world=c.getSource().getServer().overworld();
            need(world.getServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().endsWith("TideNativeSynthetic")&&world.getSeed()==12001,"disposable native seed only");
            need(world.players().isEmpty()&&world.getForcedChunks().isEmpty(),"no other players/forced chunks");
            cold=Boolean.getBoolean("riftstrata.qa.worldevents.cold");
            expectedNext=Long.getLong("riftstrata.qa.worldevents.expectedNext",0L);
            var s=eventState();need(!s.hasUUID("Owner")&&(cold?s.getLong("Next")==expectedNext&&expectedNext>world.getGameTime():s.getLong("Next")<=world.getGameTime()),"initial slot");
            need(world.getDifficulty()==net.minecraft.world.Difficulty.EASY&&world.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DAYLIGHT),"ordinary original Easy daylight");
            actor=join(world,new GameProfile(ID,"TideNativeActor"),STAND);
            if(!cold){actor.setGameMode(GameType.SPECTATOR);actor.connection.teleport(STAND.getX()+.5,STAND.getY(),STAND.getZ()+.5,0,0);}
            phase=-1;begin=world.getGameTime();running=true;return 1;
        }));
    }
    private static boolean loaded(){return world.getChunkSource().getChunkNow(STAND.getX()>>4,STAND.getZ()>>4)!=null&&world.getChunkSource().getChunkNow(TARGET.getX()>>4,TARGET.getZ()>>4)!=null&&world.isPositionEntityTicking(STAND);}
    private static void valid()throws Exception{
        need(loaded()&&actor.isAlive()&&actor.getHealth()>=9&&actor.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&actor.blockPosition().equals(STAND)&&actor.isUnderWater()&&actor.getAirSupply()>120&&actor.hasEffect(net.minecraft.world.effect.MobEffects.WATER_BREATHING)&&world.getBlockState(STAND).is(Blocks.WATER)&&world.getBlockState(STAND.above()).is(Blocks.WATER)&&world.getBlockState(STAND.below()).isFaceSturdy(world,STAND.below(),Direction.UP)&&world.getForcedChunks().isEmpty(),"actual deep natural water and survival air/safety");
        need(world.getBiome(STAND).is(net.minecraft.world.level.biome.Biomes.DEEP_COLD_OCEAN)&&TARGET.equals(find()),"original real trench chest and approach");
        need(actor.getInventory().countItem(Items.GLASS_BOTTLE)==1&&actor.getInventory().items.stream().filter(s->!s.isEmpty()).count()==1&&actor.getInventory().offhand.stream().allMatch(ItemStack::isEmpty)&&actor.getInventory().armor.stream().allMatch(ItemStack::isEmpty)&&actor.totalExperience==0,"one original native potion bottle, no event rewards or other inventory");
    }
    private static void snapshotBells(){
       for(int[] b:BELLS){
        BlockPos base=new BlockPos(b[0],b[1],b[2]);
        for(int y=0;y<=5;y++) {BlockPos p=base.above(y);snapshot.put(p,world.getBlockState(p));}
        for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=0;dz++)for(int dy=0;dy<=1;dy++){BlockPos p=base.offset(dx,dy,dz);snapshot.put(p,world.getBlockState(p));}
       }
       for(BlockPos p:java.util.List.of(STAND.below(),STAND,STAND.above(),TARGET,CHEST))snapshot.put(p,world.getBlockState(p));
    }
    private static final Map<UUID,Vec3> fishVel=new HashMap<>();private static final java.util.Set<UUID> observed=new java.util.HashSet<>();private static int fishMoves,fishWindows;
    private static java.util.List<net.minecraft.world.entity.animal.AbstractSchoolingFish> fish(){
       return world.getEntitiesOfClass(net.minecraft.world.entity.animal.AbstractSchoolingFish.class,new net.minecraft.world.phys.AABB(TARGET).inflate(4),m->m.isAlive()&&m.isInWater()&&!m.fromBucket()&&!m.isPersistenceRequired()&&!m.hasCustomName());
    }
    private static boolean pulseTick(net.minecraftforge.event.TickEvent.LevelTickEvent e){
       if(!running||cold||world==null||e.level!=world||e.phase!=TickEvent.Phase.END||phase<1||phase>2)return false;
       long now=world.getGameTime();return now>=warnDue&&now<endAt&&(now-warnDue)%100==0;
    }
    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.HIGHEST) public static void beforeFish(net.minecraftforge.event.TickEvent.LevelTickEvent e){
       if(!pulseTick(e))return;fishVel.clear();for(var m:fish()){fishVel.put(m.getUUID(),m.getDeltaMovement());if(m.getSpawnType()==net.minecraft.world.entity.MobSpawnType.NATURAL)observed.add(m.getUUID());}
    }
    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.LOWEST) public static void afterFish(net.minecraftforge.event.TickEvent.LevelTickEvent e){
       if(!pulseTick(e))return;fishWindows++;
       for(var m:fish()){Vec3 previous=fishVel.get(m.getUUID());if(previous==null)continue;
          Vec3 delta=Vec3.atCenterOf(TARGET).subtract(m.position()).multiply(1,.2,1);
          Vec3 expected=previous.add(delta.normalize().scale(.07)).scale(.97);
          if(previous.distanceTo(m.getDeltaMovement())>1e-6&&expected.distanceTo(m.getDeltaMovement())<1e-6){fishMoves++;System.out.println("TIDE_NATIVE_FISH_MATCH uuid="+m.getUUID()+" actualSpawnType="+m.getSpawnType()+" before="+previous+" after="+m.getDeltaMovement());}
       }
       System.out.println("TIDE_NATIVE_FISH_WINDOW game="+world.getGameTime()+" realExisting="+fishVel.size()+" matchedCumulative="+fishMoves+" independentlyNative="+observed.size());
    }
    @SubscribeEvent public static void tickEvent(TickEvent.ServerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!running)return;
        try{
            long now=world.getGameTime();if(now%20!=0)return;
            if(phase==-1){
                if(!loaded()||now-begin<140){need(now-begin<600,"bounded ordinary actor residency");return;}
                if(!cold&&!drinking){
                    if(now%200!=20)return; // the real next sample cannot precede 32-tick vanilla drinking
                    actor.setGameMode(GameType.SURVIVAL);
                    var pot=net.minecraft.world.item.alchemy.PotionUtils.setPotion(new ItemStack(Items.POTION),net.minecraft.world.item.alchemy.Potions.LONG_WATER_BREATHING);
                    actor.getInventory().selected=0;actor.setItemInHand(InteractionHand.MAIN_HAND,pot);
                    var use=actor.gameMode.useItem(actor,world,pot,InteractionHand.MAIN_HAND);
                    need(use.consumesAction()&&actor.isUsingItem(),"actual normal potion use begins");
                    drinking=true;drinkStart=now;return;
                }
                if(!cold&&now-drinkStart<40)return;
                valid();snapshotBells();
                System.out.println("TIDE_NATIVE_SETUP seed="+world.getSeed()+" stand="+actor.position()+" target="+TARGET+" chest="+CHEST+" air="+actor.getAirSupply()+" cold="+cold+" source=natural old FULL; initial spectator residency/placement only, one genuine vanilla long water breathing potion consumed; no clock/weather/RNG changes; mouthSnapshot="+snapshot.size());
                begin=now;phase=0;var opening=eventState();if(!cold)need(!opening.hasUUID("Owner")&&opening.getLong("Next")<=now,"actual scheduler opening after residency");return;
            }
            valid();need(snapshot.entrySet().stream().allMatch(x->world.getBlockState(x.getKey()).equals(x.getValue())),"original four bell mouths, water column and wreck states unchanged");
            var state=eventState();boolean own=state.hasUUID("Owner")&&ID.equals(state.getUUID("Owner"));
            if(cold){
                need(!own&&state.getLong("Next")==expectedNext&&cues.isEmpty()&&!state.contains("Site"),"cold replay/deadline changed");
                if(now-begin>=240){System.out.println("TIDE_NATIVE_PASS COLD next="+expectedNext+" inventory=1 noReplay=true");running=false;leave(actor);}return;
            }
            if(phase==0&&!own&&now-begin>=5400){System.out.println("TIDE_NATIVE_NO_SAMPLE one bounded natural window complete");running=false;leave(actor);return;}
            need(now-begin<6400,"bounded lifecycle");
            if(phase==0&&own){
                need(state.getInt("WorldEventKind")==5&&state.contains("TideChest")&&BlockPos.of(state.getLong("TideChest")).equals(CHEST)&&state.contains("Site")&&BlockPos.of(state.getLong("Site")).equals(TARGET),"actual original trench tide chest/approach");
                warnDue=state.getLong("Due");endAt=state.getLong("Expires");need(warnDue-now==60&&endAt-warnDue==400,"deadlines");
                System.out.println("TIDE_NATIVE_WARN now="+now+" state="+state);phase=1;
            }else if(phase==1&&own&&state.getLong("Due")==0){
                need(now==warnDue&&state.getLong("Expires")==endAt,"active deadline");System.out.println("TIDE_NATIVE_BEGIN now="+now+" state="+state);phase=2;
            }else if(phase==2&&!own){
                need(now==endAt&&state.getLong("Next")==now+48000&&!state.contains("Site"),"terminal/cooldown");
                terminalNext=state.getLong("Next");System.out.println("TIDE_NATIVE_TERMINAL now="+now+" state="+state);phase=3;
            }else if(phase==3){
                need(received("warn")==1&&received("start")==1&&received("end")==1&&dust==4&&sounds==4,"native cue cardinalities "+cues+" dust="+dust+" sounds="+sounds);
                System.out.println("TIDE_NATIVE_PASS WARM next="+terminalNext+" inventory=1 dust="+dust+" sounds="+sounds+" fourBellMouthStatesUnchanged=true fishWindows="+fishWindows+" fishMoves="+fishMoves);running=false;leave(actor);
            }
        }catch(Exception x){System.out.println("TIDE_NATIVE_HOLD "+x);x.printStackTrace();running=false;if(actor!=null)leave(actor);}
    }
}
