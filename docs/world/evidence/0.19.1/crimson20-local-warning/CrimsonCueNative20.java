package privateqa.crimson20;
import net.minecraft.world.Difficulty;
import java.util.UUID;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.common.Mod;

@Mod("crimsoncuenative20qa") public final class CrimsonCueNative20 {
 static final BlockPos AUTH=new BlockPos(-523,58,35),NEAR=AUTH.south(),PLAIN=AUTH.south(2);
 static final BlockPos B_OUT=new BlockPos(-536,58,32),B_IN=new BlockPos(-534,58,32);
 ServerLevel w; Actor a,b; int stage;long start,first,changed;
 static final class Actor{
   final ServerPlayer p;final EmbeddedChannel ch;int beat,dust;
   Actor(ServerPlayer p,EmbeddedChannel ch){this.p=p;this.ch=ch;}
 }
 public CrimsonCueNative20(){if(Boolean.getBoolean("riftstrata.qa.crimsoncuenative20")){
  MinecraftForge.EVENT_BUS.addListener(this::commands);MinecraftForge.EVENT_BUS.addListener(this::tick);}}
 static void need(boolean b,String why){if(!b)throw new IllegalStateException(why);}
 void log(String s){System.out.println("CRIMSONCUE20_"+s);}
 void commands(RegisterCommandsEvent e){e.getDispatcher().register(Commands.literal("crimsoncuenative20")
   .requires(c->c.getEntity()==null&&c.hasPermission(4)).executes(c->{
   try{w=c.getSource().getServer().overworld();
     need(stage==0&&w.getSeed()==12001&&w.getDifficulty()==Difficulty.NORMAL&&w.players().isEmpty()&&w.getForcedChunks().isEmpty()
       &&w.getServer().getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().equals("CrimsonCue20Synthetic"),"private exact donor only");
     a=join("CrimsonCueA",21,NEAR);b=join("CrimsonCueB",22,B_OUT);
     a.p.getInventory().setItem(0,new ItemStack(Items.STONE_PRESSURE_PLATE));
     a.p.getInventory().selected=0;start=w.getGameTime();stage=1;
   }catch(Throwable z){close("HOLD "+z);}return 1;}));}
 Actor join(String name,int tail,BlockPos pos){
   var id=UUID.fromString("20000000-0000-4000-8000-0000000000"+tail);
   need(!java.nio.file.Files.exists(w.getServer().getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(id+".dat")),"no prior actor");
   var p=new ServerPlayer(w.getServer(),w,new GameProfile(id,name));
   var v=Vec3.atBottomCenterOf(pos);p.moveTo(v.x,v.y,v.z,0,0);
   var c=new Connection(PacketFlow.SERVERBOUND);var ch=new EmbeddedChannel(c); c.setProtocol(ConnectionProtocol.PLAY);ch.runPendingTasks();
   w.getServer().getPlayerList().placeNewPlayer(c,p);w.getServer().getConnection().getConnections().add(c);
   need(p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&p.blockPosition().equals(pos),"real Survival near canonical lair");
   return new Actor(p,ch);
 }
 void read(Actor t){
   t.ch.runPendingTasks();Object o;ClientboundPlayerPositionPacket set=null;
   while((o=t.ch.readOutbound())!=null)try{
     if(o instanceof ClientboundPlayerPositionPacket x)set=x;
     if(o instanceof ClientboundKeepAlivePacket k)t.p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));
     if(o instanceof ClientboundSoundPacket s&&s.getSound().value()==SoundEvents.WARDEN_HEARTBEAT&&
        (near(s.getX(),s.getZ(),AUTH,.16)||near(s.getX(),s.getZ(),PLAIN,.16)))t.beat++;
     if(o instanceof ClientboundLevelParticlesPacket p&&p.getParticle() instanceof DustParticleOptions&&p.getCount()==0&&
        (near(p.getX(),p.getZ(),AUTH,1.3)||near(p.getX(),p.getZ(),PLAIN,1.3))&&Math.abs(p.getY()-AUTH.getY()-.6)<.15)t.dust++;
   }finally{ReferenceCountUtil.release(o);}
   if(set!=null)t.p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(set.getId()));
 }
 static boolean near(double x,double z,BlockPos q,double radius){return Math.hypot(x-q.getX()-.5,z-q.getZ()-.5)<radius;}
 boolean powered(BlockPos q){return w.getBlockState(q).is(Blocks.STONE_PRESSURE_PLATE)&&w.getBlockState(q).getValue(BlockStateProperties.POWERED);}
 boolean lit(){return w.getBlockState(AUTH.below()).is(Blocks.REDSTONE_LAMP)&&w.getBlockState(AUTH.below()).getValue(BlockStateProperties.LIT);}
 boolean go(Actor r,BlockPos q){
   var p=r.p;var v=Vec3.atBottomCenterOf(q).subtract(p.position());
   if(v.length()<.055)return true;
   p.move(MoverType.PLAYER,v.scale(Math.min(1,.15/v.length())));
   need(w.noCollision(p,p.getBoundingBox())&&w.getFluidState(p.blockPosition()).isEmpty(),"native physical collision and dry walkway");
   return false;
 }
 void tick(TickEvent.ServerTickEvent e){
  if(e.phase!=TickEvent.Phase.END||stage<=0||b==null)return;
  try{
    read(a);read(b);long now=w.getGameTime();
    need(now-start<280&&a.p.getHealth()>=12&&b.p.getHealth()>=12&&w.getForcedChunks().isEmpty(),"bounded healthy actors; no tickets");
    if(!w.isPositionEntityTicking(a.p.blockPosition())||!w.isPositionEntityTicking(b.p.blockPosition()))return;
    for(Actor t:new Actor[]{a,b}){
      t.p.setDeltaMovement(Vec3.ZERO);t.p.doTick();
      if(now%20==0)t.p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(t.p.getX(),t.p.getY(),t.p.getZ(),t.p.onGround()));
    }
    if(stage==1){
      need(w.getChunkSource().getChunkNow(AUTH.getX()>>4,AUTH.getZ()>>4)!=null&&w.getChunkSource().getChunkNow(-32,3)!=null,
           "both original natural FULL pieces resident by actual nearby actors");
      need(!powered(AUTH)&&!lit()&&w.getBlockState(AUTH).is(Blocks.STONE_PRESSURE_PLATE)&&w.getBlockState(PLAIN).isAir(),"canonical old native plate/lamp initially off, control void");
      var floor=PLAIN.below();var eye=a.p.getEyePosition();
      var hit=w.clip(new ClipContext(eye,Vec3.atCenterOf(floor).add(0,.499,0),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,a.p));
      need(hit.getType()==HitResult.Type.BLOCK&&hit.getBlockPos().equals(floor)&&hit.getDirection()==Direction.UP,"actual ordinary plate placement ray");
      need(a.p.gameMode.useItemOn(a.p,w,a.p.getMainHandItem(),InteractionHand.MAIN_HAND,hit).consumesAction()
        &&a.p.getMainHandItem().isEmpty()&&w.getBlockState(PLAIN).is(Blocks.STONE_PRESSURE_PLATE),"ordinary plate real placement/debit");stage=2;return;
    }
    if(stage==2){
      if(!go(a,PLAIN)||!powered(PLAIN))return;changed=now;stage=3;return;
    }
    if(stage==3){
      if(now-changed<4)return;
      need(a.beat==0&&a.dust==0&&b.beat==0&&b.dust==0,"ordinary player plate silent for both");
      log("CONTROL native ordinary plate powered, no per-client heartbeat/inward dust");stage=4;return;
    }
    if(stage==4){if(!go(a,NEAR))return;stage=5;return;}
    if(stage==5){
      need(b.p.position().distanceToSqr(Vec3.atCenterOf(AUTH))>144,"B actual outside 12 block radius");
      if(!go(a,AUTH)||!powered(AUTH))return;first=now;stage=6;return;
    }
    if(stage==6){
      if(now-first<4)return;
      need(lit()&&a.beat==1&&a.dust==6&&b.beat==0&&b.dust==0,"native A accepted, B outside, original vanilla lamp powered");
      log("FIRST native A=heartbeat1,dust6 B=0, pre-existing lamp on true");stage=7;return;
    }
    if(stage==7){
      if(!go(a,NEAR))return;stage=8;return;
    }
    if(stage==8){
      if(!go(b,B_IN)||powered(AUTH))return;
      need(now-first<65&&b.p.position().distanceToSqr(Vec3.atCenterOf(AUTH))<144,"B walked inside while A remains inside its original cooldown");
      stage=9;return;
    }
    if(stage==9){
      if(!go(a,AUTH)||!powered(AUTH))return;changed=now;stage=10;return;
    }
    if(stage==10&&now-changed>=4){
      need(changed-first<80&&lit()&&a.beat==1&&a.dust==6&&b.beat==1&&b.dust==6,
           "real same plate cycle + original lamp; A independently cooled down and new in-range B actually receives");
      close("PASS vanilla nonauthored control quiet; per-player independent cooldown and distance; 1 native sound/6 directional particles each; old redstone lamp intact, visual not geometry");
    }
  }catch(Throwable z){close("HOLD "+z);}
 }
 void close(String s){
   log(s);stage=-1;
   for(Actor t:new Actor[]{a,b})if(t!=null){
     if(t.p.connection!=null)w.getServer().getConnection().getConnections().remove(t.p.connection.connection);
     w.getServer().getPlayerList().remove(t.p);t.ch.finishAndReleaseAll();
   }
   a=null;b=null;
 }
}
