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
 static final String ROOT="Village278Synthetic";
 record Local(ServerPlayer p,EmbeddedChannel ch){}
 final Map<UUID,Local> clients=new HashMap<>();
 static final BlockPos STATION_STAND=new BlockPos(1298,71,-1829), STATION_TABLE=new BlockPos(1297,71,-1826);
 BlockPos readyA,readyB,expectedStation;
 long stationBegin=-1, workBefore=-1;
 boolean stationReady;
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
  for(String arm:List.of("join","joinnight","ready","readynight","competition","bellraid","bellrepeat","raidwatch","nightbind","nightstation","nightauto","nightwatch","nextday"))
   e.getDispatcher().register(Commands.literal("village278"+arm).requires(c->c.hasPermission(4)&&c.getEntity()==null)
    .then(Commands.argument("pos",net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos()).executes(c->{
     try{w=c.getSource().getLevel().getServer().overworld();
      need(w.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).normalize().getFileName().toString().equals(ROOT),"isolation");
      run(arm,net.minecraft.commands.arguments.coordinates.BlockPosArgument.getBlockPos(c,"pos"));
     }catch(Throwable t){System.out.println("QA278_HOLD "+arm+" "+t);}
     return 1;
    })));
 }
 boolean standTicking(BlockPos p){return w.hasChunkAt(p)&&w.isPositionEntityTicking(p);}
 boolean readyFloor(BlockPos p){return w.getBlockState(p.below()).isFaceSturdy(w,p.below(),Direction.UP)&&w.getBlockState(p).isAir()&&w.getBlockState(p.above()).isAir();}
 void run(String arm,BlockPos at)throws Exception{
  if(arm.equals("ready")||arm.equals("readynight")){
   need(readyA==null&&clients.isEmpty(),"one pre-join native readiness watch");
   readyA=at.immutable();readyB=arm.equals("readynight")?STATION_STAND:readyA;
   System.out.println("QA278_STANDS_WAITING a="+readyA+" b="+readyB);return;
  }
  if(arm.equals("join")||arm.equals("joinnight")){
   need(clients.isEmpty(),"fresh actors only");
   need(w.hasChunkAt(at)&&w.isPositionEntityTicking(at),"native initial village position entity-ticking");
   need(w.getBlockState(at.below()).isFaceSturdy(w,at.below(),Direction.UP)
    &&w.getBlockState(at).isAir()&&w.getBlockState(at.above()).isAir(),"validated dry supported initial stand");
   nightMode=arm.equals("joinnight"); BlockPos next=nightMode?STATION_STAND:at; need(w.hasChunkAt(next)&&w.isPositionEntityTicking(next)&&w.getBlockState(next.below()).isFaceSturdy(w,next.below(),Direction.UP)&&w.getBlockState(next).isAir()&&w.getBlockState(next.above()).isAir(),"B actual dry stand"); clients.put(A,join(A,at));clients.put(B,join(B,next));System.out.println("QA278_JOIN actual PlayerList");return;
  }
  need(clients.size()==2,"native players ready");var a=clients.get(A).p();var b=clients.get(B).p();
  if(arm.equals("raidwatch")) { need(w.isVillage(a.blockPosition())&&w.getRaidAt(at)==null,"actual village/no existing raid before Bad Omen"); raidArmed=true;System.out.println("QA278_RAID_ARMED");return; }
  if(arm.equals("nightbind")) {
   need(nightMode&&merchant==null,"fresh separate night arm");
   var target=UUID.fromString("2516337d-3a79-4461-aece-be40dfcb5bd0");
   var e=w.getEntity(target);
   need(e instanceof net.minecraft.world.entity.npc.Villager,"known natural resident loaded: "+target+" found="+e);
   merchant=(net.minecraft.world.entity.npc.Villager)e;
   need(merchant.isAlive()&&w.isPositionEntityTicking(merchant.blockPosition())&&merchant.getVillagerData().getProfession()==net.minecraft.world.entity.npc.VillagerProfession.CARTOGRAPHER&&!offers(merchant).isEmpty()&&merchant.distanceToSqr(Vec3.atCenterOf(at))<64*64,"same actual loaded cartographer and ordinary offers");
   System.out.println("QA278_NIGHT_RESIDENT UUID-bound uuid="+target+" pos="+merchant.position()+" job="+merchant.getBrain().getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.JOB_SITE));return;
  }
  if(arm.equals("nightstation")){
   need(nightMode&&stationBegin==-1&&merchant!=null&&merchant.isAlive()&&at.equals(STATION_TABLE)&&w.isDay(),"daytime station setup once");
   var job=merchant.getBrain().getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.JOB_SITE);
   need(job.isPresent(), "original saved JOB_SITE required; never place, claim or edit a table");
   var gp=job.get();
   need(gp.dimension()==w.dimension() && gp.pos().equals(STATION_TABLE) && stationPoi(), "actual claimed vanilla cartography POI");
   expectedStation=gp.pos();
   System.out.println("QA278_STATION_REUSE existing JOB_SITE="+gp+"; no placement or brain edit");
   stationBegin=w.getGameTime();return;
  }
  if(arm.equals("nightauto")) { need(stationReady,"native job station precontrol passed"); need(merchant!=null&&merchant.isAlive()&&Math.floorDiv(w.getDayTime(),24000L)==2,"same merchant and forecast day setup");nightArmed=true;System.out.println("QA278_NIGHT_ARMED");return; }
  if(arm.equals("competition")){
   var carts=w.getEntitiesOfClass(net.minecraft.world.entity.npc.Villager.class,new AABB(at).inflate(2),
    v->v.getVillagerData().getProfession()==net.minecraft.world.entity.npc.VillagerProfession.CARTOGRAPHER);
   need(carts.size()==1,"unique resident cartographer");merchant=carts.get(0);
   need(merchant.getUUID().equals(UUID.fromString("2516337d-3a79-4461-aece-be40dfcb5bd0"))&& w.isPositionEntityTicking(merchant.blockPosition()),"exact native saved resident and entity ticking");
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
   var shape=w.getBlockState(at).getShape(w,at);
   var eye=a.getEyePosition(); BlockHitResult hit=null;
   for(double y:new double[]{.25,.375,.50,.60}){
    var ray=w.clip(new ClipContext(eye,Vec3.atLowerCornerOf(at).add(.5,y,.5),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,a));
    if(ray.getType()==HitResult.Type.BLOCK&&ray.getBlockPos().equals(at)&&ray.getDirection().getAxis().isHorizontal()){hit=ray;break;}
   }
   need(hit!=null,"native side ray");
   if(arm.equals("bellraid")){
    need(!bell.shaking&&flee.getInt(ghost)==0,"fresh vanilla bell and wraith");
    var r=a.gameMode.useItemOn(a,w,a.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
    need(r.consumesAction()&&bell.shaking&&flee.getInt(ghost)==40,"first actual bell and reveal");
    bellFirst=w.getGameTime(); ghostId=ghost.getUUID();bellPos=at;firstRaid=raid;
    need(sameDeadline(at),"bell starts original cooldown");
    System.out.println("QA278_BELL_FIRST tick="+bellFirst);return;
   }
   long elapsed=w.getGameTime()-bellFirst;int before=flee.getInt(ghost);
   need(elapsed>0&&elapsed<26&&before>0&&before<40&&at.equals(bellPos)&&ghost.getUUID().equals(ghostId)&&raid==firstRaid,"retry actual later tick, same ghost/bell/raid");
   var r=a.gameMode.useItemOn(a,w,a.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
   need(r.consumesAction()&&sameDeadline(at)&&flee.getInt(ghost)==before&&w.getRaidAt(at)==raid&&raid.isActive(),"real repeat does not renew cooldown/reveal or replace active raid");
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
 long lastWorked(){return merchant.getBrain().getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.LAST_WORKED_AT_POI).orElse(-1L);}
 boolean stationPoi(){return standTicking(STATION_TABLE)&&w.getBlockState(STATION_TABLE).is(Blocks.CARTOGRAPHY_TABLE)&&w.getPoiManager().getType(STATION_TABLE).map(h->h.is(net.minecraft.world.entity.ai.village.poi.PoiTypes.CARTOGRAPHER)).orElse(false);}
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
   if(stationBegin>=0&&!stationReady&&w.getGameTime()%10==0){
    var job=merchant.getBrain().getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.JOB_SITE);
    need(merchant.isAlive(),"resident died before blood night");
    if(w.getGameTime()-stationBegin>=1800){stationBegin=-2;throw new AssertionError("vanilla job acquisition/work timeout job="+job+" expected="+expectedStation+" resident="+merchant.position());}
    long last=lastWorked();
    if(w.getGameTime()%100==0)System.out.println("QA278_STATION_TRACE actualJob="+job+" expected="+expectedStation+" WORK="+work(merchant)+" lastWorked="+last+" resident="+merchant.position());
    if(job.isPresent()&&job.get().dimension()==w.dimension()&&job.get().pos().equals(expectedStation)&&stationPoi()
        &&work(merchant)&&last>=stationBegin&&merchant.distanceToSqr(Vec3.atCenterOf(STATION_TABLE))<16){
      workBefore=last;stationReady=true;
      System.out.println("QA278_STATION_READY native JOB_SITE and WORK uuid="+merchant.getUUID()+" job="+job.get()+" clock="+w.getDayTime()+" lastWorked="+workBefore);
    }
   }
   if(nightArmed&&w.getGameTime()%10==0){
    need(merchant.isAlive(),"resident survived blood night");
    if(w.getGameTime()%200==0)System.out.println("QA278_NIGHT_TRACE clock="+w.getDayTime()+" pos="+merchant.position()+" entityTicking="+w.isPositionEntityTicking(merchant.blockPosition())+" work="+work(merchant)+" job="+merchant.getBrain().getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.JOB_SITE)+" Anear="+clients.get(A).p().distanceToSqr(merchant)+" Bnear="+clients.get(B).p().distanceToSqr(merchant));
    long clock=w.getDayTime(); var phase=dev.riftstrata.encounter.BloodNight.phase(w);
    if(!sawNight&&clock>=61000&&clock<72000&&(phase==dev.riftstrata.encounter.BloodNight.Phase.RISING||phase==dev.riftstrata.encounter.BloodNight.Phase.DEEP)){sawNight=true;System.out.println("QA278_NIGHT actual "+phase+" clock="+clock+" uuid="+merchant.getUUID());}
    if(clock>=80000)throw new AssertionError("until day3 WORK timeout; sawNight="+sawNight+" merchant="+merchant.position()+" work="+work(merchant));
    if(sawNight&&clock>=72000&&w.isDay()&&phase==dev.riftstrata.encounter.BloodNight.Phase.NONE&&work(merchant)&&lastWorked()>workBefore&&stationPoi()&&merchant.distanceToSqr(Vec3.atCenterOf(STATION_TABLE))<16) for(Local l:clients.values()){
     var actor=l.p(); if(actor.distanceToSqr(merchant)>=16||!actor.hasLineOfSight(merchant))continue;
     trade(actor); if(!(actor.containerMenu instanceof net.minecraft.world.inventory.MerchantMenu menu))continue;
     need(merchant.getTradingPlayer()==actor,"native next-day owner");int i=0;boolean paid=false;
     for(var offer:merchant.getOffers()){
      if(!offer.isOutOfStock()&&(offer.getCostA().is(Items.PAPER)||offer.getCostA().is(Items.GLASS_PANE))&&offer.getCostB().isEmpty()&&offer.getResult().is(Items.EMERALD)){
       int old=offer.getUses(); var cost=offer.getCostA().copy(); int paidCount=cost.getCount();
       need(actor.getInventory().countItem(cost.getItem())==0 && actor.getInventory().add(cost.copy()),"controlled exact ordinary trade input");
       menu.setSelectionHint(i);menu.tryMoveItems(i);menu.clicked(2,0,net.minecraft.world.inventory.ClickType.PICKUP,actor);
       need(offer.getUses()==old+1&&menu.getCarried().is(Items.EMERALD)&&menu.getCarried().getCount()==1
           &&menu.getSlot(0).getItem().isEmpty()&&actor.getInventory().countItem(cost.getItem())==0,"native exact debit and emerald credit");
       System.out.println("QA278_NATIVE_ORDINARY_DEBIT item="+cost.getItem()+" paid="+paidCount+" uses="+old+"->"+offer.getUses()+" result=1xemerald");
       paid=true; break;
      }i++;
     }
     actor.closeContainer();need(paid,"ordinary paper or glass offer not found");nightArmed=false;System.out.println("QA278_PASS nextday WORK paid uuid="+merchant.getUUID()+" clock="+clock+" workBefore="+workBefore+" lastWorked="+lastWorked()+" job="+STATION_TABLE);break;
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
