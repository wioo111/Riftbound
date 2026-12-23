package privateqa.wild275;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

@Mod("riftwild275qa") public final class Wild275Observer {
 ServerLevel w; ServerPlayer p; EmbeddedChannel wire; int tick; BlockPos base; boolean active; int phase; Mob live; int liveAge; boolean sawWindup, sawRecovery, shieldReady; float liveBefore; String liveCase;
 public Wild275Observer(){if(Boolean.getBoolean("riftwild275qa")){var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::start);bus.addListener(this::tick);}}
 static void out(String s){System.out.println("WILD275_NATIVE "+s);}
 void start(ServerStartedEvent e){
  var s=e.getServer();if(!s.getWorldPath(LevelResource.ROOT).toString().contains("Synthetic"))throw new IllegalStateException("QA synthetic world only");
  w=s.overworld();w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,s);w.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,s);w.setDayTime(18000);
  p=new ServerPlayer(s,w,new GameProfile(UUID.fromString("6b458fee-ded2-4a59-80be-c3617df4e275"),"DrownerShoreObserver"));
  Connection c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();s.getPlayerList().placeNewPlayer(c,p);p.setGameMode(GameType.SURVIVAL);
  base=w.getSharedSpawnPos().atY(180);visit(base.offset(3,1,0));active=true;
 }
 void visit(BlockPos at){p.teleportTo(w,at.getX()+.5,at.getY(),at.getZ()+.5,Set.of(),90,0);p.setDeltaMovement(Vec3.ZERO);w.getChunkSource().move(p);}
 void drain(){wire.runPendingTasks();wire.runScheduledPendingTasks();for(int i=0;i<2048;i++){Object x=wire.readOutbound();if(x==null)break;if(x instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));else if(x instanceof ClientboundPlayerPositionPacket q)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(q.getId()));ReferenceCountUtil.release(x);}}
 void put(BlockPos p,Block b){w.setBlock(p,b.defaultBlockState(),3);}
 void arena(){for(int x=-4;x<=4;x++)for(int z=-4;z<=4;z++)for(int y=-2;y<=3;y++)put(base.offset(x,y,z),y<=0?Blocks.STONE:Blocks.AIR);}
 void water(BlockPos q,boolean deep){put(q.below(),deep?Blocks.WATER:Blocks.STONE);put(q.below(2),Blocks.STONE);put(q,Blocks.WATER);put(q.above(),Blocks.AIR);}
 @SuppressWarnings("unchecked")
 void runCase(int i) throws Exception{
   arena();BlockPos mpos=base.above();Direction[] dirs=java.util.stream.StreamSupport.stream(Direction.Plane.HORIZONTAL.spliterator(),false).toArray(Direction[]::new);
   BlockPos first=mpos.relative(dirs[0]),second=mpos.relative(dirs[1]);String name="";
   switch(i){
   case 0 -> {name="existing_below_shallow";water(first.below(),false);}
   case 1 -> {name="same_height_shallow";water(first,false);}
   case 2 -> {name="first_deep_second_shallow";water(first.below(),true);water(second.below(),false);}
   case 3 -> {name="deep_only";water(first.below(),true);}
   case 4 -> {name="bottom_of_two_deep_water";water(first,false);put(first.above(),Blocks.WATER);}
   case 5 -> {name="dry"; }
   case 6 -> {name="waterlogged_stair";water(first.below(),false);w.setBlock(first.below(),Blocks.OAK_STAIRS.defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED,true),3);}
   case 7 -> {name="low_solid_ceiling";water(first.below(),false);put(first,Blocks.STONE);}
   case 8 -> {name="unsupported_falling_water";water(first.below(),false);put(first.below(2),Blocks.AIR);}
   default -> throw new IllegalStateException();
   }
   var type=ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("riftstrata","drowner"));
   boolean qualifies=dev.riftstrata.world.wildlife.LongNightCreatures.qualifies("drowner",w,mpos,MobSpawnType.NATURAL);
   int registered=0;for(int n=0;n<16;n++)if(SpawnPlacements.checkSpawnRules((EntityType)type,w,MobSpawnType.NATURAL,mpos,net.minecraft.util.RandomSource.create(n)))registered++;
   Mob mob=(Mob)type.create(w);mob.setNoAi(true);mob.setPersistenceRequired();mob.moveTo(mpos.getX()+.5,mpos.getY(),mpos.getZ()+.5,0,0);
   w.addFreshEntity(mob);Direction pdir=dirs[2];BlockPos playerPos=mpos.relative(pdir,2);visit(playerPos);p.setHealth(20);p.invulnerableTime=0;p.hurtTime=0;p.setDeltaMovement(Vec3.ZERO);
   var method=mob.getClass().getDeclaredMethod("release",LivingEntity.class,Vec3.class);method.setAccessible(true);
   float before=p.getHealth();boolean sight=mob.hasLineOfSight(p);
   method.invoke(mob,p,p.position().subtract(mob.position()).normalize());
   float after=p.getHealth(); Vec3 delta=p.getDeltaMovement();
   out("DROWNER_SHORE_AB case="+name+" habitat="+qualifies+" registeredPredicatePassesOf16="+registered+" hp="+before+"->"+after+" push="+delta+" lineOfSight="+sight+" night="+w.isNight()+" actualRelease=true controlledGeometry=true NOT_NATURAL_SPAWN");
   mob.discard();
 }
 void beginLive(int i) {
   arena();BlockPos mp=base.above();Direction[] dirs=java.util.stream.StreamSupport.stream(Direction.Plane.HORIZONTAL.spliterator(),false).toArray(Direction[]::new);
   BlockPos first=mp.relative(dirs[0]),second=mp.relative(dirs[1]);
   liveCase=switch(i){case 0->"same_height_shallow";case 1->"first_deep_second_shallow";case 2->"deep_only";case 3->"shield_same_height";default->throw new IllegalStateException();};
   if(i==0||i==3)water(first,false);else {water(first.below(),true);if(i==1)water(second.below(),false);}
   var type=ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("riftstrata","drowner"));
   live=(Mob)type.create(w);live.setPersistenceRequired();live.moveTo(mp.getX()+.5,mp.getY(),mp.getZ()+.5,0,0);w.addFreshEntity(live);
   BlockPos playerPos=mp.relative(dirs[2],2);visit(playerPos);p.setHealth(20);p.invulnerableTime=0;p.hurtTime=0;p.setDeltaMovement(Vec3.ZERO);p.stopUsingItem();p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
   liveAge=0;sawWindup=false;sawRecovery=false;shieldReady=false;liveBefore=p.getHealth();
   out("DROWNER_SHORE_LIVE_BEGIN case="+liveCase+" mob="+live.blockPosition()+" targetPlayer="+p.blockPosition()+" actualEntity="+live.getUUID()+" noTargetAssignment=true noAIDisable=true");
 }
 int readField(String f) throws Exception{var field=live.getClass().getSuperclass().getDeclaredField(f);field.setAccessible(true);return field.getInt(live);}
 boolean tickLive() throws Exception{
   liveAge++;int wind=readField("windup"),recovery=readField("recovery");
   if(wind>0 && !sawWindup){sawWindup=true;out("DROWNER_SHORE_LIVE_WARNING case="+liveCase+" ticks="+wind+" pos="+live.blockPosition()+" target="+(live.getTarget()==p)+" hp="+p.getHealth());if(liveCase.startsWith("shield")){p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.SHIELD));p.startUsingItem(InteractionHand.MAIN_HAND);}}
   shieldReady|=p.isBlocking();sawRecovery|=recovery>0;
   if((sawWindup&&sawRecovery)||liveAge>=100){
      out("DROWNER_SHORE_LIVE_RESULT case="+liveCase+" warning="+sawWindup+" recovery="+sawRecovery+" hp="+liveBefore+"->"+p.getHealth()+" shieldActuallyBlocking="+shieldReady+" mob="+live.blockPosition()+" player="+p.blockPosition()+" actualTimedAI=true target="+(live.getTarget()==p));
      p.stopUsingItem();live.discard();live=null;return true;
   }
   return false;
 }
 void tick(TickEvent.LevelTickEvent e){
  if(!active||e.phase!=TickEvent.Phase.END||e.level!=w)return;
  try{tick++;drain();p.doTick();if(tick%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}
    if(live!=null){if(tickLive())phase++;return;}
    if(tick>=120&&w.isPositionEntityTicking(base)&&tick%20==0){
      if(phase<9){runCase(phase++);return;}
      if(phase<13&&live==null){beginLive(phase-9);return;}
      else if(phase>=13){active=false;w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();out("COMPLETE_FOR_STOP");}
    }
  }catch(Throwable t){t.printStackTrace();active=false;out("PROBE_ERROR "+t);out("COMPLETE_FOR_STOP");}
 }
}
