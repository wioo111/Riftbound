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
 static final UUID BUYER=UUID.fromString("f2710004-1c5d-4ea9-916e-811882631127"), MERCHANT=UUID.fromString("6c302021-7d3b-406b-9723-02183e2373df");
 record Site(String key,int seed, BlockPos ask, BlockPos buyer, BlockPos merchant,ResourceLocation variant){}
 static final Map<String,Site> CASES=Map.of(
   "lost",new Site("lost",2029,new BlockPos(752,144,249),new BlockPos(767,144,253),new BlockPos(766,144,253),LongNightVillages.LOST),
   "cursed",new Site("cursed",12001,new BlockPos(-573,63,1807),new BlockPos(-573,63,1807),new BlockPos(-573,63,1806),LongNightVillages.CURSED),
   "declining",new Site("declining",735,new BlockPos(161,63,979),new BlockPos(181,63,992),new BlockPos(178,63,990),LongNightVillages.DECLINING));
 ServerLevel w; ServerPlayer buyer;EmbeddedChannel wire; Villager villager;Site site;
 boolean b,wantedLegacy;int timer,afterRequest;boolean active,asked; int trained, lastTrade; boolean nativeReached; int routeIndex; static final List<BlockPos> RESUME_ROUTE=List.of(new BlockPos(179,63,987),new BlockPos(180,63,987),new BlockPos(181,63,987),new BlockPos(181,63,986),new BlockPos(181,63,985),new BlockPos(180,63,985),new BlockPos(179,63,985),new BlockPos(178,63,985),new BlockPos(177,63,985),new BlockPos(176,63,985),new BlockPos(176,63,984),new BlockPos(176,63,983),new BlockPos(176,63,982),new BlockPos(176,63,981),new BlockPos(176,63,980),new BlockPos(176,63,979)); ItemStack old=ItemStack.EMPTY,oldBefore=ItemStack.EMPTY;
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
   w.getChunkSource().move(buyer);require(buyer.position().distanceToSqr(new net.minecraft.world.phys.Vec3(178.30000001192093,63.5625,987.3000000119209))<2,"actual same saved buyer position, no teleport");
   require(buyer.gameMode.getGameModeForPlayer()==GameType.SURVIVAL,"ordinary Survival");
   require(site.key().equals("declining")&&!wantedLegacy,"native declining village only");
   require(count(Items.PAPER)==96&&count(Items.EMERALD)==20&&count(Items.COMPASS)==1,"actual prior four paper trades persisted without injected stock");
   active=true;out("START natural="+site.variant()+" candidate="+b+" original native cartographer only; same cold saved 96paper/20emerald/1compass; no stock added; no test tickets");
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
   buyer.doTick();drain();require(++timer<1400&&buyer.isAlive()&&w.getForcedChunks().isEmpty(),"bounded and zero forced chunks");
   if(timer%20==0){buyer.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(buyer.getX(),buyer.getY(),buyer.getZ(),buyer.onGround()));w.getChunkSource().move(buyer);}
   if(!w.isPositionEntityTicking(site.ask())||!w.isPositionEntityTicking(site.buyer())||!w.isPositionEntityTicking(site.merchant()))return;
   var actual=LongNightVillages.siteAt(w,site.ask());
   if(actual.isEmpty())return;
   require(actual.get().id().equals(site.variant()),"actual loaded authored natural variant");
   if(!(w.getEntity(MERCHANT) instanceof Villager actualMerchant)||!actualMerchant.isAlive()||!w.isPositionEntityTicking(actualMerchant.blockPosition()))return;
   villager=actualMerchant;require(villager.getVillagerData().getProfession()==VillagerProfession.CARTOGRAPHER,"same natural cartographer retains profession");
   if(routeIndex<RESUME_ROUTE.size()){
      if(routeIndex==0)require(villager.getVillagerXp()==8&&villager.getVillagerData().getLevel()==1&&villager.getOffers().stream().anyMatch(o->o.getCostA().is(Items.PAPER)&&o.getUses()==4),"same four original transactions preserve merchant XP and uses");
      BlockPos q=RESUME_ROUTE.get(routeIndex);if(!w.isPositionEntityTicking(q))return;
      require(w.getBlockState(q).getCollisionShape(w,q).isEmpty()&&w.getBlockState(q.above()).getCollisionShape(w,q.above()).isEmpty(),"route clearance "+q);
      var v=net.minecraft.world.phys.Vec3.atBottomCenterOf(q).subtract(buyer.position());
      if(v.horizontalDistance()<.29&&Math.abs(v.y)<.65){out("RESUME_NATIVE_WALK index="+routeIndex+" actual="+buyer.position()+" target="+q);routeIndex++;return;}
      double len=v.horizontalDistance(),f=len<1e-6?0:Math.min(.14,len)/len;
      buyer.move(net.minecraft.world.entity.MoverType.SELF,new net.minecraft.world.phys.Vec3(v.x*f,-.0784,v.z*f));return;
   }

   if(villager.isSleeping())return;
   var delta=villager.position().subtract(buyer.position());
   if(delta.lengthSqr()>6.25||!buyer.hasLineOfSight(villager)){
     double len=delta.horizontalDistance();
     if(len>0.05)buyer.move(net.minecraft.world.entity.MoverType.SELF,new net.minecraft.world.phys.Vec3(delta.x/len*.15,-.0784,delta.z/len*.15));
     return;
   }
   if(!nativeReached){nativeReached=true;out("NATIVE_ORIGINAL_CARTOGRAPHER uuid="+villager.getUUID()+" pos="+villager.blockPosition()+" tier="+villager.getVillagerData().getLevel()+" xp="+villager.getVillagerXp()+" ordinaryReach=true");}
   if(villager.getVillagerData().getLevel()<2){
     if(timer-lastTrade<15)return;
     if(villager.getVillagerXp()>=10)return;
     buyer.interactOn(villager,InteractionHand.MAIN_HAND);
     require(buyer.containerMenu instanceof MerchantMenu,"actual novice cartographer menu");
     var train=(MerchantMenu)buyer.containerMenu; int paper=-1;
     for(int i=0;i<villager.getOffers().size();i++){
       var o=villager.getOffers().get(i);if(o.getCostA().is(Items.PAPER)&&o.getCostB().isEmpty()&&o.getResult().is(Items.EMERALD)&&!o.isOutOfStock()){paper=i;break;}
     }
     require(paper>=0,"actual novice paper for emerald offer");
     int cost=villager.getOffers().get(paper).getCostA().getCount();
     int before=villager.getVillagerXp();ItemStack payment=take(Items.PAPER,cost);
     train.setSelectionHint(paper);train.getSlot(0).set(payment);
     var got=train.getSlot(2).safeTake(1,64,buyer);
     require(got.is(Items.EMERALD)&&!train.getSlot(0).hasItem()&&villager.getVillagerXp()>before,"real paper trade and native merchant XP");
     buyer.getInventory().add(got.copy());trained++;
     out("REAL_NOVICE_TRADE serial="+trained+" paperPaid="+cost+" returned="+got+" xpBefore="+before+" xpAfter="+villager.getVillagerXp());
     buyer.closeContainer();lastTrade=timer;return;
   }
   if(trained>0&&timer-lastTrade<45)return;
   if(!asked){
      require(w.getBlockState(site.buyer().below()).isFaceSturdy(w,site.buyer().below(),net.minecraft.core.Direction.UP)
              &&w.getBlockState(site.buyer()).getCollisionShape(w,site.buyer()).isEmpty(),"observed dry natural staging");
      Wayfinding.request(w,villager.blockPosition(),TARGET);asked=true;afterRequest=timer;return;
   }
   var candidate=Wayfinding.resolve(w,villager.blockPosition(),TARGET);
   if(positive()&&candidate.status()!=Wayfinding.Status.ENTRANCE&&timer-afterRequest<270)return;
   if(!positive()&&(timer-afterRequest<220||"pending".equals(candidate.evidence())))return;
   require(buyer.distanceToSqr(villager)<6.25,"player and actual native seller within ordinary reach");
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
   require(villager.getUUID().equals(MERCHANT)&&villager.getVillagerData().getLevel()>=2&&buyer.distanceToSqr(villager)<6.25,"same original native apprentice in normal reach, no created villager");
   out("NATIVE_APPRENTICE uuid="+villager.getUUID()+" tier="+villager.getVillagerData().getLevel()+" xp="+villager.getVillagerXp()+" actualTrades="+trained);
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
      menu.getSlot(0).set(take(Items.EMERALD,5));menu.getSlot(1).set(take(Items.COMPASS,1));
      var got=menu.getSlot(2).safeTake(1,64,buyer);
      require(TARGET.equals(VillageWayfinding.mapTarget(got))&&MapItem.getSavedData(got,w)!=null
          &&BlockPos.of(got.getTagElement(VillageWayfinding.MAP_TAG).getLong("anchor")).equals(candidate.position())
          &&!menu.getSlot(0).hasItem()&&!menu.getSlot(1).hasItem(),"native payment produces exact map and removes both inputs");
      buyer.getInventory().add(got.copy());
      out((site.key().equals("lost")?"POSITIVE_LOST":"A_FALSE_VARIANT_SOLD")+" variant="+site.variant()+" proof="+candidate+" map="+MapItem.getMapId(got));
   }else{
      require(slot<0&&(!wantedLegacy||ItemStack.isSameItemSameTags(old,buyer.getInventory().getItem(3))),"wrong route absent from sale; held legacy copy unchanged");
      out("B_TRUE_NEGATIVE variant="+site.variant()+" candidate="+candidate+" heldPreserved="+wantedLegacy);
   }
   buyer.closeContainer();stop();
  }catch(Throwable t){out("HOLD "+t);t.printStackTrace();stop();}
 }
 int count(Item item){return buyer.getInventory().items.stream().filter(x->x.is(item)).mapToInt(ItemStack::getCount).sum();}
 ItemStack take(Item item,int n){
  ItemStack result=new ItemStack(item,n);int need=n;
  for(int i=0;i<buyer.getInventory().items.size()&&need>0;i++){
    ItemStack stack=buyer.getInventory().getItem(i);if(!stack.is(item))continue;
    int count=Math.min(need,stack.getCount());buyer.getInventory().removeItem(i,count);need-=count;
  }
  require(need==0,"actual initial payment stock "+item);return result;
 }
 void stop(){
  active=false;if(buyer!=null){w.getServer().getPlayerList().remove(buyer);buyer=null;}
  if(wire!=null){wire.finishAndReleaseAll();wire=null;}out("STOP_NOW");
 }
}
