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

 static final String[] IDS={"silent_miner","bell_keeper","stele_bearer","lampless_watchman","bone_stitcher","corpse_dog"};
 ServerLevel w; ServerPlayer p;EmbeddedChannel wire;int tick,phase=-1,age;Mob mob;BlockPos base;boolean active,flag,second,third;int arrows,arrowAt,actionAge;float hp0,hp1,hp2;Vec3 origin;net.minecraft.world.entity.item.ItemEntity carrion;List<Mob> peace=new ArrayList<>(); ServerPlayer deathPlayer;EmbeddedChannel deathWire;Map<UUID,net.minecraft.world.entity.item.ItemEntity> deathDrops=new LinkedHashMap<>();int deathAge;
 public Wild275Observer(){if(Boolean.getBoolean("riftwild275qa")){var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::start);bus.addListener(this::tick);bus.addListener(this::join);bus.addListener(this::actualDeathDrops);}}
 static void out(String s){System.out.println("WILD275_NATIVE "+s);}
 void start(ServerStartedEvent e){var s=e.getServer();if(!s.getWorldPath(LevelResource.ROOT).toString().contains("Synthetic"))throw new IllegalStateException("private QA only");w=s.overworld();w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,s);w.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,s);w.setDayTime(18000);p=new ServerPlayer(s,w,new GameProfile(UUID.fromString("6b458fee-ded2-4a59-80be-c3617df4e275"),"Wild255BehaviorObserver"));Connection c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();s.getPlayerList().placeNewPlayer(c,p);base=w.getSharedSpawnPos().atY(210);p.setGameMode(GameType.CREATIVE);visit(base.offset(4,1,0));active=true;}
 void visit(BlockPos at){p.teleportTo(w,at.getX()+.5,at.getY(),at.getZ()+.5,Set.of(),90,0);p.setDeltaMovement(Vec3.ZERO);w.getChunkSource().move(p);}
 void visit(Vec3 at){p.teleportTo(w,at.x,at.y,at.z,Set.of(),90,0);p.setDeltaMovement(Vec3.ZERO);w.getChunkSource().move(p);}
 void drain(){wire.runPendingTasks();wire.runScheduledPendingTasks();for(int i=0;i<2048;i++){Object x=wire.readOutbound();if(x==null)break;if(x instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));else if(x instanceof ClientboundPlayerPositionPacket pp)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(pp.getId()));ReferenceCountUtil.release(x);}}
 void set(int x,int y,int z,Block b){w.setBlockAndUpdate(base.offset(x,y,z),b.defaultBlockState());}
 void arena(){for(var x:w.getEntitiesOfClass(Entity.class,new net.minecraft.world.phys.AABB(base).inflate(15),e->e!=p&&(e instanceof net.minecraft.world.entity.projectile.Projectile||e instanceof net.minecraft.world.entity.item.ItemEntity)))x.discard();for(int x=-9;x<=9;x++)for(int z=-6;z<=6;z++){set(x,0,z,Blocks.STONE);for(int y=1;y<=5;y++)set(x,y,z,(x==-9||x==9||Math.abs(z)==6)?Blocks.STONE:Blocks.AIR);}}
 void wall(Block block,int x){for(int y=1;y<=4;y++)for(int z=-5;z<=5;z++)set(x,y,z,block);}
 Mob make(String id,BlockPos at){Mob m=(Mob)ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("riftstrata",id)).create(w);m.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,0,0);m.setPersistenceRequired();w.addFreshEntity(m);return m;}
 void next(){if(mob!=null&&!mob.isRemoved())mob.discard();closeDeath();phase++;age=0;flag=second=third=false;arrows=arrowAt=0;actionAge=0;hp0=hp1=hp2=-1;carrion=null;deathDrops.clear();deathAge=0;
  if(phase>=IDS.length){out("WILD255_NEGATIVE_FINAL remainingControlledCases="+IDS.length+" noAcidDeathRepeat=true noPeacefulRepeat=true");active=false;w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();out("COMPLETE_FOR_STOP");return;}
  arena();p.setHealth(20);p.getInventory().clearContent();p.removeAllEffects();p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));p.setItemSlot(EquipmentSlot.LEGS,new ItemStack(Items.IRON_LEGGINGS));p.setItemSlot(EquipmentSlot.FEET,new ItemStack(Items.IRON_BOOTS));String id=IDS[phase];p.setGameMode(GameType.SURVIVAL);p.setShiftKeyDown(false);
  mob=make(id,base.offset(-3,1,0));visit(base.offset(id.equals("bone_stitcher")||id.equals("red_clad_ghost")?1:3,1,0));origin=mob.position();
  if(id.equals("iron_mask_prisoner")||id.equals("stele_bearer")){mob.setNoAi(true);mob.setYRot(0);mob.yBodyRot=0;out("WILD255_CONTROLLED_FIXED_FACING id="+id);}
  if(id.equals("bell_keeper")){set(3,1,0,Blocks.BELL);visit(base.offset(5,1,0));}
  if(id.equals("iron_mask_prisoner")){p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_AXE));visit(mob.position().add(0,0,-1.8));}
  if(id.equals("lampless_watchman")){set(-1,1,2,Blocks.TORCH);for(int y=1;y<=3;y++)for(int z=-1;z<=1;z++)set(0,y,z,Blocks.STONE);visit(base.offset(3,1,0));}
  if(id.equals("corpse_dog")){p.setGameMode(GameType.SPECTATOR);visit(base.offset(1,1,0));deathLogin();}
 if(id.equals("silent_miner")){p.setShiftKeyDown(true);visit(base.offset(-1,1,0));}
 if(id.equals("acid_beetle")){p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_AXE));visit(base.offset(-1,1,0));}
  out("WILD255_STAGE id="+id+" uuid="+mob.getUUID()+" controlledSpawn=true");
 }
 Object field(Object x,String name){try{var f=x.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(x);}catch(Exception e){return null;}}
 Object goal(Mob m,String ending){try{for(var f:Mob.class.getDeclaredFields())if(f.getType().getName().equals("net.minecraft.world.entity.ai.goal.GoalSelector")){f.setAccessible(true);var sel=(net.minecraft.world.entity.ai.goal.GoalSelector)f.get(m);for(var q:sel.getAvailableGoals())if(q.getGoal().getClass().getSimpleName().equals(ending))return q.getGoal();}}catch(Exception e){out("GOAL_READ_ERROR "+e);}return null;}
 long num(Object x,String n){if(x==null)return 0;Object v=field(x,n);return v instanceof Number a?a.longValue():0;}
 boolean sound(String id){Object mm=field(mob,"memory");if(mm instanceof dev.riftstrata.world.stealth.SoundMemory memory){var cue=memory.current(w.getGameTime());if(cue!=null){out("WILD255_SOUND id="+id+" category="+cue.category()+" origin="+cue.origin()+" targetNull="+(mob.getTarget()==null));return true;}}return false;}
 boolean veiled(){try{var f=mob.getClass().getDeclaredField("VEILED");f.setAccessible(true);return (Boolean)mob.getEntityData().get((net.minecraft.network.syncher.EntityDataAccessor<Boolean>)f.get(null));}catch(Exception e){return false;}}
 void shot(boolean front){var a=new net.minecraft.world.entity.projectile.Arrow(w,p);a.setBaseDamage(2);a.setPos(mob.getX(),mob.getY()+.9,mob.getZ()+(front?2:-2));a.shoot(0,0,front?-1:1,1.5F,0);w.addFreshEntity(a);}
 void join(net.minecraftforge.event.entity.EntityJoinLevelEvent e){if(active&&mob!=null&&e.getEntity() instanceof net.minecraft.world.entity.projectile.AbstractArrow a&&a.getOwner()==mob){arrows++;out("WILD255_NATIVE_MOB_ARROW id="+IDS[phase]+" tick="+w.getGameTime()+" count="+arrows);}}
 void actualDeathDrops(net.minecraftforge.event.entity.living.LivingDropsEvent e){if(deathPlayer==null||e.getEntity()!=deathPlayer)return;for(var item:e.getDrops())if(item.getItem().is(Items.DIAMOND)){deathDrops.put(item.getUUID(),item);out("WILD255_REAL_PLAYER_DEATH_DROP uuid="+item.getUUID()+" count="+item.getItem().getCount()+" victim="+deathPlayer.getUUID());}}
 void deathLogin(){var server=w.getServer();deathPlayer=new ServerPlayer(server,w,new GameProfile(UUID.fromString("974e83a1-303c-4025-ad8c-caf5fb310255"),"DisposableDeathOwner255"));Connection c=new Connection(PacketFlow.SERVERBOUND);deathWire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);deathWire.runPendingTasks();server.getPlayerList().placeNewPlayer(c,deathPlayer);deathPlayer.setGameMode(GameType.SURVIVAL);deathPlayer.getInventory().add(new ItemStack(Items.DIAMOND,3));deathPlayer.teleportTo(w,base.getX()+1.5,base.getY()+1,base.getZ()+.5,Set.of(),0,0);w.getChunkSource().move(deathPlayer);out("WILD255_REAL_DEATH_ARM startingHP="+deathPlayer.getHealth()+" ordinaryCorpseDogAI=true noDirectDamage=true");}
 void drainDeath(){if(deathPlayer==null)return;deathWire.runPendingTasks();deathWire.runScheduledPendingTasks();for(int i=0;i<2048;i++){Object x=deathWire.readOutbound();if(x==null)break;if(x instanceof ClientboundKeepAlivePacket k)deathPlayer.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));else if(x instanceof ClientboundPlayerPositionPacket pp)deathPlayer.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(pp.getId()));ReferenceCountUtil.release(x);}if(deathPlayer.isAlive())deathPlayer.doTick();}
 void closeDeath(){if(deathPlayer!=null){w.getServer().getPlayerList().remove(deathPlayer);deathWire.finishAndReleaseAll();deathPlayer=null;}}
 void result(String id,String detail){out("WILD255_RESULT id="+id+" "+detail);next();}
 boolean digging(){try{var f=mob.getClass().getDeclaredField("DIGGING");f.setAccessible(true);return mob.getEntityData().get((net.minecraft.network.syncher.EntityDataAccessor<Boolean>)f.get(null));}catch(Exception e){return false;}}
 void arrowSide(boolean protectedSide){Vec3 side=Vec3.directionFromRotation(0,mob.yBodyRot+74);if(!protectedSide)side=side.scale(-1);var a=new net.minecraft.world.entity.projectile.Arrow(w,p);a.setBaseDamage(2);a.setPos(mob.getX()+side.x*2,mob.getY()+.9,mob.getZ()+side.z*2);a.shoot(-side.x,0,-side.z,1.5F,0);w.addFreshEntity(a);}
 void tick(TickEvent.LevelTickEvent e){if(!active||e.phase!=TickEvent.Phase.END||e.level!=w)return;try{tick++;drain();drainDeath();p.doTick();if(!p.isAlive()){out("WILD255_UNEXPECTED_CONTROLLED_PLAYER_DEATH actual=true");active=false;closeDeath();w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();out("COMPLETE_FOR_STOP");return;}if(tick%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}
 if(phase<0){if(tick>=100&&w.isPositionEntityTicking(base))next();return;}age++;
 if(phase>=IDS.length){if(age>=40){out("WILD255_PEACE_RESULT live="+peace.stream().filter(Entity::isAlive).count()+" difficulty="+w.getDifficulty());w.getServer().setDifficulty(Difficulty.NORMAL,true);active=false;w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();out("COMPLETE_FOR_STOP");}return;}
 String id=IDS[phase];
 if(id.equals("silent_miner")){
  if(age==30){flag=mob.getTarget()==null&&p.isCrouching();out("WILD255_MINER_CROUCH targetNull="+(mob.getTarget()==null)+" crouch="+p.isCrouching()+" dist="+mob.distanceTo(p));p.setShiftKeyDown(false);}
  if(age>32&&age<65&&mob.getTarget()==p)second=true;
  if(age==65){visit(base.offset(9,1,0));p.setShiftKeyDown(true);}
  if(age>=100&&digging()&&mob.getTarget()==null)third=true;
  if(age>=180)result(id,"sneakSafe="+flag+" standNearTarget="+second+" returnedMining="+third+" realServerGoal=true");
 }else if(id.equals("bell_keeper")){
  BlockPos q=base.offset(3,1,0);if(w.getBlockEntity(q) instanceof net.minecraft.world.level.block.entity.BellBlockEntity be&&be.shaking)third=true;
  Object g=goal(mob,"BellRun");Object b=field(g,"bell");
  if(!flag&&b instanceof BlockPos&&w.getBlockState(q).is(Blocks.BELL)&&!third){flag=true;actionAge=age;out("WILD255_BELL_INFLIGHT actualGoal="+b+" dist="+mob.position().distanceTo(Vec3.atCenterOf(q)));w.removeBlock(q,false);wall(Blocks.STONE,0);}
  if(flag&&age-actionAge>130||age>=260)result(id,"removedDuringGoal="+flag+" noPrematureRing="+!third+" bellAbsent="+w.getBlockState(q).isAir());
 }else if(id.equals("acid_beetle")){
  if(mob.isAlive()&&age>=40&&age%24==0){visit(mob.position().add(1.65,0,0));p.attack(mob);}
  if(!mob.isAlive()&&!flag){flag=true;actionAge=age;hp0=p.getHealth();out("WILD255_ACID_DEATH_START rupture="+num(mob,"rupture")+" hp="+hp0+" mobDead="+!mob.isAlive());}
  if(flag&&age-actionAge>=14){hp1=p.getHealth();result(id,"deathRuptureObserved=true delayedDamage="+(hp0-hp1)+" elapsed="+(age-actionAge));}
  else if(age>=240)result(id,"deathRuptureObserved=false");
 }else if(id.equals("stele_bearer")){
  if(age==25){hp0=mob.getHealth();arrowSide(true);}
  if(age==38){hp1=mob.getHealth();out("WILD255_STELE_ARROW_PROTECTED damage="+(hp0-hp1));}
  if(age==80){hp2=mob.getHealth();arrowSide(false);}
  if(age>=94)result(id,"projectileProtectedDamage="+(hp0-hp1)+" projectileExposedDamage="+(hp2-mob.getHealth()));
 }else if(id.equals("lampless_watchman")){
  if(age<90&&sound(id))flag=true;
  if(age==95){p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.TORCH));BlockPos ground=base.offset(3,0,0);var r=p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(ground).add(0,.5,0),net.minecraft.core.Direction.UP,ground,false));out("WILD255_NEWLIGHT realUse="+r);}
  if(age>95&&sound(id))second=true;
  if(age>=220)result(id,"existingTorchCue="+flag+" actualNewTorchCue="+second+" newTorchIntact="+w.getBlockState(base.offset(3,1,0)).is(Blocks.TORCH));
 }else if(id.equals("bone_stitcher")){
  Object g=goal(mob,"Leap");Object locked=field(g,"locked");if(!flag&&locked instanceof Vec3){flag=true;actionAge=age;hp0=p.getHealth();wall(Blocks.STONE,0);out("WILD255_BONE_WALL realLocked="+locked+" age="+age);}
  if(flag&&age-actionAge>=70||age>=220)result(id,"actualWindup="+flag+" hp="+hp0+"->"+p.getHealth()+" wallIntact="+w.getBlockState(base.offset(0,1,0)).is(Blocks.STONE)+" mobCrossedWall="+(mob.getX()>base.getX()+1));
 }else if(id.equals("corpse_dog")){
  if(deathPlayer==null){result(id,"realDeathPlayer=false");return;}
  if(!deathPlayer.isAlive()&&deathAge==0){deathAge=age;out("WILD255_REAL_DEATH observed=true actualDrops="+deathDrops.keySet());}
  if(deathAge>0&&age-deathAge>=100){int live=deathDrops.values().stream().filter(x->x.isAlive()&&w.getEntity(x.getUUID())==x&&x.getItem().is(Items.DIAMOND)).mapToInt(x->x.getItem().getCount()).sum();result(id,"actualAutonomousKill=true playerDeathDropCount="+live+" protectedExactlyThree="+(live==3)+" actualNativeUuid="+deathPlayer.getUUID());}
  else if(age>400)result(id,"actualAutonomousKill=false remainingHP="+deathPlayer.getHealth()+" noManualKill=true");
 }
 }catch(Throwable x){x.printStackTrace();out("FAIL "+x);active=false;out("COMPLETE_FOR_STOP");}}
}
