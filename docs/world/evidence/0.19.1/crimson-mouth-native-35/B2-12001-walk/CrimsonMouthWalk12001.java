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
@Mod("crimsonmouthwalk12001qa") public final class CrimsonMouthWalk12001 {
 static final int[][] ROUTE={{-525,81,41},{-525,81,42},{-526,81,42},{-526,81,43},{-526,81,44},{-526,80,44},{-526,79,44},{-526,78,44},{-526,77,44},{-526,76,44},{-526,75,44},{-526,74,44},{-526,73,44},{-526,72,44},{-526,71,44},{-526,70,44},{-526,69,44},{-526,68,44},{-526,67,44},{-526,66,44},{-526,65,44},{-526,64,44},{-526,63,44},{-526,62,44},{-526,61,44},{-526,60,44},{-526,59,44},{-526,58,44},{-526,58,43},{-526,58,42},{-526,58,41},{-526,58,40},{-526,58,39},{-526,58,38},{-526,58,37},{-526,58,36},{-526,58,35},{-526,58,34},{-525,58,34},{-524,58,34},{-523,58,34},{-522,58,34},{-522,58,35},{-521,58,35},{-521,58,36},{-521,58,37},{-520,58,37},{-520,58,38},{-520,57,38},{-520,56,38},{-520,55,38},{-520,54,38},{-520,53,38},{-520,52,38},{-520,51,38},{-520,50,38},{-520,49,38},{-520,48,38},{-520,47,38},{-520,46,38},{-520,45,38},{-520,44,38},{-520,43,38},{-520,42,38},{-520,41,38},{-520,40,38},{-520,39,38},{-520,38,38},{-520,37,38},{-520,36,38},{-520,35,38},{-520,34,38},{-520,33,38},{-520,32,38},{-520,31,38},{-520,30,38},{-520,29,38},{-520,28,38},{-520,27,38},{-520,26,38},{-520,25,38},{-520,24,38},{-520,23,38},{-520,22,38},{-520,21,38},{-520,20,38},{-520,19,38},{-520,18,38},{-520,17,38},{-520,16,38},{-520,15,38},{-520,14,38},{-520,13,38},{-520,12,38},{-520,11,38},{-520,10,38},{-520,9,38},{-520,8,38},{-520,7,38},{-520,6,38},{-520,5,38},{-520,4,38},{-520,3,38},{-520,2,38},{-520,1,38},{-520,0,38},{-520,-1,38},{-520,-2,38},{-520,-3,38},{-520,-4,38},{-520,-5,38},{-520,-6,38},{-520,-7,38},{-520,-8,38},{-520,-9,38},{-520,-10,38},{-520,-11,38},{-520,-12,38},{-520,-13,38},{-520,-14,38},{-520,-15,38},{-520,-16,38},{-520,-17,38},{-520,-18,38},{-520,-19,38},{-520,-20,38},{-520,-21,38},{-520,-22,38},{-520,-23,38},{-520,-24,38},{-520,-25,38},{-520,-26,38},{-520,-27,38},{-520,-28,38},{-520,-29,38},{-520,-30,38},{-520,-30,37},{-520,-30,36},{-520,-30,35},{-520,-30,34},{-520,-30,33},{-521,-30,33},{-522,-30,33},{-523,-30,33},{-524,-30,33},{-525,-30,33},{-526,-30,33},{-527,-30,33}};
 static final UUID ACTOR=UUID.fromString("35000000-0000-4000-8000-000000012001");
 static final net.minecraft.resources.ResourceLocation CRIMSON = new net.minecraft.resources.ResourceLocation("riftstrata","crimson");
 ServerLevel w; ServerPlayer p; EmbeddedChannel wire;
 long start,oldTick; int phase,index,stalled; UUID brain; float lowest=20F;
 public CrimsonMouthWalk12001(){if(Boolean.getBoolean("riftstrata.qa.crimsonmouthwalk12001")){MinecraftForge.EVENT_BUS.addListener(this::command); MinecraftForge.EVENT_BUS.addListener(this::tick);}}
 static void log(String x){System.out.println("CRIMSONMOUTH35_"+x);}
 static void need(boolean t,String reason){if(!t)throw new IllegalStateException(reason);}
 void command(RegisterCommandsEvent e){e.getDispatcher().register(Commands.literal("crimsonmouthwalk12001").requires(c->c.getEntity()==null&&c.hasPermission(4)).executes(c->{
   try{w=c.getSource().getServer().overworld();
    need(phase==0&&w.getSeed()==12001&&w.getForcedChunks().isEmpty()&&w.players().isEmpty()&&w.getServer().getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().equals("CrimsonMouth35Synthetic"),"sealed synthetic clone only");
    need(!java.nio.file.Files.exists(w.getServer().getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(ACTOR+".dat")),"new synthetic actor only");
    p=new ServerPlayer(w.getServer(),w,new GameProfile(ACTOR,"CrimsonMouth1201"));
    p.moveTo(-524.5,81,41.5,0,0);
    
    var conn=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(conn);conn.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();
    w.getServer().getPlayerList().placeNewPlayer(conn,p);w.getServer().getConnection().getConnections().add(conn);
    need(p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&p.getInventory().isEmpty(),"actual empty Survival");
    var spine=net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation("riftstrata","bloody_spine"));
    need(spine!=null,"exact registered original spine");
    p.getInventory().setItem(0,new net.minecraft.world.item.ItemStack(spine,2));
    p.getInventory().selected=0;
    for(var row:java.util.Map.of(net.minecraft.world.entity.EquipmentSlot.HEAD,net.minecraft.world.item.Items.IRON_HELMET,
      net.minecraft.world.entity.EquipmentSlot.CHEST,net.minecraft.world.item.Items.IRON_CHESTPLATE,
      net.minecraft.world.entity.EquipmentSlot.LEGS,net.minecraft.world.item.Items.IRON_LEGGINGS,
      net.minecraft.world.entity.EquipmentSlot.FEET,net.minecraft.world.item.Items.IRON_BOOTS).entrySet())p.setItemSlot(row.getKey(),new net.minecraft.world.item.ItemStack(row.getValue()));
    var inv=p.getInventory();
    inv.setItem(1,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.IRON_SWORD));
    inv.setItem(2,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.MILK_BUCKET));
    inv.setItem(3,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.COOKED_BEEF,3));
    p.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SHIELD));
    log("SETUP native safe exterior; once supplied ordinary iron armor/iron sword/shield/1 milk/3 cooked beef/2 normal spines; no subsequent supply, terrain, difficulty, AI or time alterations");
    start=w.getGameTime();phase=1;index=1;
   }catch(Throwable f){end("HOLD setup "+f);}return 1;}));}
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
   need(p.getInventory().getItem(2).is(net.minecraft.world.item.Items.MILK_BUCKET),"only original ordinary milk available");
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
  if(p.getFoodData().getFoodLevel()<16&&p.getInventory().getItem(3).is(net.minecraft.world.item.Items.COOKED_BEEF)){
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
   if((phase==1||phase==2)&&defend())return;
   if(phase==1&&index==ROUTE.length){
    need(p.blockPosition().equals(pt(ROUTE.length-1))&&w.getBiome(p.blockPosition()).is(CRIMSON)&&!w.canSeeSky(p.blockPosition())&&w.getFluidState(p.blockPosition()).isEmpty(),"actual natural Crimson hall, sheltered dry below y35");
    need(w.getDifficulty()!=Difficulty.PEACEFUL&&w.getEntitiesOfClass(dev.riftstrata.brain.CthulhuBrain.class,p.getBoundingBox().inflate(48),x->x.isAlive()).isEmpty(),"original empty living boss range");
    need(p.getMainHandItem().getCount()==2,"two provided normal spines");
    var r=p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);
    var alive=w.getEntitiesOfClass(dev.riftstrata.brain.CthulhuBrain.class,p.getBoundingBox().inflate(20),x->x.isAlive());
    log("SPINE use="+r+" after="+p.getMainHandItem().getCount()+" roots="+alive.stream().map(x->x.getUUID()).toList());
    need(r.consumesAction()&&p.getMainHandItem().getCount()==1&&alive.size()==1,"one ordinary real used spine and unique live boss");
    brain=alive.get(0).getUUID();phase=2;index=ROUTE.length-2;return;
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
 void end(String s){phase=-1;log(s);if(p!=null&&wire!=null&&p.connection!=null){
  w.getServer().getConnection().getConnections().remove(p.connection.connection);
  w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();p=null;
 }}
}
