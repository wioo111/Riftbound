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
    static int fixtureTicks;
    static boolean veto;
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
            if(fixtureTicks==0)prepareOverworld();
            if(++fixtureTicks<15||!level.canSeeSky(stand))return;
            run();
            System.out.println("SUMMON_NATIVE_PASS cases="+passed+" scope=multi_boss_conditional_boundaries");
            cleanup();
        } catch(Throwable t) {
            System.out.println("SUMMON_NATIVE_HOLD "+t);
            t.printStackTrace();
            cleanup();
        }
    }
    static void cleanup() {
        veto=false;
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
        for(int x=-6;x<=6;x++) for(int z=-6;z<=6;z++) {
            level.setBlockAndUpdate(stand.offset(x,-1,z),Blocks.STONE.defaultBlockState());
            for(int y=0;y<=4;y++) level.setBlockAndUpdate(stand.offset(x,y,z),Blocks.AIR.defaultBlockState());
        }
    }
    static void check(boolean condition,String message) {
        if(!condition) throw new AssertionError(message);
    }
    static Set<UUID> bosses(String type) {
        var ids=new HashSet<UUID>();
        for(var entity:level.getAllEntities()) {
            if (entity.isAlive() && BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString().equals("riftstrata:"+type)) ids.add(entity.getUUID());
        }
        return ids;
    }
    static BlockHitResult hit(BlockPos support,Direction dir) {
        return new BlockHitResult(Vec3.atCenterOf(support).add(dir.getStepX()*.5,dir.getStepY()*.5,dir.getStepZ()*.5),dir,support,false);
    }
    static void at(BlockPos support,long time) {
        level.setDayTime(time);
        actor.moveTo(support.getX()+.5,support.getY()+1,support.getZ()+.5,0,-45);
        actor.setOnGround(true);
    }
    static void equip(String item,int n) {
        var id=new ResourceLocation("riftstrata:"+item);
        var obj=BuiltInRegistries.ITEM.get(id);
        check(obj!=Items.AIR,"not registered "+id);
        var stack=new ItemStack(obj,n);
        stack.setHoverName(net.minecraft.network.chat.Component.literal("private-native-summon"));
        actor.setItemInHand(InteractionHand.MAIN_HAND,stack);
    }
    static InteractionResult click(BlockHitResult where) {
        return where==null ? actor.gameMode.useItem(actor,level,actor.getMainHandItem(),InteractionHand.MAIN_HAND)
                : actor.gameMode.useItemOn(actor,level,actor.getMainHandItem(),InteractionHand.MAIN_HAND,where);
    }
    static void reject(String item,String reason,BlockHitResult where) {
        equip(item,2);
        var c=new NativeSummonProbe.Case(item+":"+reason,InteractionHand.MAIN_HAND,where,"riftstrata."+reason,false);
        System.out.println("SUMMON_NATIVE_CASE "+NativeSummonProbe.rejection(actor,channel,c,SummonSuite::snapshot));
        passed++;
    }
    static void success(String item,String type,BlockHitResult where,List<String> expected) {
        equip(item,2);
        NativeSummonProbe.overlays(channel);
        var before=bosses(type);
        var stack=actor.getMainHandItem().copy(); stack.shrink(1);
        var action=click(where);
        check(action.consumesAction(),"real "+type+" use did not succeed: "+action);
        check(ItemStack.matches(stack,actor.getMainHandItem()),"wrong post-commit item count or tag: "+actor.getMainHandItem());
        var after=bosses(type);
        check(after.containsAll(before)&&after.size()==before.size()+1,"expected one new live "+type+" UUID: "+after);
        var overlays=NativeSummonProbe.overlays(channel);
        check(overlays.equals(expected),"unexpected success overlay "+overlays);
        after.removeAll(before);
        System.out.println("SUMMON_NATIVE_CASE success "+type+" count=2->1 entity="+after+" overlay="+overlays);
        passed++;
    }
    @SubscribeEvent public static void join(net.minecraftforge.event.entity.EntityJoinLevelEvent event) {
        if(veto && event.getLevel()==level
                && BuiltInRegistries.ENTITY_TYPE.getKey(event.getEntity().getType()).toString().equals("riftstrata:the_destroyer"))
            event.setCanceled(true);
    }
    static void biome(BlockPos site,String name) {
        var lo=site.offset(-4,-4,-4); var hi=site.offset(4,4,4);
        var cmd="fillbiome "+lo.getX()+" "+lo.getY()+" "+lo.getZ()+" "+hi.getX()+" "+hi.getY()+" "+hi.getZ()+" minecraft:"+name;
        level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack(),cmd);
        check(level.getBiome(site).unwrapKey().orElseThrow().location().toString().equals("minecraft:"+name), "vanilla fillbiome failed: "+site);
    }
    static void run() {
        var support=stand.below(); var crown=support.offset(4,0,0);
        var srv=level.getServer();
        check(level.canSeeSky(stand),"open-sky test fixture");
        // Simultaneous first failures: distinguish guard priority, not only single isolated reasons.
        srv.setDifficulty(net.minecraft.world.Difficulty.PEACEFUL,true);
        at(support,12999); actor.setOnGround(false);
        reject("mechanical_worm","destroyer.wait_night",null);
        reject("slime_crown","king_slime.non_peaceful",hit(crown,Direction.NORTH));
        srv.setDifficulty(net.minecraft.world.Difficulty.NORMAL,true);
        at(support,13000);
        reject("slime_crown","king_slime.top_face",hit(crown,Direction.NORTH));
        biome(crown.above(),"plains");
        reject("slime_crown","king_slime.swamp",hit(crown,Direction.UP));
        biome(crown.above(),"swamp");
        at(support,22999);
        level.setBlockAndUpdate(crown.above(),Blocks.STONE.defaultBlockState());
        reject("slime_crown","king_slime.ground",hit(crown,Direction.UP));
        level.setBlockAndUpdate(crown.above(),Blocks.AIR.defaultBlockState());
        success("slime_crown","king_slime",hit(crown,Direction.UP),List.of());
        // A separate position keeps the new boss in radius without obstructing placement.
        var crown2=support.offset(-4,0,0);
        biome(crown2.above(),"swamp");
        reject("slime_crown","king_slime.nearby",hit(crown2,Direction.UP));
        at(support,23000);
        reject("slime_crown","king_slime.wait_night",hit(crown2,Direction.UP));
        level.setBlockAndUpdate(support,Blocks.REDSTONE_LAMP.defaultBlockState());
        level.setBlockAndUpdate(support.relative(Direction.EAST),Blocks.REDSTONE_BLOCK.defaultBlockState());
        check(level.hasNeighborSignal(support),"actual adjacent redstone signal");
        at(support,13000);
        veto=true;
        try { reject("mechanical_worm","destroyer.retry",null); }
        finally { veto=false; }
        success("mechanical_worm","the_destroyer",null,List.of("riftstrata.destroyer.arrived"));
        level.setBlockAndUpdate(support,Blocks.STONE.defaultBlockState());
        reject("mechanical_worm","destroyer.near",null);
        at(support,23000);
        reject("mechanical_worm","destroyer.wait_night",null);
    }
}
