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


    static ServerLevel w;static ServerPlayer p;
    static dev.riftstrata.RiftRay ray;
    static dev.riftstrata.wyrm.EidolonWyrm wyrm;
    static net.minecraft.world.entity.LivingEntity subject;
    static int stage,age,started,cancel,accepted,drops,passes;
    static boolean rayMode;
    static UUID child;
    static final java.util.Set<String> acts=new java.util.TreeSet<>();
    static final BlockPos DEEP=new BlockPos(360,48,-550), SHORE=new BlockPos(363,48,-550), SKY=new BlockPos(4,140,4);
    static final java.util.Set<net.minecraft.world.level.ChunkPos> held=new java.util.HashSet<>();
    static void need(boolean b,String m){if(!b)throw new IllegalStateException(m);}
    @SubscribeEvent public static void cmd(net.minecraftforge.event.RegisterCommandsEvent e){
      e.getDispatcher().register(net.minecraft.commands.Commands.literal("bosscommitqa").requires(q->q.hasPermission(4)).executes(c->{
        w=c.getSource().getServer().overworld();w.setDayTime(14000);rayMode=Boolean.getBoolean("riftstrata.rayqa");
        for(var b:rayMode?java.util.List.of(DEEP,SKY):java.util.List.of(DEEP,SHORE)){
          var cp=new net.minecraft.world.level.ChunkPos(b);
          if(w.setChunkForced(cp.x,cp.z,true))held.add(cp);
        }
        stage=1;return 1;
      }));
    }
    void unused(){}
    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
    public static void death(net.minecraftforge.event.entity.living.LivingDeathEvent e){
      if(e.getEntity()!=subject)return;need(e.getSource().getEntity()==p,"native real attacker");
      if(cancel==0){e.setCanceled(true);subject.setHealth(rayMode?5:subject.getMaxHealth()*.20f);cancel++;
        System.out.println("BOSSCOMMIT_CANCEL "+subject.getUUID());}else accepted++;
    }
    @SubscribeEvent public static void drops(net.minecraftforge.event.entity.living.LivingDropsEvent e){
      if(e.getEntity()==subject){drops++;System.out.println("BOSSCOMMIT_DROPS "+e.getDrops().stream().map(q->q.getItem().toString()).toList());}
    }
    static void stop(boolean pass,String why){for(var cp:held)w.setChunkForced(cp.x,cp.z,false);stage=-1;
      System.out.println("BOSSCOMMIT_END "+(pass?"PASS":"HOLD")+" "+why);}
    static <T extends net.minecraft.world.entity.LivingEntity> T add(T mob,BlockPos place){
      need(mob!=null,"registrar");mob.moveTo(place.getX()+.5,place.getY(),place.getZ()+.5,0,0);
      need(w.addFreshEntity(mob),"native add");return mob;
    }
    static void hit(net.minecraft.world.entity.LivingEntity target,float damage){target.hurt(w.damageSources().playerAttack(p),damage);}
    static void phase(int n){stage=n;started=age;}
    static UUID ownedYoung(){
      var tag=wyrm.saveWithoutId(new CompoundTag());
      if(!tag.hasUUID("EidolonChild"))return null;
      var id=tag.getUUID("EidolonChild");return w.getEntity(id) instanceof dev.riftstrata.wyrm.EidolonWyrm m&&m.isAlive()?id:null;
    }
    static java.util.List<dev.riftstrata.RayPup> livePups(){
      return w.getEntitiesOfClass(dev.riftstrata.RayPup.class,ray.getBoundingBox().inflate(22),q->q.isAlive());
    }
    @SubscribeEvent public static void combat(TickEvent.ServerTickEvent e){
      if(e.phase!=TickEvent.Phase.END||stage<=0)return;
      try{
        age++;need(age<2600,"bounded total "+stage);
        if(stage==1){
          BlockPos origin=rayMode?SKY:DEEP;if(!w.isPositionEntityTicking(origin))return;
          if(!rayMode) {
           for(int y=46;y<=58;y++)need(w.getFluidState(new BlockPos(SHORE.getX(),y,SHORE.getZ())).is(net.minecraft.tags.FluidTags.WATER),"natural deep water");
          }
          p=join(w,new GameProfile(UUID.fromString("df88ff0c-9636-4a0c-9850-af42667ab9bb"),"RiftAquaticQA"),rayMode?SKY.offset(3,0,0):SHORE);
          p.setGameMode(GameType.SURVIVAL);p.setNoGravity(true);
          if(!rayMode)p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.WATER_BREATHING,3000));
          var site=rayMode?SKY.offset(3,0,0):SHORE;p.teleportTo(w,site.getX()+.5,site.getY(),site.getZ()+.5,0,0);
          if(rayMode){
            // Controlled stone arena, not claimed as a natural Rift Ray spawning site.
            for(int dx=-12;dx<=12;dx++)for(int dz=-12;dz<=12;dz++)w.setBlock(SKY.offset(dx,-1,dz),Blocks.STONE.defaultBlockState(),2);
          }
          if(rayMode){ray=add(dev.riftstrata.Riftstrata.RAY.get().create(w),SKY);phase(10);}
          else{wyrm=add(dev.riftstrata.wyrm.WyrmContent.ADULT.get().create(w),DEEP);subject=wyrm;phase(2);}
          return;
        }
        need(p.isAlive()&&p.level()==w,"same Survivor");p.setHealth(p.getMaxHealth());
        if(!rayMode&&wyrm.isAlive())acts.add(wyrm.action().name());
        if(!rayMode&&stage>=2&&stage<=4){
          var desired=Vec3.atBottomCenterOf(SHORE).subtract(p.position());
          if(desired.lengthSqr()>.05)p.move(net.minecraft.world.entity.MoverType.SELF,desired.normalize().scale(Math.min(.12,desired.length())));
        }
        if(stage==2){
          if(!p.isUnderWater()||!wyrm.isInWater()||age-started<24)return;
          hit(wyrm,wyrm.getMaxHealth()*.45f);
          need(wyrm.getHealth()<wyrm.getMaxHealth()&&wyrm.getHealth()>0,"real nonlethal deep-water hit");
          phase(3);return;
        }
        if(stage==3){
          var young=ownedYoung();if(young==null||wyrm.phase()!=2)return;
          child=young;hit(wyrm,1000);
          need(cancel==1&&wyrm.isAlive()&&child.equals(ownedYoung())&&drops==0,"canceled adult preserves exact natural young and no drop");phase(4);return;
        }
        if(stage==4){
          if(wyrm.phase()!=3||age-started<56)return;
          hit(wyrm,1000);
          if(accepted==0)return;
          need(accepted==1&&drops==1&&wyrm.getPose()==net.minecraft.world.entity.Pose.DYING&&ownedYoung()==null,"real phase-3 lethal commit: one loot batch, young cleared");
          System.out.println("BOSSCOMMIT_FULL_WYRM acts="+acts+" child="+child+" cancel=1 accept=1");
          subject=null;
          wyrm=add(dev.riftstrata.wyrm.WyrmContent.ADULT.get().create(w),DEEP);phase(5);return;
        }
        if(stage==5){
          if(age-started<32)return;
          p.setDeltaMovement(Vec3.ZERO);
          if(p.getY()<63.25){p.move(net.minecraft.world.entity.MoverType.SELF,new Vec3(0,.23,0));return;}
          if(p.isInWater())return;
          phase(6);return;
        }
        if(stage==6){
          p.setDeltaMovement(Vec3.ZERO);
          if(age-started==18){
           need(wyrm.isAlive()&&wyrm.action().name().equals("RETREAT"),"actual dry player triggers live retreat");
           float before=wyrm.getHealth();hit(wyrm,10);need(wyrm.getHealth()==before,"shore hit rejected by original retreat rule");
           System.out.println("BOSSCOMMIT_WYRM_RETREAT dry="+!p.isInWater()+" actorY="+p.getY()+" noDryDamage=true");
          }
          if(!wyrm.isRemoved())return;
          stop(true,"natural deep-water real phases and child, credited kill, second native retreat no reward");return;
        }
        if(stage==10){
          var pups=livePups();
          if(!ray.second()&&ray.getHealth()>ray.getMaxHealth()*.60f&&age-started>30&&age%20==0)hit(ray,ray.getMaxHealth()*.20f);
          if(pups.isEmpty()||ray.pupCount()==0)return;
          subject=pups.get(0);final int prior=ray.opened();hit(subject,1000);
          System.out.println("BOSSCOMMIT_RAY_PUP canceled="+cancel+" oldMask="+prior+" current="+ray.opened());
          if(cancel!=1||!subject.isAlive()||ray.opened()!=prior){
            System.out.println("BOSSCOMMIT_CASE_HOLD canceled pup must not open living shield");passes--;
          } else passes++;
          phase(11);return;
        }
        if(stage==11){
          if(age-started<12)return;
          if(accepted==0&&age%3==0)hit(subject,1000);
          if(accepted==0)return;
          System.out.println("BOSSCOMMIT_RAY_PUP_ACCEPT openMask="+ray.opened()+" committed="+accepted);
          subject=null;cancel=accepted=drops=0;phase(12);return;
        }
        if(stage==12){
          var pups=livePups();if(pups.isEmpty()||ray.pupCount()==0)return;
          child=pups.get(0).getUUID();subject=ray;hit(ray,1000);
          need(cancel==1&&ray.isAlive()&&livePups().stream().anyMatch(x->x.getUUID().equals(child))&&drops==0,"canceled Ray root preserved exact native pup and attack");
          phase(13);return;
        }
        if(stage==13){
          if(age-started<30)return;
          if(accepted==0&&age%10==0)hit(ray,1000);
          if(accepted==0)return;
          need(accepted==1&&drops==1&&ray.getPose()==net.minecraft.world.entity.Pose.DYING&&ray.pupCount()==0,"accepted Ray root finally clears pups and gives one loot batch");
          stop(passes==1,"Ray pup cancellation and root cleanup twice-confirmed");return;
        }
      }catch(Exception x){stop(false,x.toString());}
    }
}
