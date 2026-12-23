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
 record Point(String group,BlockPos pos){}
 record Route(String name,BlockPos anchor,Point[] points){}
 static final Route[] ROUTES={new Route("rain_northeast_swamp",new BlockPos(2108,75,-2948),new Point[]{new Point("old_one_step",new BlockPos(2058,63,-2948)),new Point("old_one_step",new BlockPos(2059,63,-2948)),new Point("old_one_step",new BlockPos(2060,63,-2947)),new Point("old_one_step",new BlockPos(2060,63,-2946)),new Point("old_one_step",new BlockPos(2061,63,-2945)),new Point("old_one_step",new BlockPos(2062,63,-2945)),new Point("old_one_step",new BlockPos(2063,63,-2947)),new Point("old_one_step",new BlockPos(2063,63,-2946)),new Point("old_one_step",new BlockPos(2057,63,-2930)),new Point("old_one_step",new BlockPos(2057,63,-2929)),new Point("new_two_step",new BlockPos(2058,63,-2947)),new Point("new_two_step",new BlockPos(2059,63,-2947)),new Point("new_two_step",new BlockPos(2059,63,-2946)),new Point("new_two_step",new BlockPos(2060,63,-2945)),new Point("new_two_step",new BlockPos(2058,63,-2943)),new Point("new_two_step",new BlockPos(2058,63,-2931)),new Point("new_two_step",new BlockPos(2059,63,-2943)),new Point("new_two_step",new BlockPos(2060,63,-2942)),new Point("new_two_step",new BlockPos(2061,63,-2944)),new Point("new_two_step",new BlockPos(2061,63,-2942)),new Point("new_two_step",new BlockPos(2062,63,-2943)),new Point("new_two_step",new BlockPos(2062,63,-2941)),new Point("new_two_step",new BlockPos(2062,63,-2937)),new Point("new_two_step",new BlockPos(2063,63,-2942)),new Point("new_two_step",new BlockPos(2051,63,-2926)),new Point("new_two_step",new BlockPos(2052,63,-2926)),new Point("new_two_step",new BlockPos(2057,63,-2922)),new Point("new_two_step",new BlockPos(2058,63,-2928)),new Point("new_two_step",new BlockPos(2058,63,-2922)),new Point("new_two_step",new BlockPos(2060,63,-2923))}),
new Route("clear_southwest_river",new BlockPos(-3216,64,1836),new Point[]{new Point("old_one_step",new BlockPos(-3270,63,1797)),new Point("old_one_step",new BlockPos(-3268,63,1793)),new Point("old_one_step",new BlockPos(-3266,63,1793)),new Point("old_one_step",new BlockPos(-3272,63,1812)),new Point("old_one_step",new BlockPos(-3272,63,1813)),new Point("old_one_step",new BlockPos(-3272,63,1814)),new Point("old_one_step",new BlockPos(-3259,63,1788)),new Point("old_one_step",new BlockPos(-3258,63,1788)),new Point("old_one_step",new BlockPos(-3257,63,1789)),new Point("old_one_step",new BlockPos(-3255,63,1790)),new Point("new_two_step",new BlockPos(-3270,63,1796)),new Point("new_two_step",new BlockPos(-3269,63,1797)),new Point("new_two_step",new BlockPos(-3268,63,1794)),new Point("new_two_step",new BlockPos(-3267,63,1793)),new Point("new_two_step",new BlockPos(-3266,63,1792)),new Point("new_two_step",new BlockPos(-3266,63,1794)),new Point("new_two_step",new BlockPos(-3259,63,1789)),new Point("new_two_step",new BlockPos(-3258,63,1789)),new Point("new_two_step",new BlockPos(-3258,63,1791)),new Point("new_two_step",new BlockPos(-3257,63,1790)),new Point("new_two_step",new BlockPos(-3256,63,1791)),new Point("new_two_step",new BlockPos(-3255,63,1791)),new Point("new_two_step",new BlockPos(-3250,63,1778)),new Point("new_two_step",new BlockPos(-3249,63,1777)),new Point("new_two_step",new BlockPos(-3249,63,1778)),new Point("new_two_step",new BlockPos(-3257,63,1792)),new Point("new_two_step",new BlockPos(-3255,63,1792)),new Point("new_two_step",new BlockPos(-3249,63,1820)),new Point("new_two_step",new BlockPos(-3251,63,1836)),new Point("new_two_step",new BlockPos(-3250,63,1835))}),
new Route("clear_northwest_swamp",new BlockPos(-2690,70,-3894),new Point[]{new Point("old_one_step",new BlockPos(-2683,63,-3863)),new Point("old_one_step",new BlockPos(-2681,63,-3867)),new Point("old_one_step",new BlockPos(-2680,63,-3865)),new Point("old_one_step",new BlockPos(-2677,63,-3868)),new Point("old_one_step",new BlockPos(-2677,63,-3866)),new Point("old_one_step",new BlockPos(-2677,63,-3865)),new Point("old_one_step",new BlockPos(-2676,63,-3860)),new Point("old_one_step",new BlockPos(-2675,63,-3861)),new Point("old_one_step",new BlockPos(-2674,63,-3867)),new Point("old_one_step",new BlockPos(-2674,63,-3866)),new Point("new_two_step",new BlockPos(-2690,63,-3859)),new Point("new_two_step",new BlockPos(-2682,63,-3863)),new Point("new_two_step",new BlockPos(-2680,63,-3867)),new Point("new_two_step",new BlockPos(-2679,63,-3865)),new Point("new_two_step",new BlockPos(-2679,63,-3859)),new Point("new_two_step",new BlockPos(-2679,63,-3858)),new Point("new_two_step",new BlockPos(-2678,63,-3868)),new Point("new_two_step",new BlockPos(-2678,63,-3866)),new Point("new_two_step",new BlockPos(-2678,63,-3865)),new Point("new_two_step",new BlockPos(-2677,63,-3860)),new Point("new_two_step",new BlockPos(-2676,63,-3859)),new Point("new_two_step",new BlockPos(-2675,63,-3860)),new Point("new_two_step",new BlockPos(-2674,63,-3861)),new Point("new_two_step",new BlockPos(-2686,63,-3851)),new Point("new_two_step",new BlockPos(-2686,63,-3848)),new Point("new_two_step",new BlockPos(-2685,63,-3851)),new Point("new_two_step",new BlockPos(-2685,63,-3850)),new Point("new_two_step",new BlockPos(-2685,63,-3849)),new Point("new_two_step",new BlockPos(-2685,63,-3847)),new Point("new_two_step",new BlockPos(-2684,63,-3854))}),
new Route("clear_far_east_beach",new BlockPos(3376,63,-504),new Point[]{new Point("old_one_step",new BlockPos(3352,63,-458)),new Point("old_one_step",new BlockPos(3352,63,-457)),new Point("old_one_step",new BlockPos(3352,63,-456)),new Point("old_one_step",new BlockPos(3352,63,-455)),new Point("old_one_step",new BlockPos(3353,63,-454)),new Point("old_one_step",new BlockPos(3353,63,-453)),new Point("old_one_step",new BlockPos(3354,63,-452)),new Point("old_one_step",new BlockPos(3354,63,-451)),new Point("old_one_step",new BlockPos(3354,63,-450)),new Point("old_one_step",new BlockPos(3355,63,-449)),new Point("new_two_step",new BlockPos(3353,63,-458)),new Point("new_two_step",new BlockPos(3353,63,-457)),new Point("new_two_step",new BlockPos(3353,63,-456)),new Point("new_two_step",new BlockPos(3353,63,-455)),new Point("new_two_step",new BlockPos(3354,63,-460)),new Point("new_two_step",new BlockPos(3354,63,-454)),new Point("new_two_step",new BlockPos(3354,63,-453)),new Point("new_two_step",new BlockPos(3355,63,-452)),new Point("new_two_step",new BlockPos(3355,63,-451)),new Point("new_two_step",new BlockPos(3355,63,-450)),new Point("new_two_step",new BlockPos(3356,63,-449)),new Point("new_two_step",new BlockPos(3356,63,-448)),new Point("new_two_step",new BlockPos(3356,63,-447)),new Point("new_two_step",new BlockPos(3357,63,-446)),new Point("new_two_step",new BlockPos(3357,63,-445)),new Point("new_two_step",new BlockPos(3357,63,-444)),new Point("new_two_step",new BlockPos(3357,63,-443)),new Point("new_two_step",new BlockPos(3357,63,-442)),new Point("new_two_step",new BlockPos(3357,63,-441)),new Point("new_two_step",new BlockPos(3357,63,-440))})};
 ServerLevel w; ServerPlayer p;EmbeddedChannel wire; int ticks,phase=-1,age,fixtureIndex;BlockPos base;boolean active;
 java.lang.reflect.Method strictLookup;
 public Wild275Observer(){if(Boolean.getBoolean("riftwild275qa")){var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::start);bus.addListener(this::tick);}}
 static void out(String s){System.out.println("WILD275_NATIVE "+s);}
 void start(ServerStartedEvent e){
  var s=e.getServer();if(!s.getWorldPath(LevelResource.ROOT).toString().contains("Synthetic"))throw new IllegalStateException("QA synthetic world only");
  w=s.overworld();w.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,s);w.setDayTime(18000);w.setWeatherParameters(15000,0,false,false);
  p=new ServerPlayer(s,w,new GameProfile(UUID.fromString("6b458fee-ded2-4a59-80be-c3617df4e275"),"DrownerTwoStepObserver"));
  Connection c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();s.getPlayerList().placeNewPlayer(c,p);p.setGameMode(GameType.SPECTATOR);
  try{strictLookup=Class.forName("dev.riftstrata.world.wildlife.LongNightHabitat").getDeclaredMethod("nearbyShallowWater",ServerLevel.class,BlockPos.class);strictLookup.setAccessible(true);}catch(Exception t){throw new IllegalStateException(t);}
  active=true;
 }
 void visit(BlockPos at){p.teleportTo(w,at.getX()+.5,at.getY(),at.getZ()+.5,Set.of(),90,0);p.setDeltaMovement(Vec3.ZERO);w.getChunkSource().move(p);}
 void drain(){wire.runPendingTasks();wire.runScheduledPendingTasks();for(int i=0;i<2048;i++){Object x=wire.readOutbound();if(x==null)break;if(x instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));else if(x instanceof ClientboundPlayerPositionPacket q)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(q.getId()));ReferenceCountUtil.release(x);}}
 boolean loaded(BlockPos q){return w.getChunkSource().getChunkNow(q.getX()>>4,q.getZ()>>4)!=null;}
 boolean vicinityLoaded(BlockPos at){for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++)if(!loaded(at.offset(x,0,z)))return false;return true;}
 String biome(BlockPos q){return w.getBiome(q).unwrapKey().map(k->k.location().getPath()).orElse("?");}
 @SuppressWarnings("unchecked")
 void check(String route,String group,BlockPos at) throws Exception{
  if(!vicinityLoaded(at)){out("TWO_STEP_HOLD_NOT_FULL route="+route+" group="+group+" pos="+at);return;}
  var type=ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("riftstrata","drowner"));
  boolean originalGround=net.minecraft.world.level.NaturalSpawner.isSpawnPositionOk(SpawnPlacements.Type.ON_GROUND,w,at,type);
  boolean actualHabitat=dev.riftstrata.world.wildlife.LongNightCreatures.qualifies("drowner",w,at,MobSpawnType.NATURAL);
  Object strict=strictLookup.invoke(null,w,at);
  int placement=0,vanilla=0;
  for(int i=0;i<16;i++){
   if(net.minecraft.world.entity.monster.Monster.checkMonsterSpawnRules((EntityType)type,w,MobSpawnType.NATURAL,at,net.minecraft.util.RandomSource.create(i)))vanilla++;
   if(SpawnPlacements.checkSpawnRules((EntityType)type,w,MobSpawnType.NATURAL,at,net.minecraft.util.RandomSource.create(i)))placement++;
  }
  var mob=type.create(w);boolean collision=false;
  if(mob!=null){mob.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,0,0);collision=w.noCollision(mob,mob.getBoundingBox());}
  int weight=w.getBiome(at).value().getMobSettings().getMobs(MobCategory.MONSTER).unwrap().stream().filter(x->x.type==type).mapToInt(x->x.getWeight().asInt()).sum();
  out("TWO_STEP_QUAL route="+route+" group="+group+" pos="+at+" biome="+biome(at)+" poolWeight="+weight+" originalGround="+originalGround+" actualHabitat="+actualHabitat+" strictAttackWater="+strict+" originalMonsterPass16="+vanilla+" registeredPass16="+placement+" collisionFree="+collision+" sky="+w.canSeeSky(at)+" light="+w.getBrightness(net.minecraft.world.level.LightLayer.SKY,at)+"/"+w.getBrightness(net.minecraft.world.level.LightLayer.BLOCK,at)+"/"+w.getMaxLocalRawBrightness(at)+" DIRECT_QUALIFICATION_NOT_NATURAL_SPAWN");
 }
 void nextRoute(){
  phase++;age=0;
  if(phase<ROUTES.length){p.setGameMode(GameType.SPECTATOR);visit(ROUTES[phase].anchor());out("TWO_STEP_NATURAL_TERRAIN_ROUTE "+ROUTES[phase].name()+" anchor="+ROUTES[phase].anchor());}
  else {base=w.getSharedSpawnPos().atY(180);p.setGameMode(GameType.SPECTATOR);visit(base.above());}
 }
 void put(BlockPos at,Block b){w.setBlock(at,b.defaultBlockState(),3);}
 void arena(){for(int x=-5;x<=5;x++)for(int z=-5;z<=5;z++)for(int y=-2;y<=3;y++)put(base.offset(x,y,z),y<=0?Blocks.STONE:Blocks.AIR);}
 void water(BlockPos at,boolean deep){put(at.below(),deep?Blocks.WATER:Blocks.STONE);put(at.below(2),Blocks.STONE);put(at,Blocks.WATER);put(at.above(),Blocks.AIR);}
 void fixture(int i) throws Exception{
  arena();BlockPos q=base.above();String name="";
  switch(i){
   case 0->{name="old_adjacent";water(q.offset(1,-1,0),false);}
   case 1->{name="straight_two_step";water(q.offset(2,-1,0),false);}
   case 2->{name="diagonal_two_step";water(q.offset(1,-1,1),false);}
   case 3->{name="blocked_middle_wall";water(q.offset(2,-1,0),false);put(q.offset(1,0,0),Blocks.STONE);}
   case 4->{name="unsupported_middle";water(q.offset(2,-1,0),false);put(q.offset(1,-1,0),Blocks.AIR);}
   case 5->{name="deep_target";water(q.offset(2,-1,0),true);}
   case 6->{name="three_step_too_far";water(q.offset(3,-1,0),false);}
   case 7->{name="waterlogged_stair";water(q.offset(2,-1,0),false);w.setBlock(q.offset(2,-1,0),Blocks.OAK_STAIRS.defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED,true),3);}
   case 8->{name="blocked_water_ceiling";water(q.offset(2,-1,0),false);put(q.offset(2,0,0),Blocks.STONE);}
   case 9->{name="dry_no_water";}
   default->throw new IllegalStateException();
  }
  check("controlled_geometry",name,q);
  if(i<2){
    p.setGameMode(GameType.SURVIVAL);visit(q.offset(0,0,2));p.setHealth(20);p.invulnerableTime=0;p.hurtTime=0;p.setDeltaMovement(Vec3.ZERO);
    var type=ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("riftstrata","drowner"));Mob mob=(Mob)type.create(w);mob.setNoAi(true);mob.setPersistenceRequired();mob.moveTo(q.getX()+.5,q.getY(),q.getZ()+.5,0,0);w.addFreshEntity(mob);
    var method=mob.getClass().getDeclaredMethod("release",LivingEntity.class,Vec3.class);method.setAccessible(true);
    float before=p.getHealth();method.invoke(mob,p,p.position().subtract(mob.position()).normalize());out("TWO_STEP_ATTACK_CONTROL case="+name+" actualRelease=true hp="+before+"->"+p.getHealth()+" controlled_geometry_not_natural");
    mob.discard();p.setGameMode(GameType.SPECTATOR);
  }
 }
 void tick(TickEvent.LevelTickEvent e){
  if(!active||e.phase!=TickEvent.Phase.END||e.level!=w)return;
  try{ticks++;drain();p.doTick();if(ticks%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}
    if(phase<0){if(ticks>=20)nextRoute();return;}age++;
    if(phase<ROUTES.length){
      Route r=ROUTES[phase];if(age<180)return;
      if(age<500 && java.util.Arrays.stream(r.points()).anyMatch(t->!vicinityLoaded(t.pos())))return;
      for(Point t:r.points())check(r.name(),t.group(),t.pos());
      nextRoute();return;
    }
    if(!loaded(base)||age<100||ticks%20!=0)return;
    if(fixtureIndex<10){fixture(fixtureIndex++);return;}
    active=false;w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();out("COMPLETE_FOR_STOP");
  }catch(Throwable t){t.printStackTrace();active=false;out("PROBE_ERROR "+t);out("COMPLETE_FOR_STOP");}
 }
}
