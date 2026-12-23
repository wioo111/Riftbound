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
    static ServerLevel w; static ServerPlayer p;
    static net.minecraft.world.entity.LivingEntity focused, cancelSubject;
    static dev.riftstrata.brain.CthulhuBrain brain;
    static int test,stage,age,cancelCount,acceptedCount,brainMask,deerBefore,delay,lootEvents,passes,failures,lastTest;
    static final String[] TARGETS={"the_destroyer","eater_of_worlds","brain_of_cthulhu","deerclops","brain_of_cthulhu"};
    static java.util.Set<UUID> children, dropped;
    static net.minecraft.world.phys.AABB scope(){return new net.minecraft.world.phys.AABB(START).inflate(36);}
    static void need(boolean test,String message){if(!test)throw new IllegalStateException(message);}
    @SubscribeEvent public static void commands(net.minecraftforge.event.RegisterCommandsEvent e){
        e.getDispatcher().register(net.minecraft.commands.Commands.literal("bosscommitqa").requires(q->q.hasPermission(4)).executes(c->{
            w=c.getSource().getServer().overworld();w.setDayTime(14000);
            int selected=Integer.getInteger("riftstrata.bosscommit.case",-1);test=Math.max(0,selected);lastTest=selected<0?TARGETS.length:selected+1;w.setChunkForced(0,0,true); stage=1;return 1;
        }));
    }
    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
    public static void onDeath(net.minecraftforge.event.entity.living.LivingDeathEvent e){
        if(e.getEntity()!=cancelSubject)return;
        if(cancelCount==0){
            e.setCanceled(true);cancelCount++;
            need(e.getSource().getEntity()==p&&cancelSubject.getHealth()==0,"native zero HP cancel for same credited player");
            // Deer reproduces the bug only if the callback has not restored HP yet.
            if(test!=3)cancelSubject.setHealth(5);
            System.out.println("BOSSCOMMIT_CANCEL "+TARGETS[test]+" "+cancelSubject.getUUID());
        }else acceptedCount++;
    }
    @SubscribeEvent public static void drops(net.minecraftforge.event.entity.living.LivingDropsEvent e){
        if(e.getEntity()!=cancelSubject)return;
        lootEvents++;
        System.out.println("BOSSCOMMIT_DROPS "+TARGETS[test]+" events="+lootEvents+" actual="+e.getDrops().stream().map(q->q.getItem().toString()).toList());
    }
    static void stop(boolean pass,String why){
        w.setChunkForced(0,0,false);stage=-1;
        System.out.println("BOSSCOMMIT_END "+(pass?"PASS":"HOLD")+" "+why);
    }
    static int brainMask(){
        var n=new CompoundTag();brain.addAdditionalSaveData(n);return n.getInt("BrainClearMask");
    }
    static java.util.Set<UUID> track(String key){
      var set=new java.util.HashSet<UUID>();
      for(var x:w.getEntities((net.minecraft.world.entity.Entity)null,scope(),q->q.isAlive()&&net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getKey(q.getType()).getPath().equals(key)))set.add(x.getUUID());
      return set;
    }
    static final java.util.Set<UUID> nativeCorpses = new java.util.HashSet<>();
    @SubscribeEvent public static void joined(net.minecraftforge.event.entity.EntityJoinLevelEvent e){
      if(e.getLevel()==w&&test==3&&stage>=3&&e.getEntity() instanceof dev.riftstrata.Deerclops deer&&deer.isCorpse()){
        nativeCorpses.add(deer.getUUID());
        System.out.println("BOSSCOMMIT_CORPSE entity="+deer.getUUID()+" nativePosition="+deer.position()+" cancel="+cancelCount+" accept="+acceptedCount);
      }
    }
    static int corpses(){return nativeCorpses.size();}
    static void hit(net.minecraft.world.entity.LivingEntity target,float d){target.hurt(w.damageSources().playerAttack(p),d);}
    @SubscribeEvent public static void physics(TickEvent.ServerTickEvent e){
      if(e.phase!=TickEvent.Phase.END||stage<=0)return;
      try{
       need(++age<4800,"bounded "+stage+"/"+test);
       if(stage==1){
        if(!w.isPositionEntityTicking(START))return;
        p=join(w,new GameProfile(UUID.fromString("f3856f27-963f-4a73-b38f-7ec715ce8e90"),"BossCommitQA"),START.offset(3,0,0));
        p.setGameMode(GameType.SURVIVAL);p.setNoGravity(true);p.teleportTo(w,7.5,140,4.5,0,0);stage=2;return;}
       need(p.isAlive()&&p.level()==w,"same alive survival actor");
       p.setHealth(p.getMaxHealth());
       if(stage==2){
        if(test>=lastTest){stop(failures==0,"native independent cases passes="+passes+" failures="+failures);return;}
        var type=net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getValue(new net.minecraft.resources.ResourceLocation("riftstrata",TARGETS[test]));
        focused=(net.minecraft.world.entity.LivingEntity)type.create(w);focused.moveTo(4.5,140,4.5,0,0);
        need(w.addFreshEntity(focused),"native boss registered "+TARGETS[test]);
        cancelSubject=test==2?null:focused;cancelCount=acceptedCount=lootEvents=0;delay=0;children=null;stage=3;return;}
       if(stage==3){
        if(++delay<38)return;
        if(test==0){children=track("destroyer_segment");if(children.isEmpty())return;hit(focused,1000);
           need(cancelCount==1&&focused.isAlive()&&track("destroyer_segment").containsAll(children),"Destroyer cancellation keeps exact attached parts");}
        if(test==1){
           var parts=w.getEntitiesOfClass(dev.riftstrata.Eater.class,scope(),q->q.isAlive()&&q!=focused&&q.craftsContributionRoot()==focused);
           if(parts.isEmpty()&&cancelCount==0)return;
           if(cancelCount==0){
              for(var part:parts)hit(part,1000);return; // Native mortal Eater segments, no root bypass.
           }
           need(focused.isAlive()&&focused.getPose()!=net.minecraft.world.entity.Pose.DYING,"Eater stayed alive after real last segment");
        }
        if(test==2){
         brain=(dev.riftstrata.brain.CthulhuBrain)focused;
         var guards=w.getEntitiesOfClass(dev.riftstrata.brain.BrainGuard.class,scope(),q->q.isAlive());if(guards.isEmpty())return;
         cancelSubject=guards.get(0);brainMask=brainMask();hit(cancelSubject,1000);
         need(cancelCount==1&&cancelSubject.isAlive()&&brainMask()==brainMask,"canceled guard never retires authoritative roster slot");
        }
        if(test==4){
           brain=(dev.riftstrata.brain.CthulhuBrain)focused;
           var n=brain.saveWithoutId(new CompoundTag());
           if(!n.getBoolean("BrainOpened")||n.getInt("BrainOpeningRemaining")>0){
             if(delay%10==0)for(var g:w.getEntitiesOfClass(dev.riftstrata.brain.BrainGuard.class,scope(),q->q.isAlive())){
              var owner=g.saveWithoutId(new CompoundTag());
              if(owner.hasUUID("BrainOwner")&&owner.getUUID("BrainOwner").equals(brain.getUUID()))hit(g,1000);
             }
             return;
           }
           var f=dev.riftstrata.brain.CthulhuBrain.class.getDeclaredField("bar");f.setAccessible(true);
           var bar=(net.minecraft.server.level.ServerBossEvent)f.get(brain);
           brain.startSeenByPlayer(p);need(bar.getPlayers().contains(p),"native boss bar attached before canceled death");
           hit(focused,1000);
           need(cancelCount==1&&focused.isAlive()&&bar.getPlayers().contains(p),"true exposed brain cancellation keeps boss bar");
         }
        if(test==3){
         deerBefore=corpses();hit(focused,1000);
         need(cancelCount==1&&focused.getPose()!=net.minecraft.world.entity.Pose.DYING&&corpses()==deerBefore,"zero-health canceled Deer does not spawn a revivable corpse");
         focused.setHealth(5);
        }
        need(lootEvents==0,"canceled native death creates no loot event");delay=0;stage=4;return;
       }
       if(stage==4){
        if(++delay<23)return;
        if(test!=1&&acceptedCount==0&&delay%5==0) hit(cancelSubject,1000);
        if(acceptedCount<1)return;
        need(acceptedCount==1&&cancelSubject.getPose()==net.minecraft.world.entity.Pose.DYING,"second controlled native lethal hit committed");
        if(test==2)need(brainMask()!=brainMask,"real second guard death releases exact roster slot");
        if(test!=2)need(lootEvents==1,"exactly one normal loot transaction for accepted death");
        if(test==3)need(corpses()==deerBefore+1,"real Deer death yields one revivable corpse");
        if(test==0)need(track("destroyer_segment").stream().noneMatch(children::contains),"committed Destroyer cleans actual owned parts");
        System.out.println("BOSSCOMMIT_RESULT "+TARGETS[test]+" cancel="+cancelCount+" accept="+acceptedCount);
        if(test==2)focused.discard();
        passes++;test++;stage=2;
       }
      }catch(Exception x){
         if(stage>=3&&test<lastTest&&age<4800){
           System.out.println("BOSSCOMMIT_CASE_HOLD "+TARGETS[test]+" "+x);
           if(focused!=null)focused.discard();
           cancelSubject=null;failures++;test++;stage=2;
         }else stop(false,x.toString());
      }
    }
}
