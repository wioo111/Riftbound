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
import net.minecraft.world.level.Level;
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
    static int passed;
    static int phase=3;
    static boolean located;
    static int phaseTick;
    static boolean placedFixture;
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
            if(++tick>900)throw new AssertionError("player chunk never became loaded phase="+phase);
            if(phase==3&&!located){
                locateCourt();
                located=true; phaseTick=0;
                return;
            }
            if(!level.hasChunkAt(stand))return;
            if(!placedFixture){fixtures();placedFixture=true;}
            if(++phaseTick<30)return;
            if((phase==0 || phase==2) && level.canSeeSky(stand))return;
            if(phase==0){run();runExtendedOverworld();NativeSummonProbe.manaShortage(actor,channel);passed++; phase++;travel(Level.NETHER,119);return;}
            if(phase==1){nether();phase++;travel(net.minecraft.resources.ResourceKey.create(
                net.minecraft.core.registries.Registries.DIMENSION,new ResourceLocation("riftstrata","far_rift")),250);return;}
            if(phase==2){
                farRift();phase++;
                stand=new BlockPos(376,85,456);
                actor.teleportTo(level,376.5,85,456.5,0,0);phaseTick=0;placedFixture=false;return;
            }
            if(phase==3){court();phase++;travel(Level.END,200);return;}
            if(phase==4)end();
            System.out.println("SUMMON_NATIVE_PASS cases="+passed+" scope=court_end_addendum");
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
        oneAt(item,reason,face,expectedGround,pitch,time,fallback,stand.below());
    }
    static void oneAt(String item,String reason, Direction face, boolean expectedGround,float pitch,long time,boolean fallback,BlockPos support) {
        var id=new ResourceLocation(item.contains(":")?item:"riftstrata:"+item);
        var obj=BuiltInRegistries.ITEM.get(id);
        if(obj==Items.AIR)throw new AssertionError("unregistered "+id);
        level.setDayTime(time);
        actor.moveTo(stand.getX()+.5,stand.getY(),stand.getZ()+.5,0,pitch);
        actor.setOnGround(expectedGround);
        var stack=new ItemStack(obj);
        stack.setHoverName(net.minecraft.network.chat.Component.literal("native-summon-fixture"));
        actor.setItemInHand(InteractionHand.MAIN_HAND,stack);
        var hit=face==null?null:new BlockHitResult(Vec3.atCenterOf(support).add(face.getStepX()*.5,face.getStepY()*.5,face.getStepZ()*.5),face,support,false);
        var receipt=NativeSummonProbe.rejection(actor,channel,new NativeSummonProbe.Case(item+":"+reason,InteractionHand.MAIN_HAND,hit,reason==null?null:"riftstrata."+reason,fallback),SummonSuite::snapshot);
        actor.stopUsingItem();
        passed++; System.out.println("SUMMON_NATIVE_CASE "+receipt);
    }
    static void fixtures() {
        if(phase!=0&&phase!=2)return;
        for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++)block(stand.offset(x,3,z),Blocks.STONE);
        if(phase==0) {
            block(stand.below(),Blocks.STONE);block(stand,Blocks.AIR);block(stand.above(),Blocks.AIR);
            BlockPos open=stand.east(6);
            block(open.below(),Blocks.STONE);block(open,Blocks.AIR);block(open.above(),Blocks.AIR);
        }
        if(phase==2) {
            BlockPos open=stand.east(7);
            for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++)
                block(open.offset(x,-1,z),Blocks.END_STONE);
        }
    }
    static void run() {
        level.getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL,true);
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
    static void travel(net.minecraft.resources.ResourceKey<Level> target,int y) {
        level=Objects.requireNonNull(actor.getServer().getLevel(target),target.toString());
        stand=new BlockPos(8,Math.min(level.getMaxBuildHeight()-12,y),8);
        actor.teleportTo(level,stand.getX()+.5,stand.getY(),stand.getZ()+.5,0,0);
        phaseTick=0; placedFixture=false;
        System.out.println("SUMMON_NATIVE_PHASE "+phase+" "+target.location()+" "+stand);
    }
    static void difficulty(Difficulty value) { level.getServer().setDifficulty(value,true); }
    static void block(BlockPos p, net.minecraft.world.level.block.Block b) {level.setBlockAndUpdate(p,b.defaultBlockState());}
    static void runExtendedOverworld() {
        BlockPos original=stand;
        block(stand.below(),Blocks.STONE);
        difficulty(Difficulty.PEACEFUL);
        one("frost_sigil","sigil.fail.peaceful",Direction.UP,true,0,0,false);
        one("suspicious_lens","eye.non_peaceful",null,true,-45,14000,false);
        one("worm_food","ritual.non_peaceful",null,true,0,14000,false);
        one("hostile_flare","ritual.non_peaceful",null,true,0,14000,false);
        one("slime_crown","king_slime.non_peaceful",Direction.UP,true,0,14000,false);
        one("mechanical_worm","ritual.non_peaceful",null,true,0,14000,false);
        one("abyssal_conch","wyrm.call.peaceful",null,true,0,0,false);
        difficulty(Difficulty.NORMAL);
        stand=original.east(6);
        if(!level.canSeeSky(stand))throw new AssertionError("open control obstructed");
        one("hostile_flare","ritual.stand",null,false,0,14000,false);
        one("slime_crown","king_slime.wait_night",Direction.UP,true,0,12000,false);
        one("mechanical_worm","destroyer.stand_lamp",null,true,0,14000,false);
        block(stand.below(),Blocks.REDSTONE_LAMP);
        one("mechanical_worm","destroyer.power_lamp",null,true,0,14000,false);
        // Concrete v2 crystal structure signature, never rely on a generic geode for the positive match.
        BlockPos anchor=original.offset(1,0,1);
        for(int x:new int[]{3,12})for(int z:new int[]{3,6}){
            BlockPos a=anchor.offset(x,0,z);
            block(a,Blocks.CALCITE);block(a.above(),Blocks.AMETHYST_BLOCK);block(a.above(2),Blocks.AMETHYST_CLUSTER);
        }
        block(anchor.offset(8,4,4),Blocks.SHROOMLIGHT);block(anchor.offset(8,4,9),Blocks.SHROOMLIGHT);
        block(anchor.offset(8,0,6),Blocks.STONE);block(anchor.offset(8,1,6),Blocks.STONE);
        BlockPos marker=anchor.offset(3,2,3);
        stand=marker.south();
        oneAt("minecraft:amethyst_shard","matriarch.nest_clearance",Direction.UP,true,0,0,true,marker);
        block(anchor.offset(8,1,6),Blocks.AIR);difficulty(Difficulty.PEACEFUL);
        oneAt("minecraft:amethyst_shard","matriarch.peaceful",Direction.UP,true,0,0,true,marker);
        difficulty(Difficulty.NORMAL); stand=original.east(6);
        level.setDayTime(14000);
        actor.moveTo(stand.getX()+.5,stand.getY(),stand.getZ()+.5,0,-45);
        actor.setOnGround(true);
        actor.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation("riftstrata","suspicious_lens"))));
        NativeSummonProbe.acceptedEye(actor,channel); passed++;

    }
    static void nether() {
        BlockPos shore=stand.below();
        block(shore,Blocks.NETHERRACK);block(stand,Blocks.AIR);block(stand.above(),Blocks.AIR);
        one("frost_sigil","sigil.fail.dimension",Direction.UP,true,0,0,false);
        one("sky_lure","lure.overworld",Direction.UP,true,0,0,false);
        one("suspicious_lens","eye.overworld",null,true,-45,14000,false);
        one("worm_food","ritual.overworld",null,true,0,14000,false);
        one("hostile_flare","ritual.overworld",null,true,0,14000,false);
        one("slime_crown","king_slime.overworld",Direction.UP,true,0,14000,false);
        one("bloody_spine","brain.dimension",null,true,0,14000,false);
        one("mechanical_worm","ritual.overworld",null,true,0,14000,false);
        for(Direction d:Direction.Plane.HORIZONTAL) block(shore.relative(d),Blocks.NETHERRACK);
        actor.setShiftKeyDown(true);
        one("minecraft:ghast_tear","wall.shore_lava",Direction.UP,true,0,0,true);
        block(shore,Blocks.MAGMA_BLOCK);block(shore.east(),Blocks.LAVA);
        one("minecraft:ghast_tear","wall.shore_block",Direction.UP,true,0,0,true);
        block(shore,Blocks.NETHERRACK);
        one("minecraft:ghast_tear","wall.shore_stance",Direction.UP,false,0,0,true);
        actor.setShiftKeyDown(false);
        one("minecraft:ghast_tear",null,Direction.UP,true,0,0,true);
    }
    static void farRift() {
        block(stand,Blocks.AIR);block(stand.above(),Blocks.AIR);
        one("minecraft:spyglass","sky_whale.summon.land",null,false,-45,0,true);
        one("minecraft:spyglass","sky_whale.summon.sky",null,true,-45,0,true);
        stand=stand.east(7);
        if(!level.canSeeSky(stand))throw new AssertionError("open sky whale control obstructed");
        one("minecraft:spyglass","sky_whale.summon.look_up",null,true,0,0,true);
        actor.setShiftKeyDown(true);
        // Unrelated basalt on OFF_HAND must not enter the palace rite or vanilla emergency return.
        block(stand.below(),Blocks.SMOOTH_BASALT);
        actor.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        actor.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.AMETHYST_SHARD));
        var hit=new BlockHitResult(Vec3.atCenterOf(stand.below()).add(0,.5,0),Direction.UP,stand.below(),false);
        var receipt=NativeSummonProbe.rejection(actor,channel,new NativeSummonProbe.Case("ordinary basalt off-hand",
            InteractionHand.OFF_HAND,hit,null,true),SummonSuite::snapshot);
        passed++;System.out.println("SUMMON_NATIVE_CASE "+receipt);actor.setShiftKeyDown(false);
    }
    static BlockPos floor;
    static BlockPos canonicalLamp;
    static void locateCourt() {
        var realm=net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,
            new ResourceLocation("riftstrata","far_rift"));
        level=Objects.requireNonNull(actor.getServer().getLevel(realm));
        var rk=net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.STRUCTURE,
            new ResourceLocation("riftstrata","far_rift/sites/collapsed_palace"));
        var reg=level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
        var h=reg.getHolderOrThrow(rk);
        var found=level.getChunkSource().getGenerator().findNearestMapStructure(level,
            net.minecraft.core.HolderSet.direct(h),new BlockPos(0,88,0),48,false);
        if(found==null)throw new AssertionError("native locate no palace within 48 region search rings");
        var anchor=found.getFirst();
        var chunk=level.getChunk(anchor);
        var start=chunk.getStartForStructure(h.value());
        if(start==null||!start.isValid()||start.getPieces().size()!=1
            ||!(start.getPieces().get(0) instanceof net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece piece))
            throw new AssertionError("native palace locate="+anchor+" did not resolve a single valid piece");
        var transform=net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.transform(
            new BlockPos(8,0,9),net.minecraft.world.level.block.Mirror.NONE,piece.getRotation(),BlockPos.ZERO);
        floor=piece.getPosition().offset(transform);
        stand=floor.above();
        level.getChunk(floor);
        actor.teleportTo(level,stand.getX()+.5,stand.getY(),stand.getZ()+.5,0,0);
        System.out.println("SUMMON_NATIVE_COURT_LOCATE seed="+level.getSeed()+" at="+anchor+" piece="+piece.getPosition()
            +" rotation="+piece.getRotation()+" floor="+floor+" block="+level.getBlockState(floor));
    }
    static void court() {
        try {
            var type=Class.forName("dev.riftstrata.boss.courtlord.CourtLordContent");
            var lamp=type.getDeclaredMethod("canonicalLamp",ServerLevel.class,BlockPos.class);
            lamp.setAccessible(true);
            canonicalLamp=(BlockPos)lamp.invoke(null,level,floor);
        } catch(ReflectiveOperationException ex) {throw new IllegalStateException(ex);}
        if(canonicalLamp==null)throw new AssertionError("native palace altar not canonical at "+floor);
        System.out.println("SUMMON_NATIVE_COURT_CANONICAL floor="+floor+" lamp="+canonicalLamp);
        stand=floor.above();actor.setShiftKeyDown(true);
        var before=level.getBlockState(stand);
        try {
            block(stand,Blocks.STONE);
            oneAt("minecraft:amethyst_shard","court_lord.summon.clearance",Direction.UP,true,0,0,false,floor);
        } finally {level.setBlockAndUpdate(stand,before);}
        difficulty(Difficulty.PEACEFUL);
        try {
            oneAt("minecraft:amethyst_shard","court_lord.summon.peaceful",Direction.UP,true,0,0,false,floor);
        } finally {
            difficulty(Difficulty.NORMAL);actor.setShiftKeyDown(false);
        }
    }
    static void end() {
        block(stand.below(),Blocks.STONE); block(stand,Blocks.AIR);block(stand.above(),Blocks.AIR);
        difficulty(Difficulty.PEACEFUL);
        one("celestial_sigil","moon.non_peaceful",null,true,0,0,false);
        difficulty(Difficulty.NORMAL);
        one("celestial_sigil","moon.land_on_altar",null,false,0,0,false);
        one("celestial_sigil","moon.stand_obsidian",null,true,0,0,false);
        block(stand.below(),Blocks.OBSIDIAN);
        one("celestial_sigil","moon.add_purpur",null,true,0,0,false);
    }

}
