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
    static boolean cancelInsertion;
    static int deniedInserts;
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
            if(++roofTicks<30||!level.canSeeSky(stand))return;
            run();
            System.out.println("SUMMON_NATIVE_PASS cases="+passed+" scope=sky_lure_six_unique");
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
    @SubscribeEvent public static void denyOne(net.minecraftforge.event.entity.EntityJoinLevelEvent event) {
        if(cancelInsertion && event.getLevel()==level && BuiltInRegistries.ENTITY_TYPE.getKey(event.getEntity().getType())
            .toString().equals("riftstrata:rift_ray")){
            deniedInserts++;
            event.setCanceled(true);
        }
    }
    static void block(BlockPos p, net.minecraft.world.level.block.Block b){level.setBlockAndUpdate(p,b.defaultBlockState());}
    static void prepareOverworld() {
        level.getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL,true);
        // Large airborne site; column minima above native terrain. Clear only this test parcel.
        for(int x=-4;x<=4;x++)for(int z=-4;z<=4;z++)for(int y=0;y<=9;y++)block(stand.offset(x,y,z),Blocks.AIR);
        block(stand.below(),Blocks.STONE);
    }
    static void cast(String expected){one("sky_lure",expected,Direction.UP,true,0,12500,false);}
    static void validBorder(){
        var obj=BuiltInRegistries.ITEM.get(new ResourceLocation("riftstrata","sky_lure"));
        actor.moveTo(stand.getX()+.5,stand.getY(),stand.getZ()+.5,0,0);actor.setOnGround(true);level.setDayTime(12500);
        actor.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(obj));
        NativeSummonProbe.overlays(channel);var before=NativeSummonProbe.identities(actor);
        var support=stand.below();
        var result=actor.gameMode.useItemOn(actor,level,actor.getMainHandItem(),InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atCenterOf(support).add(0,.5,0),Direction.UP,support,false));
        var after=NativeSummonProbe.identities(actor);var seen=NativeSummonProbe.overlays(channel);
        if(result!=InteractionResult.CONSUME||!actor.getMainHandItem().isEmpty()||after.size()!=before.size()+1||!after.containsAll(before)||!seen.isEmpty())throw new AssertionError("legal exact-edge summon failed "+result+" "+seen+" "+before+" "+after);
        var diff=new java.util.HashSet<UUID>(after);diff.removeAll(before);for(var uuid:diff)level.getEntity(uuid).discard();
        System.out.println("SUMMON_NATIVE_LEGAL_BORDER actualConsume="+result+" itemsRemaining="+actor.getMainHandItem().getCount()+" actualNewBossUUID="+diff+" noOverlay="+seen.isEmpty());
    }
    static void run(){
        level.getServer().setDifficulty(net.minecraft.world.Difficulty.PEACEFUL,true);
        cast("lure.peaceful");
        level.getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL,true);
        var id=new ResourceLocation("riftstrata","rift_ray");
        var nearby=Objects.requireNonNull(BuiltInRegistries.ENTITY_TYPE.get(id).create(level));
        nearby.moveTo(stand.getX()+12.5,stand.getY()+7,stand.getZ()+.5,0,0);
        if(!level.addFreshEntity(nearby))throw new AssertionError("nearby ray did not spawn");
        try{cast("lure.near");}finally{nearby.discard();}
        var normal=stand;
        stand=normal.atY(level.getMaxBuildHeight()-5);
        block(stand.below(),Blocks.STONE);
        try{cast("lure.ceiling");}finally{stand=normal;}
        BlockPos obstruction=stand.offset(2,4,0);
        block(obstruction,Blocks.STONE);
        try{cast("lure.space");}finally{block(obstruction,Blocks.AIR);}
        var border=level.getWorldBorder();
        double width=border.getSize(), cx=border.getCenterX(), cz=border.getCenterZ();
        try{
            border.setSize(512);border.setCenter(stand.getX()+254.,stand.getZ());
            cast("lure.border");
            var testRay=Objects.requireNonNull(BuiltInRegistries.ENTITY_TYPE.get(id).create(level));
            testRay.moveTo(stand.getX()+.5,stand.getY()+6,stand.getZ()+.5,180,0);
            var volume=testRay.getBoundingBox().inflate(2,1,2).expandTowards(0,-5,0);
            // The edge is measured from the very same vanilla entity AABB and production margin.
            border.setCenter(volume.minX+256.01,stand.getZ());
            cast("lure.border");
            border.setCenter(volume.minX+256,stand.getZ());
            System.out.println("SUMMON_NATIVE_EXACT_BORDER volumeMin="+volume.minX+" borderMin="+border.getMinX()+" volumeMax="+volume.maxX+" borderMax="+border.getMaxX());
            validBorder();
        }finally{
            border.setCenter(cx,cz);border.setSize(width);
        }
        cancelInsertion=true;
        try{cast("lure.failed");}finally{cancelInsertion=false;}
        if(deniedInserts!=1)throw new AssertionError("expected exactly one real Forge insertion cancellation, got "+deniedInserts);
        System.out.println("SUMMON_NATIVE_SKY_ONE_FORGE_INSERT_CANCEL count="+deniedInserts);
    }
}
