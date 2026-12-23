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
    private static int ticks;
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
    static void join(MinecraftServer server) {
        if(actor!=null)throw new IllegalStateException("already started");
        level=server.overworld();var origin=level.getSharedSpawnPos();
        actor=new ServerPlayer(server,level,new GameProfile(UUID.fromString("d131a265-a7ed-4247-b355-e2baeabcdd34"),"ambience_probe"));
        actor.moveTo(origin.getX()+.5,origin.getY()+12,origin.getZ()+.5,0,0);
        connection=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(connection);
        connection.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();
        server.getPlayerList().placeNewPlayer(connection,actor);server.getConnection().getConnections().add(connection);
        actor.setGameMode(GameType.CREATIVE);actor.setInvulnerable(true);
        actor.connection.teleport(actor.getX(),actor.getY(),actor.getZ(),0,0);
    }
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e) {
        if(actor==null||e.phase!=TickEvent.Phase.END)return;
        try {
            drain(); if(++ticks<20)return;
            compare();
            System.out.println("AMBIENCE_NATIVE_PASS arm="+(FIXED?"candidate":"baseline"));
            cleanup();
        } catch(Throwable t){System.out.println("AMBIENCE_NATIVE_HOLD "+t);t.printStackTrace();cleanup();}
    }
    static void cleanup(){if(actor==null)return;level.getServer().getConnection().getConnections().remove(connection);
        level.getServer().getPlayerList().remove(actor);wire.finishAndReleaseAll();actor=null;}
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
    static void assertSample(String label,BlockPos p,String expected,BlockPos source,String hint) throws Exception {
        actor.moveTo(p.getX()+.5,p.getY(),p.getZ()+.5,0,0);drain();
        var method=Class.forName("dev.riftstrata.encounter.BloodNightAmbience",false,LOADER)
            .getMethod("sample",TickEvent.PlayerTickEvent.class);
        int previous=actor.tickCount;actor.tickCount+=Math.floorMod(37-actor.getId()-actor.tickCount,120);
        try{method.invoke(null,new TickEvent.PlayerTickEvent(TickEvent.Phase.END,actor));}
        finally{actor.tickCount=previous;}
        var seen=drain();
        if(expected==null ? !seen.isEmpty()
             : seen.size()!=2||!(seen.get(0) instanceof Packet sound)||!sound.event().equals(expected)
              ||sound.x()!=source.getX()+.5||sound.y()!=source.getY()+.5||sound.z()!=source.getZ()+.5||!seen.get(1).equals("riftstrata.blood_ambience."+hint))
            throw new AssertionError(label+" at "+p+" expected "+expected+" actual "+seen);
        System.out.println("AMBIENCE_NATIVE_CASE "+label+" pos="+p+" d="+(source==null?"null":d(atEyes(p),source))+" "+seen);
    }
    static boolean scheduled(long seed,long day){
        long x=seed^(day*0x9E3779B97F4A7C15L)^0x24BB2E7186C91D37L;
        x=(x^(x>>>30))*0xBF58476D1CE4E5B9L;x=(x^(x>>>27))*0x94D049BB133111EBL;
        x^=x>>>31;return Math.floorMod(x,6L)==0;
    }
    static void twoListeners(BlockPos far,BlockPos near,BlockPos bell) throws Exception {
        var first=actor;var firstConn=connection;var firstWire=wire;
        var second=new ServerPlayer(level.getServer(),level,new GameProfile(UUID.fromString("d131a265-a7ed-4247-b355-e2baeabcdd35"),"ambience_far"));
        var other=new Connection(PacketFlow.SERVERBOUND);var otherWire=new EmbeddedChannel(other);
        other.setProtocol(ConnectionProtocol.PLAY);otherWire.runPendingTasks();
        level.getServer().getPlayerList().placeNewPlayer(other,second);
        level.getServer().getConnection().getConnections().add(other);
        try{
            actor=second;connection=other;wire=otherWire;
            actor.setGameMode(GameType.CREATIVE);actor.setInvulnerable(true);
            assertSample("second listener far, no consumption",far,null,bell,null);
            assertSample("second listener near later, independent from first",near,"riftstrata:blood_ambience.empty_bell",bell,"empty_bell");
            assertSample("second listener same-day repeat",near,null,bell,null);
            actor=first;connection=firstConn;wire=firstWire;
            if(!drain().isEmpty())throw new AssertionError("second listener sound leaked to first recipient");
            System.out.println("AMBIENCE_NATIVE_CASE independent actual two-player recipients PASS");
        }finally{
            actor=first;connection=firstConn;wire=firstWire;
            level.getServer().getConnection().getConnections().remove(other);
            level.getServer().getPlayerList().remove(second);otherWire.finishAndReleaseAll();
        }
    }
    static void compare() throws Exception {
        level.getServer().setDifficulty(Difficulty.NORMAL,true);
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(true,level.getServer());
        level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(true,level.getServer());
        String fixture=System.getProperty("riftstrata.qa.ambience.site","lost_village");
        Site site=locate(fixture);
        var mf=Class.forName("dev.riftstrata.encounter.BloodNight",false,LOADER).getDeclaredMethod("tick",ServerLevel.class);
        mf.setAccessible(true);
        long day=Math.floorDiv(level.getDayTime(),24000)+64;
        while(!scheduled(level.getSeed(),day))day++;
        if(fixture.equals("cursed_village")) {
            var lantern=site.anchor(20,6,6);
            var farL=choose(site,p->d(atEyes(p),lantern)>=10 && d(atEyes(p),lantern)<=16);
            var nearL=choose(site,p->d(atEyes(p),lantern)<=6);
            level.setDayTime(day*24000+7000);
            mf.invoke(null,level);drain();
            assertSample("daytime at actual cursed lantern",nearL,null,lantern,null);
            level.setDayTime(day*24000+19000);
            mf.invoke(null,level);drain();
            assertSample("far lantern",farL,FIXED?null:"minecraft:block.respawn_anchor.ambient",lantern,"cursed_lantern");
            assertSample("near lantern later",nearL,FIXED?"riftstrata:blood_ambience.blue_lantern":null,lantern,"cursed_lantern");
            assertSample("repeat lantern",nearL,null,lantern,null);
            return;
        }
        if(!fixture.equals("lost_village"))throw new IllegalArgumentException(fixture);
        Site lost=site;
        level.setDayTime(day*24000+19000);
        mf.invoke(null,level);drain();
        var bell=lost.anchor(4,15,11);var boards=lost.anchor(9,7,10);
        var farB=choose(lost,p->d(atEyes(p),bell)>17 && bell.distSqr(p)<=27*27 && boards.distSqr(p)>20*20);
        var onlyB=choose(lost,p->d(atEyes(p),bell)<=15 && d(atEyes(p),boards)>=16.2);
        var onlyW=choose(lost,p->d(atEyes(p),bell)>=16.2 && d(atEyes(p),boards)<=15);
        assertSample("far lost",farB,FIXED?null:"minecraft:block.bell.resonate",bell,"empty_tower");
        assertSample("only bell later",onlyB,FIXED?"riftstrata:blood_ambience.empty_bell":null,bell,"empty_bell");
        assertSample("only boards later",onlyW,FIXED?"riftstrata:blood_ambience.old_boards":null,boards,"old_boards");
        assertSample("repeat boards",onlyW,null,boards,"old_boards");
        if (FIXED) twoListeners(farB,onlyB,bell);
    }
}
