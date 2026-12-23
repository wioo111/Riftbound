package privateqa.bolt;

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

@Mod("privateboltqa")
@Mod.EventBusSubscriber(modid="privateboltqa")
public final class BoltProbe {
    private static ServerPlayer actor;
    private static Connection connection;
    private static EmbeddedChannel wire;
    private static ServerLevel level;
    private static int ticks;
    private static final boolean FIXED = Boolean.getBoolean("riftstrata.qa.bolt.fixed");
    private static final ClassLoader LOADER = BoltProbe.class.getClassLoader();
    private static final List<net.minecraft.world.level.block.Block> BLOCKS=List.of(
        net.minecraft.world.level.block.Blocks.OAK_PLANKS, net.minecraft.world.level.block.Blocks.STONE,
        net.minecraft.world.level.block.Blocks.IRON_BLOCK, net.minecraft.world.level.block.Blocks.GLASS);
    private static final List<String> EXPECTED=List.of("minecraft:block.wood.hit","minecraft:block.stone.hit",
        "minecraft:block.metal.hit","minecraft:block.glass.hit","minecraft:block.amethyst_block.hit");
    private static int trial;
    private static int stage;
    private static int stageTicks; private static UUID airBolt; private static int lastLiveAirTick;
    private static BlockPos start;
    private static net.minecraft.world.entity.monster.Zombie target;
    private static final List<Packet> heard=new ArrayList<>();
    record Packet(String event,double x,double y,double z,float volume,float pitch) {}

