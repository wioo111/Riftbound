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
 final String[] IDS={"star_deer","floating_whale","crystal_butterfly","rock_shell","rift_hound","void_eel","lost_sentinel","court_guard","wendigo","wraith","coffin_revenant","werewolf","mimic","night_hag","drowner","shriek_wraith","silent_miner","acid_beetle"};
 final BlockPos base=new BlockPos(184,120,-40); ServerLevel w;ServerPlayer p;EmbeddedChannel wire;Mob mob;int phase=-1,age,tick,lethalAt,actualDeathEvents,actualDamageEvents,lastVisibleDeathTime;boolean active,initial,hurt,recovered,deathPriority,visible16;float before;
 java.lang.reflect.Method life,wildLife; boolean wild,canOverride,hasHurtTrigger;
 public Wild275Observer(){if(Boolean.getBoolean("riftwild275qa")){var b=MinecraftForge.EVENT_BUS;b.addListener(this::start);b.addListener(this::tick);b.addListener(this::damage);b.addListener(this::death);}}
 void out(String s){System.out.println("WILD275_NATIVE "+s);}
 void start(ServerStartedEvent e){try{var server=e.getServer();if(!server.getWorldPath(LevelResource.ROOT).toString().contains("Synthetic"))throw new IllegalStateException("private QA only");w=server.getLevel(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,new net.minecraft.resources.ResourceLocation("riftstrata","far_rift")));if(w==null)throw new IllegalStateException("actual Far Rift absent");life=Class.forName("dev.riftstrata.world.riftlife.RiftLifeAnimation").getDeclaredMethod("lifecycle",net.minecraft.world.entity.LivingEntity.class);life.setAccessible(true);wildLife=Class.forName("dev.riftstrata.world.wildlife.WildMonster").getDeclaredMethod("deathAnimation");wildLife.setAccessible(true);p=new ServerPlayer(server,server.overworld(),new GameProfile(UUID.fromString("6b458fee-ded2-4a59-80be-c3617df4e275"),"FarLifeAnimationObserver"));Connection c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();server.getPlayerList().placeNewPlayer(c,p);p.setGameMode(GameType.CREATIVE);p.teleportTo(w,base.getX()+.5,base.getY()+1,base.getZ()+.5,Set.of(),0,0);w.getChunkSource().move(p);active=true;}catch(Throwable x){x.printStackTrace();out("COMPLETE_FOR_STOP");}}
 String selected(){try{Object raw=wild?wildLife.invoke(mob):life.invoke(null,mob);if(raw==null)return "normal";var r=(software.bernie.geckolib.core.animation.RawAnimation)raw;return r.getAnimationStages().get(0).animationName();}catch(Throwable x){throw new RuntimeException(x);}}
 void drain(){wire.runPendingTasks();wire.runScheduledPendingTasks();for(int i=0;i<2048;i++){Object x=wire.readOutbound();if(x==null)break;if(x instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));else if(x instanceof ClientboundPlayerPositionPacket pp)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(pp.getId()));ReferenceCountUtil.release(x);}}
 void damage(net.minecraftforge.event.entity.living.LivingDamageEvent e){if(e.getEntity()==mob)actualDamageEvents++;}
 void death(net.minecraftforge.event.entity.living.LivingDeathEvent e){if(e.getEntity()==mob)actualDeathEvents++;}
 void next(){if(mob!=null&&!mob.isRemoved())mob.discard();phase++;age=0;lethalAt=0;actualDeathEvents=actualDamageEvents=lastVisibleDeathTime=0;initial=hurt=recovered=deathPriority=visible16=false;
   if(phase>=IDS.length){active=false;w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();out("COMPLETE_FOR_STOP");return;}
   String id=IDS[phase];wild=phase>=8;canOverride=hasHurtTrigger=false;for(int x=-4;x<=4;x++)for(int z=-4;z<=4;z++)w.setBlockAndUpdate(base.offset(x,0,z),Blocks.STONE.defaultBlockState());
   mob=(Mob)net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getValue(new net.minecraft.resources.ResourceLocation("riftstrata",id)).create(w);mob.moveTo(base.getX()+3.5,base.getY()+1,base.getZ()+.5,0,0);mob.setNoAi(true);mob.setPersistenceRequired();w.addFreshEntity(mob);
   var geo=(software.bernie.geckolib.animatable.GeoEntity)mob;var manager=geo.getAnimatableInstanceCache().getManagerForId(mob.getId());
   initial=selected().equals("normal")&&!manager.getAnimationControllers().isEmpty();
   if(wild)try{var c=manager.getAnimationControllers().get("body");var enabled=c.getClass().getDeclaredField("handlingTriggeredAnimations");enabled.setAccessible(true);canOverride=enabled.getBoolean(c);var keys=c.getClass().getDeclaredField("triggerableAnimations");keys.setAccessible(true);hasHurtTrigger=((java.util.Map<?,?>)keys.get(c)).containsKey("hurt");initial&=canOverride&&hasHurtTrigger;out("WILD_LIFECYCLE_CONTROLLER id="+id+" actualAcceptTriggeredPredicate="+canOverride+" registered="+((java.util.Map<?,?>)keys.get(c)).keySet());}catch(Exception ex){out("WILD_LIFECYCLE_CONTROLLER_ERROR "+ex);initial=false;}out("FAR_LIFECYCLE_ACTUAL id="+id+" initial="+selected()+" controllers="+manager.getAnimationControllers().keySet()+" controlledSpawn="+mob.getUUID());}
 void tick(TickEvent.LevelTickEvent e){if(!active||e.phase!=TickEvent.Phase.END||e.level!=w)return;try{tick++;drain();p.doTick();if(tick%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));w.getChunkSource().move(p);}if(phase<0){if(tick>=80&&w.isPositionEntityTicking(base))next();return;}age++;
 if(age==20){before=mob.getHealth();boolean accepted=mob.hurt(p.damageSources().playerAttack(p),3.0F);hurt=accepted&&mob.getHealth()<before&&(wild?hasHurtTrigger:selected().equals("hurt"))&&mob.hurtTime>0;out("FAR_LIFECYCLE_HURT id="+IDS[phase]+" realDamage="+before+"->"+mob.getHealth()+" hurtTime="+mob.hurtTime+" actualSelection="+selected()+" damageEvent="+actualDamageEvents);}
 if(age==40){recovered=mob.isAlive()&&mob.hurtTime==0&&selected().equals("normal");out("FAR_LIFECYCLE_RECOVERY id="+IDS[phase]+" realHurtTime="+mob.hurtTime+" actualSelection="+selected());}
 if(age==45){if(wild){((software.bernie.geckolib.animatable.GeoEntity)mob).triggerAnim("body","attack");out("WILD_LIFECYCLE_ACTUAL_SERVER_TRIGGER priorAttack=true id="+IDS[phase]);}boolean accepted=mob.hurt(p.damageSources().playerAttack(p),1000F);lethalAt=age;deathPriority=accepted&&mob.isDeadOrDying()&&selected().equals("death");out("FAR_LIFECYCLE_DEATH_START id="+IDS[phase]+" actualAccepted="+accepted+" dead="+mob.isDeadOrDying()+" hurtTime="+mob.hurtTime+" deathTime="+mob.deathTime+" selection="+selected()+" deathEvents="+actualDeathEvents);}
 if(lethalAt>0&&!mob.isRemoved()){lastVisibleDeathTime=Math.max(lastVisibleDeathTime,mob.deathTime);if(mob.deathTime>=16&&selected().equals("death"))visible16=true;deathPriority&=selected().equals("death");}
 if(lethalAt>0&&(mob.isRemoved()||age-lethalAt>=30)){boolean pass=initial&&hurt&&recovered&&deathPriority&&visible16&&lastVisibleDeathTime>=(wild?19:16)&&mob.isRemoved()&&actualDeathEvents==1&&actualDamageEvents==2;out("FAR_LIFECYCLE_NATIVE_RESULT id="+IDS[phase]+" pass="+pass+" realHurt="+hurt+" recovered="+recovered+" deathPriority="+deathPriority+" visibleAtTick16="+visible16+" lastVisibleDeathTick="+lastVisibleDeathTime+" removed="+mob.isRemoved()+" elapsedAfterLethal="+(age-lethalAt)+" deathEvents="+actualDeathEvents+" damageEvents="+actualDamageEvents+" scope=actual_entity_lifecycle_and_production_clip_selection_NOT_render wild="+wild+" predicateWithTriggered="+canOverride+"");next();}
 }catch(Throwable x){x.printStackTrace();active=false;out("COMPLETE_FOR_STOP");}}
}
