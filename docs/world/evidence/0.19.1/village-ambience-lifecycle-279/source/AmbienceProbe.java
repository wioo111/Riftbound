package privateqa.ambience;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import java.util.function.Predicate;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.*;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.resources.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod("privateambienceqa")
@Mod.EventBusSubscriber(modid="privateambienceqa")
public final class AmbienceProbe {
    private static ServerPlayer actor;
    private static Connection connection;
    private static EmbeddedChannel wire;
    private static ServerLevel level;
    private static int ticks, stage;
    private static final UUID UUID_ACTOR = UUID.fromString("4a4a8ace-81e8-45a2-8342-034daee6b279");
    private static final boolean COLD = Boolean.getBoolean("riftstrata.qa.ambience.cold");
    private static final List<Object> observed = new ArrayList<>();
    private static MinecraftServer server;
    private static Site lost;
    private static BlockPos bell, boards, outside, inside;
    private static long sessionDay;
    // WorldEvents selects day within 20 ticks; ambience then samples every 120.
    private static final int WINDOW = 160;
    private static final String BELL = "empty_bell", BOARDS = "old_boards";
    private static net.minecraft.server.level.ServerPlayer oldActor;
    private static final boolean FIXED = Boolean.getBoolean("riftstrata.qa.ambience.fixed");
    private static final ClassLoader LOADER = AmbienceProbe.class.getClassLoader();
    private static final Set<String> OLD = Set.of("minecraft:block.bell.resonate",
        "minecraft:block.wooden_door.close","minecraft:block.respawn_anchor.ambient");
    record Site(ResourceLocation id, PoolElementStructurePiece piece) {
        BlockPos anchor(int x,int y,int z){return piece.getPosition().offset(StructureTemplate.transform(
            new BlockPos(x,y,z),Mirror.NONE,piece.getRotation(),BlockPos.ZERO));}
    }
    record Packet(String event,double x,double y,double z,float volume,float pitch) {}

