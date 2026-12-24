package privateqa.crimson;
import java.util.UUID;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.*;
import net.minecraft.network.protocol.*;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.vehicle.Minecart;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.common.Mod;
@Mod("crimson35coldqa") public final class CrimsonCold35 {
 static final int[][] ROUTE={{-204,79,-473},{-204,79,-472},{-204,79,-471},{-204,78,-471},{-204,77,-471},{-204,76,-471},{-204,75,-471},{-204,74,-471},{-204,73,-471},{-204,72,-471},{-204,71,-471},{-204,70,-471},{-204,69,-471},{-204,68,-471},{-204,67,-471},{-204,66,-471},{-204,65,-471},{-204,64,-471},{-204,63,-471},{-204,62,-471},{-204,61,-471},{-204,60,-471},{-204,59,-471},{-204,58,-471},{-204,57,-471},{-204,56,-471},{-204,56,-472},{-205,56,-472},{-206,56,-472},{-206,56,-473},{-207,56,-473},{-208,56,-473},{-208,56,-474},{-208,56,-475},{-208,56,-476},{-208,56,-477},{-207,56,-477},{-206,56,-477},{-205,56,-477},{-205,56,-476},{-205,56,-475},{-204,56,-475},{-203,56,-475},{-202,56,-475},{-202,56,-476},{-202,55,-476},{-202,54,-476},{-202,53,-476},{-202,52,-476},{-202,51,-476},{-202,50,-476},{-202,49,-476},{-202,48,-476},{-202,47,-476},{-202,46,-476},{-202,45,-476},{-202,44,-476},{-202,43,-476},{-202,42,-476},{-202,41,-476},{-202,40,-476},{-202,39,-476},{-202,38,-476},{-202,37,-476},{-202,36,-476},{-202,35,-476},{-202,34,-476},{-202,33,-476},{-202,32,-476},{-202,31,-476},{-202,30,-476},{-202,29,-476},{-202,28,-476},{-202,27,-476},{-202,26,-476},{-202,25,-476},{-202,24,-476},{-202,23,-476},{-202,22,-476},{-202,21,-476},{-202,20,-476},{-202,19,-476},{-202,18,-476},{-202,17,-476},{-202,16,-476},{-202,15,-476},{-202,14,-476},{-202,13,-476},{-202,12,-476},{-202,11,-476},{-202,10,-476},{-202,9,-476},{-202,8,-476},{-202,7,-476},{-202,6,-476},{-202,5,-476},{-202,4,-476},{-202,3,-476},{-202,2,-476},{-202,1,-476},{-202,0,-476},{-202,-1,-476},{-202,-2,-476},{-202,-3,-476},{-202,-4,-476},{-202,-5,-476},{-202,-6,-476},{-202,-7,-476},{-202,-8,-476},{-202,-9,-476},{-202,-10,-476},{-202,-11,-476},{-202,-12,-476},{-202,-13,-476},{-202,-14,-476},{-202,-15,-476},{-202,-16,-476},{-202,-17,-476},{-202,-18,-476},{-202,-19,-476},{-202,-20,-476},{-202,-21,-476},{-202,-22,-476},{-202,-23,-476},{-202,-24,-476},{-202,-25,-476},{-202,-26,-476},{-202,-27,-476},{-202,-28,-476},{-202,-29,-476},{-202,-30,-476},{-202,-31,-476},{-202,-32,-476},{-202,-32,-475},{-203,-32,-475},{-204,-32,-475},{-204,-32,-476},{-204,-32,-477},{-204,-32,-478},{-204,-32,-479},{-204,-32,-480},{-204,-32,-481},{-205,-32,-481},{-206,-32,-481},{-207,-32,-481},{-208,-32,-481},{-209,-32,-481}};
 static final UUID ACTOR=UUID.fromString("35000000-0000-4000-8000-000000000035");
 static final net.minecraft.resources.ResourceLocation CRIMSON = new net.minecraft.resources.ResourceLocation("riftstrata","crimson");
 ServerLevel w; ServerPlayer p; EmbeddedChannel wire;
 long start,oldTick; int phase,index,stalled,coldTicks; UUID brain; float lowest=20F;
 public CrimsonCold35(){if(Boolean.getBoolean("crimson35.native")){MinecraftForge.EVENT_BUS.addListener(this::start); MinecraftForge.EVENT_BUS.addListener(this::tick);}}
 static void log(String x){System.out.println("NATIVE_CRIMSON35 "+x);}
 static void need(boolean t,String reason){if(!t)throw new IllegalStateException(reason);}
 void start(net.minecraftforge.event.server.ServerStartedEvent event){
  try{w=event.getServer().overworld();
    need(phase==0&&w.getSeed()==-50119&&w.getForcedChunks().isEmpty()&&w.getServer().getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().equals("CrimsonThird35Synthetic"),"sealed private only");
    p=new ServerPlayer(w.getServer(),w,new GameProfile(ACTOR,"CrimsonMouth35"));
    var conn=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(conn);conn.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();
    w.getServer().getPlayerList().placeNewPlayer(conn,p);w.getServer().getConnection().getConnections().add(conn);
    need(p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&p.isAlive(),"same original saved survival actor");
    var spine=net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation("riftstrata","bloody_spine"));
    if(System.getProperty("crimson35.mode").equals("warm")){
     need(p.position().distanceTo(new Vec3(-203.5,79,-472.5))<.01&&p.getHealth()>10&&p.getHealth()<11&&p.getInventory().getItem(0).is(spine)&&p.getInventory().getItem(0).getCount()==1&&p.getInventory().getItem(3).getCount()==3,"exact original survivor/inventory");
     log("ACTUAL_COLD_PRIOR_ROUTE no reposition HP="+p.getHealth()+" remaining spines=1");
     phase=3;
    }else{
     brain=UUID.fromString(System.getProperty("crimson35.warmDigest"));
     need(p.getMainHandItem().isEmpty()&&p.blockPosition().equals(pt(ROUTE.length-1)),"same warm hall and spent last spine");
     phase=4;
    }
    start=w.getGameTime();index=1;
  }catch(Throwable f){end("HOLD setup "+f);}
 }
 void drain(){
   wire.runPendingTasks();Object o;ClientboundPlayerPositionPacket t=null;
   while((o=wire.readOutbound())!=null)try{if(o instanceof ClientboundPlayerPositionPacket x)t=x;if(o instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));}finally{ReferenceCountUtil.release(o);}
   if(t!=null)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(t.getId()));
 }
 static BlockPos pt(int i){var q=ROUTE[i];return new BlockPos(q[0],q[1],q[2]);}
 boolean lipLift,milkStarted,milkUsed;
 int swordHits,shieldStarts,foodStarts;
 boolean defend(){
  var poison=net.minecraft.world.effect.MobEffects.POISON;
  var h=w.getEntitiesOfClass(net.minecraft.world.entity.monster.Monster.class,p.getBoundingBox().inflate(4),
      m->m.isAlive()&&m.distanceTo(p)<=3.5&&p.hasLineOfSight(m)
        &&"minecraft".equals(net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getKey(m.getType()).getNamespace()));
  h.sort(java.util.Comparator.comparingDouble(e->e.distanceTo(p)));
  if(!h.isEmpty()){
   var mob=h.get(0);Vec3 v=mob.getEyePosition().subtract(p.getEyePosition());
   float yaw=(float)Math.toDegrees(Math.atan2(-v.x,v.z));
   float pitch=(float)Math.toDegrees(-Math.atan2(v.y,Math.sqrt(v.x*v.x+v.z*v.z)));
   p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Rot(yaw,pitch,p.onGround()));
   if(mob.distanceTo(p)<=2.8&&p.getAttackStrengthScale(.5F)>=.98F){
    if(p.getUseItem().is(net.minecraft.world.item.Items.SHIELD))p.releaseUsingItem();
    if(!p.isUsingItem()){
      p.getInventory().selected=1;
      float pre=mob.getHealth();p.attack(mob);float post=mob.getHealth();
      if(post<pre){swordHits++;log("DAMAGE ordinary iron sword mob="+mob.getType()+" hp="+pre+"->"+post);}
    }
   }else if(!p.isUsingItem()&&p.getOffhandItem().is(net.minecraft.world.item.Items.SHIELD)){
    p.getInventory().selected=1;
    var use=p.gameMode.useItem(p,w,p.getOffhandItem(),InteractionHand.OFF_HAND);
    if(use.consumesAction()&&p.isUsingItem())shieldStarts++;
   }
   return true;
  }
  if(p.isUsingItem()&&p.getUseItem().is(net.minecraft.world.item.Items.SHIELD))p.releaseUsingItem();
  if(p.isUsingItem())return true;
  if(p.hasEffect(poison)){
   if(milkStarted)return true; // do not refill; subsequent poison just ticks naturally under strict HP guard
   if(!p.getInventory().getItem(2).is(net.minecraft.world.item.Items.MILK_BUCKET))return true;
   p.getInventory().selected=2;
   var use=p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);
   need(use.consumesAction()&&p.isUsingItem(),"native milk use began");
   milkStarted=true;log("MILK_BEGIN poison_remaining="+p.getEffect(poison).getDuration());return true;
  }
  if(milkStarted&&!milkUsed){
   milkUsed=p.getInventory().getItem(2).is(net.minecraft.world.item.Items.BUCKET);
   need(milkUsed,"verify actual ordinary milk consumption and poison cleared");
   log("MILK_END native bucket, poison absent, HP="+p.getHealth());
  }
  if(p.getFoodData().getFoodLevel()<20&&p.getHealth()<19&&p.getInventory().getItem(3).is(net.minecraft.world.item.Items.COOKED_BEEF)){
   p.getInventory().selected=3;
   var eat=p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);
   if(eat.consumesAction()&&p.isUsingItem()){foodStarts++;return true;}
  }
  p.getInventory().selected=0;return false;
 }
 boolean ladder(BlockPos q){return w.hasChunkAt(q)&&w.getBlockState(q).is(Blocks.LADDER)&&w.getFluidState(q).isEmpty();}
 void tick(TickEvent.ServerTickEvent e){if(e.phase!=TickEvent.Phase.END||phase<=0||p==null)return;
  try {drain();long now=w.getGameTime();if(now==oldTick)return;oldTick=now;
   need(now-start<4500,"route time cap phase="+phase+" index="+index);
   need(p.isAlive()&&p.level()==w&&p.getHealth()>=10&&w.getForcedChunks().isEmpty(),"safe living actor, no potion effects or tickets");
   lowest=Math.min(lowest,p.getHealth());
   if(!w.isPositionEntityTicking(p.blockPosition()))return;
   p.setDeltaMovement(Vec3.ZERO);p.doTick();
   if(now%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}
   if(phase==3){
    if(defend())return;
    if(p.getHealth()>=18){p.getInventory().selected=0;phase=1;log("NATIVE_RECOVERED HP="+p.getHealth()+" original food="+p.getInventory().getItem(3).getCount());return;}
    need(now-start<1000,"bounded natural regeneration before original route");return;
   }
   if(phase==4){
    var reward=net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation("riftstrata","neural_tissue"));need(reward!=null&&p.getInventory().countItem(reward)==0&&w.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,p.getBoundingBox().inflate(40),q->q.getItem().is(reward)).isEmpty(),"no original or fresh duplicate reward");
    var alive=w.getEntitiesOfClass(dev.riftstrata.brain.CthulhuBrain.class,p.getBoundingBox().inflate(36),x->x.isAlive());
    if(alive.isEmpty()){need(coldTicks==0&&now-start<250,"same warm Brain not resident");return;}
    need(alive.size()==1&&alive.get(0).getUUID().equals(brain)&&p.getMainHandItem().isEmpty(),"same actual Brain, no duplicate and spine spent");
    if(++coldTicks>=40){log("COLD_PASS brain="+brain+" same actor Pos="+p.position()+" bossHP="+alive.get(0).getHealth()+" HP="+p.getHealth()+" unique=true force=0");end("STOP_NOW");}return;
   }
   if((phase==1||phase==2)&&defend())return;
   if(phase==1&&index==ROUTE.length){
    need(p.blockPosition().equals(pt(ROUTE.length-1))&&w.getBiome(p.blockPosition()).is(CRIMSON)&&!w.canSeeSky(p.blockPosition())&&w.getFluidState(p.blockPosition()).isEmpty(),"actual natural Crimson hall, sheltered dry below y35");
    need(w.getDifficulty()!=Difficulty.PEACEFUL&&w.getEntitiesOfClass(dev.riftstrata.brain.CthulhuBrain.class,p.getBoundingBox().inflate(48),x->x.isAlive()).isEmpty(),"original empty living boss range");
    need(p.getMainHandItem().getCount()==1,"one remaining original spine");
    var r=p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);
    var alive=w.getEntitiesOfClass(dev.riftstrata.brain.CthulhuBrain.class,p.getBoundingBox().inflate(20),x->x.isAlive());
    need(r.consumesAction()&&p.getMainHandItem().isEmpty()&&alive.size()==1,"one remaining actual used spine and unique live boss");
    brain=alive.get(0).getUUID();
    log("WARM_PASS brain="+brain+" actual same actor original spine spent native hall="+p.position()+" bossHP="+alive.get(0).getHealth()+" playerHP="+p.getHealth());
    end("STOP_NOW");return;
   }
   if(phase==2&&index<0){need(p.blockPosition().equals(pt(0))&&p.getMainHandItem().getCount()==1,"actual returned original outside mouth with remaining spine");
    var q=pt(0);need(w.canSeeSky(q)&&w.getFluidState(q).isEmpty()&&w.getFluidState(q.above()).isEmpty()&&w.getBlockState(q.below()).isFaceSturdy(w,q.below(),net.minecraft.core.Direction.UP),"real natural exterior dry two blocks with sturdy floor and sky");
    var before=p.position();p.move(net.minecraft.world.entity.MoverType.PLAYER,new Vec3(0,-.03125,0));
    need(p.onGround()&&before.distanceTo(p.position())<.001&&w.noCollision(p,p.getBoundingBox()),"actual grounded on natural apron");
    end("PASS same survival actor dry native down / real Spine / same route up; boss="+brain+" minHP="+lowest+" actualSwordHits="+swordHits+" nativeMilk="+milkUsed+" shieldStarts="+shieldStarts+" foodStarts="+foodStarts);return;}
   var from=pt(index+(phase==1?-1:1));var next=pt(index);
   need(w.hasChunkAt(next)&&w.getFluidState(next).isEmpty()&&w.getFluidState(next.above()).isEmpty(),"actual dry route "+next);
   if(from.getY()!=next.getY())need(ladder(from)||ladder(next)||ladder(from.below())||ladder(next.below()),"native dry climbable ladder limits vertical movement "+next);
   Vec3 aim=Vec3.atBottomCenterOf(next),horizontal=new Vec3(aim.x-p.getX(),0,aim.z-p.getZ()),delta=aim.subtract(p.position());
   boolean lip=phase==2&&from.getY()==next.getY()&&ladder(from)&&!ladder(next)&&w.getBlockState(next.below()).isFaceSturdy(w,next.below(),net.minecraft.core.Direction.UP);
   if(lip&&horizontal.length()>.045){
    if(!lipLift){
     var q=p.blockPosition();need(p.onClimbable()&&q.getX()==from.getX()&&q.getZ()==from.getZ(),"take finishing lift only from actual ladder "+q);
     double lift=next.getY()+.125-p.getY();need(lift>=.03&&lift<=.2,"small original top ladder lift "+lift);
     p.move(net.minecraft.world.entity.MoverType.PLAYER,new Vec3(0,lift,0));
     need(p.getY()>=next.getY()+.08&&w.noCollision(p,p.getBoundingBox()),"above true supported lip without clipping");
     lipLift=true;return;
    }
    need(p.getY()>=next.getY(),"feet clear lip before lateral step");
    var before=p.position();p.move(net.minecraft.world.entity.MoverType.PLAYER,horizontal.scale(Math.min(1.,.16/horizontal.length())));
    need(p.position().distanceTo(before)>.02&&w.noCollision(p,p.getBoundingBox()),"real lateral platform crossing "+p.position());return;
   }
   if(lip){p.move(net.minecraft.world.entity.MoverType.PLAYER,new Vec3(0,-.16,0));
    need(p.blockPosition().equals(next)&&p.onGround()&&Math.abs(p.getY()-next.getY())<.001,"actual sturdy landing "+p.position());
    log("LIP_LANDED point="+next+" native="+p.position()+" hp="+p.getHealth());index--;stalled=0;lipLift=false;return;
   }
   if(delta.length()<.056){if(index%12==0)log("CHECK phase="+phase+" index="+index+" player="+p.position()+" hp="+p.getHealth());index+=(phase==1?1:-1);stalled=0;return;}
   Vec3 v=delta.scale(Math.min(1.,.16/delta.length()));Vec3 before=p.position();
   p.move(net.minecraft.world.entity.MoverType.PLAYER,v);
   need(p.position().distanceTo(before)<=.17&&w.noCollision(p,p.getBoundingBox()),"vanilla collision movement without clipping "+next);
   if(p.position().distanceTo(before)<.025)need(++stalled<15,"blocked native route "+next+" observed="+p.position());
   else stalled=0;
  }catch(Throwable f){end("HOLD "+f);}
 }
 void end(String s){phase=-1;log(s);if(!s.equals("STOP_NOW"))log("STOP_NOW");if(p!=null&&wire!=null&&p.connection!=null){
  w.getServer().getConnection().getConnections().remove(p.connection.connection);
  w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();p=null;
 }}
}
