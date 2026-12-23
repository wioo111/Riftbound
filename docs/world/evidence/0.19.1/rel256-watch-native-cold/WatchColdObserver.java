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
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** Controlled native lifecycle observation: never changes world time, NBT, attributes or health directly. */
@Mod("riftwild275qa") public final class WatchColdObserver {
 static final UUID WHO=UUID.fromString("9f65ca25-e437-4a8f-87fb-002560001201");
 static final String READY="riftstrataRelicWatchReady";
 ServerLevel home,nether; ServerPlayer p,dead; EmbeddedChannel wire; BlockPos stand,netherStand; Item watch;
 boolean active,cold,firstArmSeen,deadlineMinusOne,cloneSeen,respawnSeen,dropSeenNative;
 long startAt,deadline,triggerAt,lastTick=-1,stateAt;
 int phase,dimensions,deathEvents,cloneEvents,respawnEvents,playerTicks; UUID droppedWatch;
 public WatchColdObserver(){if(Boolean.getBoolean("riftwild275qa")){var b=MinecraftForge.EVENT_BUS;b.addListener(this::start);b.addListener(this::tick);b.addListener(this::dimension);b.addListener(this::onClone);b.addListener(this::respawn);b.addListener(this::drops);b.addListener(this::join);b.addListener(this::playerTick);}}
 static void out(String s){System.out.println("WILD275_NATIVE WATCH256 "+s);}
 long now(){return home.getGameTime();}
 long ready(ServerPlayer x){return x.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getLong(READY);}
 double speed(){return p.getAttributeValue(Attributes.MOVEMENT_SPEED);}
 double speedBase(){return p.getAttribute(Attributes.MOVEMENT_SPEED).getBaseValue();}
 double attack(){return p.getAttributeValue(Attributes.ATTACK_DAMAGE);}
 double attackBase(){return p.getAttribute(Attributes.ATTACK_DAMAGE).getBaseValue();}
 boolean equipped(){return p.getOffhandItem().is(watch);}
 int watchCount(){int n=p.getOffhandItem().is(watch)?p.getOffhandItem().getCount():0;for(ItemStack x:p.getInventory().items)if(x.is(watch))n+=x.getCount();return n;}
 boolean onCooldown(){return p.getCooldowns().isOnCooldown(watch);}
 static boolean eq(double a,double b){return Math.abs(a-b)<1e-6;}
 boolean haste(){return eq(speed(),speedBase()*1.32);}
 boolean weakness(){return eq(attack(),attackBase()*.75);}
 boolean neutral(){return eq(speed(),speedBase())&&eq(attack(),attackBase());}
 void start(ServerStartedEvent e){var s=e.getServer();if(!s.getWorldPath(LevelResource.ROOT).toString().contains("Synthetic"))throw new IllegalStateException("private synthetic world only");home=s.overworld();nether=s.getLevel(Level.NETHER);if(nether==null)throw new IllegalStateException("actual Nether absent");cold=System.getProperty("riftwild275qa.suite","").equals("watch-cold");watch=ForgeRegistries.ITEMS.getValue(new ResourceLocation("riftstrata","ash_pocket_watch"));if(watch==null||watch==Items.AIR)throw new IllegalStateException("real item absent");stand=home.getSharedSpawnPos().atY(181);netherStand=new BlockPos(0,80,0);home.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,s);home.getGameRules().getRule(GameRules.RULE_NATURAL_REGENERATION).set(false,s);home.getGameRules().getRule(GameRules.RULE_KEEPINVENTORY).set(false,s);
  p=new ServerPlayer(s,home,new GameProfile(WHO,"NativeWatch256"));Connection c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();s.getPlayerList().placeNewPlayer(c,p);s.getConnection().getConnections().add(c);p.setGameMode(GameType.SURVIVAL);startAt=now();stateAt=now();if(!cold){p.getInventory().clearContent();p.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(watch));}else{deadline=ready(p);triggerAt=deadline-1200;out("COLD_SAME_UUID item="+p.getOffhandItem()+" count="+watchCount()+" deadline="+deadline+" nativeTime="+now()+" hp="+p.getHealth()+" remaining="+(deadline-now()));}active=true;out("START mode="+(cold?"cold":"warm")+" uuid="+WHO+" gameTime="+now()+" survival=true controlledArena=true noTimeOrNbtWrites=true naturalRegenDisabledForReadinessOnly=true keepInventoryFalse=true");}
 void platform(ServerLevel l,BlockPos feet){for(int x=-4;x<=4;x++)for(int z=-4;z<=4;z++){l.setBlockAndUpdate(feet.offset(x,-1,z),Blocks.STONE.defaultBlockState());for(int y=0;y<=4;y++)l.setBlockAndUpdate(feet.offset(x,y,z),Blocks.AIR.defaultBlockState());}}
 void actualTransfer(ServerLevel l,BlockPos feet){p.teleportTo(l,feet.getX()+.5,feet.getY(),feet.getZ()+.5,Set.of(),0,0);l.getChunkSource().move(p);out("CONTROLLED_NATIVE_TELEPORT dimension="+l.dimension().location()+" actual="+p.serverLevel().dimension().location()+" pos="+p.position()+" unchangedDeadline="+ready(p)+" notPortalRouteClaim=true");}
 void playerTick(TickEvent.PlayerTickEvent e){if(active&&e.player.getUUID().equals(WHO)&&e.phase==TickEvent.Phase.END)playerTicks++;}
 void dimension(PlayerEvent.PlayerChangedDimensionEvent e){if(active&&e.getEntity() instanceof ServerPlayer x&&x.getUUID().equals(WHO)){dimensions++;out("ACTUAL_FORGE_DIMENSION from="+e.getFrom().location()+" to="+e.getTo().location()+" uuid="+x.getUUID()+" deadline="+ready(x)+" count="+dimensions);}}
 void onClone(PlayerEvent.Clone e){if(active&&e.getEntity() instanceof ServerPlayer x&&x.getUUID().equals(WHO)){cloneEvents++;cloneSeen=e.isWasDeath();out("ACTUAL_FORGE_CLONE death="+e.isWasDeath()+" newObject="+(x!=e.getOriginal())+" uuid="+x.getUUID()+" originalDeadline="+e.getOriginal().getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getLong(READY)+" newDeadline="+ready(x));}}
 void respawn(PlayerEvent.PlayerRespawnEvent e){if(active&&e.getEntity() instanceof ServerPlayer x&&x.getUUID().equals(WHO)){respawnSeen=true;respawnEvents++;out("ACTUAL_FORGE_RESPAWN uuid="+x.getUUID()+" hp="+x.getHealth()+" deadline="+ready(x)+" newObject="+(x!=dead));}}
 void drops(LivingDropsEvent e){if(active&&cold&&e.getEntity() instanceof ServerPlayer x&&x.getUUID().equals(WHO)){deathEvents++;for(ItemEntity i:e.getDrops())if(i.getItem().is(watch)){droppedWatch=i.getUUID();out("ACTUAL_WATCH_DEATH_DROP uuid="+droppedWatch+" item="+i.getItem()+" pos="+i.position()+" owner="+x.getUUID());}}}
 void join(EntityJoinLevelEvent e){if(active&&cold&&droppedWatch!=null&&e.getEntity() instanceof ItemEntity item&&item.getUUID().equals(droppedWatch)&&!e.loadedFromDisk()){dropSeenNative=true;out("ACTUAL_WATCH_DROP_JOIN uuid="+item.getUUID()+" item="+item.getItem()+" pos="+item.position());}}
 void drain(){wire.runPendingTasks();wire.runScheduledPendingTasks();for(int i=0;i<2048;i++){Object x=wire.readOutbound();if(x==null)break;if(x instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));else if(x instanceof ClientboundPlayerPositionPacket a)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(a.getId()));ReferenceCountUtil.release(x);}}
 void snap(String tag){out(tag+" realGameTime="+now()+" deadline="+ready(p)+" remaining="+(ready(p)-now())+" hp="+p.getHealth()+" speed="+speed()+" attack="+attack()+" haste="+haste()+" weakness="+weakness()+" cooldown="+onCooldown()+" fraction="+p.getCooldowns().getCooldownPercent(watch,0)+" offhand="+p.getOffhandItem()+" count="+watchCount()+" dimension="+p.serverLevel().dimension().location()+" uuid="+p.getUUID()+" playerTicks="+playerTicks);}
 void finish(String reason){snap("FINAL");out("END reason="+reason+" mode="+(cold?"cold":"warm")+" originalDeadline="+deadline+" triggerAt="+triggerAt+" dimensionEvents="+dimensions+" deathEvents="+deathEvents+" cloneEvents="+cloneEvents+" respawnEvents="+respawnEvents+" dropUuid="+droppedWatch+" dropJoin="+dropSeenNative+" deadlineMinusOne="+deadlineMinusOne);active=false;home.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();out("COMPLETE_FOR_STOP");}
 void setPhase(int next){phase=next;stateAt=now();}
 void need(boolean b,String reason){if(!b)throw new IllegalStateException(reason);}
 void tick(TickEvent.ServerTickEvent e){if(!active||e.phase!=TickEvent.Phase.END)return;try{long t=now();if(lastTick>=0&&t!=lastTick+1){finish("HOLD_world_time_not_contiguous");return;}lastTick=t;drain();if((t-startAt)%40==0)snap("PROGRESS phase="+phase);if(t-startAt>1600){finish("HOLD_bounded_real_time");return;}if(!cold)warm(t);else cold(t);}catch(Throwable x){x.printStackTrace();finish("HOLD "+x);}}
 void warm(long t){switch(phase){case 0->{if(t-startAt<80)return;platform(home,stand);actualTransfer(home,stand);p.setRespawnPosition(home.dimension(),stand,0,true,false);setPhase(1);}case 1->{if(t-stateAt<8)return;need(p.isAlive()&&equipped()&&watchCount()==1&&p.getHealth()==20&&ready(p)==0,"fresh survival watch state");need(p.hurt(home.damageSources().generic(),14.5F),"actual low-health damage accepted");out("ACTUAL_LOW_HEALTH_DAMAGE hp="+p.getHealth());setPhase(2);}case 2->{if(ready(p)==0){if(t-stateAt>20)throw new IllegalStateException("watch did not naturally trigger");return;}deadline=ready(p);triggerAt=deadline-1200;need(t-triggerAt<=2&&haste()&&onCooldown()&&p.getHealth()>0&&p.getHealth()<=p.getMaxHealth()*.30F,"actual first haste and deadline");snap("WARM_FIRST_TRIGGER");platform(nether,netherStand);setPhase(3);}case 3->{if(t-stateAt<4)return;actualTransfer(nether,netherStand);setPhase(4);}case 4->{if(t-stateAt<5)return;need(p.serverLevel()==nether&&dimensions==1&&equipped()&&ready(p)==deadline,"same watch and exact deadline after real Nether dimension event");snap("WARM_NETHER_CHECK");actualTransfer(home,stand);setPhase(5);}case 5->{if(t-stateAt<5)return;need(p.serverLevel()==home&&dimensions==2&&equipped()&&ready(p)==deadline,"same watch and deadline after real return event");snap("WARM_RETURN_CHECK");setPhase(6);}case 6->{need(ready(p)==deadline&&equipped()&&watchCount()==1,"warm no reset");if(t-triggerAt>=112){need(weakness()&&!haste()&&onCooldown(),"warm real second phase before disk save");snap("WARM_BEFORE_NORMAL_STOP");finish("PASS_WARM_NATIVE_DEADLINE_DIMENSION");}}default->throw new IllegalStateException("warm state");}}
 void cold(long t){switch(phase){case 0->{if(t-startAt<5)return;need(equipped()&&watchCount()==1&&deadline>t&&ready(p)==deadline&&onCooldown(),"cold real persisted watch restored with active native cooldown");snap("COLD_REHYDRATED");setPhase(1);}case 1->{need(ready(p)==deadline,"cold unchanged deadline");if(t-startAt<85)return;dead=p;need(equipped()&&watchCount()==1&&p.isAlive(),"one original watch at actual death");need(p.hurt(home.damageSources().fellOutOfWorld(),1000F)&&!p.isAlive(),"real fatal vanilla damage accepted");snap("COLD_ACTUAL_DEATH");setPhase(2);}case 2->{if(t-stateAt<25)return;need(!p.isAlive()&&deathEvents==1&&droppedWatch!=null,"original watch exists in native drops only");dead.connection.handleClientCommand(new ServerboundClientCommandPacket(ServerboundClientCommandPacket.Action.PERFORM_RESPAWN));p=home.getServer().getPlayerList().getPlayer(WHO);need(p!=null&&p!=dead&&p.isAlive()&&p.getUUID().equals(WHO)&&ready(p)==deadline,"native respawn new object same UUID and deadline");snap("COLD_AFTER_NATIVE_RESPAWN");setPhase(3);}case 3->{need(ready(p)==deadline&&p.isAlive(),"cooldown must persist after death");if(t-stateAt>140)throw new IllegalStateException("original drop not recovered with normal movement");var entity=home.getEntity(droppedWatch);if(entity instanceof ItemEntity i){Vec3 d=i.position().subtract(p.position()).multiply(1,0,1);if(d.length()>.2&&d.length()<8){Vec3 v=d.normalize().scale(Math.min(.11,d.length()));p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX()+v.x,p.getY(),p.getZ()+v.z,p.onGround()));}return;}if(watchCount()!=1)return;int slot=-1;for(int i=0;i<p.getInventory().items.size();i++)if(p.getInventory().items.get(i).is(watch)){slot=i;break;}need(slot>=0&&!equipped(),"recover exactly one native dropped watch from inventory");ItemStack recovered=p.getInventory().removeItem(slot,1);p.setItemInHand(InteractionHand.OFF_HAND,recovered);out("ACTUAL_ORIGINAL_DROP_RECOVERED dropUuid="+droppedWatch+" item="+recovered+" noNewItem=true");setPhase(4);}case 4->{need(equipped()&&watchCount()==1&&ready(p)==deadline&&onCooldown(),"native cooldown rehydrated after re-equip same death drop");if(t-stateAt<75)return;need(p.getHealth()==20&&p.isAlive(),"natural respawn HP without manipulation");need(p.hurt(home.damageSources().generic(),14.5F),"second real low-health damage accepted");snap("COLD_LOW_HEALTH_STILL_COOLDOWN");setPhase(5);}case 5->{need(equipped()&&p.getHealth()>0&&p.getHealth()<=p.getMaxHealth()*.30F,"watch held continuously low health");if(t<deadline){need(ready(p)==deadline&&neutral()&&onCooldown(),"no cooldown reset or temporary effect while waiting real clock");if(t==deadline-1){deadlineMinusOne=true;snap("ACTUAL_TICK_BEFORE_60SEC");}return;}if(t==deadline){need(deadlineMinusOne&&ready(p)==deadline+1200&&haste()&&!weakness()&&onCooldown(),"exact one real retrigger at original expiry");firstArmSeen=true;snap("ACTUAL_TICK_EXACT_60SEC_NEW_DEADLINE");setPhase(6);return;}throw new IllegalStateException("missed exact original expiry");}case 6->{need(firstArmSeen&&ready(p)==deadline+1200&&haste(),"one retrigger only");if(t-stateAt>=12){need(cloneSeen&&respawnSeen&&cloneEvents==1&&respawnEvents==1&&deathEvents==1&&dropSeenNative,"actual native death/clone/respawn and recovered entity observed");finish("PASS_COLD_DEATH_60SEC_REAL_COOLDOWN");}}default->throw new IllegalStateException("cold state");}}
}