    @SubscribeEvent public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(LiteralArgumentBuilder.<CommandSourceStack>literal("boltnativeqa")
            .requires(s -> s.hasPermission(4) && Boolean.getBoolean("riftstrata.qa.bolt"))
            .executes(ctx->{join(ctx.getSource().getServer());return 1;}));
    }
    static void join(MinecraftServer server) {
        if(actor!=null)throw new IllegalStateException("already started");
        level=server.overworld();var origin=level.getSharedSpawnPos();
        actor=new ServerPlayer(server,level,new GameProfile(UUID.fromString("d131a265-a7ed-4247-b355-e2baeabcdd34"),"bolt_probe"));
        actor.moveTo(origin.getX()+.5,origin.getY()+12,origin.getZ()+.5,0,0);
        connection=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(connection);
        connection.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();
        server.getPlayerList().placeNewPlayer(connection,actor);server.getConnection().getConnections().add(connection);
        actor.setGameMode(GameType.SURVIVAL);actor.setInvulnerable(true);
        start=new BlockPos(origin.getX(),Math.min(level.getMaxBuildHeight()-13,Math.max(128,origin.getY()+24)),origin.getZ());
        actor.connection.teleport(actor.getX(),actor.getY(),actor.getZ(),0,0);
    }
    @SubscribeEvent public static void tick(TickEvent.ServerTickEvent e) {
        if(actor==null||e.phase!=TickEvent.Phase.END)return;
        try {
            heard.addAll(drain()); if(++ticks<25||!level.hasChunkAt(start))return;
            if(stage==0){fixture();stage=1;stageTicks=0;return;}
            if(stage==1){
                if(++stageTicks<8)return;
                cast();stage=2;stageTicks=0;return;
            }
            stageTicks++;
            if(trial==5){
                var bolts=level.getEntitiesOfClass(net.minecraft.world.entity.projectile.ThrowableItemProjectile.class,actor.getBoundingBox().inflate(48),v->String.valueOf(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(v.getType())).equals("riftstrata:magic_bolt"));
                if(stageTicks<=3 && !bolts.isEmpty())airBolt=bolts.get(0).getUUID();
                if(airBolt!=null&&bolts.stream().anyMatch(b->b.getUUID().equals(airBolt)))lastLiveAirTick=stageTicks;
                if(stageTicks<32)return;
                if(airBolt==null || lastLiveAirTick<24 || bolts.stream().anyMatch(b->b.getUUID().equals(airBolt)))throw new AssertionError("air bolt not genuinely observed through lifetime "+airBolt+" last="+lastLiveAirTick);
            }else if(stageTicks<16)return;
            verify();
            if(++trial<6){stage=0;return;}
            System.out.println("BOLT_NATIVE_PASS arm="+(FIXED?"candidate":"baseline")+" trials=6");
            cleanup();
        } catch(Throwable t){System.out.println("BOLT_NATIVE_HOLD "+t);t.printStackTrace();cleanup();}
    }
    static void cleanup(){if(actor==null)return;level.getServer().getConnection().getConnections().remove(connection);
        level.getServer().getPlayerList().remove(actor);wire.finishAndReleaseAll();actor=null;}
    static List<Packet> drain(){
        wire.runPendingTasks();List<Packet> out=new ArrayList<>();Object x;
        while((x=wire.readOutbound())!=null) {
            try {
                if(x instanceof ClientboundPlayerPositionPacket p)actor.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(p.getId()));
                else if(x instanceof ClientboundKeepAlivePacket p)actor.connection.handleKeepAlive(new ServerboundKeepAlivePacket(p.getId()));
                else if(x instanceof ClientboundSoundPacket p) {
                    String id=p.getSound().value().getLocation().toString();
                    if(EXPECTED.contains(id)||id.equals("minecraft:block.amethyst_block.chime"))
                        out.add(new Packet(id,p.getX(),p.getY(),p.getZ(),p.getVolume(),p.getPitch()));
                }
            }finally{ReferenceCountUtil.release(x);}
        }
        return out;
    }
    static void fixture(){
        var air=net.minecraft.world.level.block.Blocks.AIR.defaultBlockState();
        var stone=net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
        level.getServer().setDifficulty(Difficulty.NORMAL,true);
        for(int x=-2;x<=2;x++)for(int z=-2;z<=8;z++){
            level.setBlockAndUpdate(start.offset(x,-1,z),stone);
            for(int y=0;y<=4;y++)level.setBlockAndUpdate(start.offset(x,y,z),air);
        }
        if(trial==5){
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,level.getServer());
            for(int z=1;z<=48;z++) {
                var at=start.offset(0,1,z);
                if(!level.hasChunkAt(at))throw new AssertionError("air course missing chunk "+at);
                for(int x=-1;x<=1;x++)for(int y=0;y<=3;y++)level.setBlockAndUpdate(start.offset(x,y,z),air);
            }
        }
        if(trial<4)for(int x=-1;x<=1;x++)for(int y=0;y<=3;y++)
            level.setBlockAndUpdate(start.offset(x,y,5),BLOCKS.get(trial).defaultBlockState());
        if(trial==4){
            target=net.minecraft.world.entity.EntityType.ZOMBIE.create(level);
            target.setNoAi(true);target.setPersistenceRequired();
            target.moveTo(start.getX()+.5,start.getY(),start.getZ()+5.5,0,0);
            if(!level.addFreshEntity(target))throw new AssertionError("fixture target not spawned");
        }
        actor.connection.teleport(start.getX()+.5,start.getY(),start.getZ()+.5,0,0);
    }
    private static float mana()throws Exception{
        var api=Class.forName("dev.riftstrata.progression.PlayerProgression");
        return (float)api.getMethod("getMana",net.minecraft.world.entity.player.Player.class).invoke(null,actor);
    }
    static void cast()throws Exception{
        var staff=net.minecraft.core.registries.BuiltInRegistries.ITEM.get(new ResourceLocation("riftstrata","starlight_staff"));
        actor.getCooldowns().removeCooldown(staff);
        var item=new net.minecraft.world.item.ItemStack(staff);
        actor.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,item);
        Class.forName("dev.riftstrata.progression.PlayerProgression").getMethod("restoreMana",ServerPlayer.class,float.class)
            .invoke(null,actor,120f);
        if(mana()!=20)throw new AssertionError("expected vanilla unlocked mana cap20");
        heard.clear();drain();
        var u=actor.gameMode.useItem(actor,level,item,net.minecraft.world.InteractionHand.MAIN_HAND);
        if(!u.consumesAction()||mana()!=8||!actor.getCooldowns().isOnCooldown(staff)||actor.getMainHandItem().getDamageValue()!=1)
            throw new AssertionError("cast must spend exactly12, lock cooldown and wear once");
    }
    static void verify()throws Exception{
        long releases=heard.stream().filter(p->p.event().equals("minecraft:block.amethyst_block.chime")).count();
        var impacts=heard.stream().filter(p->!p.event().equals("minecraft:block.amethyst_block.chime")).toList();
        if(trial==5){
            if(releases!=1||!impacts.isEmpty()||mana()!=8)throw new AssertionError("air expiry sound/mana "+heard+" "+mana());
            System.out.println("BOLT_NATIVE_AIR realUUID="+airBolt+" lastLiveTick="+lastLiveAirTick+" one_release=true zero_contact=true mana=8 durability="+actor.getMainHandItem().getDamageValue());return;
        }
        String expected=FIXED?EXPECTED.get(trial):EXPECTED.get(4);
        if(releases!=1||impacts.size()!=1||!impacts.get(0).event().equals(expected)||mana()!=8)
            throw new AssertionError("trial "+trial+" expected "+expected+" actual "+heard+" mana "+mana());
        if(trial==4 && (target==null||target.getHealth()>=target.getMaxHealth()))throw new AssertionError("no real entity damage");
        if(target!=null){target.discard();target=null;}
        System.out.println("BOLT_NATIVE_CASE trial="+trial+" one_release=true one_contact=true mana=8 "+heard);
    }
}
