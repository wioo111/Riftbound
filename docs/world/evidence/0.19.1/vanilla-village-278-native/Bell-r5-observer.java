package privateqa.farrift;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.*;
import net.minecraft.commands.Commands;
import net.minecraft.core.*;
import net.minecraft.network.*;
import net.minecraft.network.protocol.*;
import net.minecraft.network.protocol.game.*;
import net.minecraft.network.protocol.game.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import dev.riftstrata.world.farrift.FarRiftPortal;
@Mod("village278qa") public class Village278QA {
 static final java.util.UUID A=UUID.fromString("27800000-0000-4000-8000-000000000001"),B=UUID.fromString("27800000-0000-4000-8000-000000000002");
 static final BlockPos BELL_SITE=new BlockPos(1322,69,-1830), BELL_STAND=new BlockPos(1324,69,-1830);
 static final String ROOT="Village278Synthetic";
 record Local(ServerPlayer p,EmbeddedChannel ch){}
 final Map<UUID,Local> clients=new HashMap<>();
 BlockPos readyA,readyB;
 ServerLevel w; net.minecraft.world.entity.npc.Villager merchant; boolean sawNight, nightArmed, raidArmed, nightMode; long bellFirst=-1; UUID ghostId; BlockPos bellPos; net.minecraft.world.entity.raid.Raid firstRaid;
 static void need(boolean ok,String detail){if(!ok)throw new AssertionError(detail);}
 public Village278QA(){MinecraftForge.EVENT_BUS.register(this);}
 Local join(UUID id,BlockPos p){
  MinecraftServer server=w.getServer();var actor=new ServerPlayer(server,w,new GameProfile(id,"QA278"+(id.equals(A)?"A":"B")));
  actor.moveTo(p.getX()+.5,p.getY(),p.getZ()+.5,0,0);
  var wire=new Connection(PacketFlow.SERVERBOUND);var ch=new EmbeddedChannel(wire);wire.setProtocol(ConnectionProtocol.PLAY);ch.runPendingTasks();
  server.getPlayerList().placeNewPlayer(wire,actor);server.getConnection().getConnections().add(wire);
  need(actor.gameMode.getGameModeForPlayer()==GameType.SURVIVAL,"survival");
  return new Local(actor,ch);
 }
 static boolean work(net.minecraft.world.entity.npc.Villager v){return v.getBrain().isActive(net.minecraft.world.entity.schedule.Activity.WORK);}
 void trade(ServerPlayer p){
  need(p.distanceToSqr(merchant)<16&&p.hasLineOfSight(merchant),"actual merchant close and visible");
  p.interactOn(merchant,InteractionHand.MAIN_HAND);
 }
 static List<String> offers(net.minecraft.world.entity.npc.Villager v){
  return v.getOffers().stream().map(o->o.createTag().toString()).toList();
 }
 @SubscribeEvent public void commands(RegisterCommandsEvent e){
  for(String arm:List.of("join","joinnight","ready","readynight","competition","bellraid","bellrepeat","raidwatch","nightauto","nightwatch","nextday"))
   e.getDispatcher().register(Commands.literal("village278"+arm).requires(c->c.hasPermission(4)&&c.getEntity()==null)
    .then(Commands.argument("pos",net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos()).executes(c->{
     try{w=c.getSource().getLevel().getServer().overworld();
      need(w.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).normalize().getFileName().toString().equals(ROOT),"isolation");
      run(arm,net.minecraft.commands.arguments.coordinates.BlockPosArgument.getBlockPos(c,"pos"));
     }catch(Throwable t){System.out.println("QA278_HOLD "+arm+" "+t);}
     return 1;
    })));
 }
 boolean standFloor(BlockPos p){var s=w.getBlockState(p.below());return s.isFaceSturdy(w,p.below(),Direction.UP)||(p.equals(BELL_STAND)&&s.is(Blocks.DIRT_PATH));}
 @SubscribeEvent public void observedBell(net.minecraftforge.event.VanillaGameEvent e){
  if(w!=null&&e.getLevel()==w&&e.getVanillaEvent()==net.minecraft.world.level.gameevent.GameEvent.BLOCK_CHANGE&&BlockPos.containing(e.getEventPosition()).equals(BELL_SITE)&&w.getBlockEntity(BELL_SITE) instanceof net.minecraft.world.level.block.entity.BellBlockEntity b)System.out.println("QA278_BELL_EVENT ticks="+b.ticks+" shaking="+b.shaking+" game="+w.getGameTime());
 }
 boolean standTicking(BlockPos p){return w.hasChunkAt(p)&&w.isPositionEntityTicking(p);}
 boolean readyFloor(BlockPos p){return standFloor(p)&&w.getBlockState(p).isAir()&&w.getBlockState(p.above()).isAir();}
 void run(String arm,BlockPos at)throws Exception{
  if(arm.equals("ready")||arm.equals("readynight")){
   need(readyA==null&&clients.isEmpty(),"one pre-join native readiness watch");
   readyA=at.immutable();readyB=arm.equals("readynight")?new BlockPos(1297,71,-1827):readyA;
   System.out.println("QA278_STANDS_WAITING a="+readyA+" b="+readyB);return;
  }
  if(arm.equals("join")||arm.equals("joinnight")){
   need(clients.isEmpty(),"fresh actors only");
   need(w.hasChunkAt(at)&&w.isPositionEntityTicking(at),"native initial village position entity-ticking");
   need(standFloor(at)
    &&w.getBlockState(at).isAir()&&w.getBlockState(at.above()).isAir(),"validated dry supported initial stand");
   nightMode=arm.equals("joinnight"); BlockPos next=nightMode?new BlockPos(1297,71,-1827):at; need(w.hasChunkAt(next)&&w.isPositionEntityTicking(next)&&standFloor(next)&&w.getBlockState(next).isAir()&&w.getBlockState(next.above()).isAir(),"B actual dry stand"); clients.put(A,join(A,at));clients.put(B,join(B,next));System.out.println("QA278_JOIN actual PlayerList");return;
  }
  need(clients.size()==2,"native players ready");var a=clients.get(A).p();var b=clients.get(B).p();
  if(arm.equals("raidwatch")) { need(w.isVillage(a.blockPosition())&&w.getRaidAt(at)==null,"actual village/no existing raid before Bad Omen"); raidArmed=true;System.out.println("QA278_RAID_ARMED");return; }
  if(arm.equals("nightauto")) { need(merchant!=null&&merchant.isAlive()&&Math.floorDiv(w.getDayTime(),24000L)==2,"same merchant and forecast day setup");nightArmed=true;System.out.println("QA278_NIGHT_ARMED");return; }
  if(arm.equals("competition")){
   var carts=w.getEntitiesOfClass(net.minecraft.world.entity.npc.Villager.class,new AABB(at).inflate(2),
    v->v.getVillagerData().getProfession()==net.minecraft.world.entity.npc.VillagerProfession.CARTOGRAPHER);
   need(carts.size()==1,"unique resident cartographer");merchant=carts.get(0);
   need(merchant.getUUID().equals(UUID.fromString("7b38fd77-eac8-408a-a3e1-806ea083e837"))&& w.isPositionEntityTicking(merchant.blockPosition()),"exact native saved resident and entity ticking");
   trade(a);need(merchant.getTradingPlayer()==a&&a.containerMenu instanceof net.minecraft.world.inventory.MerchantMenu,"first native ownership");
   var before=offers(merchant);need(!before.isEmpty(),"ordinary offers");
   if(nightMode){a.closeContainer();System.out.println("QA278_NIGHT_RESIDENT real initial menu uuid="+merchant.getUUID());return;}
   trade(b);need(merchant.getTradingPlayer()==a&&!(b.containerMenu instanceof net.minecraft.world.inventory.MerchantMenu)&&offers(merchant).equals(before),"no offer mutation/no steal by B");
   a.closeContainer();need(merchant.getTradingPlayer()==null,"actual menu close released owner");
   trade(b);need(merchant.getTradingPlayer()==b&&b.containerMenu instanceof net.minecraft.world.inventory.MerchantMenu&&offers(merchant).equals(before),"B opens same offers only after release");
   b.closeContainer();System.out.println("QA278_PASS competition uuid="+merchant.getUUID());return;
  }
  if(arm.equals("bellraid")||arm.equals("bellrepeat")){
   need(w.hasChunkAt(at)&&w.getBlockEntity(at) instanceof net.minecraft.world.level.block.entity.BellBlockEntity,"native bell");
   var bell=(net.minecraft.world.level.block.entity.BellBlockEntity)w.getBlockEntity(at);
   var raid=w.getRaidAt(at);need(raid!=null&&raid.isActive(),"actual active raid required");
   var ghosts=w.getEntitiesOfClass(net.minecraft.world.entity.monster.Monster.class,new AABB(at).inflate(5),
    m->"riftstrata:wraith".equals(net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getKey(m.getType()).toString()));
   need(ghosts.size()==1,"one existing loaded wraith");
   var ghost=ghosts.get(0);var flee=ghost.getClass().getDeclaredField("fleeTicks");flee.setAccessible(true);

   need(Vec3.atCenterOf(at).distanceToSqr(a.getEyePosition())<20,"bell reach");
   var state=w.getBlockState(at);
   need(at.equals(BELL_SITE)&&state.getValue(BellBlock.ATTACHMENT)==net.minecraft.world.level.block.state.properties.BellAttachType.FLOOR&&state.getValue(BellBlock.FACING)==Direction.EAST,"exact natural floor bell east");
   need(Math.abs(a.getY()-68.9375)<.065&&BlockPos.containing(a.getX(),69,a.getZ()).equals(BELL_STAND),"native path feet at calibrated east stand: "+a.position());
   var eye=a.getEyePosition(); BlockHitResult hit=null;
   choose: for(double y:new double[]{.25,.375,.50,.60,.63,.66,.69,.74})for(double z:new double[]{.375,.5,.625}){
    var ray=w.clip(new ClipContext(eye,Vec3.atLowerCornerOf(at).add(.5,y,z),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,a));
    if(ray.getType()==HitResult.Type.BLOCK&&ray.getBlockPos().equals(at)&&ray.getDirection()==Direction.EAST&&ray.getLocation().y-at.getY()<=.8123999834060669){hit=ray;break choose;}
   }
   need(hit!=null,"native east bell ray absent: eye="+eye+" bell="+state);
   var stat=net.minecraft.stats.Stats.CUSTOM.get(net.minecraft.stats.Stats.BELL_RING);
   int pre=a.getStats().getValue(stat);
   System.out.println("QA278_BELL_AIM arm="+arm+" pose="+a.position()+" face="+hit.getDirection()+" at="+hit.getLocation()+" ghost="+ghost.getUUID()+" ghostPos="+ghost.position()+" raid="+raid.isActive()+" stat="+pre);
   if(arm.equals("bellraid")){
    need(!bell.shaking&&flee.getInt(ghost)==0,"fresh vanilla bell and wraith");
    var r=a.gameMode.useItemOn(a,w,a.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
    System.out.println("QA278_BELL_RESULT first result="+r+" consumes="+r.consumesAction()+" shaking="+bell.shaking+" ticks="+bell.ticks+" flee="+flee.getInt(ghost)+" statDelta="+(a.getStats().getValue(stat)-pre));
    need(r.consumesAction()&&bell.shaking&&flee.getInt(ghost)==40&&a.getStats().getValue(stat)==pre+1,"first actual bell and reveal");
    bellFirst=w.getGameTime(); ghostId=ghost.getUUID();bellPos=at;firstRaid=raid;
    need(sameDeadline(at),"bell starts original cooldown");
    System.out.println("QA278_BELL_FIRST tick="+bellFirst);return;
   }
   long elapsed=w.getGameTime()-bellFirst;int before=flee.getInt(ghost);
   need(elapsed>0&&elapsed<26&&before>0&&before<40&&at.equals(bellPos)&&ghost.getUUID().equals(ghostId)&&raid==firstRaid,"retry actual later tick, same ghost/bell/raid");
   var r=a.gameMode.useItemOn(a,w,a.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
   System.out.println("QA278_BELL_RESULT repeat result="+r+" shaking="+bell.shaking+" ticks="+bell.ticks+" flee="+flee.getInt(ghost)+" before="+before+" sameDeadline="+sameDeadline(at)+" statDelta="+(a.getStats().getValue(stat)-pre));
   need(r.consumesAction()&&a.getStats().getValue(stat)==pre+1&&sameDeadline(at)&&flee.getInt(ghost)==before&&w.getRaidAt(at)==raid&&raid.isActive(),"real repeat does not renew cooldown/reveal or replace active raid");
   System.out.println("QA278_PASS bellrepeat raidActive elapsed="+elapsed+" flee="+before);return;
  }
  need(merchant!=null&&merchant.isAlive(),"same resident captured by competition");
  if(arm.equals("nightwatch")){
   var phase=dev.riftstrata.encounter.BloodNight.phase(w);
   need(phase==dev.riftstrata.encounter.BloodNight.Phase.RISING||phase==dev.riftstrata.encounter.BloodNight.Phase.DEEP,"real Blood Night phase");
   sawNight=true;System.out.println("QA278_NIGHT witness="+merchant.getUUID()+" phase="+phase+" time="+w.getDayTime());return;
  }
  need(sawNight&&w.isDay()&&dev.riftstrata.encounter.BloodNight.phase(w)==dev.riftstrata.encounter.BloodNight.Phase.NONE&&work(merchant),"same actual resident resumes vanilla WORK after blood night");
  trade(a);need(merchant.getTradingPlayer()==a&&a.containerMenu instanceof net.minecraft.world.inventory.MerchantMenu&&!offers(merchant).isEmpty(),"same resident true next-day trade");
  a.closeContainer();System.out.println("QA278_PASS nextday "+merchant.getUUID());
 }
 boolean sameDeadline(BlockPos at)throws Exception{
  var c=dev.riftstrata.world.longnight.VillageNightDefense.class.getDeclaredField("ACTIVE");c.setAccessible(true);
  var value=((Map<?,?>)c.get(null)).get(w);var b=value.getClass().getDeclaredField("bells");b.setAccessible(true);
  return Long.valueOf(bellFirst+26).equals(((Map<?,?>)b.get(value)).get(at.asLong()));
 }
 @SubscribeEvent public void tick(TickEvent.ServerTickEvent e){
  if(e.phase!=TickEvent.Phase.END)return;
  if(readyA!=null){
   boolean a=standTicking(readyA), b=standTicking(readyB);
   if(a&&b){
    boolean fa=readyFloor(readyA),fb=readyFloor(readyB);
    System.out.println((fa&&fb?"QA278_STANDS_READY":"QA278_HOLD stands geometry")+" a="+readyA+" b="+readyB+" aTicking="+a+" bTicking="+b+" aFloor="+fa+" bFloor="+fb+" tick="+w.getGameTime());
    readyA=null;readyB=null;
   }else if(w.getGameTime()%40==0) System.out.println("QA278_STANDS_TICKING a="+a+" b="+b+" tick="+w.getGameTime());
  }
  try {
   if(raidArmed) { var raid=w.getRaidAt(new BlockPos(1322,69,-1830)); if(raid!=null&&raid.isActive()){raidArmed=false;System.out.println("QA278_RAID_ACTIVE actual vanilla raid tick="+w.getGameTime());} }
   if(nightArmed&&w.getGameTime()%10==0){
    need(merchant.isAlive(),"resident survived blood night");
    long clock=w.getDayTime(); var phase=dev.riftstrata.encounter.BloodNight.phase(w);
    if(!sawNight&&clock>=61000&&clock<72000&&(phase==dev.riftstrata.encounter.BloodNight.Phase.RISING||phase==dev.riftstrata.encounter.BloodNight.Phase.DEEP)){sawNight=true;System.out.println("QA278_NIGHT actual "+phase+" clock="+clock+" uuid="+merchant.getUUID());}
    if(clock>=80000)throw new AssertionError("until day3 WORK timeout; sawNight="+sawNight+" merchant="+merchant.position()+" work="+work(merchant));
    if(sawNight&&clock>=72000&&w.isDay()&&phase==dev.riftstrata.encounter.BloodNight.Phase.NONE&&work(merchant)) for(Local l:clients.values()){
     var actor=l.p(); if(actor.distanceToSqr(merchant)>=16||!actor.hasLineOfSight(merchant))continue;
     trade(actor); if(!(actor.containerMenu instanceof net.minecraft.world.inventory.MerchantMenu menu))continue;
     need(merchant.getTradingPlayer()==actor,"native next-day owner");int i=0;boolean paid=false;
     for(var offer:merchant.getOffers()){
      if(!offer.isOutOfStock()&&offer.getCostA().is(Items.GLASS_PANE)&&offer.getCostB().isEmpty()&&offer.getResult().is(Items.EMERALD)){
       int old=offer.getUses(); need(actor.getInventory().add(offer.getCostA().copy()),"controlled ordinary panes only");
       menu.setSelectionHint(i);menu.tryMoveItems(i);menu.clicked(2,0,net.minecraft.world.inventory.ClickType.PICKUP,actor);
       need(offer.getUses()==old+1&&menu.getCarried().is(Items.EMERALD),"native paid next day"); paid=true; break;
      }i++;
     }
     actor.closeContainer();need(paid,"ordinary glass offer not found");nightArmed=false;System.out.println("QA278_PASS nextday WORK paid uuid="+merchant.getUUID()+" clock="+clock);break;
    }
   }
  }catch(Throwable t){nightArmed=false;raidArmed=false;System.out.println("QA278_HOLD autonomous "+t);}
  for(Local l:clients.values()){
   l.ch().runPendingTasks(); Object o;ClientboundPlayerPositionPacket tp=null;
   while((o=l.ch().readOutbound())!=null)try{
    if(o instanceof ClientboundPlayerPositionPacket x)tp=x;
    if(o instanceof ClientboundKeepAlivePacket k)l.p().connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));
   }finally{io.netty.util.ReferenceCountUtil.release(o);}
   if(tp!=null)l.p().connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(tp.getId()));
  }
 }
}
