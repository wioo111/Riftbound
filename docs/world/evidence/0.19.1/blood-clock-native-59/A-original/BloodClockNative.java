package privateqa.worldevents;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.*;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import dev.riftstrata.encounter.BloodNight;

@Mod("privateworldeventqa")
@Mod.EventBusSubscriber(modid="privateworldeventqa")
public final class BloodClockNative {
    private static final UUID ID=UUID.fromString("f9b9d491-4e60-423c-9611-0000000059a7");
    private static final BlockPos ROOM = new BlockPos(748,144,241);
    private static final BlockPos BED_FOOT = new BlockPos(748,144,242);
    private static final int WINDOW=140;
    private static MinecraftServer server;
    private static ServerLevel overworld;
    private static ServerPlayer actor, prior;
    private static Connection connection;
    private static EmbeddedChannel wire;
    private static long day, previousDay, initialDelta;
    private static int phase,ticks;
    private static boolean fixed,cold,legacy;
    private static final List<String> hints=new ArrayList<>();
    private static final List<BloodNight.Phase> views=new ArrayList<>();

    @SubscribeEvent public static void command(RegisterCommandsEvent e){
        if(!Boolean.getBoolean("riftstrata.qa.bloodclock"))return;
        e.getDispatcher().register(net.minecraft.commands.Commands.literal("bloodclocknativeqa").requires(c->c.hasPermission(4)).executes(c->{
            start(c.getSource().getServer());return 1;
        }));
    }
    private static void need(boolean b,String why){if(!b)throw new IllegalStateException(why);}
    private static long local(){return Math.floorMod(overworld.getDayTime(),24000L);}
    private static long currentDay(){return Math.floorDiv(overworld.getDayTime(),24000L);}
    private static long offset(){return overworld.getDayTime()-overworld.getGameTime();}
    private static long eligible(long d){
        while(true){
            long x=overworld.getSeed()^(d*0x9E3779B97F4A7C15L)^0x24BB2E7186C91D37L;
            x=(x^(x>>>30))*0xBF58476D1CE4E5B9L;x=(x^(x>>>27))*0x94D049BB133111EBL;x^=x>>>31;
            if(Math.floorMod(x,6L)==0)return d;
            ++d;
        }
    }
    private static void note(String label){System.out.println("BLOOD_CLOCK_NATIVE_CASE "+label+" game="+overworld.getGameTime()+" dayTime="+overworld.getDayTime()+" phase="+BloodNight.phase(overworld)+" hints="+hints+" views="+views+" state="+state());}
    private static CompoundTag state(){
        try{
            var type=Class.forName("dev.riftstrata.encounter.EncounterSavedData");
            var m=type.getDeclaredMethod("peek",ServerLevel.class,String.class);m.setAccessible(true);
            var data=(net.minecraft.world.level.saveddata.SavedData)m.invoke(null,overworld,"riftstrata_blood_night");
            return data==null?new CompoundTag():data.save(new CompoundTag());
        }catch(ReflectiveOperationException bad){throw new IllegalStateException(bad);}
    }
    private static void connect(){
        actor=new ServerPlayer(server,overworld,new GameProfile(ID,"BloodClockNativeQA"));
        connection=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(connection);
        connection.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();
        server.getPlayerList().placeNewPlayer(connection,actor);
        server.getConnection().getConnections().add(connection);
        actor.setGameMode(GameType.SURVIVAL);
        actor.setInvulnerable(true);
    }
    private static void drain(){
        if(actor==null)return;
        wire.runPendingTasks();
        Object msg;
        while((msg=wire.readOutbound())!=null){
            try{
                if(msg instanceof ClientboundPlayerPositionPacket p)actor.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(p.getId()));
                else if(msg instanceof ClientboundKeepAlivePacket p)actor.connection.handleKeepAlive(new ServerboundKeepAlivePacket(p.getId()));
                else if(msg instanceof ClientboundSystemChatPacket p&&p.overlay()&&p.content().getContents() instanceof TranslatableContents t
                        &&t.getKey().startsWith("riftstrata.world_event.blood."))hints.add(t.getKey().substring("riftstrata.world_event.blood.".length()));
                else if(msg instanceof ClientboundCustomPayloadPacket p&&p.getIdentifier().toString().equals("riftstrata:blood_night")){
                    var data=p.getData();
                    try{
                        int id=data.readVarInt();
                        need(id==0,"unexpected production message discriminator "+id);
                        int owner=data.readVarInt();var v=data.readEnum(BloodNight.Phase.class);
                        need(owner==actor.getId()&&!data.isReadable(),"production view owner/trailer");
                        views.add(v);
                    }finally{data.release();}
                }
            }finally{ReferenceCountUtil.release(msg);}
        }
    }
    private static void clearWindow(){hints.clear();views.clear();ticks=0;}
    private static void closeNative(){
        prior=actor;wire.close().awaitUninterruptibly();actor=null;ticks=0;
    }
    private static void finish(String arm){
        note(arm+" completed");
        if(actor!=null){
            server.getConnection().getConnections().remove(connection);
            server.getPlayerList().remove(actor);
            wire.finishAndReleaseAll();actor=null;
        }
        server=null;
        System.out.println("BLOOD_CLOCK_NATIVE_PASS "+arm);
    }
    private static void requireView(BloodNight.Phase expected){
        need(BloodNight.phase(overworld)==expected,"wrong actual main phase");
        need(!views.isEmpty()&&views.get(views.size()-1)==expected,"latest production player view absent/wrong "+views);
    }
    private static void clock(long target){
        var command="time set "+target;
        int r=server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),command);
        need(r>=0&&overworld.getDayTime()==target,"original console command rejected "+command+" actual "+overworld.getDayTime());
        note("vanilla-command "+command);
    }
    private static void start(MinecraftServer s){
        need(server==null,"already running");
        var path=s.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        need(path.getFileName().toString().equals("BloodClock59Synthetic"),"isolated private world only "+path);
        overworld=s.overworld();need(overworld.getSeed()==2029L,"true seed2029 natural lost village");
        fixed=Boolean.getBoolean("riftstrata.qa.bloodclock.fixed");
        var mode=System.getProperty("riftstrata.qa.bloodclock.mode","warm");
        need(Set.of("warm","cold","legacy").contains(mode),"unsupported arm");
        cold=!mode.equals("warm");legacy=mode.equals("legacy");
        if(legacy)need(fixed,"legacy arm loads A disk with B runtime");
        server=s;s.setDifficulty(Difficulty.NORMAL,true);
        overworld.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(true,s);
        overworld.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(true,s);
        overworld.getGameRules().getRule(GameRules.RULE_PLAYERS_SLEEPING_PERCENTAGE).set(100,s);
        s.getCommands().performPrefixedCommand(s.createCommandSourceStack(),"weather clear");
        var room=overworld.getChunk(ROOM);
        need(room.getBlockState(ROOM).isAir()&&room.getBlockState(ROOM.above()).isAir()
                &&room.getBlockState(ROOM.below()).is(Blocks.MOSSY_COBBLESTONE)&&!overworld.canSeeSky(ROOM),
                "native seed fixture room doesn't match worldgen");
        clearWindow();connect();
        if(cold){
            need(actor.blockPosition().closerThan(ROOM,2),"cold did not load same saved player "+actor.blockPosition());
            day=currentDay();phase=10;
        }else{
            need(actor.teleportTo(overworld,748.5,144,241.5,Set.of(),0f,0f),"venilla initial placement rejected");
            day=eligible(currentDay()+2);
            clearWindow();clock(day*24000+21000);initialDelta=offset();phase=1;
        }
    }
    private static void daylight(boolean enabled) {
        String command="gamerule doDaylightCycle "+enabled;
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(),command);
        need(overworld.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT)==enabled,"actual gamerule command failed");
    }
    private static void nativeSleep(){
        // Private copy only. Actual vanilla bed use and countdown; never call stopSleepInBed or set dawn.
        var base=Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING,Direction.NORTH);
        overworld.setBlockAndUpdate(ROOM,base.setValue(BedBlock.PART,BedPart.HEAD));
        overworld.setBlockAndUpdate(BED_FOOT,base.setValue(BedBlock.PART,BedPart.FOOT));
        need(actor.teleportTo(overworld,748.5,144,243.5,Set.of(),180f,16f),"same native room approach");
        drain();
        var hit=new BlockHitResult(Vec3.atCenterOf(BED_FOOT).add(0,.05,0),Direction.UP,BED_FOOT,false);
        var result=actor.gameMode.useItemOn(actor,overworld,actor.getItemInHand(InteractionHand.MAIN_HAND),InteractionHand.MAIN_HAND,hit);
        need(result.consumesAction()&&actor.isSleeping(),"original bed use failed (nearby monsters/path) "+result+" sleeping="+actor.isSleeping());
        note("actual vanilla bed use result="+result);
    }
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||server==null)return;
        try{
            drain();++ticks;
            if(phase==3){
                need(ticks<=80,"native connection did not remove disconnected actor");
                if(server.getPlayerList().getPlayer(ID)==null){
                    wire.finishAndReleaseAll();clearWindow();connect();
                    need(actor!=prior&&actor.blockPosition().closerThan(ROOM,2),"reconnect did not restore same room");
                    phase=4;
                }
                return;
            }
            if(ticks<WINDOW)return;
            switch(phase){
                case 1 -> {
                    requireView(BloodNight.Phase.DEEP);
                    need(Collections.frequency(hints,"deep")==1&&offset()==initialDelta&&local()>21000&&currentDay()==day,"deep positive/normal native clock");
                    note("natural ticking under stable active clock");
                    clearWindow();clock(day*24000+18000);phase=2;
                }
                case 2 -> {
                    requireView(fixed?BloodNight.Phase.NONE:BloodNight.Phase.DEEP);
                    need(currentDay()==day&&local()>18000&&local()<19000,"actual secondary clock window");
                    need(Collections.frequency(hints,"quiet")== (fixed?1:0),"rewind cleanup cue count");
                    if(fixed)need(state().getLong("Expires")==5&&state().getLong("BloodClockOffset")==initialDelta,"fixed state preserves initial anchor and consumes day");
                    note("same DEEP ordinal rewind");
                    clearWindow();closeNative();phase=3;
                }
                case 4 -> {
                    requireView(fixed?BloodNight.Phase.NONE:BloodNight.Phase.DEEP);
                    need(!hints.contains("quiet")&&!hints.contains("deep"),"same-day hints replay");
                    note("same UUID genuine same-day reconnect");
                    finish("warm");
                }
                case 10 -> {
                    requireView(fixed&&!legacy?BloodNight.Phase.NONE:BloodNight.Phase.DEEP);
                    need(!hints.contains("quiet")&&!hints.contains("deep"),"cold replay");
                    if(legacy){
                        need(state().contains("BloodClockOffset",Tag.TAG_LONG)&&state().getLong("BloodClockOffset")==offset(),"legacy active snapshot did not backfill");
                        note("old-format snapshot backfill without cue");
                        clearWindow();clock(day*24000+17700);phase=11;
                    }else{
                        note("cold reloaded active/consumed day");
                        previousDay=day;day=eligible(day+1);
                        clearWindow();clock(day*24000+18400);phase=12;
                    }
                }
                case 11 -> {
                    requireView(BloodNight.Phase.NONE);
                    need(Collections.frequency(hints,"quiet")==1,"legacy post-backfill rewind needs one clear");
                    note("legacy subsequent rewind clears");finish("legacy");
                }
                case 12 -> {
                    requireView(BloodNight.Phase.DEEP);
                    need(day>previousDay&&currentDay()==day&&Collections.frequency(hints,"deep")==1,"next eligible day failed to begin normally");
                    note("fresh next eligible day and stable native progression");
                    clearWindow();nativeSleep();phase=13;
                }
                case 13 -> {
                    requireView(BloodNight.Phase.NONE);
                    need(!actor.isSleeping()&&currentDay()>day&&local()<1000,"must wake at natural next dawn");
                    need(Collections.frequency(hints,"end")==1&&!hints.contains("quiet"),"original sleep causes one dawn end, not quiet interruption");
                    note("actual sleep→vanilla dawn, no duplicate end");
                    day=eligible(currentDay()+1);
                    clearWindow();clock(day*24000+20500);phase=14;
                }
                case 14 -> {
                    requireView(BloodNight.Phase.DEEP);
                    note("new natural-progressing DEEP before genuine gamerule freeze");
                    clearWindow();daylight(false);phase=15;
                }
                case 15 -> {
                    requireView(BloodNight.Phase.NONE);
                    need(local()>=20500&&local()<21000&&Collections.frequency(hints,"quiet")==1,"vanilla freeze should suspend without a second cue");
                    if(fixed)need(!state().getBoolean("BloodClockMoving")&&state().getLong("Expires")<5
                        && state().getLong("BloodClockOffset")==overworld.getDayTime(),"freeze must not consume selected day");
                    note("gamerule freeze retained selected day/only preexisting quiet");
                    clearWindow();daylight(true);phase=16;
                }
                case 16 -> {
                    requireView(BloodNight.Phase.DEEP);
                    need(!hints.contains("deep")&&!hints.contains("quiet"),"resume must not replay historical cues");
                    if(fixed)need(state().getBoolean("BloodClockMoving")&&state().getLong("BloodClockOffset")==offset(),"same-day resume time anchor");
                    note("natural resume preserved phase without replay");
                    clearWindow();daylight(false);phase=17;
                }
                case 17 -> {
                    requireView(BloodNight.Phase.NONE);
                    clearWindow();clock(day*24000+18000);phase=18;
                }
                case 18 -> {
                    requireView(BloodNight.Phase.NONE);
                    if(fixed)need(state().getLong("Expires")==5,"explicit same-phase jump while frozen must consume the event");
                    clearWindow();daylight(true);phase=19;
                }
                case 19 -> {
                    requireView(fixed?BloodNight.Phase.NONE:BloodNight.Phase.DEEP);
                    need(!hints.contains("deep")&&!hints.contains("quiet"),"re-enable after frozen rewind must not replay historical cues");
                    note("denied day cannot be revived by repeated daylight toggles");
                    finish("cold");
                }
                default -> throw new IllegalStateException("invalid observer step "+phase);
            }
        }catch(Throwable failure){
            System.out.println("BLOOD_CLOCK_NATIVE_HOLD "+failure);failure.printStackTrace();
            if(actor!=null){server.getConnection().getConnections().remove(connection);server.getPlayerList().remove(actor);wire.finishAndReleaseAll();actor=null;}
            server=null;
        }
    }
}
