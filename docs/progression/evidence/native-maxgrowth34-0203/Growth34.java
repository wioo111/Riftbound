package privateqa.farrift;
import java.util.UUID;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import net.minecraft.network.*;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;
import dev.riftstrata.progression.PlayerProgression;
import dev.riftstrata.progression.ProgressionContent;

@Mod("farrift62coldqa")
public final class Growth34 {
 private static final UUID ID=UUID.fromString("bdc15b0c-f947-3675-8118-4e2000a91d66");
 private static final UUID LIFE=UUID.fromString("46628ecc-ba90-46dd-99bf-628137f115ce");
 private static final Vec3 POS=new Vec3(-313.46000000000015,102.0,-505.5);
 private ServerLevel w;private ServerPlayer p;private Connection c;private EmbeddedChannel wire;
 private boolean running,cold;private int age,phase,casts;
 public Growth34(){if(Boolean.getBoolean("qa.growth34")){var b=MinecraftForge.EVENT_BUS;b.addListener(this::start);b.addListener(this::tick);}}
 static void need(boolean v,String why){if(!v)throw new AssertionError(why);}
 static void log(String s){System.out.println("GROWTH34_"+s);}
 static Item life(){return ProgressionContent.LIFE_CRYSTAL.get();}static Item mana(){return ProgressionContent.MANA_CRYSTAL.get();}static Item staff(){return ProgressionContent.STARLIGHT_STAFF.get();}
 void start(ServerStartedEvent e){try{
  var server=e.getServer();w=server.overworld();cold=Boolean.getBoolean("qa.growth34.cold");var root=server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();log("NATIVE_PRECHECK seed="+w.getSeed()+" rootPath="+root+" forced="+w.getForcedChunks());need(w.getSeed()==948123&&w.getForcedChunks().isEmpty()&&root.getFileName().toString().equals("Growth34Synthetic"),"isolated original scene");
  p=new ServerPlayer(server,w,new GameProfile(ID,"RiftFreshQA"));c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();server.getPlayerList().placeNewPlayer(c,p);server.getConnection().getConnections().add(c);w.getChunkSource().move(p);
  need(!p.isCreative()&&!p.isSpectator()&&p.getUUID().equals(ID)&&p.position().distanceTo(POS)<.03,"native cold same survival role without relocation");
  if(cold){checkMax();need(count(life())==1&&count(mana())==1&&count(staff())==1&&damage()==16&&PlayerProgression.getMana(p)==8,"same saved real max caps/remaining resources, current mana8 before actual play");log("COLD_LOGIN same="+p.getUUID()+" health="+p.getHealth()+" maxHealth="+p.getMaxHealth()+" mana="+PlayerProgression.getMana(p)+" maxMana="+PlayerProgression.getMaxMana(p)+" crystal extras=1/1 staffDamage=16");}
  else{need(PlayerProgression.getLifeCrystalCount(p)==0&&PlayerProgression.getManaCrystalCount(p)==0&&p.getMaxHealth()==20&&p.getHealth()==20&&PlayerProgression.getMaxMana(p)==20&&PlayerProgression.getMana(p)==20,"old genuine base role 20/20");
   need(count(life())==0&&count(mana())==0&&count(staff())==0,"controlled source absent");
   need(p.getInventory().add(new ItemStack(life(),11))&&p.getInventory().add(new ItemStack(mana(),10))&&p.getInventory().add(new ItemStack(staff(),1)),"admit declared ordinary progression items only");
   need(count(life())==11&&count(mana())==10&&count(staff())==1,"exact controlled item counts");
   log("CONTROLLED_INPUT 11life+10mana crystals, ordinary unenchanted starlight staff; no stats edits; base actor20/20");}
  running=true;
 }catch(Throwable t){t.printStackTrace();finish("HOLD start "+t);}}
 void drain(){wire.runPendingTasks();for(int i=0;i<4096;i++){Object x=wire.readOutbound();if(x==null)break;try{
  if(x instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));
  else if(x instanceof ClientboundPlayerPositionPacket q)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(q.getId()));
  else if(x instanceof ClientboundSystemChatPacket q){String t=net.minecraft.network.chat.Component.Serializer.toJson(q.content());if(t.contains("progression."))log("MESSAGE "+t);}
 }finally{ReferenceCountUtil.release(x);}}}
 int count(Item item){return p.getInventory().countItem(item);}
 int damage(){for(var s:p.getInventory().items)if(s.is(staff()))return s.getDamageValue();return -1;}
 void select(Item i){if(!p.getInventory().getItem(8).is(i)){
  int n=-1;for(int k=0;k<p.containerMenu.slots.size();k++){var sl=p.containerMenu.slots.get(k);if(sl.container==p.getInventory()&&sl.getItem().is(i)){n=k;break;}}
  need(n>=0,"actual inventory item "+i);p.containerMenu.clicked(n,8,ClickType.SWAP,p);
 }p.getInventory().selected=8;need(p.getMainHandItem().is(i),"selected native item");}
 InteractionResult use(Item i){select(i);return p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);}
 void checkMax(){var max=p.getAttribute(Attributes.MAX_HEALTH);var mod=max.getModifier(LIFE);need(PlayerProgression.getLifeCrystalCount(p)==10&&PlayerProgression.getManaCrystalCount(p)==9&&p.getMaxHealth()==40&&PlayerProgression.getMaxMana(p)==200&&mod!=null&&mod.getAmount()==20&&max.getModifiers().stream().filter(m->m.getId().equals(LIFE)).count()==1,"actual max and singular derived life modifier");}
 void tick(TickEvent.ServerTickEvent e){if(!running||e.phase!=TickEvent.Phase.END)return;try{
  ++age;drain();need(age<1200&&p.isAlive()&&p.getHealth()>=18&&w.getForcedChunks().isEmpty(),"bounded actual living player");if(age<10||!w.isPositionEntityTicking(p.blockPosition()))return;
  if(cold){checkMax();need(count(life())==1&&count(mana())==1&&damage()==16,"cold actual inventory intact");var l=use(life());var m=use(mana());checkMax();need(!l.consumesAction()&&!m.consumesAction()&&count(life())==1&&count(mana())==1&&damage()==16,"cold max refusal retains both extra crystals");log("COLD_NO_DUPLICATE max40/200 extras1/1; mana now="+PlayerProgression.getMana(p)+" hp="+p.getHealth());finish("PASS_COLD");return;}
  if(phase==0){int before=PlayerProgression.getLifeCrystalCount(p);int n=count(life());var result=use(life());need(result.consumesAction()&&PlayerProgression.getLifeCrystalCount(p)==before+1&&count(life())==n-1&&p.getMaxHealth()==20+2*(before+1),"actual life growth one native crystal");
   log("LIFE count="+(before+1)+" lifeCap="+p.getMaxHealth()+" remaining="+count(life()));if(before+1==10)phase=1;return;}
  if(phase==1){int before=PlayerProgression.getManaCrystalCount(p),n=count(mana());var result=use(mana());need(result.consumesAction()&&PlayerProgression.getManaCrystalCount(p)==before+1&&count(mana())==n-1&&PlayerProgression.getMaxMana(p)==20*(before+2),"actual mana growth one native crystal");log("MANA count="+(before+1)+" manaCap="+PlayerProgression.getMaxMana(p)+" actual="+PlayerProgression.getMana(p)+" remaining="+count(mana()));if(before+1==9)phase=2;return;}
  if(phase==2){checkMax();need(PlayerProgression.getMana(p)==200,"fully grown mana200");var l=use(life());var m=use(mana());need(!l.consumesAction()&&!m.consumesAction()&&count(life())==1&&count(mana())==1,"max native refusal zero crystal use");checkMax();log("MAX_PASS hp="+p.getHealth()+" max40 mana200 extras1/1");phase=3;return;}
  if(phase==3){if(p.getCooldowns().isOnCooldown(staff()))return;select(staff());p.setXRot(-89);float pre=PlayerProgression.getMana(p);int damage=p.getMainHandItem().getDamageValue();var result=use(staff());float post=PlayerProgression.getMana(p);
   if(casts<16){need(result.consumesAction()&&post==pre-12&&p.getMainHandItem().getDamageValue()==damage+1&&p.getCooldowns().isOnCooldown(staff()),"real normal cast exactly once");
    casts++;var again=use(staff());need(!again.consumesAction()&&PlayerProgression.getMana(p)==post&&p.getMainHandItem().getDamageValue()==damage+1,"immediate actual cooldown no duplicate cost");
    log("CAST "+casts+" mana="+pre+"->"+post+" damage="+(damage+1)+" immediateCooldownNoCost=true");return;}
   need(pre==8&&post==8&&!result.consumesAction()&&p.getMainHandItem().getDamageValue()==16,"actual insufficient mana8/12 zero cost or damage");drain();log("INSUFFICIENT_PASS before8 after8 damage16");checkMax();finish("PASS_WARM");return;}
 }catch(Throwable t){t.printStackTrace();finish("HOLD "+t);}}
 void finish(String why){running=false;log("END "+why+(p==null?"":" same="+p.getUUID()+" pos="+p.position()+" mana="+PlayerProgression.getMana(p)+" hp="+p.getHealth()+" max200="+PlayerProgression.getMaxMana(p)+" inventory="+p.getInventory().items));if(p!=null){w.getServer().getConnection().getConnections().remove(c);w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();p=null;}log("COMPLETE_FOR_STOP");}
}
