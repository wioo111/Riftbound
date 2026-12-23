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



    static ServerLevel w; static ServerPlayer p;
    static dev.riftstrata.wyrm.EidolonWyrm adult;
    static net.minecraft.world.entity.vehicle.Boat boat;
    static UUID youngId,adultId,playerId=UUID.fromString("37e2ddcb-f00a-42cd-aaf0-85bea24dbf0d");
    static int state,tick,since,learntPhase;
    static float cachedHp;static long expiry,cut;
    static boolean cold;
    static Vec3 boatStart;
    static CompoundTag snapshot;
    static final BlockPos ADULT=new BlockPos(360,48,-550),PLAYER=new BlockPos(363,48,-550);
    static final java.util.Set<net.minecraft.world.level.ChunkPos> held=new java.util.HashSet<>();
    static int observedPlayerHits;
    static void need(boolean good,String message){if(!good)throw new IllegalStateException(message);}
    static void phase(int n){state=n;since=tick;}
    static void ticket(BlockPos p){var c=new net.minecraft.world.level.ChunkPos(p);if(w.setChunkForced(c.x,c.z,true))held.add(c);}
    static java.io.File proof(){return w.getServer().getWorldPath(LevelResource.ROOT).resolve("private-wyrm-cold-cut.dat").toFile();}
    @SubscribeEvent public static void bossHits(net.minecraftforge.event.entity.living.LivingHurtEvent e){
      if(e.getEntity()==p && (e.getSource().getEntity()==adult || e.getSource().getEntity()!=null&&e.getSource().getEntity().getUUID().equals(youngId)))observedPlayerHits++;
    }
    @SubscribeEvent public static void command(net.minecraftforge.event.RegisterCommandsEvent e){
       e.getDispatcher().register(net.minecraft.commands.Commands.literal("bosscommitqa").requires(q->q.hasPermission(4)).executes(c->{
        w=c.getSource().getServer().overworld();cold=Boolean.getBoolean("riftstrata.wyrmqa.cold");
        need(w.getSeed()==12001&&w.getForcedChunks().isEmpty(),"private exact cold seed");
        ticket(ADULT);ticket(PLAYER);ticket(PLAYER.offset(16,0,0));
        if(cold){
          try{snapshot=NbtIo.readCompressed(proof());}catch(IOException x){throw new IllegalStateException(x);}
          adultId=snapshot.getUUID("Adult");youngId=snapshot.getUUID("Young");cut=snapshot.getLong("Cut");
          learntPhase=snapshot.getInt("Phase");cachedHp=snapshot.getFloat("HP");expiry=snapshot.getLong("Expiry");
          ticket(BlockPos.of(snapshot.getLong("AdultPos")));ticket(BlockPos.of(snapshot.getLong("YoungPos")));
        }
        phase(1);return 1;
       }));
    }
    static void end(boolean pass,String why){
      for(var cell:held)w.setChunkForced(cell.x,cell.z,false);state=-1;
      System.out.println("BOSSCOMMIT_END "+(pass?"PASS":"HOLD")+" "+why);
    }
    static void joinActor(boolean reentry){
      p=join(w,new GameProfile(playerId,"WyrmColdQA"),PLAYER);p.setGameMode(GameType.SURVIVAL);p.setNoGravity(true);
      if(!reentry){p.teleportTo(w,PLAYER.getX()+.5,PLAYER.getY(),PLAYER.getZ()+.5,0,0);
         p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.WATER_BREATHING,3000));}
    }
    static void keepDeep(){
      var offset=Vec3.atBottomCenterOf(PLAYER).subtract(p.position());
      if(offset.lengthSqr()>.05)p.move(net.minecraft.world.entity.MoverType.SELF,offset.normalize().scale(Math.min(.1,offset.length())));
    }
    static dev.riftstrata.wyrm.EidolonWyrm youth(){
      var a=adult.saveWithoutId(new CompoundTag());
      if(!a.hasUUID("EidolonChild"))return null;
      var entity=w.getEntity(a.getUUID("EidolonChild"));
      return entity instanceof dev.riftstrata.wyrm.EidolonWyrm x&&x.isAlive()?x:null;
    }
    @SubscribeEvent public static void trial(TickEvent.ServerTickEvent e){
      if(e.phase!=TickEvent.Phase.END || state<=0)return;
      try{
        need(++tick<1800,"bounded state "+state);
        if(state==1){
          if(!w.isPositionEntityTicking(ADULT))return;
          if(!cold){
            joinActor(false);adult=dev.riftstrata.wyrm.WyrmContent.ADULT.get().create(w);need(adult!=null,"adult registry");
            adult.moveTo(ADULT.getX()+.5,ADULT.getY(),ADULT.getZ()+.5,0,0);need(w.addFreshEntity(adult),"isolated natural deep water");
            phase(2);return;
          }
          if(!(w.getEntity(adultId) instanceof dev.riftstrata.wyrm.EidolonWyrm persisted)
              || !(w.getEntity(youngId) instanceof dev.riftstrata.wyrm.EidolonWyrm child))return;
          adult=persisted;
          need(adult.isAlive()&&child.isAlive()&&adult.phase()==learntPhase&&Math.abs(adult.getHealth()-cachedHp)<.001
               &&youth()==child,"exact prior saved adult/young/ownership/health/phase");
          var n=child.saveWithoutId(new CompoundTag());
          need(n.getLong("EidolonExpires")==expiry&&w.getGameTime()>=cut,"exact juvenile TTL and monotonic clock");
          need(adult.action().name().equals("RETREAT")||adult.action().name().equals("RECOVER"),"no replay of saved active attack before login");
          joinActor(true);need(p.blockPosition().distSqr(PLAYER)<100&&p.getUUID().equals(playerId),"same actual native saved Survivor");
          System.out.println("BOSSCOMMIT_WYRM_COLD adult="+adultId+" young="+youngId+" phase="+learntPhase+" hp="+cachedHp+" resume="+adult.action()+" expiry="+expiry);
          phase(5);return;
        }
        need(p.isAlive(),"same Survivor alive");p.setHealth(p.getMaxHealth());
        if(state==2){
          keepDeep();if(!p.isUnderWater()||!adult.isInWater()||tick-since<25)return;
          adult.hurt(w.damageSources().playerAttack(p),adult.getMaxHealth()*.45f);phase(3);return;
        }
        if(state==3){
          keepDeep();var q=youth();
          if(q==null||adult.phase()!=2||!"CALL".equals(adult.action().name()))return;
          var data=new CompoundTag();
          data.putUUID("Adult",adult.getUUID());data.putUUID("Young",q.getUUID());data.putInt("Phase",adult.phase());data.putFloat("HP",adult.getHealth());
          data.putLong("AdultPos",adult.blockPosition().asLong());data.putLong("YoungPos",q.blockPosition().asLong());
          data.putLong("Expiry",q.saveWithoutId(new CompoundTag()).getLong("EidolonExpires"));data.putLong("Cut",w.getGameTime());
          try{NbtIo.writeCompressed(data,proof());}catch(IOException x){throw new IllegalStateException(x);}
          System.out.println("BOSSCOMMIT_WYRM_CUT "+data+" actualAct="+adult.action());
          end(true,"active production adults saved by normal STOP; actual young and lock");return;
        }
        if(state==5){
          keepDeep();if(tick-since<12)return;
          need(observedPlayerHits==0,"armed attack was not replayed immediately");
          phase(6);return;
        }
        if(state==6){
           if(p.getY()<63.4){p.setDeltaMovement(Vec3.ZERO);var x=Vec3.atBottomCenterOf(PLAYER).subtract(p.position());
             p.move(net.minecraft.world.entity.MoverType.SELF,new Vec3(Math.max(-.08,Math.min(.08,x.x)),.22,Math.max(-.08,Math.min(.08,x.z))));return;}
           boat=net.minecraft.world.entity.EntityType.BOAT.create(w);need(boat!=null,"vanilla ordinary boat");
           boat.setPos(p.getX()+.7,p.getY()-.16,p.getZ());need(w.addFreshEntity(boat),"controlled vanilla boat placement");phase(7);return;
        }
        if(state==7){
          var mount=boat.interact(p,InteractionHand.MAIN_HAND);
          if(!p.isPassenger()&&tick-since<20)return;
          need(p.getVehicle()==boat,"authentic vanilla boat-interaction mount "+mount);
          boatStart=boat.position();phase(8);return;
        }
        if(state==8){
          if(boat.position().distanceToSqr(boatStart)<14*14)
            boat.move(net.minecraft.world.entity.MoverType.SELF,new Vec3(.21,0,0));
          if(tick-since==20){
           need(adult.isAlive()&&adult.action().name().equals("RETREAT"),"native boat surface escape triggers adult retreat");
           float before=adult.getHealth();adult.hurt(w.damageSources().playerAttack(p),20);
           need(adult.getHealth()==before,"native boat rider cannot draw adult dry");
           System.out.println("BOSSCOMMIT_WYRM_BOAT mount=true dryBody="+!p.isInWater()+" originalRetreat=true");
          }
          if(adult.isRemoved()){
           need(boat.position().distanceToSqr(boatStart)>=12*12&&p.getVehicle()==boat,"same boat traveled while adult left");
           end(true,"native cold adult+young, no stale attack, real surface boat mount and retreat without reward");return;
          }
        }
      }catch(Exception x){end(false,x.toString());}
    }
}
