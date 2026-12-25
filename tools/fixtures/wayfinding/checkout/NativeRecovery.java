package privateqa.wayfindingcheckout;

import com.mojang.authlib.GameProfile;
import dev.riftstrata.world.wayfinding.VillageWayfinding;
import dev.riftstrata.world.wayfinding.WayfindingRegionRead;
import io.netty.channel.embedded.EmbeddedChannel;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.*;
import net.minecraft.server.level.*;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.npc.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.trading.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.chunk.storage.RegionFileStorage;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.common.Mod;

/** Controlled native server transactions. No natural merchant, client, or real-world/player save is claimed. */
@Mod("privateqa_recoverynative")
public final class NativeRecovery {
    private ServerLevel w;private ServerPlayer p;private Villager v;private EmbeddedChannel wire;
    private MerchantMenu m;private MerchantOffer o;private int cues;private Component lastCue;
    private final ChunkPos far=new ChunkPos(320514,-321733);
    private CompletableFuture<Void> io;private Path regionFile;private WayfindingRegionRead.Absence absence;
    private final ChunkPos adjacent=new ChunkPos(far.x+1,far.z);
    private CompletableFuture<Void> ioOrphan;private Path orphan;private WayfindingRegionRead.Absence orphanProbe;
    private boolean done,negativePassed;int age;private Path worldDir;
    private final boolean chart=Boolean.getBoolean("qa.riftstrata.chart");
    private ChunkPos expected;private Path targetRegion;private BlockPos origin;
    private static final net.minecraft.resources.ResourceLocation TOWN=new net.minecraft.resources.ResourceLocation("riftstrata","wild_badlands_settlement");
    public NativeRecovery(){if(Boolean.getBoolean("qa.riftstrata.checkout"))MinecraftForge.EVENT_BUS.addListener(this::tick);}
    /** Optional read-only observer in a separately provisioned private client/server QA world.
     * It never feeds a command, opens a container, changes inventory, loads a chunk or creates a player. */
    @net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid="privateqa_recoverynative")
    public static final class DeepRecordObserver{
        private record Open(BlockPos at,long tick,net.minecraft.resources.ResourceLocation table,net.minecraft.resources.ResourceLocation dest,boolean owned){}
        private static final Map<ServerPlayer,Open> waiting=new WeakHashMap<>();
        private static boolean allowed(ServerPlayer p){
            if(!Boolean.getBoolean("qa.riftstrata.observeDeepRecords")||p.isCreative()||p.isSpectator()
                    ||p instanceof net.minecraftforge.common.util.FakePlayer||!p.isAlive()
                    ||!p.serverLevel().dimension().equals(Level.OVERWORLD))return false;
            var name=p.serverLevel().getServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName();
            return name!=null&&name.toString().equals("PrivateWayfindingDeepRecord");
        }
        @net.minecraftforge.eventbus.api.SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.LOWEST)
        public static void click(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock e){
            if(!(e.getEntity() instanceof ServerPlayer p)||!allowed(p)||e.getHand()!=net.minecraft.world.InteractionHand.MAIN_HAND)return;
            waiting.remove(p);var l=p.serverLevel();var at=e.getPos();
            var c=l.getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4);
            if(c==null||!(c.getBlockEntity(at) instanceof net.minecraft.world.level.block.entity.BarrelBlockEntity b)
                ||p.getEyePosition().distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(at))>36)return;
            var sealed=b.saveWithoutMetadata();if(!sealed.contains("LootTable",net.minecraft.nbt.Tag.TAG_STRING))return;
            var t=net.minecraft.resources.ResourceLocation.tryParse(sealed.getString("LootTable"));if(t==null||!t.getNamespace().equals("riftstrata"))return;
            String target=switch(t.getPath()){case "chests/wilderness/reshape_mine_deep"->"ancient_waystation";case "chests/wilderness/reshape_court_relic"->"far_rift_ring";default->null;};if(target==null)return;
            if(!dev.riftstrata.world.wayfinding.Wayfinding.nativeDeepRecordSource(l,at,t)){log("HOLD_DEEP_RECORD noNativeRootOrClip "+at+" "+t);return;}
            var dest=new net.minecraft.resources.ResourceLocation("riftstrata",target);boolean owned=false;
            for(int i=0;i<p.getInventory().getContainerSize();i++)if(dest.equals(VillageWayfinding.fieldTarget(p.getInventory().getItem(i)))){owned=true;break;}
            waiting.put(p,new Open(at.immutable(),l.getGameTime(),t,dest,owned));
        }
        @net.minecraftforge.eventbus.api.SubscribeEvent
        public static void open(net.minecraftforge.event.entity.player.PlayerContainerEvent.Open e){
            if(!(e.getEntity() instanceof ServerPlayer p)||!allowed(p))return;var plan=waiting.remove(p);if(plan==null)return;
            var l=p.serverLevel();var at=plan.at();var c=l.getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4);
            if(l.getGameTime()<plan.tick()||l.getGameTime()-plan.tick()>2||c==null||!(e.getContainer() instanceof ChestMenu menu)
                ||!(c.getBlockEntity(at) instanceof net.minecraft.world.level.block.entity.BarrelBlockEntity b)||menu.getContainer()!=b
                ||b.saveWithoutMetadata().contains("LootTable")){log("HOLD_DEEP_RECORD menuOrUnpackMismatch "+at);return;}
            int ordinary=0,notes=0;String item="none";
            for(int i=0;i<b.getContainerSize();i++){var stack=b.getItem(i);if(stack.isEmpty())continue;
                if(plan.dest().equals(VillageWayfinding.fieldTarget(stack))){notes+=stack.getCount();item=net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();}
                else ordinary+=stack.getCount();
            }
            log((notes==(plan.owned()?0:1)&&ordinary>0?"PASS_DEEP_RECORD ":"HOLD_DEEP_RECORD ")+plan.table()+" pos="+at+" target="+plan.dest()
                +" priorOwned="+plan.owned()+" notes="+notes+" noteType="+item+" stockItems="+ordinary+" nativeSealedToOpened=true firstDiscoveryUnassessed=true");
        }
    }
    /** A real connected survival observer. It never moves a player, creates a chart, chooses a seed,
     * issues a command, opens a menu, mutates a block, inventory or travel record. */
    @net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid="privateqa_recoverynative")
    public static final class NaturalRoutes{
        private record Source(BlockPos at,long tick,String table){}
        private record OpenBox(Source source,int menu,Map<CompoundTag,Integer> prior,List<ItemStack> originals){}
        private record Brush(BlockPos at,long tick,long root,ItemStack seen){}
        private static final class Journey{
            final net.minecraft.resources.ResourceLocation target;final ItemStack held;final BlockPos start;final Long chartRoot;boolean started;BlockPos door,farPoint;long root=-1,last;net.minecraft.world.phys.Vec3 previous;boolean discontinuous,throughRift;
            Journey(net.minecraft.resources.ResourceLocation t,ItemStack it,BlockPos a,Long r){target=t;held=it.copy();start=a;chartRoot=r;}
        }
        private static final Map<ServerPlayer,Source> clicked=new WeakHashMap<>();
        private static final Map<ServerPlayer,OpenBox> boxes=new WeakHashMap<>();
        private static final Map<ServerPlayer,Brush> brushes=new WeakHashMap<>();
        private record PendingTrade(ItemStack result,int startTick){}
        private static final Map<ServerPlayer,PendingTrade> pendingTrade=new WeakHashMap<>();
        private static final Map<ServerPlayer,ItemStack> found=new WeakHashMap<>();
        private static final Map<ServerPlayer,Journey> journeys=new WeakHashMap<>();
        static boolean enabled(ServerPlayer p){
            if(!Boolean.getBoolean("qa.riftstrata.naturalRoutes")||!p.isAlive()||p.isCreative()||p.isSpectator()||p.connection==null||!p.connection.isAcceptingMessages()
               ||p instanceof net.minecraftforge.common.util.FakePlayer||!p.serverLevel().players().contains(p))return false;
            var name=p.serverLevel().getServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName();
            return name!=null&&name.toString().equals("PrivateNaturalWayfinding");
        }
        static Map<CompoundTag,Integer> carried(ServerPlayer p){
            var all=new ArrayList<ItemStack>();for(int i=0;i<p.getInventory().getContainerSize();i++)all.add(p.getInventory().getItem(i));
            return records(all);
        }
        static Map<CompoundTag,Integer> records(List<ItemStack> items){
            var map=new HashMap<CompoundTag,Integer>();for(var item:items)if(VillageWayfinding.fieldTarget(item)!=null){var tag=item.save(new CompoundTag());tag.putByte("Count",(byte)1);map.merge(tag,item.getCount(),Integer::sum);}return map;
        }
        static void acquired(ServerPlayer p,ItemStack item,String source){
            var t=VillageWayfinding.fieldTarget(item);if(t==null)return;
            found.put(p,item.copy());log("OBSERVED_NATURAL_ACQUISITION player="+p.getUUID()+" target="+t+" source="+source+" item="+item.save(new CompoundTag()));
        }
        @net.minecraftforge.eventbus.api.SubscribeEvent
        public static void trades(net.minecraftforge.event.entity.player.TradeWithVillagerEvent e){
            if(!(e.getEntity() instanceof ServerPlayer p)||!enabled(p)||!(e.getAbstractVillager() instanceof Villager v)
                ||v.getVillagerData().getProfession()!=VillagerProfession.CARTOGRAPHER||v.getTradingPlayer()!=p)return;
            var o=e.getMerchantOffer();var out=o.getResult();var target=VillageWayfinding.fieldTarget(out);if(target==null)return;
            var proof=out.getTagElement(VillageWayfinding.MAP_TAG);if(proof==null)return;
            var spec=MapItem.getSavedData(out,p.serverLevel());var anchor=BlockPos.of(proof.getLong("anchor"));
            var dec=out.getTag().getList("Decorations",net.minecraft.nbt.Tag.TAG_COMPOUND);
            boolean correct=spec!=null&&spec.dimension.equals(Level.OVERWORLD)&&dec.size()==1&&dec.getCompound(0).getDouble("x")==anchor.getX()&&dec.getCompound(0).getDouble("z")==anchor.getZ();
            var poi=v.getBrain().getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.JOB_SITE).orElse(null);
            boolean table=poi!=null&&poi.dimension().equals(p.serverLevel().dimension())&&p.serverLevel().getChunkSource().getChunkNow(poi.pos().getX()>>4,poi.pos().getZ()>>4)!=null
                &&p.serverLevel().getBlockState(poi.pos()).is(net.minecraft.world.level.block.Blocks.CARTOGRAPHY_TABLE);
            log("OBSERVED_NATURAL_TRADE target="+target+" villager="+v.getUUID()+" level="+v.getVillagerData().getLevel()+" realJobBlock="+table
                +" markerMatches="+correct+" kind="+(VillageWayfinding.isSurvey(out)?"AREA":"ENTRANCE")+" priceA="+o.getCostA()+" priceB="+o.getCostB()+" nativeUses="+o.getUses());
            // Do not say the buyer has the chart merely from the native result event; track real inventory afterwards.
            if(correct&&dev.riftstrata.world.wayfinding.WayfindingMerchantCheckout.currentlySaleable(p.serverLevel(),out))
                pendingTrade.put(p,new PendingTrade(out.copy(),p.tickCount));
        }
        @net.minecraftforge.eventbus.api.SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.LOWEST)
        public static void click(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock e){
            if(!(e.getEntity() instanceof ServerPlayer p)||!enabled(p)||e.getHand()!=net.minecraft.world.InteractionHand.MAIN_HAND)return;
            var l=p.serverLevel();var at=e.getPos();var c=l.getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4);if(c==null)return;var be=c.getBlockEntity(at);
            if(be instanceof net.minecraft.world.level.block.entity.BrushableBlockEntity b&&e.getItemStack().is(Items.BRUSH)){
                var root=dev.riftstrata.world.lostvillage.LostVillageProductionStructure.loadedFinalInstance(l,c).orElse(null);
                if(root==null||!Set.of(new BlockPos(70,32,17),new BlockPos(98,32,11)).contains(root.local(at)))return;
                if(!c.getBlockState(at).is(net.minecraft.world.level.block.Blocks.SUSPICIOUS_GRAVEL)||!c.getBlockState(at.below()).is(net.minecraft.world.level.block.Blocks.MOSSY_COBBLESTONE))return;
                var saved=b.saveWithoutMetadata();if(!"riftstrata:archaeology/village".equals(saved.getString("LootTable")))return;
                if(p.getEyePosition().distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(at))>36)return;
                brushes.put(p,new Brush(at.immutable(),l.getGameTime(),root.root().toLong(),ItemStack.EMPTY));return;
            }
            if(be instanceof net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity b){
                var raw=b.saveWithoutMetadata();
                if(raw.contains("LootTable",net.minecraft.nbt.Tag.TAG_STRING))clicked.put(p,new Source(at.immutable(),l.getGameTime(),raw.getString("LootTable")));
            }
        }
        @net.minecraftforge.eventbus.api.SubscribeEvent
        public static void boxOpen(net.minecraftforge.event.entity.player.PlayerContainerEvent.Open e){
            if(!(e.getEntity() instanceof ServerPlayer p)||!enabled(p))return;
            var src=clicked.remove(p);if(src==null||p.serverLevel().getGameTime()-src.tick()>2||!(e.getContainer() instanceof ChestMenu m))return;
            var at=src.at();var c=p.serverLevel().getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4);
            if(c==null||!(c.getBlockEntity(at) instanceof net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity nativeBox)||m.getContainer()!=nativeBox)return;
            // The observer must never be the first getter that unpacks the chest. Read only already materialized NBT.
            var raw=nativeBox.saveWithoutMetadata();if(raw.contains("LootTable"))return;
            var list=raw.getList("Items",net.minecraft.nbt.Tag.TAG_COMPOUND);var before=new ArrayList<ItemStack>();
            for(int i=0;i<list.size();i++)before.add(ItemStack.of(list.getCompound(i)));
            if(!records(before).isEmpty())boxes.put(p,new OpenBox(src,m.containerId,carried(p),before));
        }
        @net.minecraftforge.eventbus.api.SubscribeEvent
        public static void boxClose(net.minecraftforge.event.entity.player.PlayerContainerEvent.Close e){
            if(!(e.getEntity() instanceof ServerPlayer p)||!enabled(p))return;var was=boxes.remove(p);if(was==null||was.menu()!=e.getContainer().containerId)return;
            var held=carried(p);for(var item:was.originals())if(VillageWayfinding.fieldTarget(item)!=null){
                var key=item.save(new CompoundTag());key.putByte("Count",(byte)1);
                if(held.getOrDefault(key,0)>was.prior().getOrDefault(key,0))acquired(p,item,"native-loot-transfer:"+was.source().table()+"@"+was.source().at());
            }
        }
        @net.minecraftforge.eventbus.api.SubscribeEvent
        public static void pickup(net.minecraftforge.event.entity.player.PlayerEvent.ItemPickupEvent e){
            if(!(e.getEntity() instanceof ServerPlayer p)||!enabled(p))return;var b=brushes.get(p);var item=e.getStack();if(b==null||b.seen().isEmpty()||!ItemStack.isSameItemSameTags(b.seen(),item))return;
            var c=p.serverLevel().getChunkSource().getChunkNow(b.at().getX()>>4,b.at().getZ()>>4);
            if(!p.serverLevel().dimension().equals(Level.OVERWORLD)||c==null||e.getOriginalEntity().position().distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(b.at()))>25
                ||!c.getBlockState(b.at()).is(net.minecraft.world.level.block.Blocks.GRAVEL))return;
            if(VillageWayfinding.fieldTarget(item)!=null)acquired(p,item,"native-grave-brushing");
            log("OBSERVED_NATURAL_ARCHAEOLOGY root="+b.root()+" pos="+b.at()+" actualBrushReward="+item.save(new CompoundTag())+" elapsedTicks="+(p.serverLevel().getGameTime()-b.tick()));
            brushes.remove(p);
        }
        @net.minecraftforge.eventbus.api.SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.LOWEST,receiveCanceled=true)
        public static void read(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickItem e){
            if(!(e.getEntity() instanceof ServerPlayer p)||!enabled(p)||!p.isShiftKeyDown()
                ||!e.isCanceled()||e.getCancellationResult()!=net.minecraft.world.InteractionResult.CONSUME)return;
            var item=e.getItemStack();var remembered=found.get(p);
            if(remembered==null||!ItemStack.isSameItemSameTags(remembered,item))return;
            var target=VillageWayfinding.fieldTarget(item);if(target==null)return;var prior=journeys.get(p);if(prior!=null&&prior.target.equals(target))return;
            var tag=item.getTagElement(VillageWayfinding.MAP_TAG);Long root=tag!=null&&tag.contains("root",net.minecraft.nbt.Tag.TAG_LONG)?tag.getLong("root"):null;
            journeys.put(p,new Journey(target,item,p.blockPosition(),root));
            log("OBSERVED_NATURAL_GESTURE target="+target+" itemHeld=true at="+p.blockPosition()+" legitimateRouteAcquisitionPreviouslyObserved=true");
        }
        @net.minecraftforge.eventbus.api.SubscribeEvent
        public static void tick(net.minecraftforge.event.TickEvent.PlayerTickEvent e){
            if(e.phase!=net.minecraftforge.event.TickEvent.Phase.END||!(e.player instanceof ServerPlayer p)||!enabled(p))return;
            var trade=pendingTrade.get(p);
            if(trade!=null){
                boolean inCursor=ItemStack.isSameItemSameTags(p.containerMenu.getCarried(),trade.result());boolean inInventory=false;
                for(int i=0;i<p.getInventory().getContainerSize();i++)if(ItemStack.isSameItemSameTags(p.getInventory().getItem(i),trade.result())){inInventory=true;break;}
                if(inCursor||inInventory){pendingTrade.remove(p);acquired(p,trade.result(),"native-cartographer-paid-item-observed");}
                else if(p.tickCount-trade.startTick()>20)pendingTrade.remove(p);
            }
            var b=brushes.get(p);var l=p.serverLevel();
            if(b!=null){var at=b.at();if(l.getGameTime()-b.tick()>600||p.blockPosition().distSqr(at)>64)brushes.remove(p);
                else {var c=l.getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4);
                    if(c!=null&&c.getBlockEntity(at) instanceof net.minecraft.world.level.block.entity.BrushableBlockEntity dep
                        &&!dep.getItem().isEmpty()&&b.seen().isEmpty())brushes.put(p,new Brush(at,b.tick(),b.root(),dep.getItem().copy()));}
            }
            var j=journeys.get(p);if(j==null||p.tickCount%10!=0)return;
            if(j.previous!=null&&p.position().distanceToSqr(j.previous)>64*64)j.discontinuous=true;
            j.previous=p.position();var at=p.blockPosition();if(!l.dimension().equals(Level.OVERWORLD))return;
            if(j.door==null){
                if(!p.onGround()&&!p.isInWater()&&!p.onClimbable())return;
                // The exact resident source and optional chart root must identify this block as an entrance.
                var actual=dev.riftstrata.world.wayfinding.Wayfinding.observedOverworldSite(l,j.target,at,j.chartRoot);
                if((actual==null||actual.status()!=dev.riftstrata.world.wayfinding.Wayfinding.Status.ENTRANCE)&&(p.isInWater()||p.onClimbable())){
                    actual=dev.riftstrata.world.wayfinding.Wayfinding.observedOverworldSite(l,j.target,at.above(),j.chartRoot);
                    if(actual==null||actual.status()!=dev.riftstrata.world.wayfinding.Wayfinding.Status.ENTRANCE)
                        actual=dev.riftstrata.world.wayfinding.Wayfinding.observedOverworldSite(l,j.target,at.below(),j.chartRoot);
                }
                if(actual!=null&&actual.status()==dev.riftstrata.world.wayfinding.Wayfinding.Status.ENTRANCE){
                    j.door=actual.position().immutable();log("OBSERVED_NATURAL_THRESHOLD target="+j.target+" door="+actual.position()+" actualFeet="+at+" from="+j.start+" chartRoot="+j.chartRoot+" sampledDiscontinuity="+j.discontinuous);
                }return;
            }
            if(j.farPoint==null&&at.distSqr(j.door)>400){j.farPoint=at.immutable();return;}
            if(j.farPoint!=null&&at.distSqr(j.door)<=2&&(p.onGround()||p.isInWater()||p.onClimbable())){
                log("OBSERVED_NATURAL_RETURN_TO_THRESHOLD target="+j.target+" door="+j.door+" outlyingFoot="+j.farPoint
                    +" sampledDiscontinuity="+j.discontinuous+" explorationDirectionAndNoCommandsStillRequireClientEvidence=true");
                journeys.remove(p);
            }
        }
        @net.minecraftforge.eventbus.api.SubscribeEvent
        public static void changed(net.minecraftforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent e){
            if(!(e.getEntity() instanceof ServerPlayer p)||!enabled(p))return;
            brushes.remove(p);clicked.remove(p);boxes.remove(p);pendingTrade.remove(p);
            var j=journeys.get(p);
            if(j==null||!j.target.getPath().equals("far_rift_ring")||j.door==null)return;
            var r=dev.riftstrata.world.farrift.FarRiftPortal.DIMENSION;
            if(e.getFrom().equals(Level.OVERWORLD)&&e.getTo().equals(r)){
                j.throughRift=true;j.previous=null;log("OBSERVED_NATURAL_RIFT_ENTER originalGate="+j.door+" arrival="+p.blockPosition());
            }else if(j.throughRift&&e.getFrom().equals(r)&&e.getTo().equals(Level.OVERWORLD)){
                log("OBSERVED_NATURAL_RIFT_RETURN originalGate="+j.door+" actualReturn="+p.blockPosition()+" originalGateNear="+(p.blockPosition().distSqr(j.door)<=256));
                journeys.remove(p);
            }
        }
    }
    static void check(boolean pass,String why){if(!pass)throw new IllegalStateException(why);}
    static void log(String value){System.out.println("WAYFINDING_NATIVE "+value);}
    void init(TickEvent.ServerTickEvent e)throws Exception{
        w=e.getServer().overworld();var world=e.getServer().getWorldPath(LevelResource.ROOT).toRealPath();
        worldDir=world;check(world.getFileName().toString().equals("PrivateWayfindingCheckout")&&w.players().isEmpty()&&w.getForcedChunks().isEmpty()&&w.getSeed()==7105814753089342048L,"wrong world");
        check(Files.readString(world.resolveSibling("checkout-sentinel")).equals("private synthetic transaction QA"),"sentinel");
        check(WayfindingRegionRead.Installed.class.isAssignableFrom(RegionFileStorage.class),"native no-create hook absent");
        regionFile=world.resolve("region/r."+Math.floorDiv(far.x,32)+"."+Math.floorDiv(far.z,32)+".mca");
        check(Files.isDirectory(regionFile.getParent())&&Files.notExists(regionFile)&&w.getChunkSource().getChunkNow(far.x,far.z)==null,"region precondition");
        orphan=regionFile.getParent().resolve("c."+adjacent.x+"."+adjacent.z+".mcc");
        check(Files.notExists(orphan),"synthetic orphan already present");Files.write(orphan,new byte[]{67,84,76},StandardOpenOption.CREATE_NEW);
        orphanProbe=new WayfindingRegionRead.Absence(adjacent,regionFile);ioOrphan=w.getChunkSource().chunkScanner().scanChunk(adjacent,orphanProbe);
        absence=new WayfindingRegionRead.Absence(far,regionFile);io=w.getChunkSource().chunkScanner().scanChunk(far,absence);
        p=new ServerPlayer(e.getServer(),w,new GameProfile(UUID.fromString("510a0000-0000-4000-8000-000000002330"),"CheckoutProbe")){
            @Override public void displayClientMessage(Component msg,boolean overlay){if(overlay){cues++;lastCue=msg;}}
        };
        var net=new Connection(PacketFlow.SERVERBOUND){
            @Override public void send(Packet<?> pkt){} @Override public void send(Packet<?> pkt,PacketSendListener cb){}
        };wire=new EmbeddedChannel(net);p.connection=new ServerGamePacketListenerImpl(e.getServer(),net,p);p.moveTo(w.getSharedSpawnPos().getX()+.5,w.getSharedSpawnPos().getY(),w.getSharedSpawnPos().getZ()+.5,0,0);
        v=EntityType.VILLAGER.create(w);check(v!=null,"villager creation");
        v.setVillagerData(v.getVillagerData().setProfession(VillagerProfession.CARTOGRAPHER).setLevel(3));v.moveTo(p.position());v.setTradingPlayer(p);
        // Synthesize invalid CURRENT inventory row; do not record it as a real located site.
        var stale=MapItem.create(w,far.getMiddleBlockX(),far.getMiddleBlockZ(),(byte)2,true,true);
        var proof=stale.getOrCreateTagElement(VillageWayfinding.MAP_TAG);proof.putString("target","riftstrata:corruption_ravine");
        proof.putString("dimension","minecraft:overworld");proof.putLong("anchor",new BlockPos(far.getMiddleBlockX(),64,far.getMiddleBlockZ()).asLong());
        proof.putString("kind","planned_structure");proof.putLong("root",far.toLong());proof.putBoolean("sourceAnchor",true);
        var historical=stale.copy();p.getInventory().setItem(5,historical);var before=historical.save(new CompoundTag());
        for(var click:List.of(ClickType.PICKUP,ClickType.QUICK_MOVE)){
            setup(stale,false);var price0=m.getSlot(0).getItem().save(new CompoundTag());var price1=m.getSlot(1).getItem().save(new CompoundTag());
            var row=o.createTag();var expected=m.getSlot(2).getItem().save(new CompoundTag());int maps=p.getInventory().countItem(Items.FILLED_MAP);
            if(click==ClickType.QUICK_MOVE)check(m.quickMoveStack(p,2).isEmpty(),"direct quick transfer");
            m.clicked(2,0,click,p);
            check(o.createTag().equals(row)&&m.getSlot(0).getItem().save(new CompoundTag()).equals(price0)&&m.getSlot(1).getItem().save(new CompoundTag()).equals(price1)
              &&m.getSlot(2).getItem().save(new CompoundTag()).equals(expected)&&m.getCarried().isEmpty()&&p.getInventory().countItem(Items.FILLED_MAP)==maps,"stale transaction mutated "+click);
        }
        check(cues==1&&lastCue.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents words
                &&words.getKey().equals("riftstrata.wayfinding.field.no_charge")&&p.getInventory().getItem(5).save(new CompoundTag()).equals(before),"unverified chart fee/holding/status feedback");log("PASS stale pickup/double quick no movement/charge oldMapPreserved true");
        // Depleted merchant and full pockets are distinct vanilla cases; do not reject a normal cursor pickup merely because pockets are full.
        setup(new ItemStack(Items.PAPER),true);check(m.getSlot(2).getItem().isEmpty(),"sold-out result");m.clicked(2,0,ClickType.PICKUP,p);
        check(m.getCarried().isEmpty()&&o.getUses()==o.getMaxUses()&&m.getSlot(0).getItem().getCount()==2&&m.getSlot(1).getItem().getCount()==1,"sold-out spent");
        for(int i=0;i<36;i++)p.getInventory().setItem(i,new ItemStack(Items.COBBLESTONE,64));
        setup(new ItemStack(Items.PAPER),false);check(m.quickMoveStack(p,2).isEmpty()&&o.getUses()==0&&m.getSlot(0).getItem().getCount()==2&&m.getSlot(1).getItem().getCount()==1,"full bags charged");
        // Genuine vanilla path positive: paid once by pickup and quick move, and nothing more.
        m.clicked(2,0,ClickType.PICKUP,p);check(m.getCarried().is(Items.PAPER)&&m.getCarried().getCount()==1&&o.getUses()==1&&m.getSlot(0).getItem().isEmpty()&&m.getSlot(1).getItem().isEmpty(),"ordinary click did not trade exactly once");
        p.getInventory().setItem(8,ItemStack.EMPTY);setup(new ItemStack(Items.PAPER),false);m.clicked(2,0,ClickType.QUICK_MOVE,p);
        check(o.getUses()==1&&p.getInventory().countItem(Items.PAPER)==1&&m.getSlot(0).getItem().isEmpty()&&m.getSlot(1).getItem().isEmpty(),"quick control did not trade exactly once");log("PASS full bag shift/sold-out/paid pickup/paid quick");
        if(Boolean.getBoolean("qa.riftstrata.fieldRecords"))fieldControls();
    }
    // Opt-in only in a disposable save. Check equal seeded stock with and without an authentic container,
    // then use vanilla's normal initial unpack. No authored structure or naturally found village is claimed.
    Map<CompoundTag,Integer> stock(List<ItemStack> items){
        var totals=new HashMap<CompoundTag,Integer>();
        for(var stack:items)if(!stack.isEmpty()&&VillageWayfinding.fieldTarget(stack)==null){
            var key=stack.save(new CompoundTag());key.putByte("Count",(byte)1);
            // Vanilla shipwreck loot allocates a fresh map ID for each evaluation even with identical RNG.
            // Compare the entire physical SavedData and item tags, changing only the allocated numeric ID.
            if(stack.is(Items.FILLED_MAP)){
                var saved=MapItem.getSavedData(stack,w);check(saved!=null,"vanilla map lacks actual SavedData");
                key.getCompound("tag").remove("map");key.put("QAActualVanillaMapData",saved.save(new CompoundTag()));
            }
            totals.merge(key,stack.getCount(),Integer::sum);
        }
        return totals;
    }
    static List<ItemStack> contents(net.minecraft.world.Container box){
        var items=new ArrayList<ItemStack>();for(int i=0;i<box.getContainerSize();i++)items.add(box.getItem(i).copy());return items;
    }
    // Real native collision and resident cells in the private spawn sky. A ray does not establish a native structure.
    void opticalControls()throws Exception{
        var test=dev.riftstrata.world.farrift.FarRiftWayfinding.class.getDeclaredMethod("visibleFooting",ServerPlayer.class,BlockPos.class,int.class);
        test.setAccessible(true);var spawn=new ChunkPos(w.getSharedSpawnPos());int y=w.getMaxBuildHeight()-8,z=spawn.getMiddleBlockZ(),x=spawn.getMiddleBlockX()-4;
        var feet=new BlockPos(x+8,y,z);var floor=feet.below();var wall=new BlockPos(x+4,y,z);
        var c=w.getChunkSource().getChunkNow(spawn.x,spawn.z);check(c!=null&&new ChunkPos(floor).equals(spawn),"optical fixture residency");
        var initial=c.getBlockState(floor);var oldWall=c.getBlockState(wall);var oldUpper=c.getBlockState(wall.above());
        check(initial.isAir()&&oldWall.isAir()&&oldUpper.isAir(),"optical sky positions occupied");
        var saved=p.position();float yaw=p.getYRot(),pitch=p.getXRot();var material=net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
        try{
            p.moveTo(x+.5,y,z+.5,-90,0);
            check(!((Boolean)test.invoke(null,p,feet,32)),"empty target considered visible");w.setBlock(floor,material,2);
            check((Boolean)test.invoke(null,p,feet,32),"visible native footing rejected");check(!((Boolean)test.invoke(null,p,feet,4)),"range ignored");
            p.moveTo(x+.5,y,z+.5,90,0);check(!((Boolean)test.invoke(null,p,feet,32)),"backwards sight");
            p.moveTo(x+.5,y,z+.5,-90,0);w.setBlock(wall,material,2);w.setBlock(wall.above(),material,2);
            check(!((Boolean)test.invoke(null,p,feet,32)),"opaque ridge reported as visible");
            var window=net.minecraft.world.level.block.Blocks.GLASS.defaultBlockState();w.setBlock(wall,window,2);w.setBlock(wall.above(),window,2);
            check((Boolean)test.invoke(null,p,feet,32),"clear window blocked native sight");
        }finally{w.setBlock(floor,initial,2);w.setBlock(wall,oldWall,2);w.setBlock(wall.above(),oldUpper,2);p.moveTo(saved.x,saved.y,saved.z,yaw,pitch);}
        check(w.getForcedChunks().isEmpty(),"optical fixture force-loaded");log("PASS_OPTICS realFooting=true glass=true wallBlocked=true outsideRangeBlocked=true behindPlayerBlocked=true noFloorBlocked=true naturalLandmark=false");
    }
    void thresholdControls()throws Exception{
        var test=dev.riftstrata.world.wayfinding.Wayfinding.class.getDeclaredMethod("arrivalFooting",BlockPos.class,BlockPos.class,boolean.class,boolean.class,boolean.class);
        test.setAccessible(true);BlockPos door=new BlockPos(10,40,8);int count=0;
        for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)for(int dy:new int[]{-72,-2,-1,0,1,2,72})
            for(int motion=0;motion<8;motion++){
                boolean dry=(motion&1)!=0,swim=(motion&2)!=0,climb=(motion&4)!=0;
                boolean expected=dx==0&&dz==0&&((dy==0&&dry)||(dy>=-1&&dy<=1&&(swim||climb)));
                check(expected==((Boolean)test.invoke(null,door.offset(dx,dy,dz),door,dry,swim,climb)),"false physical threshold "+dx+","+dy+","+dz+" motion="+motion);
                count++;
            }
        var range=Class.forName("dev.riftstrata.world.wayfinding.MarineEntranceRoute").getDeclaredMethod("readingRange",String.class,BlockPos.class,BlockPos.class);range.setAccessible(true);
        int oceanRange=0;
        for(String t:List.of("deep_sea_trench","ancient_waystation"))
            for(int x:new int[]{0,4,6,7,72,73})for(int z:new int[]{0,3,5,7})for(int delta:new int[]{-73,-72,0,71,72,73,340,347,348}){
                boolean bedside=(long)x*x+(long)z*z+(long)delta*delta<=5184;
                boolean tube=t.equals("deep_sea_trench")&&delta>0&&delta<=347&&x*x+z*z<=36;
                check((bedside||tube)==(Boolean)range.invoke(null,t,door,door.offset(x,-delta,z)),"underwater route range "+t+" "+x+" "+z+" "+delta);
                oceanRange++;
            }
        log("PASS_FIELD_RANGE actualReadingRangeCases="+oceanRange+" fullHeightNarrowOnly=true physicalWaterAndSourceNotCertifiedByRange=true");
        var match=Class.forName("dev.riftstrata.world.wayfinding.WayfindingTargets").getDeclaredMethod("rootMatches",Long.class,ChunkPos.class);
        match.setAccessible(true);int roots=0;
        for(var source:List.of(new ChunkPos(0,0),new ChunkPos(-1,0),new ChunkPos(0,-1),new ChunkPos(-558,436),
                new ChunkPos(Integer.MIN_VALUE,Integer.MAX_VALUE),new ChunkPos(Integer.MAX_VALUE,Integer.MIN_VALUE))){
            for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++){
                var other=new ChunkPos(source.x+dx,source.z+dz);
                check((dx==0&&dz==0)==(Boolean)match.invoke(null,Long.valueOf(source.toLong()),other),"chart root alias "+source+" vs "+other);
                check((Boolean)match.invoke(null,null,other),"free local clue incorrectly pinned");roots++;
            }
        }
        check(roots==54,"root cases");log("PASS_ROOT_BINDING nativeChunkPosPairs=54 freeCluePairs=54 sameTypeNeighborRejected=true nativeNaturalEncounter=false");
        check(count==504,"threshold cases");log("PASS_THRESHOLD geometryCases=504 includesGroundWaterClimbFlightAndRoof=true naturalTraversal=false");
    }
    /** Every registered trade route gets real map IDs but deliberately false proofs in this private save.
        This is a controlled rejection trial; no natural merchant or route is claimed. */
    void allRouteFailures()throws Exception{
        var nether=w.getServer().getLevel(Level.NETHER);check(nether!=null,"missing native cross-dimension control");
        var marked=Class.forName("dev.riftstrata.world.wayfinding.FieldRouteReading").getDeclaredMethod("marked",ServerLevel.class,ItemStack.class,net.minecraft.resources.ResourceLocation.class);
        marked.setAccessible(true);
        var status=Class.forName("dev.riftstrata.world.wayfinding.VillageWayfinding").getDeclaredMethod("fieldStatus",VillageWayfinding.Route.class,dev.riftstrata.world.wayfinding.Wayfinding.Result.class,Component.class);
        status.setAccessible(true);
        var reason=Map.of("pending","seeking","not_requested","no_record","no_evidence_in_range","not_found","queue_full","incomplete",
            "survey_interrupted","incomplete","no_verified_lead","unconfirmed","invalid_lead","unconfirmed","invalidated_entrance","unconfirmed","area_recheck","unconfirmed");
        var at=new BlockPos(far.getMiddleBlockX(),64,far.getMiddleBlockZ());int n=0,clicks=0,statuses=0;
        for(var route:VillageWayfinding.routes()){
            var target=route.target();var book=VillageWayfinding.newClueBook(w,at,target);var beforeBook=book.save(new CompoundTag());
            check(target.equals(VillageWayfinding.fieldTarget(book)),"missing target's non-NPC clue "+target);
            var pages=book.getTag().getList("pages",net.minecraft.nbt.Tag.TAG_STRING);
            check(pages.size()==1&&pages.getString(0).contains("riftstrata.wayfinding.clue."+route.clue()),"unhelpful alternate clue "+target);
            for(var why:reason.entrySet()){
                var r=new dev.riftstrata.world.wayfinding.Wayfinding.Result(dev.riftstrata.world.wayfinding.Wayfinding.Status.UNAVAILABLE,Level.OVERWORLD,null,why.getKey());
                var next=Component.translatable("riftstrata.wayfinding.clue."+route.clue());
                Component msg=(Component)status.invoke(null,route,r,next);
                var json=Component.Serializer.toJson(msg);
                check(json.contains("riftstrata.wayfinding.search."+why.getValue())&&json.contains(route.shortKey())&&json.contains("riftstrata.wayfinding.clue."+route.clue()),"search state lost practical alternative "+target+" "+why.getKey());statuses++;
            }
            var old=MapItem.create(w,at.getX(),at.getZ(),(byte)2,true,true);
            var tag=old.getOrCreateTagElement(VillageWayfinding.MAP_TAG);tag.putString("target",target.toString());tag.putString("dimension","minecraft:overworld");tag.putLong("anchor",at.asLong());
            var planned=old.copy();var other=planned.getOrCreateTagElement(VillageWayfinding.MAP_TAG);other.putString("kind","planned_structure");other.putLong("root",far.toLong());other.putBoolean("sourceAnchor",true);
            for(var held:List.of(old,planned)){
                check(target.equals(VillageWayfinding.fieldTarget(held)),"historical held proof erased "+target);
                var before=held.save(new CompoundTag());
                check(marked.invoke(null,w,held,target)==null&&marked.invoke(null,nether,held,target)==null,"unsupported or cross-dimension mark read as real "+target);
                check(!dev.riftstrata.world.wayfinding.WayfindingMerchantCheckout.currentlySaleable(w,held)
                    &&!dev.riftstrata.world.wayfinding.WayfindingMerchantCheckout.currentlySaleable(nether,held),"unproven map saleable "+target);
                for(var click:List.of(ClickType.PICKUP,ClickType.QUICK_MOVE)){
                    setup(held,false);var row=o.createTag();var a=m.getSlot(0).getItem().save(new CompoundTag());var b=m.getSlot(1).getItem().save(new CompoundTag());
                    m.clicked(2,0,click,p);
                    check(row.equals(o.createTag())&&a.equals(m.getSlot(0).getItem().save(new CompoundTag()))&&b.equals(m.getSlot(1).getItem().save(new CompoundTag()))
                        &&m.getCarried().isEmpty()&&before.equals(held.save(new CompoundTag())),"missing route charged or erased held proof "+target);clicks++;
                }
            }
            var displaced=dev.riftstrata.world.wayfinding.Wayfinding.resolve(nether,at,target);
            check(displaced.status()==dev.riftstrata.world.wayfinding.Wayfinding.Status.UNAVAILABLE&&"wrong_dimension".equals(displaced.evidence()),"cross-dimensional bearing "+target);
            check(beforeBook.equals(book.save(new CompoundTag())),"field book mutated "+target);n++;
        }
        check(n==10&&clicks==40&&statuses==90&&w.getChunkSource().getChunkNow(far.x,far.z)==null&&w.getForcedChunks().isEmpty(),"all-route matrix cardinality or generated absent target");
        log("PASS_ALL_ROUTE_FAILURES targets="+n+" nativeFailedClicks="+clicks+" feedbackBranches="+statuses+" oldMapHeldPreserved=true fieldBookPreserved=true wrongDimensionBothKinds=true noTargetGeneration=true");
    }
    void fieldControls()throws Exception{
        opticalControls();thresholdControls();allRouteFailures();
        var src=new LinkedHashMap<String,String>();
        for(var k:List.of("plains","desert","savanna","taiga","snowy"))src.put("minecraft:chests/village/village_"+k+"_house","lost_village");
        src.put("minecraft:chests/shipwreck_map","deep_sea_trench");src.put("riftstrata:chests/abyss/large_wreck_captain","deep_sea_trench");
        src.put("minecraft:chests/ruined_portal","far_rift_ring");src.put("minecraft:chests/ancient_city","ancient_waystation");
        src.put("minecraft:chests/igloo_chest","ice_temple");
        src.put("minecraft:chests/simple_dungeon","crystal_cavern");
        src.put("riftstrata:chests/corruption_cache","crimson_nest");
        src.put("riftstrata:chests/wilderness/altar","corruption_ravine");
        var spawn=w.getSharedSpawnPos();var at=new BlockPos(spawn.getX(),w.getMaxBuildHeight()-4,spawn.getZ());
        var chunk=w.getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4);check(chunk!=null,"field fixture spawn chunk not resident");
        var initial=chunk.getBlockState(at);check(initial.is(net.minecraft.world.level.block.Blocks.AIR)&&chunk.getBlockEntity(at)==null,"field fixture needs original sky air");
        String cartTarget=w.getBiome(at).is(net.minecraft.tags.BiomeTags.IS_BADLANDS)?"wild_badlands_settlement":"expansion_mine";
        src.put("minecraft:chests/abandoned_mineshaft",cartTarget);p.getInventory().clearContent();
        var center=net.minecraft.world.phys.Vec3.atCenterOf(at);int n=0;
        for(var rec:src.entrySet()){
            var table=net.minecraft.resources.ResourceLocation.tryParse(rec.getKey());var target=new net.minecraft.resources.ResourceLocation("riftstrata",rec.getValue());
            var lt=w.getServer().getLootData().getLootTable(table);check(lt.getParamSet()==net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST,"missing field table "+table);
            var params=new net.minecraft.world.level.storage.loot.LootParams.Builder(w).withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN,center)
                    .withOptionalParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.THIS_ENTITY,p).withLuck(p.getLuck())
                    .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);
            long seed=581416L+n;var ordinary=lt.getRandomItems(params,seed);
            check(ordinary.stream().noneMatch(item->VillageWayfinding.fieldTarget(item)!=null),"imaginary field cache "+table);
            boolean cart=rec.getKey().endsWith("abandoned_mineshaft");
            net.minecraft.world.entity.vehicle.MinecartChest vehicle=null;
            try{
                List<ItemStack> after;
                if(cart){
                    vehicle=EntityType.CHEST_MINECART.create(w);check(vehicle!=null,"cart creation");vehicle.moveTo(center);
                    check(w.addFreshEntity(vehicle),"cart add");vehicle.setLootTable(table,seed);vehicle.unpackChestVehicleLootTable(p);after=contents(vehicle);
                }else{
                    check(w.setBlock(at,net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState(),2),"field fixture chest");
                    var box=(net.minecraft.world.level.block.entity.ChestBlockEntity)chunk.getBlockEntity(at);check(box!=null,"field block entity");
                    box.setLootTable(table,seed);box.unpackLootTable(p);after=contents(box);
                }
                // Exact origin/table and an already-open real container, but no real unpack caller.
                var preview=lt.getRandomItems(params,seed);
                check(preview.stream().noneMatch(item->VillageWayfinding.fieldTarget(item)!=null),
                    "standalone preview against a real container produced a field chart/book "+table);
                check(stock(ordinary).equals(stock(preview)),"standalone stock differs even after verifying actual vanilla SavedData "+table);
                if(rec.getKey().equals("minecraft:chests/shipwreck_map")){
                    log("OBSERVED_VANILLA_SHIPWRECK_MAP_IDS ordinary="+ordinary.stream().filter(i->i.is(Items.FILLED_MAP)).map(MapItem::getMapId).toList()
                        +" native="+after.stream().filter(i->i.is(Items.FILLED_MAP)&&VillageWayfinding.fieldTarget(i)==null).map(MapItem::getMapId).toList()
                        +" preview="+preview.stream().filter(i->i.is(Items.FILLED_MAP)).map(MapItem::getMapId).toList());
                }
                check(stock(ordinary).equals(stock(after)),"native field record displaced seeded stock "+table);
                var added=after.stream().filter(item->target.equals(VillageWayfinding.fieldTarget(item))).toList();
                check(added.size()==1&&added.get(0).getCount()==1,"field clue absence/duplication "+table);
                var saved=added.get(0).save(new CompoundTag());var loaded=ItemStack.of(saved.copy());
                check(target.equals(VillageWayfinding.fieldTarget(loaded))&&saved.equals(loaded.save(new CompoundTag())),"field route save/reload");
                if(added.get(0).is(Items.WRITTEN_BOOK)){
                    var mark=loaded.getTagElement("RiftstrataFieldClue");check(mark!=null,"missing genuine marker");
                    loaded.getOrCreateTag().putString("author","Player");check(VillageWayfinding.fieldTarget(loaded)==null,"hijacked player book");
                }
                if(n==0){
                    p.getInventory().setItem(0,added.get(0).copy());
                    var box=(net.minecraft.world.level.block.entity.ChestBlockEntity)chunk.getBlockEntity(at);box.clearContent();
                    box.setLootTable(table,seed);box.unpackLootTable(p);var dup=contents(box);
                    check(dup.stream().noneMatch(item->VillageWayfinding.fieldTarget(item)!=null)&&stock(dup).equals(stock(ordinary)),"duplicate owned field book or changed stock");
                    p.getInventory().clearContent();
                    for(int j=0;j<box.getContainerSize();j++)box.setItem(j,new ItemStack(Items.BRICK,2));
                    box.setLootTable(table,seed);box.unpackLootTable(p);
                    check(contents(box).stream().allMatch(i->i.is(Items.BRICK)&&i.getCount()==2),"full chest overwritten");
                }
            }finally{
                if(vehicle!=null){vehicle.clearContent();vehicle.discard();}
                var be=chunk.getBlockEntity(at);if(be instanceof net.minecraft.world.Container c)c.clearContent();
                if(!chunk.getBlockState(at).equals(initial))w.setBlock(at,initial,2);
                check(initial.equals(chunk.getBlockState(at))&&chunk.getBlockEntity(at)==null,"field sandbox restoration");
            }
            n++;
        }
        // Even real upward-facing barrels with these genuine tables must not dispense a regional clue at
        // the sky fixture. Native positive cases require those same barrels in actual generated source clips.
        for(String deep:List.of("reshape_mine_deep","reshape_court_relic")){
            var table=new net.minecraft.resources.ResourceLocation("riftstrata","chests/wilderness/"+deep);
            var original=w.getBlockState(at);
            try{
                w.setBlock(at,net.minecraft.world.level.block.Blocks.BARREL.defaultBlockState()
                    .setValue(net.minecraft.world.level.block.BarrelBlock.FACING,net.minecraft.core.Direction.UP),2);
                var barrel=(net.minecraft.world.level.block.entity.BarrelBlockEntity)chunk.getBlockEntity(at);check(barrel!=null,"deep negative barrel");
                barrel.setLootTable(table,7748L);barrel.unpackLootTable(p);
                check(contents(barrel).stream().noneMatch(i->VillageWayfinding.fieldTarget(i)!=null),"wrong deep barrel granted field note "+deep);
            }finally{
                var be=chunk.getBlockEntity(at);if(be instanceof net.minecraft.world.Container c)c.clearContent();
                w.setBlock(at,original,2);
            }
        }
        check(n==14&&w.getForcedChunks().isEmpty(),"field inventory tests count or forced chunks");
        log("PASS_FIELD_RECORDS actualChestTables=13 actualMinecartTables=1 sourceLessLocations=14 openContainerPreviewsRejected=14 seededStockComparisons=14 saveReload=14 duplicateOwned=true fullChestUntouched=true naturalLootDiscovery=false");
    }
    void setup(ItemStack result,boolean exhausted){
        o=new MerchantOffer(new ItemStack(Items.EMERALD,2),new ItemStack(Items.COMPASS),result.copy(),4,1,0F);
        if(exhausted)o.setToOutOfStock();bindNativeOffer(o);
    }
    void bindNativeOffer(MerchantOffer offered){
        o=offered;var rows=new MerchantOffers();rows.add(o);v.setOffers(rows);
        m=new MerchantMenu(5,p.getInventory(),v);p.containerMenu=m;m.setSelectionHint(0);m.getSlot(0).set(o.getCostA().copy());m.getSlot(1).set(o.getCostB().copy());
        check(o.isOutOfStock()||!m.getSlot(2).getItem().isEmpty(),"no actual output");
    }
    /** Additional opt-in: real production survey and genuine map, never uses a preinserted directory row. */
    boolean realChart()throws Exception{
        if(expected==null){
            expected=new ChunkPos(Integer.parseInt(System.getProperty("qa.riftstrata.rx")),Integer.parseInt(System.getProperty("qa.riftstrata.rz")));
            origin=new BlockPos(expected.getMiddleBlockX(),64,expected.getMiddleBlockZ());
            targetRegion=worldDir.resolve("region/r."+Math.floorDiv(expected.x,32)+"."+Math.floorDiv(expected.z,32)+".mca");
            check(w.getChunkSource().getChunkNow(expected.x,expected.z)==null&&Files.notExists(targetRegion),"target must start fully remote");
            var requested=dev.riftstrata.world.wayfinding.Wayfinding.requestMerchant(w,origin,TOWN);
            check("pending".equals(requested.evidence()),"fresh target already present "+requested.evidence());return false;
        }
        if(age%20!=0)return false;
        check(w.getChunkSource().getChunkNow(expected.x,expected.z)==null&&Files.notExists(targetRegion)&&w.getForcedChunks().isEmpty(),"production survey generated target chunks");
        var ready=VillageWayfinding.merchantChart(w,origin,TOWN);
        if(ready.isEmpty()){
            var state=dev.riftstrata.world.wayfinding.Wayfinding.resolve(w,origin,TOWN);
            if(age%200==0)log("SURVEY_WAIT tick="+age+" state="+state.status()+" evidence="+state.evidence());
            if(!"pending".equals(state.evidence())&&state.status()!=dev.riftstrata.world.wayfinding.Wayfinding.Status.AREA)
                throw new IllegalStateException("no real survey for fixed eligible root: "+state.evidence());
            return false;
        }
        var offer=ready.get();check(offer.surveyRoot()!=null&&offer.surveyRoot()==expected.toLong(),"different unselected root");
        var nativeRow=VillageWayfinding.newMerchantRow(w,origin,TOWN,false).orElseThrow();
        check(nativeRow.getBaseCostA().is(Items.EMERALD)&&nativeRow.getBaseCostA().getCount()==8&&nativeRow.getCostB().is(Items.COMPASS)
            &&nativeRow.getCostB().getCount()==1&&nativeRow.getMaxUses()==4&&nativeRow.getXp()==5,"production cartographer row changed");
        var result=nativeRow.getResult();var tag=result.getTagElement(VillageWayfinding.MAP_TAG);
        check(result.is(Items.FILLED_MAP)&&VillageWayfinding.isSurvey(result)&&TOWN.equals(VillageWayfinding.mapTarget(result))&&MapItem.getSavedData(result,w)!=null
            &&tag!=null&&tag.getBoolean("sourceAnchor")&&tag.getLong("root")==expected.toLong()&&tag.getLong("anchor")==offer.anchor().asLong()
            &&!offer.anchor().equals(origin),"result not exact current source chart");
        var decor=result.getOrCreateTag().getList("Decorations",net.minecraft.nbt.Tag.TAG_COMPOUND);
        check(decor.size()==1&&decor.getCompound(0).getDouble("x")==offer.anchor().getX()&&decor.getCompound(0).getDouble("z")==offer.anchor().getZ(),"wrong vanilla marker");
        for(var click:List.of(ClickType.PICKUP,ClickType.QUICK_MOVE)){
            p.getInventory().clearContent();int uses=nativeRow.getUses();bindNativeOffer(nativeRow);m.clicked(2,0,click,p);
            check(o.getUses()==uses+1&&m.getSlot(0).getItem().isEmpty()&&m.getSlot(1).getItem().isEmpty(),"actual map charge not once");
            ItemStack delivered=click==ClickType.PICKUP?m.getCarried():p.getInventory().items.stream().filter(i->i.is(Items.FILLED_MAP)).findFirst().orElseThrow();
            check(delivered.getCount()==1&&Objects.equals(MapItem.getMapId(delivered),MapItem.getMapId(result))&&ItemStack.isSameItemSameTags(result,delivered),"map contents altered in delivery");
        }
        check(w.getChunkSource().getChunkNow(expected.x,expected.z)==null&&Files.notExists(targetRegion)&&w.getForcedChunks().isEmpty(),"checkout generated target");
        log("PASS_REGISTERED_CHART exactRoot="+expected.x+","+expected.z+" actualMarker="+offer.anchor().toShortString()+" independentSourceSelection=true actualVanillaClicks=2 emeralds=8 compass=1 uses=2/4 naturalMerchant=false generatedTarget=false");
        return true;
    }
    void tick(TickEvent.ServerTickEvent e){
        if(done||e.phase!=TickEvent.Phase.END)return;
        try{if(w==null)init(e);if(++age>(chart?5000:240))throw new IllegalStateException("pending native work timeout");if(!negativePassed){
            if(!io.isDone()||!ioOrphan.isDone())return;
            ioOrphan.join();check(!orphanProbe.provenAbsent()&&Arrays.equals(Files.readAllBytes(orphan),new byte[]{67,84,76})&&w.getChunkSource().getChunkNow(adjacent.x,adjacent.z)==null,"orphan was called virgin or mutated");
            io.join();check(absence.provenAbsent()&&Files.notExists(regionFile)&&w.getChunkSource().getChunkNow(far.x,far.z)==null,"native absence created file or loaded chunk");
            negativePassed=true;}
            if(chart&&!realChart())return;
            log("PASS_COMPLETE nativeMissingRegionNoCreate=true orphanExternalUnknownUnchanged=true controls=stale,soldout,full,pickup,quick priorOwnedMapUnchanged=true");
        }catch(Throwable failure){log("HOLD "+failure);failure.printStackTrace();}
        done=true;if(wire!=null)wire.finishAndReleaseAll();
    }
}
