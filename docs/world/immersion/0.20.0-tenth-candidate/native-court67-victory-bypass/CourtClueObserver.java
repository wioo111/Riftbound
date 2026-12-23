package privateqa.court67;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.network.*;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;

@Mod("riftwild275qa")
public final class CourtClueObserver {
 static final UUID WINNER=UUID.fromString("64646400-0000-4000-8000-000000000064"), FRESH=UUID.fromString("64646700-0000-4000-8000-000000000067");
 static final BlockPos LAMP=new BlockPos(368,85,462), BLOCKER=new BlockPos(367,85,467);
 static final Vec3 STAND=new Vec3(367.5,85,464.5);
 static final int[][] ROUTE={{11,1,9},{12,1,9},{12,1,10},{12,1,11},{12,1,12},{12,2,13},{12,2,14},{11,2,14},{10,2,14},{9,2,14},{8,2,14},{8,2,13},{8,1,12},{8,1,11}};
 ServerLevel w; ServerPlayer p; EmbeddedChannel wire; Connection connection; int tick,stage,entered,particles,hints,checks; boolean ready,done; int heldSlot=-1,originalSlot;
 public CourtClueObserver(){if(Boolean.getBoolean("court67qa")){var b=MinecraftForge.EVENT_BUS;b.addListener(this::start);b.addListener(this::tick);}}
 static void out(String s){System.out.println("COURT67 "+s);}
 void need(boolean b,String why){checks++;if(!b)throw new IllegalStateException(why);}
 void start(ServerStartedEvent e){w=e.getServer().getLevel(ResourceKey.create(Registries.DIMENSION,new ResourceLocation("riftstrata:far_rift")));need(w!=null&&w.getSeed()==2029,"known natural seed");join(FRESH,"Court67Pre");go(1);}
 void go(int n){stage=n;entered=tick;}
 void join(UUID id,String name){
  var server=w.getServer();p=new ServerPlayer(server,w,new GameProfile(id,name));p.moveTo(STAND.x,STAND.y,STAND.z,0,0);
  connection=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(connection);connection.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();
  server.getPlayerList().placeNewPlayer(connection,p);server.getConnection().getConnections().add(connection);p.setGameMode(GameType.SURVIVAL);
  // Setup only: place each synthetic observer at the same real stand. No adventure victory or path is synthesized.
  p.teleportTo(w,STAND.x,STAND.y,STAND.z,Set.of(),0,0);w.getChunkSource().move(p);ready=false;
 }
 void disconnect(){if(p!=null){w.getServer().getPlayerList().remove(p);w.getServer().getConnection().getConnections().remove(connection);wire.finishAndReleaseAll();p=null;}}
 void drain(){wire.runPendingTasks();wire.runScheduledPendingTasks();for(int i=0;i<8192;i++){Object x=wire.readOutbound();if(x==null)break;
  if(x instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));
  else if(x instanceof ClientboundPlayerPositionPacket a){p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(a.getId()));ready=true;}
  else if(x instanceof ClientboundLevelParticlesPacket)particles++;
  else if(x instanceof ClientboundSystemChatPacket a&&a.overlay()&&a.content().getContents() instanceof TranslatableContents tr&&tr.getKey().equals("riftstrata.court_bypass.revealed"))hints++;
  else if(x instanceof ClientboundSetActionBarTextPacket a&&a.getText().getContents() instanceof TranslatableContents tr&&tr.getKey().equals("riftstrata.court_bypass.revealed"))hints++;
  ReferenceCountUtil.release(x);
 }}
 boolean victory(){var a=w.getServer().getAdvancements().getAdvancement(new ResourceLocation("riftstrata:court_lord_defeated"));return a!=null&&p.getAdvancements().getOrStartProgress(a).isDone();}
 boolean loaded(){return w.getForcedChunks().isEmpty()&&w.isPositionEntityTicking(LAMP)&&w.isPositionEntityTicking(BLOCKER)&&w.getChunkSource().getChunkNow(23,28)!=null&&w.getChunkSource().getChunkNow(22,29)!=null;}
 void canonical(){var structure=w.registryAccess().registryOrThrow(Registries.STRUCTURE).get(new ResourceLocation("riftstrata:far_rift/sites/collapsed_palace"));var root=w.getChunkSource().getChunkNow(23,28).getStartForStructure(structure);need(root!=null&&root.isValid()&&root.getPieces().size()==1,"true original native canonical start");need(w.getBlockState(LAMP).is(Blocks.SEA_LANTERN)&&w.getBlockState(LAMP.below()).is(Blocks.SMOOTH_BASALT),"actual canonical lamp");}
 void emptyHand(){for(int i=0;i<9;i++)if(p.getInventory().getItem(i).isEmpty()){p.getInventory().selected=i;return;}throw new IllegalStateException("no original empty hotbar slot");}
 void click(String label,boolean expected){
  emptyHand();p.setShiftKeyDown(true);need(p.distanceToSqr(Vec3.atCenterOf(LAMP))<=25,"ordinary reachable lamp");
  drain();hints=particles=0;
  var result=p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atCenterOf(LAMP).add(0,.5,0),Direction.UP,LAMP,false));
  drain();p.setShiftKeyDown(false);
  out("CLICK "+label+" actor="+p.getUUID()+" victory="+victory()+" result="+result+" particles="+particles+" hints="+hints);
  need(hints==(expected?1:0),"exact path feedback "+label);
  need(expected?particles>=1&&particles<=8:particles==0,"bounded actual targeted packets "+label);
  need(p.getMainHandItem().isEmpty(),"empty hand retained");
 }
 void geometry(){int samples=0;
  for(int i=0;i<ROUTE.length;i++){
   int[] a=ROUTE[i];BlockPos pos=new BlockPos(376-a[2],84+a[1],456+a[0]);
   need(w.getBlockState(pos.below()).is(Blocks.END_STONE)||w.getBlockState(pos.below()).is(Blocks.SMOOTH_BASALT),"real path native support "+pos);
   need(w.noCollision(EntityType.PLAYER.getDimensions().makeBoundingBox(pos.getX()+.5,pos.getY(),pos.getZ()+.5)),"native body "+pos);samples++;
   if(i>0){int[] b=ROUTE[i-1];int bx=376-b[2],by=84+b[1],bz=456+b[0],hi=Math.max(by,pos.getY());
    // Step-up is a normal jump/step geometry check; continuous horizontal sweep at upper floor height.
    for(int k=0;k<=8;k++){double t=k/8d;need(w.noCollision(EntityType.PLAYER.getDimensions().makeBoundingBox(bx+.5+(pos.getX()-bx)*t,hi,bz+.5+(pos.getZ()-bz)*t)),"native swept path "+pos+" t="+t);samples++;}
   }
  }out("GEOMETRY path="+ROUTE.length+" samples="+samples+" actual collision feasibility; not conducted human walk");
 }
 void block(){
  need(w.getBlockState(BLOCKER).isAir(),"natural path mouth still air");originalSlot=p.getInventory().selected;
  for(int i=0;i<9;i++)if(p.getInventory().getItem(i).isEmpty()){heldSlot=i;break;}
  need(heldSlot>=0,"spare slot");p.getInventory().selected=heldSlot;p.getInventory().setItem(heldSlot,new ItemStack(Items.STONE)); // explicit one test placement material, original loot untouched
  var floor=BLOCKER.below();need(p.distanceToSqr(Vec3.atCenterOf(floor))<20.25,"legal placement distance");
  var hit=new BlockHitResult(Vec3.atCenterOf(floor).add(0,.5,0),Direction.UP,floor,false);
  var res=p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
  need(res.consumesAction()&&p.getMainHandItem().isEmpty()&&w.getBlockState(BLOCKER).is(Blocks.STONE),"ordinary native use consumed one blocker");
  out("BLOCK actual native placement "+BLOCKER+" consumed=1");
 }
 void unblock(){need(p.distanceToSqr(Vec3.atCenterOf(BLOCKER))<20.25,"legal removal distance");need(p.gameMode.destroyBlock(BLOCKER)&&w.getBlockState(BLOCKER).isAir(),"native player break restored natural mouth");out("UNBLOCK actual player break");}
 void finish(boolean pass,String why){done=true;out("RESULT pass="+pass+" checks="+checks+" reason="+why);disconnect();out("COMPLETE_FOR_STOP");}
 void tick(TickEvent.ServerTickEvent e){if(done||p==null||e.phase!=TickEvent.Phase.END)return;try{tick++;drain();need(tick<500&&p.isAlive()&&p.level()==w,"bounded same actual actor");if(!ready||!loaded()||tick-entered<20)return;
  if(stage==1){canonical();geometry();need(!victory(),"unvictorious real new actor");click("BEFORE_NO_VICTORY",false);disconnect();join(WINNER,"Court64Stock");go(2);return;}
  if(stage==2){canonical();need(victory(),"actual cold same winner advancement");need(p.getInventory().countItem(Items.EMERALD)>=3&&p.getInventory().countItem(Items.IRON_INGOT)>=5,"original actual reward retained");click("AFTER_GENUINE_VICTORY",true);geometry();block();go(3);return;}
  if(stage==3){click("BLOCKED_PLAYER_CONSTRUCTION",false);unblock();go(4);return;}
  if(stage==4){click("RESTORED_PLAYER_ROUTE",true);geometry();need(victory()&&p.getInventory().countItem(Items.EMERALD)>=3&&p.getInventory().countItem(Items.IRON_INGOT)>=5,"winner and original reward remain");finish(true,"same natural palace before/after advancement plus actual blockage/recovery");}
 }catch(Throwable t){t.printStackTrace();finish(false,t.toString());}}
}
