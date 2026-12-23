package privateqa.legacy;

import net.minecraft.core.BlockPos;
import dev.riftstrata.progression.PlayerProgression;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;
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

@Mod("privatelegacy177qa")
@Mod.EventBusSubscriber(modid="privatelegacy177qa")
public final class Legacy177Native {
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
    private static final UUID ID=UUID.fromString("fdaffec9-4aa7-3ca0-91e9-063bcc975695");
    private static ServerPlayer actor;private static int checks;private static int ticks,stage;private static boolean running;private static net.minecraft.world.phys.Vec3 origin;
    static void check(boolean yes,String what){if(!yes)throw new IllegalStateException(what);System.out.println("LEGACY177_ASSERT "+(++checks)+" "+what);}
    static ResourceLocation key(String id){return new ResourceLocation("riftstrata",id);}
    @SubscribeEvent public static void register(net.minecraftforge.event.RegisterCommandsEvent e){
        if(!Boolean.getBoolean("riftstrata.qa.legacy177"))return;
        e.getDispatcher().register(net.minecraft.commands.Commands.literal("legacy177qa").requires(c->c.hasPermission(4)).executes(c->{
            var server=c.getSource().getServer();var world=server.overworld();
            check(server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().endsWith("Legacy177Synthetic"),"original official synthetic converted copy only");
            check(world.players().isEmpty(),"no unrelated player");
            actor=join(world,new GameProfile(ID,"RiftLegacyQA"),world.getSharedSpawnPos());
            running=true;ticks=0;return 1;
        }));
    }
    @SubscribeEvent public static void observe(TickEvent.ServerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||!running||++ticks<10)return;
        if(stage!=0){
            try{
                var in=actor.getInventory();
                check(in.getItem(0).is(ForgeRegistries.ITEMS.getValue(key("mana_crystal")))&&in.getItem(1).is(ForgeRegistries.ITEMS.getValue(key("life_crystal")))&&in.getItem(2).getCount()==7,"actual carried inventory unchanged through dimension transfer");
                if(stage==1){
                    check(actor.level().dimension().location().equals(key("far_rift")),"native dimension transfer into current Far Rift");
                    actor.teleportTo(actor.getServer().overworld(),origin.x,origin.y,origin.z,0,0);stage=2;
                }else{
                    check(actor.level().dimension()==net.minecraft.world.level.Level.OVERWORLD&&actor.getUUID().equals(ID),"native return same migrated player to Overworld");
                    check(actor.position().distanceToSqr(origin)<4,"returns to original migrated position");
                    System.out.println("LEGACY177_PASS "+checks+" authentic pre-rename player/Boss and native dimension roundtrip");
                    running=false;leave(actor);
                }
            }catch(Exception ex){running=false;System.out.println("LEGACY177_HOLD "+ex);ex.printStackTrace();if(actor!=null)leave(actor);}
            return;
        }
        UUID kingId=UUID.fromString("73177001-0000-4000-8000-000000000001"),eyeId=UUID.fromString("73177001-0000-4000-8000-000000000002");
        var king=actor.serverLevel().getEntity(kingId);var eye=actor.serverLevel().getEntity(eyeId);
        if((king==null||eye==null)&&ticks<200)return;
        try{
            var server=actor.serverLevel().getServer();var in=actor.getInventory();
            check(actor.getUUID().equals(ID),"same saved player UUID");
            check(actor.gameMode.isSurvival(),"saved survival mode");
            check(in.getItem(0).is(ForgeRegistries.ITEMS.getValue(key("mana_crystal")))&&in.getItem(0).getCount()==1,"original old mana crystal migrated to current registry");
            check(in.getItem(1).is(ForgeRegistries.ITEMS.getValue(key("life_crystal")))&&in.getItem(1).getCount()==1,"original old life crystal migrated to current registry");
            check(in.getItem(2).is(Items.APPLE)&&in.getItem(2).getCount()==7&&in.getItem(2).getHoverName().getString().equals("Legacy Orchard"),"vanilla apple stack and custom name unchanged");
            check(Math.abs(actor.getHealth()-22)<.01&&Math.abs(actor.getMaxHealth()-22)<.01,"saved player native health+attribute 22");
            check(PlayerProgression.getLifeCrystalCount(actor)==1&&PlayerProgression.getManaCrystalCount(actor)==1,"original saved capability counts 1+1");
            check(PlayerProgression.getMana(actor)==40f&&PlayerProgression.getMaxMana(actor)==40,"saved actual mana and cap 40");
            for(String id:new String[]{"life_crystal_used","mana_crystal_used","guide/grow_stronger","guide/first_exploration","guide/start","guide/first_tools"}){
                var adv=server.getAdvancements().getAdvancement(key(id));
                check(adv!=null&&actor.getAdvancements().getOrStartProgress(adv).isDone(),"old earned advancement preserved "+id);
            }
            var dimension=net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,key("far_rift"));
            check(server.getLevel(dimension)!=null&&server.getWorldPath(LevelResource.ROOT).resolve("dimensions/riftstrata/far_rift").toFile().isDirectory(),"current Far Rift level and converted namespace directory");
            check(!server.getWorldPath(LevelResource.ROOT).resolve("dimensions").resolve(System.getProperty("riftstrata.qa.retired_id")).toFile().exists(),"no retired dimension directory was created");
            check(king instanceof net.minecraft.world.entity.LivingEntity && key("king_slime").equals(ForgeRegistries.ENTITY_TYPES.getKey(king.getType())), "original old King Slime entity same UUID current registry");
            check(eye instanceof net.minecraft.world.entity.LivingEntity && key("eye_of_cthulhu").equals(ForgeRegistries.ENTITY_TYPES.getKey(eye.getType())), "original old Eye entity same UUID current registry");
            check(Math.abs(((net.minecraft.world.entity.LivingEntity)king).getHealth()-140)<.01,"historical King Slime health retained 140");
            check(Math.abs(((net.minecraft.world.entity.LivingEntity)eye).getHealth()-160)<.01,"historical Eye health retained 160");
            check(king.isAlive()&&eye.isAlive(),"both historic fixture bosses currently alive");
            origin=actor.position();
            // Native dimension movement is intentionally command-equivalent,
            // not claimed as a test of the natural portal discovery mechanic.
            stage=1;
            actor.teleportTo(server.getLevel(dimension),0.5,148.0,0.5,0,0);
            System.out.println("LEGACY177_NATIVE_DIMENSION_TRANSFER assisted");
        }catch(Exception ex){running=false;System.out.println("LEGACY177_HOLD "+ex);ex.printStackTrace();if(actor!=null)leave(actor);}
    }
}
