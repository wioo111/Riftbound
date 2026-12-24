package privateqa.fire281;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
@Mod("ecologyclosureqa")
public class FireClosure {
 ServerLevel w;ServerPlayer p;EmbeddedChannel wire;int phase=-1,age,count;Mob mob;boolean event, recent,last,causePlayer,causeNull,fire,old=Boolean.getBoolean("private281.old");int raw,cooked;float after;
 public FireClosure(){var bus=MinecraftForge.EVENT_BUS;bus.addListener(this::commands);bus.addListener(this::tick);bus.addListener(EventPriority.LOWEST,this::observe);}
 void commands(RegisterCommandsEvent e){if(Boolean.getBoolean("private281.enable"))e.getDispatcher().register(Commands.literal("ecologyfire").requires(c->c.hasPermission(4)).executes(c->start(c.getSource().getLevel())));}
 void need(String why,boolean b){if(!b)throw new AssertionError(why);System.out.println("FIRE281_ASSERT "+(++count)+" "+why);}
 int start(ServerLevel l){try{need("private sandbox only",l.getServer().getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().contains("Synthetic"));w=l;var c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();p=new ServerPlayer(l.getServer(),l,new GameProfile(UUID.fromString("aab28100-0000-4000-8000-000000000028"),"Fire281Synthetic"));l.getServer().getPlayerList().placeNewPlayer(c,p);p.setGameMode(GameType.SURVIVAL);p.setNoGravity(true);BlockPos at=l.getSharedSpawnPos();p.teleportTo(w,at.getX()+.5,290,at.getZ()+.5,0,0);w.getChunkSource().move(p);begin(0);return 1;}catch(Throwable t){fail(t);return 0;}}
 void begin(int c){phase=c;age=0;mob=null;event=false;raw=cooked=0;after=-1;w.getGameRules().getRule(GameRules.RULE_DOMOBLOOT).set(c!=4,w.getServer());}
 void observe(LivingDropsEvent e){if(mob==null||e.getEntity()!=mob)return;event=true;recent=e.isRecentlyHit();last=e.getEntity().getLastHurtByMob()==p;causePlayer=e.getSource().getEntity()==p;causeNull=e.getSource().getEntity()==null;fire=e.getSource().is(DamageTypes.ON_FIRE);for(var d:e.getDrops()){String id=String.valueOf(ForgeRegistries.ITEMS.getKey(d.getItem().getItem()));if(id.equals("riftstrata:raw_venison"))raw+=d.getItem().getCount();if(id.equals("riftstrata:cooked_venison"))cooked+=d.getItem().getCount();}System.out.println("FIRE281_NATIVE_DROP phase="+phase+" source="+e.getSource().getMsgId()+" onFire="+fire+" recent="+recent+" lastPlayer="+last+" causePlayer="+causePlayer+" causeNull="+causeNull+" raw="+raw+" cooked="+cooked);}
 void tick(TickEvent.ServerTickEvent e){if(phase<0||e.phase!=TickEvent.Phase.END)return;try{p.doTick();Object m;while((m=wire.readOutbound())!=null)ReferenceCountUtil.release(m);age++;
 if(mob==null){if(age<30||p.getAttackStrengthScale(0)<.99f||!w.isPositionEntityTicking(p.blockPosition()))return;var t=ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation("riftstrata","star_deer"));mob=(Mob)Objects.requireNonNull(t.create(w));var a=p.position().add(2,0,0);mob.moveTo(a.x,a.y,a.z,0,0);mob.setNoAi(true);mob.setNoGravity(true);mob.setHealth(phase==0?2:phase==4?5:1);need("actual controlled deer added",w.addFreshEntity(mob));if(phase==1||phase==3)mob.setSecondsOnFire(4);if(phase!=1){var s=new ItemStack(Items.WOODEN_SWORD);if(phase==0||phase==4)s.enchant(Enchantments.FIRE_ASPECT,1);p.setItemInHand(InteractionHand.MAIN_HAND,s);p.setSprinting(false);p.attack(mob);after=mob.getHealth();if(phase==0||phase==4)need("actual nonlethal fire aspect hit",after>0&&after<(phase==4?5:2)&&mob.isOnFire());}System.out.println("FIRE281_FIRST phase="+phase+" hp="+after+" fire="+mob.isOnFire()+" uuid="+mob.getUUID());return;}
 if(!event){if(age>=150)throw new AssertionError("bounded native burn ticks");return;}
 need("actual expected native death source",phase==2||phase==3?causePlayer&&!fire:fire&&causeNull);
 if(phase==0||phase==4)need("actual recent player and last attacker",recent&&last&&causeNull);
 if(phase==1)need("uncredited natural fire",!recent&&!last&&causeNull);
 boolean good=switch(phase){case 0->old?raw==0&&cooked==0:raw==0&&cooked>=1&&cooked<=2;case 1,4->raw==0&&cooked==0;case 2->raw>=1&&raw<=2&&cooked==0;case 3->raw==0&&cooked>=1&&cooked<=2;default->false;};need("bounded exclusive food case "+phase,good);
 if(phase==4){System.out.println("FIRE281_NATIVE_PASS old="+old+" five actual native death events");done();return;}begin(phase+1);
 }catch(Throwable t){fail(t);}}
 void done(){phase=-1;if(w!=null)w.getGameRules().getRule(GameRules.RULE_DOMOBLOOT).set(true,w.getServer());if(p!=null){w.getServer().getPlayerList().remove(p);p=null;}if(wire!=null){wire.finishAndReleaseAll();wire=null;}System.out.println("FIRE281_COMPLETE_FOR_STOP");}
 void fail(Throwable t){t.printStackTrace();System.out.println("FIRE281_HOLD "+t);done();}
}
