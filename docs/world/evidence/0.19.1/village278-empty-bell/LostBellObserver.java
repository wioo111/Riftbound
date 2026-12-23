package qa.lostbell;
import java.util.UUID;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.commands.Commands;
import net.minecraft.core.*;
import net.minecraft.network.*;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BellBlockEntity;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.protocol.game.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

@Mod("riftlostbellqa")
public final class LostBellObserver {
  private static final BlockPos BELL=new BlockPos(764,144,244), STAND=new BlockPos(764,144,242), NEAR=new BlockPos(763,144,247);
  private boolean used; private ServerLevel w; private ServerPlayer player; private EmbeddedChannel pipe; private long joined=-1; private boolean armed;
  public LostBellObserver(){MinecraftForge.EVENT_BUS.addListener(this::commands);MinecraftForge.EVENT_BUS.addListener(this::readyAndStrike);}
  private static void check(boolean b,String m){if(!b)throw new IllegalStateException(m);}
  void commands(RegisterCommandsEvent e){
    e.getDispatcher().register(Commands.literal("riftlostbellqa").requires(s->s.hasPermission(4)&&s.getEntity()==null).executes(c->{
      try{
        w=c.getSource().getLevel();
        check(!used&&w.dimension().equals(Level.OVERWORLD)&&w.getSeed()==2029&&w.getServer().getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().equals("Route271"),"exact private world once"); used=true;
        check(w.hasChunkAt(BELL)&&w.hasChunkAt(STAND)&&w.hasChunkAt(NEAR),"FULL natural bell/stand required for initial join");
        var area=new AABB(735,130,233,769,165,257).inflate(6);
        check(w.getEntitiesOfClass(Villager.class,area,Villager::isAlive).isEmpty(),"no live villagers in loaded lost village bounds");
        check(w.getBlockEntity(BELL) instanceof BellBlockEntity,"actual saved vanilla bell");
        var bell=(BellBlockEntity)w.getBlockEntity(BELL);
        check(!bell.shaking&&w.getBlockState(STAND).isAir()&&w.getBlockState(STAND.above()).isAir()&&w.getBlockState(STAND.below()).isFaceSturdy(w,STAND.below(),Direction.UP),"exact natural dry floor");
        player=new ServerPlayer(w.getServer(),w,new GameProfile(UUID.fromString("27800000-0000-4000-8000-000000000009"),"LostBell278QA"));
        player.moveTo(STAND.getX()+.5,STAND.getY(),STAND.getZ()+.5,0,0);
        var listener=new Connection(PacketFlow.SERVERBOUND);pipe=new EmbeddedChannel(listener);
        listener.setProtocol(ConnectionProtocol.PLAY);pipe.runPendingTasks();
        w.getServer().getPlayerList().placeNewPlayer(listener,player);
        check(player.blockPosition().equals(STAND)&&player.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&player.getMainHandItem().isEmpty(),"native actor at authorized stand");
        w.getServer().getConnection().getConnections().add(listener);
        armed=true;joined=w.getGameTime();
        System.out.println("LOST_BELL278_JOIN full=true initial="+player.position()+" seed="+w.getSeed());
        return 1;
      }catch(Throwable t){System.out.println("LOST_BELL278_NATIVE_HOLD setup "+t);return 0;}
    }));
  }
  private void readyAndStrike(TickEvent.LevelTickEvent ev){
    if(!armed||ev.phase!=TickEvent.Phase.END||ev.level!=w)return;
    try{
      pipe.runPendingTasks();Object packet;
      while((packet=pipe.readOutbound())!=null)try{
        if(packet instanceof ClientboundPlayerPositionPacket t)player.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(t.getId()));
        if(packet instanceof ClientboundKeepAlivePacket k)player.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));
      }finally{io.netty.util.ReferenceCountUtil.release(packet);}
      check(player.isAlive()&&player.blockPosition().equals(STAND),"real local actor remains alive/floored at initial stand");
      long elapsed=w.getGameTime()-joined;
      boolean tickable=w.isPositionEntityTicking(BELL)&&w.isPositionEntityTicking(STAND)&&w.isPositionEntityTicking(NEAR);
      if(elapsed>=600)throw new IllegalStateException("real entity readiness never reached");
      if(elapsed<20||!tickable){if(elapsed%40==0)System.out.println("LOST_BELL278_WAIT entityTickable="+tickable+" clock="+w.getGameTime());return;}
      armed=false;
      var area=new AABB(735,130,233,769,165,257).inflate(6);
      var bell=(BellBlockEntity)w.getBlockEntity(BELL);
      check(bell!=null&&!bell.shaking&&w.getEntitiesOfClass(Villager.class,area,Villager::isAlive).isEmpty(),"real bell and zero residents when entity-ticking");
      System.out.println("LOST_BELL278_READY actualEntityTick=true elapsed="+elapsed+" chunk="+new net.minecraft.world.level.ChunkPos(BELL));
        BlockHitResult hit=null;
        for(double y:new double[]{.38,.48,.58,.68}){
          var ray=w.clip(new ClipContext(player.getEyePosition(),Vec3.atLowerCornerOf(BELL).add(.5,y,.5),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,player));
          if(ray.getType()==HitResult.Type.BLOCK&&ray.getBlockPos().equals(BELL)&&ray.getDirection().getAxis()==Direction.Axis.Z){hit=ray;break;}
        }
        check(hit!=null && hit.getLocation().distanceToSqr(player.getEyePosition())<18,"real ray reaches north/south bell face");
        EntityType<?> type=ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("riftstrata","wraith"));
        check(type!=null,"registered original wraith");var ghost=type.create(w);check(ghost!=null,"actual control spawn object");
        ghost.moveTo(NEAR.getX()+.5,NEAR.getY(),NEAR.getZ()+.5,0,0);
        check(w.addFreshEntity(ghost)&&w.getEntity(ghost.getUUID())==ghost&&ghost.distanceToSqr(Vec3.atCenterOf(BELL))<100,"one actual test wraith at controlled radius");
        var flee=ghost.getClass().getDeclaredField("fleeTicks");flee.setAccessible(true);check(flee.getInt(ghost)==0,"no pre-reveal");
        var stat=net.minecraft.stats.Stats.CUSTOM.get(net.minecraft.stats.Stats.BELL_RING);int old=player.getStats().getValue(stat);
        var result=player.gameMode.useItemOn(player,w,player.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
        check(result.consumesAction()&&bell.shaking&&bell.ticks==0&&flee.getInt(ghost)==40&&player.getStats().getValue(stat)==old+1,"actual ring + temporary reveal on the real bell");
        check(w.getEntitiesOfClass(Villager.class,area,Villager::isAlive).isEmpty(),"still no live villagers");
        System.out.println("LOST_BELL278_NATIVE_PASS seed="+w.getSeed()+" realBell="+BELL+" actualFace="+hit.getDirection()+" nativesAlive=0 ringStatDelta=1 targetForcedFixture=true flee="+flee.getInt(ghost)+" uuid="+ghost.getUUID());
    }catch(Throwable t){armed=false;System.out.println("LOST_BELL278_NATIVE_HOLD readiness/strike "+t);}
  }
}
