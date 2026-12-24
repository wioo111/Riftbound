package privateqa.farrift;
import java.util.*;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.*;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.common.Mod;
import dev.riftstrata.moon.*;
import dev.riftstrata.progression.*;

@Mod("farrift62coldqa")
public final class MoonNative15{
 static final UUID ACTOR=UUID.fromString("15151500-0000-4000-8000-000000000015"),ROOT=UUID.fromString("7ff36edc-2e9d-451b-8cba-da905bb89b5f");
 static final Vec3 START=new Vec3(18.5,106,10.5),FIGHT=new Vec3(18.5,106,17.5);
 ServerLevel w;ServerPlayer p;Connection c;EmbeddedChannel wire;MoonLord boss;
 boolean cold,running,thornsProven,magicProven,checkpoint,gotDisk;
 int phase,age,moves,stalls,shots,impacts,bossHits,checkedDamage,castAt,diskAction=-1,restoreAt,damageAt;
 float[] beforeMagic;int[] armorBefore;float rootBefore;int lastBossHits;
 CompoundTag disk; Set<UUID> diskEyes=new HashSet<>();Properties saved=new Properties();
 public MoonNative15(){if(Boolean.getBoolean("qa.moon15magic")){var b=MinecraftForge.EVENT_BUS;b.addListener(this::start);b.addListener(this::tick);b.addListener(this::join);b.addListener(EventPriority.LOWEST,this::impact);b.addListener(this::hurt);}}
 static void need(boolean v,String msg){if(!v)throw new AssertionError(msg);}
 static void log(String s){System.out.println("MOON15MAGIC_"+s);}
 void join(EntityJoinLevelEvent e){if(!e.loadedFromDisk())return;if(e.getEntity() instanceof MoonLord m&&m.getUUID().equals(ROOT)){disk=m.saveWithoutId(new CompoundTag());diskAction=m.action();boss=m;log("DISK_NATIVE root="+ROOT+" action="+diskAction);}
  if(e.getEntity() instanceof MoonTrueEye x)diskEyes.add(x.getUUID());}
 void hurt(LivingDamageEvent e){if(e.getEntity()==p&&e.getSource().getEntity()==boss&&e.getAmount()>0){bossHits++;damageAt=age;log("NATIVE_BOSS_HIT#"+bossHits+" amount="+e.getAmount()+" type="+e.getSource().getMsgId());}}
 void impact(ProjectileImpactEvent e){if(!(e.getProjectile() instanceof MagicBolt b)||b.getOwner()!=p)return;
  if(e.getRayTraceResult() instanceof EntityHitResult h&&h.getEntity() instanceof MoonPart part&&part.getParent()==boss){impacts++;log("ACTUAL_PROJECTILE_PART impact="+impacts+" bolt="+b.getUUID()+" partNativeID="+part.getId()+" pickable="+part.isPickable()+" lockedCore="+boss.getHealth());}}
 void start(ServerStartedEvent e){try{
  var s=e.getServer();w=s.getLevel(Level.END);cold=Boolean.getBoolean("qa.moon15magic.cold");need(w!=null&&w.getSeed()==2029&&s.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName().toString().equals("Moon15MagicSynthetic")&&w.getForcedChunks().isEmpty(),"exact old native End scene");
  p=new ServerPlayer(s,w,new GameProfile(ACTOR,"Moon15Stock"));c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();s.getPlayerList().placeNewPlayer(c,p);s.getConnection().getConnections().add(c);w.getChunkSource().move(p);
  need(p.level()==w&&!p.isCreative()&&!p.isSpectator()&&p.getHealth()>=12&&count("lunar_ward")==1&&count("luminite_shard")==1,"true saved original role and previous reward");
  if(cold){try(var f=java.nio.file.Files.newInputStream(java.nio.file.Path.of("observed-moon-checkpoint.properties"))){saved.load(f);}need(p.position().distanceTo(new Vec3(Double.parseDouble(saved.getProperty("px")),Double.parseDouble(saved.getProperty("py")),Double.parseDouble(saved.getProperty("pz"))))<.03,"no cold relocation");}
  else{need(p.position().distanceTo(START)<.01&&PlayerProgression.getMana(p)==20&&count("amethyst_staff")==0,"same original base role");
   ItemStack controlled=new ItemStack(ProgressionContent.AMETHYST_STAFF.get());need(p.getInventory().add(controlled)&&controlled.isEmpty(),"one explicitly controlled test staff");
   for(var armor:p.getInventory().armor){need(!armor.isEmpty(),"original armor present");armor.enchant(Enchantments.THORNS,3);}
   log("CONTROLLED test amethyst staff and ThornsIII on original isolated armor only; no boss/stat/health edits");}
  armorBefore=armor();running=true;
 }catch(Throwable t){t.printStackTrace();finish("HOLD start "+t);}}
 int count(String id){var item=net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation("riftstrata",id));return p.getInventory().countItem(item);}
 void selectStaff(){Item i=ProgressionContent.AMETHYST_STAFF.get();if(!p.getInventory().getItem(8).is(i)){int n=-1;for(int k=0;k<p.containerMenu.slots.size();k++){var s=p.containerMenu.slots.get(k);if(s.container==p.getInventory()&&s.getItem().is(i)){n=k;break;}}need(n>=0,"actual staff slot");p.containerMenu.clicked(n,8,ClickType.SWAP,p);}p.getInventory().selected=8;need(p.getMainHandItem().is(i),"native staff select");}
 int[] armor(){return p.getInventory().armor.stream().mapToInt(ItemStack::getDamageValue).toArray();}
 float[] organs(){var t=boss.saveWithoutId(new CompoundTag());return new float[]{t.getFloat("OrganHp0"),t.getFloat("OrganHp1"),t.getFloat("OrganHp2")};}
 int elapsed(){try{var f=MoonLord.class.getDeclaredField("age");f.setAccessible(true);return f.getInt(boss);}catch(Exception ex){throw new IllegalStateException(ex);}}
 Vec3 locked(){try{var f=MoonLord.class.getDeclaredField("locked");f.setAccessible(true);return (Vec3)f.get(boss);}catch(Exception ex){throw new IllegalStateException(ex);}}
 void drain(){wire.runPendingTasks();for(int i=0;i<4096;i++){Object x=wire.readOutbound();if(x==null)break;try{
  if(x instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));
  else if(x instanceof ClientboundPlayerPositionPacket q)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(q.getId()));
 }finally{ReferenceCountUtil.release(x);}}}
 boolean approach(){Vec3 a=p.position(),d=FIGHT.subtract(a).multiply(1,0,1);if(d.length()<.18)return true;Vec3 n=a.add(d.normalize().scale(Math.min(.18,d.length())));var at=BlockPos.containing(n);need(w.hasChunkAt(at)&&w.getBlockState(at.below()).isFaceSturdy(w,at.below(),net.minecraft.core.Direction.UP)&&w.noCollision(p,p.getBoundingBox().move(n.subtract(a))),"actual saved dry floor and collision");p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(n.x,n.y,n.z,true));if(p.position().distanceTo(a)>.025){moves++;stalls=0;}else need(++stalls<40,"actual walk stalled");return false;}
 void aim(Vec3 to){var d=to.subtract(p.getEyePosition());p.setYRot((float)Math.toDegrees(Math.atan2(-d.x,d.z)));p.setXRot((float)-Math.toDegrees(Math.atan2(d.y,d.horizontalDistance())));}
 void tick(TickEvent.ServerTickEvent e){if(!running||e.phase!=TickEvent.Phase.END)return;try{
  age++;drain();need(age<1350&&p.isAlive()&&p.getHealth()>=12&&w.getForcedChunks().isEmpty(),"bounded native survival/health/no force");
  if(boss==null||!w.isPositionEntityTicking(p.blockPosition()))return;
  need(boss.isAlive()&&boss.getUUID().equals(ROOT)&&boss.getHealth()==170&&count("lunar_ward")==1&&count("luminite_shard")==1,"original active locked core/reward unchanged");
  if(cold){if(!gotDisk){need(disk!=null&&diskAction==5&&disk.getUUID("UUID").equals(ROOT),"actual saved root loads RECOVERY");
    need(disk.getFloat("Health")==Float.parseFloat(saved.getProperty("health"))&&disk.getInt("CoreGrace")==Integer.parseInt(saved.getProperty("grace")),"saved health/grace");
    for(int i=0;i<3;i++){need(disk.getFloat("OrganHp"+i)==Float.parseFloat(saved.getProperty("hp"+i)),"actual independent eyes preserved");if(saved.containsKey("eye"+i))need(disk.getUUID("TrueEye"+i).toString().equals(saved.getProperty("eye"+i)),"same true eye UUID");}
    gotDisk=true;restoreAt=age;log("COLD_RECOVERY formerBeamAge="+saved.getProperty("age")+" actualDiskAction="+diskAction+" hp="+Arrays.toString(organs()));}
   need(bossHits==0&&boss.action()==5,"no stale committed beam/harm on cold recovery");
   if(age-restoreAt>=16){for(int i=0;i<3;i++)if(saved.containsKey("eye"+i))need(diskEyes.contains(UUID.fromString(saved.getProperty("eye"+i))),"real original eye disk event");finish("PASS_COLD");}return;}
  int[] now=armor();
  if(bossHits>lastBossHits){int min=999,max=0;for(int n=0;n<4;n++){int d=now[n]-armorBefore[n];min=Math.min(min,d);max=Math.max(max,d);}
   if(!thornsProven&&max-min==2&&min>=0){thornsProven=true;log("NATIVE_THORNS actual boss damage + extra armor durability2; deltas before="+Arrays.toString(armorBefore)+" after="+Arrays.toString(now)+" lockedCore="+boss.getHealth());}
   else log("THORNS_NO_SAMPLE armor before="+Arrays.toString(armorBefore)+" after="+Arrays.toString(now));
   lastBossHits=bossHits;}armorBefore=now;
  if(phase==0){if(!approach())return;phase=1;log("ACTUAL_FRONT_STAND "+p.position()+" moves="+moves);}
  if(beforeMagic!=null){if(impacts>0){var nowEyes=organs();int loss=0;for(int j=0;j<3;j++)if(nowEyes[j]<beforeMagic[j])loss++;
    if(loss==1){magicProven=true;log("NATIVE_MAGIC_DAMAGE actual one organ "+Arrays.toString(beforeMagic)+" -> "+Arrays.toString(nowEyes)+" root170");beforeMagic=null;}}
   if(beforeMagic!=null&&age-castAt>30){beforeMagic=null;impacts=0;}}
  if(!magicProven&&beforeMagic==null&&shots<4&&!p.getCooldowns().isOnCooldown(ProgressionContent.AMETHYST_STAFF.get())){
   var parts=boss.getParts();int target=-1;for(int i=0;i<3;i++){if(!boss.canHit(i)||organs()[i]<12)continue;Vec3 aim=parts[i].getBoundingBox().getCenter();if(w.clip(new net.minecraft.world.level.ClipContext(p.getEyePosition(),aim,net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,p)).getType()==HitResult.Type.MISS){target=i;break;}}
   if(target>=0&&PlayerProgression.getMana(p)>=5){selectStaff();aim(parts[target].getBoundingBox().getCenter());beforeMagic=organs();impacts=0;castAt=age;float mana=PlayerProgression.getMana(p);int damage=p.getMainHandItem().getDamageValue();need(p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND).consumesAction()&&PlayerProgression.getMana(p)==mana-5&&p.getMainHandItem().getDamageValue()==damage+1,"native genuine staff cast");shots++;log("MAGIC_CAST actual target="+target+" count="+shots+" mana="+mana+"->"+PlayerProgression.getMana(p));}}
  if(magicProven&&thornsProven&&boss.action()==1&&elapsed()>=23&&elapsed()<=30){need(locked().lengthSqr()>1,"true actual beam lock");var t=boss.saveWithoutId(new CompoundTag());
   saved.setProperty("age",""+elapsed());saved.setProperty("health",""+boss.getHealth());saved.setProperty("grace",""+t.getInt("CoreGrace"));for(int j=0;j<3;j++){saved.setProperty("hp"+j,""+t.getFloat("OrganHp"+j));if(t.hasUUID("TrueEye"+j))saved.setProperty("eye"+j,t.getUUID("TrueEye"+j).toString());}
   saved.setProperty("px",""+p.getX());saved.setProperty("py",""+p.getY());saved.setProperty("pz",""+p.getZ());try(var f=java.nio.file.Files.newOutputStream(java.nio.file.Path.of("observed-moon-checkpoint.properties"))){saved.store(f,"native observational receipt, never loaded into production entity");}
   log("ACTIVE_BEAM_CHECKPOINT same="+ROOT+" realAge="+elapsed()+" lock="+locked()+" eyes="+Arrays.toString(organs()));finish("PASS_WARM");}
 }catch(Throwable t){t.printStackTrace();finish("HOLD "+t);}}
 void finish(String s){running=false;log("END "+s+" magic="+magicProven+" thorns="+thornsProven+" shots="+shots+" bossHits="+bossHits+(p!=null?" hp="+p.getHealth()+" pos="+p.position():""));if(p!=null){w.getServer().getConnection().getConnections().remove(c);w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();p=null;}log("COMPLETE_FOR_STOP");}
}
