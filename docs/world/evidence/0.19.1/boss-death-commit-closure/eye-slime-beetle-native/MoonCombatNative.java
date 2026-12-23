package privatemoonqa;

import net.minecraft.core.BlockPos;
import dev.riftstrata.wall.*;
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

@Mod("privatemoonqa")
@Mod.EventBusSubscriber(modid="privatemoonqa")
public final class MoonCombatNative {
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


    static final BlockPos START=new BlockPos(4,140,4);
    static ServerLevel w;static ServerPlayer p;static net.minecraft.world.entity.LivingEntity subject;
    static final String[] NAMES={"eye_of_cthulhu","king_slime","acid_beetle"};
    static int i,stage,age,started,cancels,commits,drops,passes,failures;
    static void ck(boolean b,String why){if(!b)throw new IllegalStateException(why);}
    @SubscribeEvent public static void cmd(net.minecraftforge.event.RegisterCommandsEvent e){
      e.getDispatcher().register(net.minecraft.commands.Commands.literal("bosscommitqa").requires(q->q.hasPermission(4)).executes(c->{
        w=c.getSource().getServer().overworld();w.setDayTime(14000);w.setChunkForced(0,0,true);stage=1;return 1;
      }));
    }
    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
    public static void death(net.minecraftforge.event.entity.living.LivingDeathEvent e){
      if(e.getEntity()!=subject)return;
      ck(e.getSource().getEntity()==p,"actual Survival attack attribution");
      if(cancels==0){ck(subject.getHealth()==0,"lethal hit before callback");e.setCanceled(true);subject.setHealth(5);cancels++;
      System.out.println("BOSSCOMMIT_CANCEL "+NAMES[i]+" "+subject.getUUID());}else commits++;
    }
    @SubscribeEvent public static void drops(net.minecraftforge.event.entity.living.LivingDropsEvent e){
      if(e.getEntity()==subject){drops++;System.out.println("BOSSCOMMIT_DROPS "+NAMES[i]+" "+e.getDrops().stream().map(x->x.getItem().toString()).toList());}
    }
    static java.util.Set<UUID> friends()throws Exception {
      var f=dev.riftstrata.CthulhuEye.class.getDeclaredField("brood");f.setAccessible(true);
      var ids=new java.util.HashSet<UUID>();
      for(Object u:(java.util.Collection<?>)f.get(subject)){
        var id=(UUID)u;var entity=w.getEntity(id);if(entity!=null&&entity.isAlive())ids.add(id);
      }
      return ids;
    }
    static net.minecraft.server.level.ServerBossEvent bar()throws Exception{
      var f=subject.getClass().getDeclaredField("healthBar");f.setAccessible(true);return (net.minecraft.server.level.ServerBossEvent)f.get(subject);
    }
    static int rupture()throws Exception {var f=subject.getClass().getDeclaredField("rupture");f.setAccessible(true);return f.getInt(subject);}
    static void stop(boolean pass,String why){w.setChunkForced(0,0,false);stage=-1;System.out.println("BOSSCOMMIT_END "+(pass?"PASS":"HOLD")+" "+why);}
    static void swing(){subject.hurt(w.damageSources().playerAttack(p),1000);}
    @SubscribeEvent public static void combat(TickEvent.ServerTickEvent e){
      if(e.phase!=TickEvent.Phase.END||stage<=0)return;
      try{
        age++;ck(age<2600,"bounded overall"); pHeal();
        if(stage==1){
          if(!w.isPositionEntityTicking(START))return;
          p=join(w,new GameProfile(UUID.fromString("f3856f27-963f-4a73-b38f-7ec715ce8e96"),"BossCommitQA2"),START.offset(3,0,0));
          p.setGameMode(GameType.SURVIVAL);p.setNoGravity(true);p.teleportTo(w,7.5,140,4.5,0,0);stage=2;return;}
        if(stage==2){
          if(i==NAMES.length){stop(failures==0,"passes="+passes+" failures="+failures);return;}
          subject=(net.minecraft.world.entity.LivingEntity)net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getValue(new net.minecraft.resources.ResourceLocation("riftstrata",NAMES[i])).create(w);
          subject.moveTo(4.5,140,4.5,0,0);
          ck(w.addFreshEntity(subject),"native boss spawn");cancels=commits=drops=0;started=age;stage=3;return;
        }
        ck(age-started<680,"bounded case "+NAMES[i]);
        if(stage==3){
          if(age-started<10)return;
          if(i==0){
            var before=friends();if(before.isEmpty())return;
            swing();ck(cancels==1&&subject.isAlive()&&friends().containsAll(before),"canceled Eye preserved real servant UUIDs");
          }else if(i==1){
            var b=bar();((dev.riftstrata.kingslime.KingSlime)subject).startSeenByPlayer(p);ck(b.getPlayers().contains(p),"native King boss bar");
            swing();ck(cancels==1&&subject.isAlive()&&b.getPlayers().contains(p),"canceled King retained boss bar");
          }else{
            swing();ck(cancels==1&&subject.isAlive()&&rupture()==0,"canceled Acid Beetle did not arm explosion");
          }
          ck(drops==0,"canceled no drop");started=age;stage=4;return;
        }
        if(age-started<23)return;
        if(commits==0&&age%5==0)swing();
        if(commits==0)return;
        ck(commits==1&&drops==1&&subject.getPose()==net.minecraft.world.entity.Pose.DYING,"one real death and drop batch");
        if(i==0)ck(friends().isEmpty(),"accepted Eye cleared brood");
        if(i==2)ck(rupture()==14,"accepted Acid Beetle arms native fourteen tick rupture");
        System.out.println("BOSSCOMMIT_RESULT "+NAMES[i]+" cancel="+cancels+" accept="+commits);
        passes++;i++;stage=2;
      }catch(Exception x){
        if(stage>=3&&i<NAMES.length&&age<2600){
          System.out.println("BOSSCOMMIT_CASE_HOLD "+NAMES[i]+" "+x);
          if(subject!=null)subject.discard();failures++;i++;stage=2;
        }else stop(false,x.toString());
      }
    }
    static void pHeal(){if(p!=null){ck(p.isAlive()&&p.level()==w,"same active synthetic Survivor");p.setHealth(p.getMaxHealth());}}
}
