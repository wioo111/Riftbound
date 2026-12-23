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

 static final String[] IDS={"bell_keeper","iron_mask_prisoner","acid_beetle","lampless_watchman","corpse_dog","red_clad_ghost"};
 ServerLevel w; ServerPlayer p;EmbeddedChannel wire;int tick,phase=-1,age;Mob mob;BlockPos base;boolean active,flag,second,third;int arrows,arrowAt,actionAge;float hp0,hp1,hp2;Vec3 origin;net.minecraft.world.entity.item.ItemEntity carrion;List<Mob> peace=new ArrayList<>();
 public Wild275Observer(){if(Boolean.getBoolean("riftwild275qa")){var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::start);bus.addListener(this::tick);bus.addListener(this::join);}}
 static void out(String s){System.out.println("WILD275_NATIVE "+s);}
 void start(ServerStartedEvent e){var s=e.getServer();if(!s.getWorldPath(LevelResource.ROOT).toString().contains("Synthetic"))throw new IllegalStateException("private QA only");w=s.overworld();w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,s);w.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,s);w.setDayTime(18000);p=new ServerPlayer(s,w,new GameProfile(UUID.fromString("6b458fee-ded2-4a59-80be-c3617df4e275"),"Wild255BehaviorObserver"));Connection c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();s.getPlayerList().placeNewPlayer(c,p);base=w.getSharedSpawnPos().atY(210);p.setGameMode(GameType.CREATIVE);visit(base.offset(4,1,0));active=true;}
 void visit(BlockPos at){p.teleportTo(w,at.getX()+.5,at.getY(),at.getZ()+.5,Set.of(),90,0);p.setDeltaMovement(Vec3.ZERO);w.getChunkSource().move(p);}
 void visit(Vec3 at){p.teleportTo(w,at.x,at.y,at.z,Set.of(),90,0);p.setDeltaMovement(Vec3.ZERO);w.getChunkSource().move(p);}
 void drain(){wire.runPendingTasks();wire.runScheduledPendingTasks();for(int i=0;i<2048;i++){Object x=wire.readOutbound();if(x==null)break;if(x instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));else if(x instanceof ClientboundPlayerPositionPacket pp)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(pp.getId()));ReferenceCountUtil.release(x);}}
 void set(int x,int y,int z,Block b){w.setBlockAndUpdate(base.offset(x,y,z),b.defaultBlockState());}
 void arena(){for(var x:w.getEntitiesOfClass(Entity.class,new net.minecraft.world.phys.AABB(base).inflate(15),e->e!=p&&(e instanceof net.minecraft.world.entity.projectile.Projectile||e instanceof net.minecraft.world.entity.item.ItemEntity)))x.discard();for(int x=-9;x<=9;x++)for(int z=-6;z<=6;z++){set(x,0,z,Blocks.STONE);for(int y=1;y<=5;y++)set(x,y,z,(x==-9||x==9||Math.abs(z)==6)?Blocks.STONE:Blocks.AIR);}}
 void wall(Block block,int x){for(int y=1;y<=4;y++)for(int z=-5;z<=5;z++)set(x,y,z,block);}
 Mob make(String id,BlockPos at){Mob m=(Mob)ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("riftstrata",id)).create(w);m.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,0,0);m.setPersistenceRequired();w.addFreshEntity(m);return m;}
 void next(){if(mob!=null&&!mob.isRemoved())mob.discard();phase++;age=0;flag=second=third=false;arrows=arrowAt=0;actionAge=0;hp0=hp1=hp2=-1;carrion=null;
  if(phase>=IDS.length){arena();for(int i=0;i<IDS.length;i++)peace.add(make(IDS[i],base.offset(i-5,1,0)));w.getServer().setDifficulty(Difficulty.PEACEFUL,true);out("WILD255_PEACE_START count="+peace.size());return;}
  arena();p.setHealth(20);p.getInventory().clearContent();p.removeAllEffects();String id=IDS[phase];p.setGameMode(Set.of("silent_miner","corpse_dog").contains(id)?GameType.CREATIVE:GameType.SURVIVAL);
  mob=make(id,base.offset(-3,1,0));visit(base.offset(id.equals("bone_stitcher")||id.equals("red_clad_ghost")?1:3,1,0));origin=mob.position();
  if(id.equals("iron_mask_prisoner")||id.equals("stele_bearer")){mob.setNoAi(true);mob.setYRot(0);mob.yBodyRot=0;out("WILD255_CONTROLLED_FIXED_FACING id="+id);}
  if(id.equals("bell_keeper")){set(2,1,0,Blocks.BELL);visit(base.offset(5,1,0));}
  if(id.equals("iron_mask_prisoner")){p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.IRON_AXE));visit(mob.position().add(0,0,-1.8));}
  if(id.equals("lampless_watchman")){for(int y=1;y<=3;y++)for(int z=-1;z<=1;z++)set(0,y,z,Blocks.STONE);visit(base.offset(3,1,0));}
  if(id.equals("corpse_dog")){BlockPos q=base.offset(-1,1,0);visit(base.offset(7,1,0));carrion=new net.minecraft.world.entity.item.ItemEntity(w,q.getX()+.5,q.getY(),q.getZ()+.5,new ItemStack(Items.ROTTEN_FLESH,3));w.addFreshEntity(carrion);}
  out("WILD255_STAGE id="+id+" uuid="+mob.getUUID()+" controlledSpawn=true");
 }
 Object field(Object x,String name){try{var f=x.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(x);}catch(Exception e){return null;}}
 Object goal(Mob m,String ending){try{for(var f:Mob.class.getDeclaredFields())if(f.getType().getName().equals("net.minecraft.world.entity.ai.goal.GoalSelector")){f.setAccessible(true);var sel=(net.minecraft.world.entity.ai.goal.GoalSelector)f.get(m);for(var q:sel.getAvailableGoals())if(q.getGoal().getClass().getSimpleName().equals(ending))return q.getGoal();}}catch(Exception e){out("GOAL_READ_ERROR "+e);}return null;}
 long num(Object x,String n){if(x==null)return 0;Object v=field(x,n);return v instanceof Number a?a.longValue():0;}
 boolean sound(String id){Object mm=field(mob,"memory");if(mm instanceof dev.riftstrata.world.stealth.SoundMemory memory){var cue=memory.current(w.getGameTime());if(cue!=null){out("WILD255_SOUND id="+id+" category="+cue.category()+" origin="+cue.origin()+" targetNull="+(mob.getTarget()==null));return true;}}return false;}
 boolean veiled(){try{var f=mob.getClass().getDeclaredField("VEILED");f.setAccessible(true);return (Boolean)mob.getEntityData().get((net.minecraft.network.syncher.EntityDataAccessor<Boolean>)f.get(null));}catch(Exception e){return false;}}
 void shot(boolean front){var a=new net.minecraft.world.entity.projectile.Arrow(w,p);a.setBaseDamage(2);a.setPos(mob.getX(),mob.getY()+.9,mob.getZ()+(front?2:-2));a.shoot(0,0,front?-1:1,1.5F,0);w.addFreshEntity(a);}
 void join(net.minecraftforge.event.entity.EntityJoinLevelEvent e){if(active&&mob!=null&&e.getEntity() instanceof net.minecraft.world.entity.projectile.AbstractArrow a&&a.getOwner()==mob){arrows++;out("WILD255_NATIVE_MOB_ARROW id="+IDS[phase]+" tick="+w.getGameTime()+" count="+arrows);}}
 void result(String id,String detail){out("WILD255_RESULT id="+id+" "+detail);next();}
 void tick(TickEvent.LevelTickEvent e){if(!active||e.phase!=TickEvent.Phase.END||e.level!=w)return;try{tick++;drain();p.doTick();if(p.getHealth()<5)p.setHealth(20);if(tick%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}
 if(phase<0){if(tick>=100&&w.isPositionEntityTicking(base))next();return;}age++;
 if(phase>=IDS.length){if(age>=40){out("WILD255_PEACE_RESULT live="+peace.stream().filter(Entity::isAlive).count()+" difficulty="+w.getDifficulty());w.getServer().setDifficulty(Difficulty.NORMAL,true);active=false;w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();out("COMPLETE_FOR_STOP");}return;}
 String id=IDS[phase];
 if(id.equals("silent_miner")){
  if(age==15||age==130){if(age==130)wall(Blocks.WHITE_WOOL,0);var snow=new net.minecraft.world.entity.projectile.Snowball(w,p);snow.setPos(base.getX()+2.5,base.getY()+2,base.getZ()+.5);snow.shoot(-1,0,0,1.1F,0);w.addFreshEntity(snow);}
  if(age>15&&age<100&&!flag)flag=sound(id);
  if(age>140&&age<200&&!second)second=sound(id);
  if(age>=240)result(id,"actualProjectileCue="+flag+" woolBlockedLateCue="+!second+" targetNull="+(mob.getTarget()==null)+" moved="+mob.position().distanceTo(origin));
 }else if(id.equals("bell_keeper")){
  BlockPos q=base.offset(2,1,0);if(w.getBlockEntity(q) instanceof net.minecraft.world.level.block.entity.BellBlockEntity be&&be.shaking&&!flag){flag=true;actionAge=age;out("WILD255_BELL actualShaking=true age="+age);}
  if(flag&&age-actionAge>50&&!second){second=true;wall(Blocks.STONE,0);w.removeBlock(q,false);}
  if(age>=300||second&&age-actionAge>130)result(id,"reachableBellRang="+flag+" removalAndWall="+second+" bellAbsent="+w.getBlockState(q).isAir());
 }else if(id.equals("iron_mask_prisoner")){
    if(age==45){hp0=mob.getHealth();p.attack(mob);hp1=mob.getHealth();out("WILD255_AXE_WINDOW actualDamage="+(hp0-hp1)+" guardUntil="+num(mob,"guardUntil")+" time="+w.getGameTime());}
    if(age==70){hp2=mob.getHealth();shot(true);}
    if(age==83)out("WILD255_AXE_EXPOSED before="+hp2+" after="+mob.getHealth()+" inWindow="+(num(mob,"guardUntil")>w.getGameTime()));
    if(age==115){hp2=mob.getHealth();shot(true);}
    if(age>=130)result(id,"expiredBefore="+hp2+" expiredAfter="+mob.getHealth()+" axeDamage="+(hp0-hp1));
 }else if(id.equals("stele_bearer")){
  if(age==10){Vec3 side=Vec3.directionFromRotation(0,74);visit(mob.position().add(side.scale(1.8)));hp0=mob.getHealth();p.attack(mob);hp1=mob.getHealth();}
  if(age==45){Vec3 side=Vec3.directionFromRotation(0,74);visit(mob.position().subtract(side.scale(1.8)));float before=mob.getHealth();p.attack(mob);hp2=before-mob.getHealth();result(id,"protectedDamage="+(hp0-hp1)+" exposedDamage="+hp2);}
 }else if(id.equals("lampless_watchman")){
   if(age==20){p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.TORCH));BlockPos q=base.offset(1,0,0);var hit=new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(q).add(0,.5,0),Direction.UP,q,false);var r=p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);out("WILD255_TORCH actualVanillaUse="+r);}
   if(age>20&&!flag)flag=sound(id);
   if(age>=150)result(id,"actualTorchCue="+flag+" torchIntact="+w.getBlockState(base.offset(1,1,0)).is(Blocks.TORCH)+" targetNull="+(mob.getTarget()==null));
 }else if(id.equals("corpse_dog")){
   Object g=goal(mob,"Carrion");if(g!=null&&field(g,"carrion")!=null&&!flag){flag=true;out("WILD255_DOG actualCarrionGoal="+field(g,"carrion")+" sniffUntil="+num(g,"sniffUntil"));}
   if(age>=260)result(id,"actualCarrionGoal="+flag+" distanceToCarrion="+mob.distanceToSqr(carrion)+" retained="+carrion.isAlive()+" stack="+carrion.getItem().getCount());
 }else if(id.equals("ash_feather_hunter")){
   Object g=goal(mob,"Crossbow");long fire=num(g,"fireAt");if(arrows>=1&&!flag){flag=true;actionAge=age;arrowAt=arrows;}
   if(flag&&!second&&fire>w.getGameTime()&&age-actionAge>=40){wall(Blocks.STONE,0);second=true;out("WILD255_HUNTER wallDuringTelegraph=true");}
   if(age>=220||second&&age-actionAge>90)result(id,"nativeArrows="+arrows+" firstShot="+flag+" wallDuringTelegraph="+second+" arrowCountAtFirst="+arrowAt);
 }else if(id.equals("acid_beetle")){
   Object g=goal(mob,"Spit");long spit=num(g,"spitAt");
   if(age<100&&p.getHealth()<20){flag=true;}
   if(age>5&&!second&&spit>w.getGameTime()){second=true;hp0=p.getHealth();wall(Blocks.STONE,0);actionAge=age;}
   if(second&&age-actionAge>35||age>=240)result(id,"wallOnSpit="+second+" hpAtWall="+hp0+" hpAfter="+p.getHealth()+" stoneIntact="+w.getBlockState(base.offset(0,1,0)).is(Blocks.STONE));
 }else if(id.equals("bone_stitcher")){
   Object g=goal(mob,"Leap");Object locked=g==null?null:field(g,"locked");
   if(!flag&&locked!=null){flag=true;hp0=p.getHealth();actionAge=age;p.move(net.minecraft.world.entity.MoverType.SELF,new Vec3(0,0,3));}
   if(flag&&age-actionAge>32||age>=200)result(id,"telegraph="+flag+" sideDodgeHP="+hp0+"->"+p.getHealth()+" mobMoved="+mob.position().distanceTo(origin));
 }else if(id.equals("red_clad_ghost")){
   if(!flag&&veiled()){flag=true;hp0=mob.getHealth();visit(mob.position().add(2,0,0));p.attack(mob);hp1=mob.getHealth();p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation("riftstrata","holy_salt_bottle"))));var r=p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);out("WILD255_GHOST saltUse="+r);actionAge=age;}
   if(flag&&!veiled()&&!second){second=true;out("WILD255_GHOST revealedAfterSaltTicks="+(age-actionAge)+" nextVeil="+num(mob,"nextVeil")+" now="+w.getGameTime());visit(mob.position().add(1.5,0,0));p.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);float before=mob.getHealth();p.attack(mob);hp2=before-mob.getHealth();}
   if(second||age>=200)result(id,"veiledAttack="+hp0+"->"+hp1+" visibleDamage="+hp2+" saltAction="+flag);
 }
 }catch(Throwable x){x.printStackTrace();out("FAIL "+x);active=false;out("COMPLETE_FOR_STOP");}}
}
