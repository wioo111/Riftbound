package privateqa.wild275;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** Private controlled Forge observations. Never declares natural spawn, graphical visibility, or human play. */
@Mod("riftwild275qa") public final class NightAvoidanceObserver {
 static final String[] CASES={"wendigo_wall","werewolf_wall","mimic_interrupt","shrieker_interrupt","coffin_axe","drowner_range","wraith_near","narrow_wendigo","narrow_werewolf","narrow_wraith","narrow_coffin_revenant","narrow_mimic","narrow_night_hag","narrow_drowner","narrow_shriek_wraith"};
 ServerLevel w; ServerPlayer p; Connection connection; EmbeddedChannel wire; BlockPos stand; Mob mob;
 List<Mob> extras=new ArrayList<>(); Set<UUID> own=new HashSet<>();
 int phase=-1,age,playerTicks,passes,playerDamage,actualDamageToMob,unplanned,stage,warning,prePlayerDamage,firstChargeAt=-1; 
 int clipBlockSamples,wallPositionSamples,retreatWaypoint,opaqueSamples,visibleNearSamples,narrowSamples;
 boolean active,spawned,action,hadActive,collision,stopped,frontalAxe,farInvisible,nearVisible,narrowNear,ordinaryTarget,escapeAttempt,seenClose,armedComparison;
 long started; float hp0,actorHP; Vec3 mobStart,actorStart; double maxMobDistance,minDistance,wallLimit,blockedStartHP;
 int priorActive, priorRecover, blockedDamageBefore;
 public NightAvoidanceObserver(){if(Boolean.getBoolean("riftwild275qa")){var b=MinecraftForge.EVENT_BUS;b.addListener(this::start);b.addListener(this::tick);b.addListener(this::playerTick);b.addListener(this::join);b.addListener(this::hurt);}}
 static void out(String s){System.out.println("WILD275_NATIVE NIGHT275_AVOIDANCE "+s);}
 int num(Object obj,String name){for(Class<?> c=obj.getClass();c!=null;c=c.getSuperclass())try{var f=c.getDeclaredField(name);f.setAccessible(true);return f.getInt(obj);}catch(NoSuchFieldException ignored){}catch(Exception e){throw new IllegalStateException(e);}return -1;}
 BlockPos at(int x,int y,int z){return stand.offset(x,y,z);}
 Vec3 point(int x,int y,int z){return Vec3.atBottomCenterOf(at(x,y,z));}
 String test(){return CASES[phase];}
 boolean narrow(){return test().startsWith("narrow_");}
 void place(BlockPos a,Block b){w.setBlockAndUpdate(a,b.defaultBlockState());}
 void wall(int x,int z){for(int y=0;y<3;y++)place(at(x,y,z),Blocks.STONE);}
 void arena(){
   // This entire artificial sky-pad exists only in a copied private Synthetic world.
   for(int x=-10;x<=10;x++)for(int z=-10;z<=10;z++){place(at(x,-1,z),Blocks.STONE);for(int y=0;y<=4;y++)place(at(x,y,z),(x==-10||x==10||z==-10||z==10)&&y<3?Blocks.STONE:Blocks.AIR);}
   if(narrow()){for(int x=-8;x<=8;x++){wall(x,-1);if(x!=7)wall(x,1);}
     // One-block-wide corridor, then an open corner to a parallel retreat lane. Real opaque divider stays intact.
   }else if(test().equals("wendigo_wall")||test().equals("werewolf_wall")){
     int x=test().equals("wendigo_wall")?7:4;for(int z=-2;z<=2;z++)wall(x,z);wallLimit=at(x,0,0).getX();
   }else if(test().equals("drowner_range")){place(at(0,-2,1),Blocks.STONE);place(at(0,-1,1),Blocks.WATER);}
 }
 void start(ServerStartedEvent e){var s=e.getServer();if(!s.getWorldPath(LevelResource.ROOT).toString().contains("Synthetic"))throw new IllegalStateException("private QA only");w=s.overworld();s.setDifficulty(Difficulty.NORMAL,true);w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,s);w.getGameRules().getRule(GameRules.RULE_NATURAL_REGENERATION).set(false,s);stand=w.getSharedSpawnPos().atY(181);active=true;next();}
 void playerTick(TickEvent.PlayerTickEvent e){if(active&&p!=null&&e.player==p&&e.phase==TickEvent.Phase.END)playerTicks++;}
 void close(){if(mob!=null&&!mob.isRemoved())mob.discard();for(Mob m:extras)if(!m.isRemoved())m.discard();extras.clear();if(p!=null){w.getServer().getPlayerList().remove(p);w.getServer().getConnection().getConnections().remove(connection);wire.finishAndReleaseAll();p=null;}}
 void next(){
   close();phase++;if(phase>=CASES.length){out("SUMMARY pass="+passes+" total="+CASES.length+" controlledNativeOnly=true");active=false;System.out.println("WILD275_NATIVE COMPLETE_FOR_STOP");return;}
   arena();var s=w.getServer();UUID id=UUID.nameUUIDFromBytes(("night275-avoidance-"+test()).getBytes(java.nio.charset.StandardCharsets.UTF_8));p=new ServerPlayer(s,w,new GameProfile(id,"Night275Avoidance"+phase));connection=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(connection);connection.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();s.getPlayerList().placeNewPlayer(connection,p);s.getConnection().getConnections().add(connection);p.setGameMode(GameType.SURVIVAL);p.getInventory().clearContent();
   p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(test().equals("coffin_axe")?Items.IRON_AXE:Items.IRON_SWORD));
   p.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));p.setItemSlot(EquipmentSlot.CHEST,new ItemStack(Items.IRON_CHESTPLATE));p.setItemSlot(EquipmentSlot.LEGS,new ItemStack(Items.IRON_LEGGINGS));p.setItemSlot(EquipmentSlot.FEET,new ItemStack(Items.IRON_BOOTS));
   Vec3 a=point(narrow()?6:switch(test()){case "wendigo_wall"->5;case "werewolf_wall"->3;case "wraith_near"->8;default->2;},0,0);
   p.teleportTo(w,a.x,a.y,a.z,Set.of(),90,0);w.getChunkSource().move(p);actorStart=a;
   age=playerTicks=playerDamage=actualDamageToMob=unplanned=stage=warning=prePlayerDamage=clipBlockSamples=wallPositionSamples=retreatWaypoint=opaqueSamples=visibleNearSamples=narrowSamples=priorActive=priorRecover=0;firstChargeAt=-1;
   spawned=action=hadActive=collision=stopped=frontalAxe=farInvisible=nearVisible=narrowNear=ordinaryTarget=escapeAttempt=seenClose=armedComparison=false;own.clear();mob=null;minDistance=Double.POSITIVE_INFINITY;maxMobDistance=0;hp0=actorHP=p.getHealth();
   out("CASE_START name="+test()+" actor="+p.getUUID()+" initial="+a+" privateSkyArena=true controlledSummon=true noMidcaseTeleport=true");
 }
 Mob make(String name,int x,int z){var t=ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("riftstrata",name));if(t==null)throw new IllegalStateException("missing id "+name);Mob m=(Mob)t.create(w);Vec3 spot=point(x,0,z);m.moveTo(spot.x,spot.y,spot.z,-90,0);m.yBodyRot=-90;m.setPersistenceRequired();own.add(m.getUUID());if(!w.addFreshEntity(m))throw new IllegalStateException("controlled spawn rejected "+name);return m;}
 void join(EntityJoinLevelEvent e){if(active&&spawned&&e.getLevel()==w&&e.getEntity() instanceof Mob m&&!own.contains(m.getUUID())&&!e.loadedFromDisk()){unplanned++;out("UNPLANNED_NEW_MOB "+m.getUUID());}}
 void hurt(LivingDamageEvent e){if(!active||!spawned||mob==null||e.isCanceled()||e.getAmount()<=0)return;if(e.getEntity()==p&&e.getSource().getEntity()==mob){playerDamage++;out("ACTUAL_PLAYER_DAMAGE case="+test()+" amount="+e.getAmount()+" before="+p.getHealth()+" source="+mob.getUUID()+" LOS="+mob.hasLineOfSight(p));}if(e.getEntity()==mob&&e.getSource().getEntity()==p){actualDamageToMob++;out("ACTUAL_NATIVE_WEAPON_HIT case="+test()+" amount="+e.getAmount()+" before="+mob.getHealth()+" weapon="+p.getMainHandItem()+" recovery="+num(mob,"recovery"));}}
 void drain(){wire.runPendingTasks();wire.runScheduledPendingTasks();for(int i=0;i<2048;i++){Object packet=wire.readOutbound();if(packet==null)break;if(packet instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));else if(packet instanceof ClientboundPlayerPositionPacket a)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(a.getId()));ReferenceCountUtil.release(packet);}}
 void spawn(){
   String s=test();String id=narrow()?s.substring(7):switch(s){case "wendigo_wall"->"wendigo";case "werewolf_wall"->"werewolf";case "mimic_interrupt"->"mimic";case "shrieker_interrupt"->"shriek_wraith";case "coffin_axe"->"coffin_revenant";case "drowner_range"->"drowner";default->"wraith";};
   mob=make(id,narrow()?-5:0,0);mobStart=mob.position();
   if(s.equals("shrieker_interrupt")){extras.add(make("silent_miner",-5,0));extras.add(make("silent_miner",-5,3));extras.add(make("silent_miner",-5,-3));}
   hp0=mob.getHealth();actorHP=p.getHealth();spawned=true;started=w.getGameTime();out("REAL_CONTROLLED_SUMMON id="+id+" uuid="+mob.getUUID()+" mobStart="+mobStart+" boundingBox="+mob.getBoundingBox()+" noForcedTarget=true");
   if(s.equals("coffin_axe")){
     Vec3 relative=p.position().subtract(mob.position()).multiply(1,0,1).normalize();
     frontalAxe=Vec3.directionFromRotation(0,mob.yBodyRot).dot(relative)>.45&&num(mob,"windup")==0;
     p.attack(mob);action=true;out("ACTUAL_FRONTAL_AXE initialHp="+hp0+" after="+mob.getHealth()+" facingVerified="+frontalAxe+" recovery="+num(mob,"recovery")+" weapon="+p.getMainHandItem());
   }
 }
 boolean go(Vec3 goal,double speed){
   Vec3 diff=goal.subtract(p.position());if(diff.horizontalDistance()<.12&&Math.abs(diff.y)<.24)return true;
   Vec3 before=p.position();p.move(MoverType.SELF,new Vec3(0,-.08,0));diff=goal.subtract(p.position());Vec3 h=new Vec3(diff.x,0,diff.z);if(h.lengthSqr()>1e-5)p.move(MoverType.SELF,h.normalize().scale(Math.min(speed,h.length())));
   if(before.distanceTo(p.position())>0.001&&age%10==0)out("REAL_PLAYER_MOVE case="+test()+" before="+before+" after="+p.position()+" goal="+goal);
   return false;
 }
 boolean blockFree(){return !w.getBlockCollisions(mob,mob.getBoundingBox()).iterator().hasNext();}
 int targetedExtras(){return (int)extras.stream().filter(m->m.getTarget()==p).count();}
 void finish(boolean pass,String detail){out("CASE_RESULT name="+test()+" status="+(pass?"PASS":"HOLD")+" realControlledOnly=true detail="+detail+" playerTicks="+playerTicks+" hp="+p.getHealth()+" mob="+(mob==null?"none":mob.getUUID())+" mobTarget="+(mob!=null&&mob.getTarget()==p)+" actualPlayerDamage="+playerDamage+" actualWeaponDamage="+actualDamageToMob);if(pass)passes++;next();}
 void charger(long t){
   int wind=num(mob,"windup"),recover=num(mob,"recovery"),charging=num(mob,"active");
   if(wind>0&&warning==0){warning=wind;out("REAL_CHARGE_WINDUP ticks="+wind+" actualTarget="+(mob.getTarget()==p)+" position="+mob.position());}
   if(warning>0&&!stopped)go(point(test().equals("wendigo_wall")?5:3,0,5),.29);
   if(charging>0){hadActive=true;if(firstChargeAt<0)firstChargeAt=(int)t;}
   if(hadActive){if(mob.horizontalCollision){collision=true;wallPositionSamples++;}if(mob.getBoundingBox().maxX>wallLimit+.005)clipBlockSamples++;}
   if(hadActive&&priorActive>0&&charging==0&&recover>0){stopped=true;out("ACTUAL_CHARGE_STOP activeBefore="+priorActive+" activeNow="+charging+" recover="+recover+" horizontalCollisionObserved="+collision+" playerDamage="+playerDamage+" wall="+wallLimit+" bbox="+mob.getBoundingBox()+" motion="+mob.getDeltaMovement()+" realEvade="+p.position());}
   priorActive=charging;priorRecover=recover;
   if(stopped&&recover>0&&!action){
     // Approach along the open charge side, never go through the wall.
     if(p.distanceTo(mob)>2.65)go(new Vec3(Math.min(wallLimit-0.65,mob.getX()),p.getY(),mob.getZ()+1.6),.32);
     else{float old=mob.getHealth();p.attack(mob);action=true;out("ACTUAL_RECOVERY_COUNTER_ATTACK before="+old+" after="+mob.getHealth()+" recovery="+recover+" range="+p.distanceTo(mob));}
   }
   if(action){finish(warning>0&&ordinaryTarget&&hadActive&&stopped&&collision&&clipBlockSamples==0&&playerDamage==0&&actualDamageToMob>0&&mob.getHealth()<hp0,"warning="+warning+" active="+hadActive+" collision="+collision+" blockedWallSamples="+wallPositionSamples+" wallCrossAttempts="+clipBlockSamples+" actualEvadeNoDamage="+(playerDamage==0)+" realCounter="+(actualDamageToMob>0));}
 }
 void interrupted(long t){
   int wind=num(mob,"windup"),recover=num(mob,"recovery");
   if(wind>0&&!action&&p.distanceTo(mob)<=2.9){warning=wind;prePlayerDamage=playerDamage;int before=targetedExtras();p.attack(mob);action=true;out("REAL_WINDUP_INTERRUPT beforeWind="+wind+" afterWind="+num(mob,"windup")+" afterRecovery="+num(mob,"recovery")+" extraPriorTargets="+before+" nativeWeapon="+p.getMainHandItem());stage=(int)t;}
   if(action&&t-stage>=15){finish(warning>0&&ordinaryTarget&&actualDamageToMob>0&&mob.getHealth()<hp0&&num(mob,"windup")==0&&recover>0&&playerDamage==prePlayerDamage&&targetedExtras()==0&&unplanned==0,"beforeWind="+warning+" actualCounterDamage="+actualDamageToMob+" recovery="+recover+" noReleaseDamage="+(playerDamage==prePlayerDamage)+" recruited="+targetedExtras()+" newMobs="+unplanned);}
 }
 void drowner(long t){int wind=num(mob,"windup"),recover=num(mob,"recovery");
   if(wind>0&&warning==0){warning=wind;prePlayerDamage=playerDamage;out("DROWNER_REAL_WARNING wind="+wind+" range="+p.distanceTo(mob));}
   if(warning>0&&p.distanceTo(mob)<3.2)go(point(4,0,0),.23);
   if(warning>0&&p.distanceTo(mob)>=3.1)seenClose=true;
   if(warning>0&&wind==0&&recover>0){finish(ordinaryTarget&&seenClose&&p.distanceTo(mob)>2.8&&playerDamage==prePlayerDamage&&p.getHealth()==actorHP,"realWarning="+warning+" withdrewRange="+p.distanceTo(mob)+" nativeRecovery="+recover+" noDragDamage="+(playerDamage==prePlayerDamage)+" actualMovement="+p.position().distanceTo(actorStart));}
 }
 void wraith(long t){double d=p.distanceTo(mob);
   if(ordinaryTarget&&d*d>20&&mob.isInvisible()){farInvisible=true;out("WRAITH_REAL_FAR_INVISIBLE distance="+d+" uuid="+mob.getUUID());}
   if(farInvisible&&d>2.7)go(mob.position(),.22);
   if(d<=2.8&&!mob.isInvisible()){nearVisible=true;visibleNearSamples++;out("WRAITH_REAL_NEAR_VISIBLE distance="+d+" preparing="+(num(mob,"windup")>0));}
   if(farInvisible&&nearVisible&&visibleNearSamples>=2)finish(ordinaryTarget,"farInvisible=true nearVisible=true actualCloseRange="+d+" noForcedVisibility=true");
 }
 void corridor(long t){
   AABB box=mob.getBoundingBox();boolean blocksFree=blockFree();if(!blocksFree)clipBlockSamples++;
   if(stage==0){
     narrowSamples++;double z0=at(0,0,0).getZ();
     if(box.minZ<z0-.015||box.maxZ>z0+1.015)wallPositionSamples++;
     // Leave the hostile autonomous pathfinding active before approaching.
     if(t>=30&&p.distanceTo(mob)>1.45)go(new Vec3(mob.getX()+.9,p.getY(),point(0,0,0).z),.22);
     if(p.distanceTo(mob)<=1.8&&!mob.isInvisible()&&blocksFree){narrowNear=true;visibleNearSamples++;}
     if(narrowNear&&visibleNearSamples>=2){stage=1;retreatWaypoint=0;out("NARROW_REAL_NEAR bbox="+box+" registryWidth="+mob.getBbWidth()+" registryHeight="+mob.getBbHeight()+" actualPlayerRange="+p.distanceTo(mob)+" LOS="+mob.hasLineOfSight(p)+" mobPath="+maxMobDistance+" invisible="+mob.isInvisible()+" nativeNarrowSamples="+narrowSamples);}
   }else if(stage==1){
     Vec3[] path={point(7,0,0),point(7,0,3),point(4,0,3)};if(go(path[retreatWaypoint],.30)){if(++retreatWaypoint==path.length){stage=2;escapeAttempt=true;opaqueSamples=0;blockedStartHP=p.getHealth();blockedDamageBefore=playerDamage;out("REAL_RETREAT_CORNER pos="+p.position()+" mob="+mob.position()+" vanillaLOS="+mob.hasLineOfSight(p)+" damageBefore="+blockedDamageBefore);}}
   }else{
     if(!mob.hasLineOfSight(p)){opaqueSamples++;if(opaqueSamples>=4){
       finish(ordinaryTarget&&narrowNear&&maxMobDistance>.1&&clipBlockSamples==0&&wallPositionSamples==0&&playerDamage==blockedDamageBefore&&p.getHealth()==blockedStartHP,"narrowPath="+maxMobDistance+" nearVisible="+visibleNearSamples+" mobWidth="+mob.getBbWidth()+" mobHeight="+mob.getBbHeight()+" blockOverlapSamples="+clipBlockSamples+" wallExtentViolations="+wallPositionSamples+" actualRetreat="+escapeAttempt+" opaqueLOSfalseTicks="+opaqueSamples+" noOpaqueDamage="+(playerDamage==blockedDamageBefore));return;}
     }else{opaqueSamples=0;blockedStartHP=p.getHealth();blockedDamageBefore=playerDamage;}
   }
 }
 void tick(TickEvent.ServerTickEvent event){if(!active||event.phase!=TickEvent.Phase.END)return;try{
   age++;drain();if(age%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}
   if(!spawned){if(age<100||playerTicks<80||!w.isPositionEntityTicking(p.blockPosition()))return;spawn();return;}
   long t=w.getGameTime()-started;if(!p.isAlive()){finish(false,"actual ordinary player died");return;}if(!mob.isAlive()){finish(false,"controlled mob died before evidence closure");return;}
   ordinaryTarget|=mob.getTarget()==p;maxMobDistance=Math.max(maxMobDistance,mob.position().distanceTo(mobStart));minDistance=Math.min(minDistance,p.distanceTo(mob));
   if(t%20==0)out("OBSERVE case="+test()+" elapsed="+t+" player="+p.position()+" mob="+mob.position()+" bbox="+mob.getBoundingBox()+" LOS="+mob.hasLineOfSight(p)+" target="+(mob.getTarget()==p)+" distance="+p.distanceTo(mob)+" wind="+num(mob,"windup")+" recovery="+num(mob,"recovery")+" active="+num(mob,"active")+" horizontalCollision="+mob.horizontalCollision);
   if(narrow())corridor(t);else switch(test()){
      case "wendigo_wall","werewolf_wall"->charger(t);
      case "mimic_interrupt","shrieker_interrupt"->interrupted(t);
      case "coffin_axe"->{if(action)finish(frontalAxe&&actualDamageToMob>0&&mob.getHealth()<hp0&&num(mob,"recovery")>0,"actualFrontalAxe="+frontalAxe+" mobHp="+hp0+"->"+mob.getHealth()+" recovery="+num(mob,"recovery"));}
      case "drowner_range"->drowner(t);
      case "wraith_near"->wraith(t);
   }
   if(spawned&&w.getGameTime()-started>=240)finish(false,"bounded native case no complete result stage="+stage+" warning="+warning+" actualTarget="+ordinaryTarget+" clipBlocked="+clipBlockSamples+" wallExtent="+wallPositionSamples+" near="+narrowNear+" routeEscape="+escapeAttempt+" opaqueSamples="+opaqueSamples+" mobMovement="+maxMobDistance+" closest="+minDistance);
 }catch(Throwable x){x.printStackTrace();if(active)finish(false,"exception "+x);}}
}
