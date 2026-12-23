package privateqa.wild275;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.*;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** One real connected survival actor; no direct damage, target or health intervention. */
@Mod("riftwild275qa") public final class CorpseDogObserver {
 static final UUID WHO=UUID.fromString("974e83a1-303c-4025-ad8c-caf5fb310256");
 ServerLevel w; ServerPlayer p; EmbeddedChannel wire; Mob dog; BlockPos stand; long startTime,spawnTime,deathTime,lastTime=-1;
 int ticks,playerTicks,hits,deathEvents; boolean active,seenTarget,seenCarrion,exactDogDeath,control; double dogMaxTravel,controlMaxTravel; int dogHits; Vec3 initialMobPos;
 final Map<UUID,ItemStack> drops=new HashMap<>(); final Set<UUID> joinedDrop=new HashSet<>();
 public CorpseDogObserver(){if(Boolean.getBoolean("riftwild275qa")){var b=MinecraftForge.EVENT_BUS;b.addListener(this::start);b.addListener(this::tick);b.addListener(this::realTick);b.addListener(this::hurt);b.addListener(this::dead);b.addListener(this::drop);b.addListener(this::join);}}
 static void out(String s){System.out.println("WILD275_NATIVE DOG255 "+s);}
 void start(ServerStartedEvent e){var s=e.getServer();if(!s.getWorldPath(LevelResource.ROOT).toString().contains("Synthetic"))throw new IllegalStateException("private QA world only");w=s.overworld();s.setDifficulty(Difficulty.NORMAL,true);w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,s);w.getGameRules().getRule(GameRules.RULE_NATURAL_REGENERATION).set(false,s);w.getGameRules().getRule(GameRules.RULE_KEEPINVENTORY).set(false,s);
  p=new ServerPlayer(s,w,new GameProfile(WHO,"CorpseDogNative255"));Connection c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();s.getPlayerList().placeNewPlayer(c,p);s.getConnection().getConnections().add(c);p.setGameMode(GameType.SURVIVAL);p.getInventory().clearContent();p.getInventory().add(new ItemStack(Items.DIAMOND,3));p.getInventory().add(new ItemStack(Items.ROTTEN_FLESH,3));stand=w.getSharedSpawnPos().atY(181);startTime=w.getGameTime();active=true;out("START realConnectedPlayer="+p.getUUID()+" difficulty="+w.getDifficulty()+" hp="+p.getHealth()+" controlledNoNaturalSpawnsOrRegen=true keepInventory=false noDirectDamageTargetOrHealthWrites=true");}
 void realTick(TickEvent.PlayerTickEvent e){if(active&&e.phase==TickEvent.Phase.END&&e.player==p)playerTicks++;}
 void hurt(LivingHurtEvent e){if(active&&e.getEntity()==p){boolean exact=dog!=null&&e.getSource().getEntity()==dog;if(exact)hits++;out("ACTUAL_HURT arm="+(control?"zombie":"dog")+" source="+e.getSource().getMsgId()+" exactDog="+exact+" amount="+e.getAmount()+" beforeHP="+p.getHealth()+" g="+w.getGameTime());}}
 void dead(LivingDeathEvent e){if(active&&e.getEntity()==p){deathEvents++;deathTime=w.getGameTime();exactDogDeath=dog!=null&&e.getSource().getEntity()==dog;out("ACTUAL_DEATH source="+e.getSource().getMsgId()+" exactDog="+exactDogDeath+" g="+deathTime);}}
 void drop(LivingDropsEvent e){if(active&&e.getEntity()==p){for(ItemEntity item:e.getDrops())if(item.getItem().is(Items.DIAMOND)||item.getItem().is(Items.ROTTEN_FLESH)){drops.put(item.getUUID(),item.getItem().copy());out("ACTUAL_PLAYER_DEATH_DROP uuid="+item.getUUID()+" stack="+item.getItem()+" g="+w.getGameTime());}}}
 void join(EntityJoinLevelEvent e){if(active&&drops.containsKey(e.getEntity().getUUID())&&!e.loadedFromDisk()){joinedDrop.add(e.getEntity().getUUID());out("ACTUAL_DROP_WORLD_JOIN uuid="+e.getEntity().getUUID()+" at="+e.getEntity().position());}}
 void drain(){wire.runPendingTasks();wire.runScheduledPendingTasks();for(int i=0;i<2048;i++){Object x=wire.readOutbound();if(x==null)break;if(x instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));else if(x instanceof ClientboundPlayerPositionPacket q)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(q.getId()));ReferenceCountUtil.release(x);}}
 void platform(){for(int x=-8;x<=8;x++)for(int z=-8;z<=8;z++){BlockPos q=stand.offset(x,-1,z);w.setBlockAndUpdate(q,Blocks.STONE.defaultBlockState());for(int y=1;y<=4;y++)w.setBlockAndUpdate(q.above(y),((x==-8||x==8||z==-8||z==8)&&y<=3?Blocks.STONE:Blocks.AIR).defaultBlockState());}p.teleportTo(w,stand.getX()+.5,stand.getY(),stand.getZ()+.5,Set.of(),0,0);w.getChunkSource().move(p);out("CONTROLLED_INITIAL_POS="+p.position()+" noMidfightTransfer=true");}
 void spawn(){var type=ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("riftstrata","corpse_dog"));if(type==null)throw new IllegalStateException("dog absent");dog=(Mob)type.create(w);BlockPos q=stand.west(4);dog.moveTo(q.getX()+.5,q.getY(),q.getZ()+.5,0,0);dog.setPersistenceRequired();if(!w.addFreshEntity(dog))throw new IllegalStateException("dog join failed");spawnTime=w.getGameTime();initialMobPos=dog.position();out("CONTROLLED_DOG actualUuid="+dog.getUUID()+" pos="+dog.position()+" nativeAI=true attackTargetNotSet=true noAI="+dog.isNoAi()+" dayTime="+w.getDayTime()+" speedAttr="+dog.getAttributeValue(Attributes.MOVEMENT_SPEED));}
 void startControl(){dogHits=hits;out("DOG_ARM_COMPLETE travel="+dogMaxTravel+" hits="+dogHits+" playerHP="+p.getHealth()+" noDirectHealthChange=true");dog.discard();control=true;dog=EntityType.ZOMBIE.create(w);if(dog==null)throw new IllegalStateException("vanilla zombie spawn absent");BlockPos q=stand.west(4);dog.moveTo(q.getX()+.5,q.getY(),q.getZ()+.5,0,0);dog.setPersistenceRequired(); // Normal vanilla helmet prevents accidental sunlight combustion, not a mobility modifier.
  dog.setItemSlot(EquipmentSlot.HEAD,new ItemStack(Items.IRON_HELMET));if(!w.addFreshEntity(dog))throw new IllegalStateException("vanilla zombie join failed");spawnTime=w.getGameTime();initialMobPos=dog.position();out("CONTROL_VANILLA_ZOMBIE uuid="+dog.getUUID()+" pos="+dog.position()+" noAI="+dog.isNoAi()+" speedAttr="+dog.getAttributeValue(Attributes.MOVEMENT_SPEED)+" actualPlayerPos="+p.position()+" sameGeometryAndPlayer=true");}
 String runningGoals(){ArrayList<String> goals=new ArrayList<>();try{for(var f:Mob.class.getDeclaredFields())if(f.getType()==GoalSelector.class){f.setAccessible(true);GoalSelector gs=(GoalSelector)f.get(dog);for(var q:gs.getAvailableGoals())if(q.isRunning())goals.add(q.getPriority()+":"+q.getGoal().getClass().getSimpleName());}}catch(Exception x){return "readError:"+x;}return goals.toString();}
 void navDetail(){var nav=dog.getNavigation();var path=nav.getPath();String nodes=path==null?"null":path.isDone()?"done":"next="+path.getNextNodePos()+" nextIndex="+path.getNextNodeIndex()+" nodes="+path.getNodeCount()+" target="+path.getTarget()+" canReach="+path.canReach();var mc=dog.getMoveControl(); var pos=dog.blockPosition();Vec3 dir=p.position().subtract(dog.position()).multiply(1,0,1).normalize();out("PATH_DIAG arm="+(control?"zombie":"dog")+" age="+(w.getGameTime()-spawnTime)+" pos="+dog.position()+" initDistance="+dog.position().distanceTo(initialMobPos)+" onGround="+dog.onGround()+" noAI="+dog.isNoAi()+" motion="+dog.getDeltaMovement()+" horizontalCollision="+dog.horizontalCollision+" speedAttr="+dog.getAttributeValue(Attributes.MOVEMENT_SPEED)+" actualSpeed="+dog.getSpeed()+" mcWant="+mc.hasWanted()+" mcXYZ="+mc.getWantedX()+","+mc.getWantedY()+","+mc.getWantedZ()+" goal="+runningGoals()+" path="+nodes+" ground="+w.getBlockState(pos.below())+" feet="+w.getBlockState(pos)+" head="+w.getBlockState(pos.above())+" actualBoxEmpty="+w.noCollision(dog,dog.getBoundingBox())+" aheadBoxFree="+w.noCollision(dog,dog.getBoundingBox().move(dir.scale(.2)))+" pAttackable="+p.isAttackable()+" actualTarget="+(dog.getTarget()==p)+" LOS="+dog.hasLineOfSight(p)+" dogTick="+dog.tickCount+" pTick="+playerTicks);}
 Object activeCarrion(){try{for(var f:Mob.class.getDeclaredFields())if(f.getType()==GoalSelector.class){f.setAccessible(true);GoalSelector g=(GoalSelector)f.get(dog);for(var q:g.getAvailableGoals())if(q.isRunning()&&q.getGoal().getClass().getSimpleName().equals("Carrion")){var c=q.getGoal().getClass().getDeclaredField("carrion");c.setAccessible(true);return c.get(q.getGoal());}}}catch(Exception e){out("CARRION_READ_ERROR "+e);}return null;}
 int surviving(Item type){int n=0;for(var entry:drops.entrySet())if(entry.getValue().is(type)&&w.getEntity(entry.getKey()) instanceof ItemEntity item&&item.isAlive()&&item.getItem().is(type))n+=item.getItem().getCount();return n;}
 void finish(String status){out("END result="+status+" hits="+hits+" deathEvents="+deathEvents+" nativePlayerTicks="+playerTicks+" dogTargetSeen="+seenTarget+" nativeCarrionSeen="+seenCarrion+" actualJoinedDrops="+joinedDrop+" retainedDiamonds="+surviving(Items.DIAMOND)+" retainedRottenFlesh="+surviving(Items.ROTTEN_FLESH));active=false;w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();System.out.println("WILD275_NATIVE COMPLETE_FOR_STOP");}
 void tick(TickEvent.ServerTickEvent e){if(!active||e.phase!=TickEvent.Phase.END)return;try{long g=w.getGameTime();if(lastTime>=0&&g!=lastTime+1){finish("HOLD noncontinuous gameTime");return;}lastTime=g;ticks++;drain();if(ticks==15){platform();return;}
  if(dog==null){if(ticks<120)return;if(!p.isAlive()||p.isSpectator()||p.isCreative()||p.getAbilities().invulnerable||p.isInvulnerable()||!p.isAttackable()||!w.isPositionEntityTicking(p.blockPosition())||playerTicks<100||w.getPlayerByUUID(WHO)!=p){finish("HOLD player eligibility");return;}spawn();return;}
  if(dog.getTarget()==p)seenTarget=true; double moved=dog.position().distanceTo(initialMobPos);if(control)controlMaxTravel=Math.max(controlMaxTravel,moved);else dogMaxTravel=Math.max(dogMaxTravel,moved);if((g-spawnTime)%10==0)navDetail(); if(dogMaxTravel<.1&&!control&&g-spawnTime>=130&&hits==0){startControl();return;} if(control&&(g-spawnTime>=110||hits>dogHits)){out("CONTROL_ARM_RESULT dogMaxTravel="+dogMaxTravel+" zombieMaxTravel="+controlMaxTravel+" dogHits="+dogHits+" zombieHits="+(hits-dogHits)+" sameGeometryAndPlayer=true noManualDamage=true");finish(controlMaxTravel>.5?"DIAGNOSTIC vanillaMovementPositiveDogStationary":"DIAGNOSTIC bothNativeMobPathsStationaryOrNoControl");return;}
  if((g-spawnTime)%20==0)out("NATIVE_TICK g="+g+" pHP="+p.getHealth()+" pTick="+p.tickCount+" realPlayerTicks="+playerTicks+" dogTick="+dog.tickCount+" pPos="+p.position()+" dogPos="+dog.position()+" dist="+dog.distanceTo(p)+" target="+(dog.getTarget()==null?"null":dog.getTarget().getUUID())+" LOS="+dog.hasLineOfSight(p)+" targetPredicate="+TargetingConditions.forCombat().test(dog,p)+" pAttackable="+p.isAttackable()+" pInvuln="+p.isInvulnerable()+" pCreative="+p.isCreative()+" pSpectator="+p.isSpectator()+" pNativeLookup="+(w.getPlayerByUUID(WHO)==p)+" pEntityTick="+w.isPositionEntityTicking(p.blockPosition())+" dogEntityTick="+w.isPositionEntityTicking(dog.blockPosition())+" navigationDone="+dog.getNavigation().isDone()+" hits="+hits);
  if(deathTime>0){var goal=activeCarrion();if(goal!=null&&!seenCarrion){seenCarrion=true;out("ACTUAL_CARRION_GOAL running=true realTarget="+goal+" g="+g+" drops="+drops.keySet());}if(g-deathTime>=160){if(hits>0&&seenTarget&&exactDogDeath&&deathEvents==1&&joinedDrop.size()>=2&&surviving(Items.DIAMOND)==3&&surviving(Items.ROTTEN_FLESH)==3&&seenCarrion)finish("PASS nativeDogDamageDeathAndBothRealDropsNotEaten");else finish("HOLD nativeDeathOrCarrionEvidenceIncomplete");}return;}
  if(g-spawnTime>480){finish("HOLD actualDogNoKillOrAttack");return;}
 }catch(Throwable x){x.printStackTrace();finish("HOLD exception "+x);}}
}
