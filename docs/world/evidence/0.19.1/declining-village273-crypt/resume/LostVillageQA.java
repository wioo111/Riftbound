package privateqa.lostchart;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.*;
import dev.riftstrata.world.longnight.LongNightVillages;
import dev.riftstrata.world.wayfinding.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.network.*;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.*;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;

@Mod("lostchart271qa")
public final class LostVillageQA {
 static final ResourceLocation TARGET=new ResourceLocation("riftstrata","lost_village");
 static final UUID BUYER=UUID.fromString("f2710002-1c5d-4ea9-916e-811882631127"), MERCHANT=UUID.fromString("f2710002-1c5d-4ea9-916e-811882631128");
 record Site(String key,int seed, BlockPos ask, BlockPos buyer, BlockPos merchant,ResourceLocation variant){}
 static final Map<String,Site> CASES=Map.of(
   "lost",new Site("lost",2029,new BlockPos(752,144,249),new BlockPos(767,144,253),new BlockPos(766,144,253),LongNightVillages.LOST),
   "cursed",new Site("cursed",12001,new BlockPos(-573,63,1807),new BlockPos(-573,63,1807),new BlockPos(-573,63,1806),LongNightVillages.CURSED),
   "declining",new Site("declining",735,new BlockPos(161,63,979),new BlockPos(161,63,979),new BlockPos(162,63,979),LongNightVillages.DECLINING));
 ServerLevel w; ServerPlayer buyer;EmbeddedChannel wire; Villager villager;Site site;
 boolean b,wantedLegacy;int timer,afterRequest;boolean active,asked; ItemStack old=ItemStack.EMPTY,oldBefore=ItemStack.EMPTY;
 public LostVillageQA(){
  if(Boolean.getBoolean("lostchart271.activate")){
   MinecraftForge.EVENT_BUS.addListener(this::start);MinecraftForge.EVENT_BUS.addListener(this::tick);
  }
 }
 static void out(String s){System.out.println("LOST_CHART271 "+s);}
 static void require(boolean v,String s){if(!v)throw new IllegalStateException(s);}
 boolean positive(){return site.key().equals("lost")||!b&&!wantedLegacy;}
 void start(ServerStartedEvent event){
  try{
   var s=event.getServer();
   require(s.getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().equals("LostChart271Synthetic"),"private clone only");
   w=s.overworld();site=CASES.get(System.getProperty("lostchart271.site"));b=Boolean.getBoolean("lostchart271.candidate");
   wantedLegacy=Boolean.getBoolean("lostchart271.legacy");require(site!=null&&w.getSeed()==site.seed()&&w.getForcedChunks().isEmpty(),"fixed natural world and zero forced chunks");
   if(wantedLegacy){
    require(b&&!site.key().equals("lost"),"legacy only for wrong sites on B");
    var saved=s.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(BUYER+".dat").toFile();
    var data=NbtIo.readCompressed(saved);
    for(Tag t:data.getList("Inventory",Tag.TAG_COMPOUND)){
      if(t instanceof CompoundTag c && c.getByte("Slot")==3){old=ItemStack.of(c);break;}
    }
    oldBefore=old.copy();require(TARGET.equals(VillageWayfinding.mapTarget(old)),"physical old A-purchased map loaded without changing it");
    var p=BlockPos.of(old.getTagElement(VillageWayfinding.MAP_TAG).getLong("anchor"));
    require(w.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4)==null,"wrong old entrance genuinely unloaded at first decision");
    require(!VillageWayfinding.isOfferInvalidated(w,old)&&VillageWayfinding.chart(w,site.ask(),TARGET).isEmpty(),
         "unloaded old map neither invalidated nor admitted as fresh verified sale");
    out("LEGACY_UNLOADED_OK unchanged mapId="+MapItem.getMapId(old)+" anchor="+p);
   }
   buyer=new ServerPlayer(s,w,new GameProfile(BUYER,"LostChartProbe271"));
   var at=site.buyer();buyer.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,0,0);
   var c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();
   s.getPlayerList().placeNewPlayer(c,buyer);s.getConnection().getConnections().add(c);
   buyer.teleportTo(w,at.getX()+.5,at.getY(),at.getZ()+.5,0,0);w.getChunkSource().move(buyer);
   require(buyer.gameMode.getGameModeForPlayer()==GameType.SURVIVAL,"ordinary Survival");
   active=true;out("START natural="+site.variant()+" candidate="+b+" synthetic vanilla merchant only; no test tickets");
  }catch(Throwable t){out("HOLD start "+t);stop();}
 }
 void drain(){
  wire.runPendingTasks();Object q;
  while((q=wire.readOutbound())!=null)try{
   if(q instanceof ClientboundPlayerPositionPacket pos)buyer.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(pos.getId()));
   else if(q instanceof ClientboundKeepAlivePacket keep)buyer.connection.handleKeepAlive(new ServerboundKeepAlivePacket(keep.getId()));
  }finally{ReferenceCountUtil.release(q);}
 }
 void tick(TickEvent.ServerTickEvent e){
  if(e.phase!=TickEvent.Phase.END||!active)return;
  try{
   buyer.doTick();drain();require(++timer<3500&&buyer.isAlive()&&w.getForcedChunks().isEmpty(),"bounded and zero forced chunks");
   if(timer%20==0){buyer.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(buyer.getX(),buyer.getY(),buyer.getZ(),buyer.onGround()));w.getChunkSource().move(buyer);}
   if(v273>0){run273();return;}
   if(arm273.equals("resume")){resume273();return;}
   if(!w.isPositionEntityTicking(site.ask())||!w.isPositionEntityTicking(site.buyer())||!w.isPositionEntityTicking(site.merchant()))return;
   var actual=LongNightVillages.siteAt(w,site.ask());
   if(actual.isEmpty())return;
   require(actual.get().id().equals(site.variant()),"actual loaded authored natural variant");
   if(!asked){
      require(w.getBlockState(site.buyer().below()).isFaceSturdy(w,site.buyer().below(),net.minecraft.core.Direction.UP)
              &&w.getBlockState(site.buyer()).getCollisionShape(w,site.buyer()).isEmpty(),"observed dry natural staging");
      Wayfinding.request(w,site.ask(),TARGET);asked=true;afterRequest=timer;return;
   }
   var candidate=Wayfinding.resolve(w,site.ask(),TARGET);
   if(positive()&&candidate.status()!=Wayfinding.Status.ENTRANCE&&timer-afterRequest<270)return;
   if(!positive()&&(timer-afterRequest<220||"pending".equals(candidate.evidence())))return;
   require(buyer.distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(site.merchant()))<12,"player and native seller within ordinary reach");
   if(wantedLegacy){
     require(VillageWayfinding.isOfferInvalidated(w,old),"real wrong loaded variant rejects the legacy offer");
     require(!Wayfinding.isDemolished(w,TARGET,BlockPos.of(old.getTagElement(VillageWayfinding.MAP_TAG).getLong("anchor"))),"metadata mismatch not physical demolition");
     require(ItemStack.isSameItemSameTags(old,oldBefore)&&ItemStack.isSameItemSameTags(old,buyer.getInventory().getItem(3)),
             "original held map exists with exact unchanged anchor and id");
   }
   if(positive()){
      require(candidate.status()==Wayfinding.Status.ENTRANCE
         &&candidate.evidence().equals(b?"verified_lost_village":"verified_village"),"observed natural entrance with actual proof "+candidate);
      require(LongNightVillages.siteAt(w,candidate.position()).map(s->s.id().equals(site.variant())).orElse(false),
         "issued candidate actually points at the loaded resident variant");
   }else require(candidate.status()!=Wayfinding.Status.ENTRANCE,"wrong variant cannot publish entrance "+candidate);
   if(w.getEntity(MERCHANT) instanceof Villager prior)villager=prior;
   if(villager==null){
     villager=EntityType.VILLAGER.create(w);require(villager!=null,"registered vanilla cartographer fixture");
     villager.setUUID(MERCHANT);var at=site.merchant();villager.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,0,0);
     villager.setVillagerData(new VillagerData(VillagerType.PLAINS,VillagerProfession.CARTOGRAPHER,2));
     villager.setNoAi(true);villager.setPersistenceRequired();require(w.addFreshEntity(villager),"native fixture joined");
   }
   buyer.interactOn(villager,InteractionHand.MAIN_HAND);
   require(buyer.containerMenu instanceof MerchantMenu,"actual original merchant menu present");
   var menu=(MerchantMenu)buyer.containerMenu;var list=villager.getOffers();
   int slot=-1;for(int i=0;i<list.size();i++){
      if(TARGET.equals(VillageWayfinding.mapTarget(list.get(i).getResult()))){require(slot<0,"never more than one target offer");slot=i;}
   }
   if(positive()){
      require(slot>=0,"actual Lost Village Chart sold");var offer=list.get(slot);
      require(offer.getBaseCostA().is(Items.EMERALD)&&offer.getCostA().getCount()==5&&offer.getCostB().is(Items.COMPASS),"exact five emeralds and compass");
      menu.setSelectionHint(slot);
      menu.getSlot(0).set(new ItemStack(Items.EMERALD,5));menu.getSlot(1).set(new ItemStack(Items.COMPASS));
      var got=menu.getSlot(2).safeTake(1,64,buyer);
      require(TARGET.equals(VillageWayfinding.mapTarget(got))&&MapItem.getSavedData(got,w)!=null
          &&BlockPos.of(got.getTagElement(VillageWayfinding.MAP_TAG).getLong("anchor")).equals(candidate.position())
          &&!menu.getSlot(0).hasItem()&&!menu.getSlot(1).hasItem(),"native payment produces exact map and removes both inputs");
      buyer.getInventory().setItem(3,got.copy());
      out((site.key().equals("lost")?"POSITIVE_LOST":"A_FALSE_VARIANT_SOLD")+" variant="+site.variant()+" proof="+candidate+" map="+MapItem.getMapId(got));
   }else{
      require(slot<0&&(!wantedLegacy||ItemStack.isSameItemSameTags(old,buyer.getInventory().getItem(3))),"wrong route absent from sale; held legacy copy unchanged");
      out("B_TRUE_NEGATIVE variant="+site.variant()+" candidate="+candidate+" heldPreserved="+wantedLegacy);
   }
   buyer.closeContainer();if(b&&site.key().equals("declining")&&Boolean.getBoolean("declining273.combine")){require(w.getEntity(MERCHANT)==villager,"only controlled seller discarded");villager.discard();begin273();return;}stop();
  }catch(Throwable t){out("HOLD "+t);t.printStackTrace();stop();}
 }
 void stop(){
  active=false;if(buyer!=null){w.getServer().getPlayerList().remove(buyer);buyer=null;}
  if(wire!=null){wire.finishAndReleaseAll();wire=null;}out("STOP_NOW");
 }
 final UUID D1=UUID.fromString("645a364d-b5be-4b93-8562-e1589ee3ea92"), D2=UUID.fromString("22643575-06a2-4f07-8ccc-847ea0b39050");
 final BlockPos BAR273=new BlockPos(167,59,995), LIP273=new BlockPos(166,61,991);
 final String arm273=System.getProperty("declining273.geometry","A");
 final Set<UUID> observed273=new HashSet<>(); long loot273, movedSince273;
 boolean cryptDry273(){
   for(int x=165;x<=169;x++)for(int y=59;y<=60;y++)for(int z=991;z<=996;z++)
     if(!w.getFluidState(new BlockPos(x,y,z)).isEmpty())return false;
   return true;
 }
 final List<BlockPos> walk273=new ArrayList<>();
 int v273,at273,idle273; long day273,stage273; double vy273; boolean crypt273;
 void begin273(){
   require(w.getSeed()==735&&villager.isRemoved()&&buyer.getInventory().isEmpty(),"controlled seller removed and no payment/map/inventory");
   require(Set.of("A","B","fresh").contains(arm273),"exact geometry arm");
   var lip=w.getBlockState(LIP273);var seal=w.getBlockState(LIP273.above());
   require(seal.is(net.minecraft.world.level.block.Blocks.COBBLESTONE)&&cryptDry273(),"actual dry native cellar and full overhead seal");
   require(arm273.equals("fresh")?lip.isAir():lip.is(net.minecraft.world.level.block.Blocks.COBBLESTONE),"expected actual native throat for "+arm273);
   if(arm273.equals("B")){
     require(w.setBlockAndUpdate(LIP273,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState())
       &&w.getBlockState(LIP273).isAir()&&w.getBlockState(LIP273.above()).equals(seal),"only one test-controlled air block on disposable B save");
     out("DECLINING273_B_CONTROLLED_ONE_BLOCK old="+lip+" air="+w.getBlockState(LIP273)+" overhead="+seal+" pos="+LIP273);
   }
   var cache=w.getBlockEntity(BAR273);require(cache!=null&&cache.saveWithoutMetadata().getString("LootTable").equals("riftstrata:chests/long_night/crypt"),"native unopened root tomb cache");
   loot273=cache.saveWithoutMetadata().getLong("LootTableSeed");
   require(arm273.equals("fresh")||loot273==-7147484035237769695L,"exact saved old-origin loot seed");
   movedSince273=w.getGameTime();
   out("DECLINING273_GEOMETRY arm="+arm273+" lip="+w.getBlockState(LIP273)+" overhead="+seal+" lootSeed="+loot273);
   for(int x=161;x<=165;x++)walk273.add(new BlockPos(x,63,979));
   for(int z=980;z<=986;z++)walk273.add(new BlockPos(165,63,z));
   int[] h={63,62,61,60,60,59,59,59,59,59};
   for(int i=0;i<h.length;i++)walk273.add(new BlockPos(166,h[i],986+i));
   int n=walk273.size(); for(int i=n-2;i>=0;i--)walk273.add(walk273.get(i));
   for(var p:walk273)require(w.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4)!=null&&w.getFluidState(p).isEmpty()&&w.getFluidState(p.above()).isEmpty()&&w.getBlockState(p).getCollisionShape(w,p).isEmpty()&&w.getBlockState(p.above()).getCollisionShape(w,p.above()).isEmpty()&&w.getBlockState(p.below()).isFaceSturdy(w,p.below(),net.minecraft.core.Direction.UP),"saved route collision/dry support "+p);
   v273=1;out("DECLINING273_MAIN_ROUTE_START stations="+walk273.size()+" native survival, no interim teleport/door interaction");
 }
 List<Villager> population273(){
   var box=new net.minecraft.world.phys.AABB(156,51,970,201,85,1008);
   var list=w.getEntitiesOfClass(Villager.class,box,Villager::isAlive);
   var ids=new HashSet<UUID>();for(var x:list)ids.add(x.getUUID());
   require(list.size()==2&&ids.size()==2&&!ids.contains(MERCHANT),"only two original residents and no duplicate: "+ids+" count="+list.size());
   if(arm273.equals("fresh")&&observed273.isEmpty())observed273.addAll(ids);
   require(ids.equals(arm273.equals("fresh")?observed273:Set.of(D1,D2)),"same original residents across observations");return list;
 }
 void clock273(int next,long when){
   v273=next;stage273=w.getGameTime();w.setDayTime(when);
   out("DECLINING273_CONTROLLED_CLOCK phase="+next+" dayTime="+when+" gameTime="+stage273+" mob/rules/brain unchanged");
 }
 void run273(){
   if(v273==1){
     if(at273==walk273.size()){
       require(crypt273&&buyer.position().distanceTo(net.minecraft.world.phys.Vec3.atBottomCenterOf(walk273.get(0)))<.15,"actual crypt visit and return to same dock");
       var b=w.getBlockEntity(BAR273);require(b!=null&&b.saveWithoutMetadata().getLong("LootTableSeed")==loot273&&cryptDry273(),"original crypt cache unopen and chamber still dry");
       out("DECLINING273_MAIN_ROUNDTRIP pos="+buyer.position()+" HP="+buyer.getHealth()+" stations="+at273);
       day273=(Math.floorDiv(w.getDayTime(),24000L)+1)*24000L;clock273(2,day273+2200);return;
     }
     var p=walk273.get(at273);var to=net.minecraft.world.phys.Vec3.atBottomCenterOf(p);var d=to.subtract(buyer.position());
     if(d.horizontalDistance()<.085&&Math.abs(d.y)<.10){
       if(p.equals(new BlockPos(166,59,995))){
         var b=w.getBlockEntity(BAR273);var hit=w.clip(new ClipContext(buyer.getEyePosition(),net.minecraft.world.phys.Vec3.atCenterOf(BAR273),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,buyer));
         require(b!=null&&hit.getBlockPos().equals(BAR273)&&b.saveWithoutMetadata().getString("LootTable").equals("riftstrata:chests/long_night/crypt")&&b.saveWithoutMetadata().getLong("LootTableSeed")==loot273,"real reachable untouched crypt cache before return");
         crypt273=true;out("DECLINING273_CRYPT_REAL visible="+hit.getBlockPos()+" actor="+buyer.position());
       }
       out("DECLINING273_WALK index="+at273+" actor="+buyer.position()+" hp="+buyer.getHealth());
       at273++;idle273=0;return;
     }
     if(++idle273>55){
       require(arm273.equals("A")&&!crypt273&&at273==17&&p.equals(LIP273.below(2))
         &&Math.abs(buyer.getX()-166.5)<.12&&Math.abs(buyer.getY()-60)<.11&&buyer.getZ()>990.50&&buyer.getZ()<990.82
         &&w.getBlockState(LIP273).is(net.minecraft.world.level.block.Blocks.COBBLESTONE),
         "unexpected collision failure arm="+arm273+" station="+p+" actor="+buyer.position());
       out("DECLINING273_A_LIP_REPRO nativePos="+buyer.position()+" station="+p+" ticks="+idle273+" noCryptVisit="+!crypt273);
       stop();return;
     }
     if(buyer.onGround()){vy273=d.y>.45?.42:-.0784;} else vy273=Math.max(-.5,(vy273-.08)*.98);
     double len=d.horizontalDistance(),f=len<.000001?0:Math.min(.13,len)/len;buyer.move(net.minecraft.world.entity.MoverType.SELF,new net.minecraft.world.phys.Vec3(d.x*f,vy273,d.z*f));return;
   }
   long age=w.getGameTime()-stage273;require(age<900,"natural residents did not reach requested phase "+v273);
   if(age<30||age%10!=0)return;
   var residents=arm273.equals("resume")?freshIds273():population273(); if(residents.isEmpty())return;
   boolean asleep=residents.stream().allMatch(x->x.isSleeping()&&x.getSleepingPos().filter(p->w.getBlockState(p).is(net.minecraft.world.level.block.Blocks.WHITE_BED)).isPresent());
   boolean awake=residents.stream().noneMatch(Villager::isSleeping);
   if((v273==3&&!asleep)||(v273!=3&&!awake))return;
   out("DECLINING273_RESIDENTS phase="+v273+" actualTicks="+age+" data="+residents.stream().map(x->x.getUUID()+":"+x.blockPosition()+":sleep="+x.getSleepingPos()+":job="+x.getBrain().getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.JOB_SITE)).toList());
   if(v273==2)clock273(3,day273+12400);
   else if(v273==3)clock273(4,day273+24000+650);
   else if(arm273.equals("resume")){var b=w.getBlockEntity(BAR273); require(cryptDry273()&&b!=null&&b.saveWithoutMetadata().getLong("LootTableSeed")==-7147484035237769695L,"same cellar remains dry and cache unchanged"); out("DECLINING273_RESUME_PASS originalFreshResidents=true nativeDayNightDay=true noRouteOrMerchantReplay=true");stop();}
   else{require(!arm273.equals("A")&&cryptDry273()&&w.getGameTime()-movedSince273>=300&&buyer.getInventory().isEmpty(),"not baseline, remained dry >=300 ticks, no shop payments/cache opened");
     out("DECLINING273_PASS actualDayNightDay=true twoOriginalResidents=true mainExit=true chamberStillDry=true normalTicks="+(w.getGameTime()-movedSince273));stop();}
 }

 final List<UUID> freshResidents273=List.of(UUID.fromString("8e299653-695e-4bd9-b950-c7f28a1caff0"),UUID.fromString("6c302021-7d3b-406b-9723-02183e2373df"));
 List<Villager> freshIds273(){
   var list=new ArrayList<Villager>();
   for(var id:freshResidents273){var ent=w.getEntity(id);if(ent==null)return List.of();
     require(ent instanceof Villager && ent.isAlive() && ent.distanceToSqr(178.5,63,989.5)<72*72,"exact living native resident in bounded loaded neighborhood "+id);
     if(!w.isPositionEntityTicking(ent.blockPosition()))return List.of();list.add((Villager)ent);
   }
   return list;
 }
 void resume273(){
   require(timer<500,"timed out loading the same two natural residents");
   if(timer<50||!w.isPositionEntityTicking(site.ask()))return;
   var residents=freshIds273();if(residents.size()!=2)return;
   var origin=LongNightVillages.siteAt(w,site.ask());require(origin.isPresent()&&origin.get().id().equals(LongNightVillages.DECLINING)&&w.getBlockState(LIP273).isAir()&&w.getEntity(MERCHANT)==null,"same generated village; no new fixtures");
   var b=w.getBlockEntity(BAR273);require(b!=null&&b.saveWithoutMetadata().getString("LootTable").equals("riftstrata:chests/long_night/crypt")&&b.saveWithoutMetadata().getLong("LootTableSeed")==-7147484035237769695L&&cryptDry273(),"same original unopened crypt");
   day273=Math.floorDiv(w.getDayTime(),24000L)*24000L;require(w.getDayTime()-day273<10000,"same saved morning resumed");v273=2;stage273=w.getGameTime();
   out("DECLINING273_RESUME_COLD_REOPEN originalIds="+residents.stream().map(Villager::getUUID).toList()+" actualDayTime="+w.getDayTime()+" noRouteReplay=true noMerchant=true");
 }
}
