package privateqa.natural61;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.*;
import net.minecraft.world.*;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.event.entity.living.LivingEvent.LivingJumpEvent;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;

@Mod("privatenatural61")
public final class NaturalSurvey {
 record Site(String id,int x,int z) {
  Vec3 goal(){return new Vec3(x*16+8.5,240,z*16+8.5);}
  Vec3 start(){return goal().add(-96,0,0);}
  boolean includes(int xx,int zz){return Math.abs(x-xx)<=1 && Math.abs(z-zz)<=1;}
 }
 final long seed=Long.getLong("privatenatural61.seed",Long.MIN_VALUE);
 final Site[] sites=seed==12001 ? new Site[]{new Site("yard",-220,-150)} : new Site[0];
 ServerLevel world; ServerPlayer player; Connection wire; EmbeddedChannel channel;
 volatile int index=0; int ticks,stuck; volatile boolean active,done; double distance;
 final java.util.Set<Long> fresh=java.util.concurrent.ConcurrentHashMap.newKeySet();
 public NaturalSurvey(){
  if (!Boolean.getBoolean("privatenatural61")) return;
  var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::boot);bus.addListener(this::tick);bus.addListener(this::loaded);bus.addListener(this::jumped);
 }
 static void log(String x){System.out.println("NATURAL61 "+x);}
 static void need(boolean x,String why){if(!x)throw new IllegalStateException(why);}
 int full(Site t){
  int n=0;
  for(int x=t.x-1;x<=t.x+1;x++)for(int z=t.z-1;z<=t.z+1;z++)
   if(world.getChunkSource().getChunkNow(x,z)!=null)n++;
  return n;
 }
 void boot(ServerStartedEvent e){
  world=e.getServer().overworld();
  try{
   var root=e.getServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
   var marker=root.getParent().resolve("private-natural61.sentinel");
   need(root.equals(root.toRealPath()) && root.getFileName().toString().equals("Natural61Private") &&
       root.getParent().getFileName().toString().matches("native-(12001|948123)-[a-z0-9]{1,16}") &&
       Files.isRegularFile(marker) && !Files.isSymbolicLink(marker) &&
       Files.readAllLines(marker).equals(List.of("NATURAL61_PRIVATE_PLAYER_GENERATION",root.toString(),Long.toString(seed))),
       "private disposable copy required");
   need(world.getSeed()==seed && sites.length>0 && world.players().isEmpty() && world.getForcedChunks().isEmpty(),"invalid initial world");
   log("ARM_READY seed="+seed+" sites="+sites.length+" existing_cold_start=true zero_force=true");
  }catch(Throwable t){done=true;log("HOLD "+t);log("READY_FOR_CLEAN_STOP");}
 }

 void loaded(net.minecraftforge.event.level.ChunkEvent.Load e){return;}

 static BlockPos pos(int x,int y,int z){return new BlockPos(x,y,z);}
 static final BlockPos LAMP=pos(-3523,123,-2389), LEVER=pos(-3523,124,-2388);
 static final int[][] A={{-3518,124,-2389},{-3519,124,-2389},{-3520,123,-2389},{-3521,124,-2389},{-3522,124,-2389},{-3523,124,-2389}};
 static final int[][] W={{-3524,124,-2389},{-3525,124,-2389},{-3526,124,-2389},{-3527,125,-2389},{-3528,125,-2389},{-3529,125,-2389},{-3530,124,-2389},{-3531,124,-2389},{-3532,123,-2389},{-3533,123,-2389},{-3534,122,-2389}};
 static final int[][] N={{-3530,124,-2390},{-3530,123,-2391},{-3530,123,-2392},{-3530,123,-2393},{-3530,123,-2394}};
 static final List<BlockPos> PATH=route();
 static List<BlockPos> route(){var p=new ArrayList<BlockPos>();for(int[] a:A)p.add(pos(a[0],a[1],a[2]));for(int[] a:W)p.add(pos(a[0],a[1],a[2]));for(int i=W.length-2;i>=6;i--)p.add(pos(W[i][0],W[i][1],W[i][2]));for(int[] a:N)p.add(pos(a[0],a[1],a[2]));for(int i=N.length-2;i>=0;i--)p.add(pos(N[i][0],N[i][1],N[i][2]));p.add(pos(W[6][0],W[6][1],W[6][2]));for(int i=5;i>=0;i--)p.add(pos(W[i][0],W[i][1],W[i][2]));for(int i=A.length-1;i>=0;i--)p.add(pos(A[i][0],A[i][1],A[i][2]));return List.copyOf(p);}
 boolean primed,switched,lit,west,north;int moveTick,jumps,switchTick;float lowestHP=20;
 void jumped(LivingJumpEvent e){if(active&&e.getEntity()==player){jumps++;log("YARD_NATIVE_JUMP idx="+index+" pos="+player.position());}}
 void begin(){var srv=world.getServer();need(world.players().isEmpty()&&world.getForcedChunks().isEmpty(),"private zero force");player=new ServerPlayer(srv,world,new GameProfile(UUID.fromString("19000000-0000-4000-8000-000000001919"),"Yard19QA"));wire=new Connection(PacketFlow.SERVERBOUND);channel=new EmbeddedChannel(wire);wire.setProtocol(ConnectionProtocol.PLAY);channel.runPendingTasks();srv.getPlayerList().placeNewPlayer(wire,player);srv.getConnection().getConnections().add(wire);need(player.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&player.getInventory().isEmpty(),"ordinary empty survivor");var v=Vec3.atBottomCenterOf(PATH.get(0));player.connection.teleport(v.x,v.y,v.z,0,0);active=true;index=ticks=moveTick=0;log("YARD_SURVIVAL_START uuid="+player.getUUID()+" singleInitial="+v+" nodes="+PATH.size());}
 boolean move(BlockPos b){Vec3 goal=Vec3.atBottomCenterOf(b),here=player.position(),d=goal.subtract(here);if(d.horizontalDistance()<.075&&Math.abs(d.y)<.13){player.move(MoverType.SELF,new Vec3(0,-.125,0));player.move(MoverType.SELF,new Vec3(0,-.03125,0));return player.position().distanceTo(goal)<.13&&player.onGround();}player.setShiftKeyDown(false);if(d.y>.2&&player.onGround()&&moveTick<50){player.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(here.x,here.y+.18,here.z,false));}else{double vy=Math.max(-.30,player.getDeltaMovement().y);if(d.y<-.15)vy=Math.min(vy,-.08);Vec3 h=new Vec3(d.x,0,d.z);if(h.length()>.13)h=h.normalize().scale(.13);player.move(MoverType.SELF,new Vec3(h.x,Math.abs(vy)>.001?vy:-.08,h.z));}return false;}
 void nativePlants(){BlockPos[] at={pos(-3533,121,-2393),pos(-3533,122,-2393),pos(-3533,121,-2392),pos(-3533,122,-2391),pos(-3529,123,-2393)};String[] ids={"tall_grass","tall_grass","azure_bluet","grass","dandelion"};for(int i=0;i<at.length;i++){var b=at[i];need(world.hasChunkAt(b),"actual plant chunk");var s=world.getBlockState(b);need(ForgeRegistries.BLOCKS.getKey(s.getBlock()).toString().equals("minecraft:"+ids[i])&&s.getCollisionShape(world,b).isEmpty()&&s.getFluidState().isEmpty(),"actual noncollision plant "+b+" "+s);log("YARD_PLANT_COLLISION_EMPTY "+b+" "+s);}}
 void switchOn(){need(world.getBlockState(LAMP).is(Blocks.REDSTONE_LAMP)&&!world.getBlockState(LAMP).getValue(RedstoneLampBlock.LIT)&&!world.hasNeighborSignal(LAMP)&&world.getBlockState(LEVER).is(Blocks.LEVER)&&!world.getBlockState(LEVER).getValue(LeverBlock.POWERED),"native lamp initially off");var eye=player.getEyePosition();var hit=world.clip(new ClipContext(eye,Vec3.atLowerCornerOf(LEVER).add(.5,.25,.5),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,player));if(hit.getType()!=HitResult.Type.BLOCK||!hit.getBlockPos().equals(LEVER))hit=world.clip(new ClipContext(eye,Vec3.atCenterOf(LEVER),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,player));need(hit.getType()==HitResult.Type.BLOCK&&hit.getBlockPos().equals(LEVER)&&eye.distanceToSqr(hit.getLocation())<20.25,"genuine lever target ray "+hit);var use=player.gameMode.useItemOn(player,world,player.getMainHandItem(),InteractionHand.MAIN_HAND,hit);need(use.consumesAction()&&world.getBlockState(LEVER).getValue(LeverBlock.POWERED),"actual lever use "+use);switched=true;switchTick=ticks;log("YARD_LEVER_NATIVE_USE "+use+" ray="+hit.getLocation());}
 void conditions(){need(world.getBlockState(LAMP).getValue(RedstoneLampBlock.LIT)&&world.hasNeighborSignal(LAMP)&&world.getBlockState(LEVER).getValue(LeverBlock.POWERED),"actual lit+neighbor signal");need(player.onGround()&&player.blockPosition().below().equals(LAMP)&&world.canSeeSky(LAMP.above())&&world.dimension()==net.minecraft.world.level.Level.OVERWORLD&&world.getDifficulty()!=net.minecraft.world.Difficulty.PEACEFUL,"actual grounded lamp/sky/overworld/difficulty");long old=world.getDayTime();if(Math.floorMod(old,24000L)<13000||Math.floorMod(old,24000L)>=23000){world.setDayTime(old-Math.floorMod(old,24000L)+14000);log("YARD_CONTROLLED_CLOCK old="+old+" new="+world.getDayTime());}long t=Math.floorMod(world.getDayTime(),24000L);need(t>=13000&&t<23000,"actual native night contract");player.setYRot(90F);player.setXRot(0F);var at=BlockPos.containing(player.position().add(player.getLookAngle().multiply(1,0,1).normalize().scale(7)).add(0,-2.1,0));need(at.getX()==-3530&&at.getZ()==-2389&&world.hasChunkAt(at)&&world.getWorldBorder().isWithinBounds(at)&&at.getY()>=world.getMinBuildHeight()+2,"actual outward spawn contract "+at);need(world.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,player.getBoundingBox().inflate(72),m->m.isAlive()&&new net.minecraft.resources.ResourceLocation("riftstrata","the_destroyer").equals(ForgeRegistries.ENTITY_TYPES.getKey(m.getType()))).isEmpty(),"no live nearby destroyer");lit=true;log("YARD_REAL_WORM_CONDITIONS controlledNight="+t+" lit=true neighbor=true sky=true grounded=true target="+at+" loaded=true border=true noNearby=true NO_SUMMON");}
 void remove(){
  if(!active)return;active=false;var server=world.getServer();
  server.getConnection().getConnections().remove(wire);server.getPlayerList().remove(player);channel.finishAndReleaseAll();
 }
 void drain(){
  channel.runPendingTasks();channel.runScheduledPendingTasks();
  for(int i=0;i<2048;i++){
   Object o=channel.readOutbound();if(o==null)break;
   if(o instanceof ClientboundPlayerPositionPacket p)player.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(p.getId()));
   if(o instanceof ClientboundKeepAlivePacket p)player.connection.handleKeepAlive(new ServerboundKeepAlivePacket(p.getId()));
   ReferenceCountUtil.release(o);
  }
 }


 void tick(TickEvent.LevelTickEvent e){if(done||world==null||e.phase!=TickEvent.Phase.END||e.level!=world)return;try{if(!active){begin();return;}drain();ticks++;lowestHP=Math.min(lowestHP,player.getHealth());need(ticks<3000&&moveTick<120&&player.isAlive()&&world.getForcedChunks().isEmpty()&&!player.isUnderWater()&&!player.getAbilities().flying,"bounded ordinary survival");if(ticks%20==0){player.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(player.getX(),player.getY(),player.getZ(),player.onGround()));world.getChunkSource().move(player);}if(ticks<60||!world.isPositionEntityTicking(player.blockPosition()))return;if(!primed){var c=world.getChunkSource().getChunkNow(-219,-150);if(c==null)return;var reg=world.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);var id=new net.minecraft.resources.ResourceLocation("riftstrata","ancient_waystation");need(c.getAllStarts().values().stream().anyMatch(s->s.isValid()&&id.equals(reg.getKey(s.getStructure()))&&s.getPieces().size()==7),"natural original root+optional piece");nativePlants();primed=true;}if(index==PATH.size()){need(lit&&west&&north&&player.position().distanceTo(Vec3.atBottomCenterOf(PATH.get(0)))<.13&&player.getInventory().isEmpty(),"all real route and return");log("PASS_YARD_SURVIVAL nodes="+index+" jumps="+jumps+" minHP="+lowestHP+" hp="+player.getHealth()+" pos="+player.position());remove();done=true;log("READY_FOR_CLEAN_STOP");return;}BlockPos b=PATH.get(index);moveTick++;if(!move(b))return;need(world.noCollision(player,player.getBoundingBox()),"actual native collision "+b);if(index==5){if(!switched){switchOn();return;}if(!lit){if(ticks-switchTick<2)return;need(ticks-switchTick<9,"lamp native timing");conditions();}}if(b.equals(pos(-3534,122,-2389)))west=true;if(b.equals(pos(-3530,123,-2394)))north=true;log("YARD_STEP index="+index+" target="+b+" pos="+player.position()+" hp="+player.getHealth());index++;moveTick=0;}catch(Throwable t){done=true;t.printStackTrace();remove();log("HOLD "+t);log("READY_FOR_CLEAN_STOP");}}
}