    @SubscribeEvent public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(LiteralArgumentBuilder.<CommandSourceStack>literal("ambiencenativeqa")
            .requires(s -> s.hasPermission(4) && Boolean.getBoolean("riftstrata.qa.ambience"))
            .executes(ctx->{join(ctx.getSource().getServer());return 1;}));
    }
    static void join(MinecraftServer s) {
        if(server!=null)throw new IllegalStateException("already started");
        var path=s.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).toAbsolutePath().normalize();
        if(!path.getFileName().toString().equals("Ambience279LifecycleSynthetic"))throw new IllegalStateException("private QA path only: "+path);
        server=s;level=s.overworld();
        if(level.getSeed()!=2029L)throw new IllegalStateException("need the true 2029 natural lost village");
        level.getServer().setDifficulty(Difficulty.NORMAL,true);
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(true,s);
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(true,s);
        connect();stage=0;ticks=0;
    }
    static void connect() {
        actor=new ServerPlayer(server,level,new GameProfile(UUID_ACTOR,"AmbienceLifecycleQA"));
        connection=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(connection);
        connection.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();
        server.getPlayerList().placeNewPlayer(connection,actor);
        server.getConnection().getConnections().add(connection);
        actor.setGameMode(GameType.CREATIVE);actor.setInvulnerable(true);
        // Null network client does not send movement packets. No physics drift at measured position.
        actor.setNoGravity(true);
    }
    static void disconnect() {
        oldActor=actor;
        // Closing the real EmbeddedChannel triggers native connection teardown on the server.
        wire.close().awaitUninterruptibly();
        actor=null;
        ticks=0;
    }
    static void cleanup() {
        if(actor!=null) {
            level.getServer().getConnection().getConnections().remove(connection);
            level.getServer().getPlayerList().remove(actor);wire.finishAndReleaseAll();actor=null;
        }
        server=null;
    }
    static void note(String line){System.out.println("AMBIENCE_LIFECYCLE_CASE "+line);}
    static void visit(ServerLevel dest,BlockPos p) {
        if(!actor.teleportTo(dest,p.getX()+.5,p.getY(),p.getZ()+.5,Set.of(),0,0))
            throw new AssertionError("native teleport declined "+dest.dimension()+" "+p);
        if(actor.serverLevel()!=dest)throw new AssertionError("native dimension failed");
        actor.setDeltaMovement(Vec3.ZERO);dest.getChunkSource().move(actor);
        // Keep sound packets; only teleport acknowledgements are drained by the end-of-tick logic.
        ticks=0;
    }
    static void check(String what,String expected,BlockPos src) {
        var got=List.copyOf(observed);observed.clear();
        if(expected==null ? !got.isEmpty() : got.size()!=2 || !(got.get(0) instanceof Packet p)
          || !p.event().equals("riftstrata:blood_ambience."+expected)
          || p.x()!=src.getX()+.5 || p.y()!=src.getY()+.5 || p.z()!=src.getZ()+.5
          || !got.get(1).equals("riftstrata.blood_ambience."+expected))
            throw new AssertionError(what+" expected="+expected+" got="+got);
        note(what+" day="+Math.floorDiv(level.getDayTime(),24000L)+" dim="+actor.serverLevel().dimension().location()+" pos="+actor.blockPosition()+" "+got);
    }
    static long nextDay(long minimum){while(!scheduled(level.getSeed(),minimum))minimum++;return minimum;}
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e) {
        if(server==null||e.phase!=TickEvent.Phase.END)return;
        try {
            if(actor!=null)observed.addAll(drain());
            if(stage==0) {
                lost=locate("lost_village");bell=lost.anchor(4,15,11);boards=lost.anchor(9,7,10);
                outside=choose(lost,p->level.canSeeSky(p)&&d(atEyes(p),bell)<15&&d(atEyes(p),boards)>16.2);
                // x17..24/z10..17 is the authored cartographer house; roof y10, floor y5.
                inside=lost.anchor(20,6,15);
                var roof=lost.anchor(20,10,15);
                if(level.canSeeSky(inside) || d(atEyes(inside),boards)>=15 || d(atEyes(inside),bell)<=16.2
                  || !level.getBlockState(inside).isAir() || !level.getBlockState(inside.above()).isAir()
                  || !level.getBlockState(roof).isFaceSturdy(level,roof,Direction.DOWN)
                  || !level.getBlockState(inside.below()).isFaceSturdy(level,inside.below(),Direction.UP))
                     throw new AssertionError("native cartographer floor/roof/headroom/range invalid "+inside+" "+roof);
                note("actual natural roof comparison outside="+outside+" sky="+level.canSeeSky(outside)
                    +" indoors="+inside+" sky="+level.canSeeSky(inside)+" bell="+bell+" boards="+boards);
                if(COLD) {
                    sessionDay=Math.floorDiv(level.getDayTime(),24000L);
                    if(!scheduled(level.getSeed(),sessionDay)||!actor.blockPosition().closerThan(outside,1))
                        throw new AssertionError("cold did not load yesterday's native UUID/position/phase");
                    visit(level,outside);stage=9;
                } else {
                    sessionDay=nextDay(Math.floorDiv(level.getDayTime(),24000L)+2);
                    level.setDayTime(sessionDay*24000+15500);visit(level,outside);stage=1;
                }
                return;
            }
            if(stage==6) {
                if(++ticks>=70)throw new AssertionError("native connection did not close/remove player");
                if(server.getPlayerList().getPlayer(UUID_ACTOR)==null) {
                    wire.finishAndReleaseAll();connect();
                    if(actor==oldActor || !actor.blockPosition().closerThan(outside,1))throw new AssertionError("UUID or saved location failed on true reconnect");
                    stage=7;ticks=0;
                }
                return;
            }
            if(++ticks<WINDOW)return;
            switch(stage) {
                case 1 -> {check("outdoor bell first",BELL,bell);visit(level,inside);stage=2;}
                case 2 -> {check("enter genuinely roofed other source",BOARDS,boards);visit(level,outside);stage=3;}
                case 3 -> {check("leave roof, same bell suppressed",null,null);var nether=server.getLevel(net.minecraft.world.level.Level.NETHER);
                           if(nether==null)throw new AssertionError("native Nether is absent");visit(nether,new BlockPos(0,129,0));stage=4;}
                case 4 -> {check("actual Nether quiet",null,null);visit(level,outside);stage=5;}
                case 5 -> {check("actual Overworld return no same-day replay",null,null);disconnect();stage=6;}
                case 7 -> {check("new native connection on same-day",FIXED?null:BELL,bell);
                           sessionDay=nextDay(sessionDay+1);level.setDayTime(sessionDay*24000+15500);ticks=0;stage=8;}
                case 8 -> {check("next natural eligible day same-source positive",BELL,bell);
                           cleanup();System.out.println("AMBIENCE_LIFECYCLE_PASS warm saved-day="+sessionDay+" pos="+outside);}
                case 9 -> {check("cold same-day same UUID",FIXED?null:BELL,bell);visit(level,inside);stage=10;}
                case 10 -> {check("cold other source unconsumed",BOARDS,boards);
                            cleanup();System.out.println("AMBIENCE_LIFECYCLE_PASS cold saved-day="+sessionDay);}
                default -> throw new AssertionError(stage);
            }
        }catch(Throwable t){System.out.println("AMBIENCE_LIFECYCLE_HOLD "+t);t.printStackTrace();cleanup();}
    }
    static List<Object> drain(){
        wire.runPendingTasks();List<Object> messages=new ArrayList<>();Object x;
        while((x=wire.readOutbound())!=null) {
            try {
                if(x instanceof ClientboundPlayerPositionPacket p)actor.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(p.getId()));
                else if(x instanceof ClientboundKeepAlivePacket p)actor.connection.handleKeepAlive(new ServerboundKeepAlivePacket(p.getId()));
                else if(x instanceof ClientboundSoundPacket p) {
                    String id=p.getSound().value().getLocation().toString();
                    if(OLD.contains(id)||id.startsWith("riftstrata:blood_ambience."))messages.add(new Packet(id,p.getX(),p.getY(),p.getZ(),p.getVolume(),p.getPitch()));
                } else if(x instanceof ClientboundSystemChatPacket c && c.overlay() && c.content().getContents() instanceof TranslatableContents tr
                    && tr.getKey().startsWith("riftstrata.blood_ambience.")) messages.add(tr.getKey());
            }finally{ReferenceCountUtil.release(x);}
        }
        return messages;
    }
    static Site locate(String type) {
        ResourceLocation id=new ResourceLocation("riftstrata","long_night/"+type);
        var key=ResourceKey.create(Registries.STRUCTURE,id);
        var registry=level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        var holder=registry.getHolderOrThrow(key);
        int cx=Integer.getInteger("riftstrata.qa.ambience.chunkX",48);
        int cz=Integer.getInteger("riftstrata.qa.ambience.chunkZ",16);
        var chunk=level.getChunk(cx,cz);
        var start=chunk.getStartForStructure(holder.value());
        if(start==null||!start.isValid()||start.getPieces().size()!=1||!(start.getPieces().get(0) instanceof PoolElementStructurePiece p))
            throw new AssertionError("no matching native piece for "+id+" at "+cx+","+cz);
        var bb=p.getBoundingBox();
        // Test-only: access exactly the small set of chunks intersecting the authored parcel.
        for(int x=bb.minX()>>4;x<=bb.maxX()>>4;x++)for(int z=bb.minZ()>>4;z<=bb.maxZ()>>4;z++)level.getChunk(x,z);
        System.out.println("AMBIENCE_NATIVE_SITE "+id+" seed="+level.getSeed()+" start="+p.getPosition()+" bounds="+bb);
        return new Site(id,p);
    }
    static Vec3 atEyes(BlockPos feet){return Vec3.atBottomCenterOf(feet).add(0,actor.getEyeHeight(),0);}
    static double d(Vec3 v,BlockPos at){return v.distanceTo(Vec3.atCenterOf(at));}
    static BlockPos choose(Site site, Predicate<BlockPos> condition) throws Exception {
        var bbox=site.piece().getBoundingBox();
        var siteAt=Class.forName("dev.riftstrata.world.longnight.LongNightVillages",false,LOADER)
            .getMethod("siteAt",ServerLevel.class,BlockPos.class);
        for(int y=bbox.minY()+1;y<bbox.maxY();y++)for(int x=bbox.minX();x<=bbox.maxX();x++)for(int z=bbox.minZ();z<=bbox.maxZ();z++){
            var p=new BlockPos(x,y,z);
            if(!condition.test(p)||!level.getBlockState(p).isAir()||!level.getBlockState(p.above()).isAir())continue;
            if(((Optional<?>)siteAt.invoke(null,level,p)).isPresent())return p;
        }
        throw new AssertionError("no candidate in real parcel "+site.id());
    }
    static boolean scheduled(long seed,long day){
        long x=seed^(day*0x9E3779B97F4A7C15L)^0x24BB2E7186C91D37L;
        x=(x^(x>>>30))*0xBF58476D1CE4E5B9L;x=(x^(x>>>27))*0x94D049BB133111EBL;
        x^=x>>>31;return Math.floorMod(x,6L)==0;
    }
}
