package privateqa.summon;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.*;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod("privatesummonqa")
@Mod.EventBusSubscriber(modid="privatesummonqa")
public final class SummonSuite {
    static ServerPlayer actor;
    static Connection connection;
    static EmbeddedChannel channel;
    static ServerLevel level;
    static BlockPos stand;
    static int tick;
    static int roofTicks;
    static int passed;
    static final UUID ID=UUID.fromString("28d386e1-a645-4a3b-9667-4ab50aa68c8b");
    @SubscribeEvent public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(LiteralArgumentBuilder.<CommandSourceStack>literal("summonnativeqa")
            .requires(s -> s.hasPermission(4) && Boolean.getBoolean("riftstrata.qa.summon"))
            .executes(c->{join(c.getSource().getServer()); return 1;}));
    }
    static void join(MinecraftServer server) {
        if(actor!=null) throw new IllegalStateException("already joined");
        level=server.overworld();
        var origin=level.getSharedSpawnPos();
        stand=new BlockPos(origin.getX(),Math.min(level.getMaxBuildHeight()-12,Math.max(120,origin.getY()+20)),origin.getZ());
        actor=new ServerPlayer(server,level,new GameProfile(ID,"summon_probe"));
        actor.moveTo(stand.getX()+.5,stand.getY(),stand.getZ()+.5,0,0);
        connection=new Connection(PacketFlow.SERVERBOUND);
        channel=new EmbeddedChannel(connection);
        connection.setProtocol(ConnectionProtocol.PLAY);
        channel.runPendingTasks();
        server.getPlayerList().placeNewPlayer(connection,actor);
        server.getConnection().getConnections().add(connection);
        actor.setGameMode(GameType.SURVIVAL);
        actor.setInvulnerable(true);
        actor.connection.teleport(stand.getX()+.5,stand.getY(),stand.getZ()+.5,0,0);
    }
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e) {
        if(actor==null||e.phase!=TickEvent.Phase.END)return;
        try {
            Object msg;
            channel.runPendingTasks();
            while((msg=channel.readOutbound())!=null) {
                if(msg instanceof ClientboundPlayerPositionPacket p)actor.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(p.getId()));
                if(msg instanceof ClientboundKeepAlivePacket p)actor.connection.handleKeepAlive(new ServerboundKeepAlivePacket(p.getId()));
                ReferenceCountUtil.release(msg);
            }
            if(++tick>300)throw new AssertionError("player chunk never became loaded");
            if(tick<10||!level.hasChunkAt(stand))return;
            if(roofTicks==0)prepareOverworld();
            if(++roofTicks<30||level.canSeeSky(stand))return;
            run();
            System.out.println("SUMMON_NATIVE_PASS cases="+passed+" scope=overworld_rejections");
            cleanup();
        } catch(Throwable t) {
            System.out.println("SUMMON_NATIVE_HOLD "+t);
            t.printStackTrace();
            cleanup();
        }
    }
    static void cleanup() {
        if(actor==null)return;
        level.getServer().getConnection().getConnections().remove(connection);
        level.getServer().getPlayerList().remove(actor);
        channel.finishAndReleaseAll();
        actor=null;
    }
    static Map<String,CompoundTag> snapshot() {
        // Call the mod's read-only accessor for encounter slots; copy serialized values.
        try {
            var clazz=Class.forName("dev.riftstrata.encounter.EncounterSavedData",false,SummonSuite.class.getClassLoader());
            var peek=clazz.getDeclaredMethod("peek",ServerLevel.class,String.class);
            peek.setAccessible(true);
            var result=new TreeMap<String,CompoundTag>();
            for(var key:List.of("riftstrata_winter","riftstrata_crystal_matriarch","wall_of_flesh","court_lord","sky_whale","riftstrata_corruption_seal")) {
                var s=(net.minecraft.world.level.saveddata.SavedData)peek.invoke(null,level,key);
                if(s!=null)result.put(key,s.save(new CompoundTag()));
            }
            return result;
        } catch(ReflectiveOperationException err) {throw new IllegalStateException(err);}
    }
    static void one(String item,String reason, Direction face, boolean expectedGround,float pitch,long time,boolean fallback) {
        var id=new ResourceLocation(item.contains(":")?item:"riftstrata:"+item);
        var obj=BuiltInRegistries.ITEM.get(id);
        if(obj==Items.AIR)throw new AssertionError("unregistered "+id);
        level.setDayTime(time);
        actor.moveTo(stand.getX()+.5,stand.getY(),stand.getZ()+.5,0,pitch);
        actor.setOnGround(expectedGround);
        var stack=new ItemStack(obj);
        stack.setHoverName(net.minecraft.network.chat.Component.literal("native-summon-fixture"));
        actor.setItemInHand(InteractionHand.MAIN_HAND,stack);
        var support=stand.below();
        var hit=face==null?null:new BlockHitResult(Vec3.atCenterOf(support).add(face.getStepX()*.5,face.getStepY()*.5,face.getStepZ()*.5),face,support,false);
        var receipt=NativeSummonProbe.rejection(actor,channel,new NativeSummonProbe.Case(item+":"+reason,InteractionHand.MAIN_HAND,hit,reason==null?null:"riftstrata."+reason,fallback),SummonSuite::snapshot);
        actor.stopUsingItem();
        passed++; System.out.println("SUMMON_NATIVE_CASE "+receipt);
    }
    static void prepareOverworld() {
        level.getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL,true);
        level.setBlockAndUpdate(stand.below(),Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(stand,Blocks.AIR.defaultBlockState());
        level.setBlockAndUpdate(stand.above(),Blocks.AIR.defaultBlockState());
        // Roof intentionally used for fixtures whose preceding environmental gates pass.
        for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++)
            level.setBlockAndUpdate(stand.offset(x,3,z),Blocks.STONE.defaultBlockState());
    }
    static void run() {
        System.out.println("SUMMON_NATIVE_FIXTURE sky="+level.canSeeSky(stand)+" settleTicks="+roofTicks+" "+stand);
        one("frost_sigil","sigil.fail.face",Direction.NORTH,true,0,0,false);
        one("sky_lure","lure.dusk",Direction.UP,true,0,0,false);
        one("sky_lure","lure.sky",Direction.UP,true,0,12500,false);
        one("suspicious_lens","eye.wait_night",null,true,0,12000,false);
        one("suspicious_lens","eye.look_up",null,true,0,14000,false);
        one("suspicious_lens","eye.open_sky",null,true,-45,14000,false);
        one("worm_food","ritual.stand",null,false,0,14000,false);
        one("hostile_flare","deer.open_sky",null,true,0,14000,false);
        one("slime_crown","king_slime.top_face",Direction.NORTH,true,0,0,false);
        one("bloody_spine","brain.depth",null,true,0,14000,false);
        one("mechanical_worm","destroyer.wait_night",null,true,0,12000,false);
        one("mechanical_worm","ritual.stand",null,false,0,14000,false);
        one("mechanical_worm","destroyer.open_sky",null,true,0,14000,false);
        one("abyssal_conch","wyrm.call.depth",null,true,0,14000,false);
        one("celestial_sigil","moon.go_end",null,true,0,14000,false);
        one("minecraft:spyglass",null,null,true,-45,14000,true);
        one("minecraft:ghast_tear",null,Direction.UP,true,0,14000,true);
        // Ordinary crystal is an isolation control, not the special chamber fixture.
        level.setBlockAndUpdate(stand.below(),Blocks.AMETHYST_CLUSTER.defaultBlockState());
        one("minecraft:amethyst_shard",null,Direction.UP,true,0,14000,true);
    }
}
