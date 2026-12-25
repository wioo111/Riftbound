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
    private MerchantMenu m;private MerchantOffer o;private int cues;
    private final ChunkPos far=new ChunkPos(320514,-321733);
    private CompletableFuture<Void> io;private Path regionFile;private WayfindingRegionRead.Absence absence;
    private final ChunkPos adjacent=new ChunkPos(far.x+1,far.z);
    private CompletableFuture<Void> ioOrphan;private Path orphan;private WayfindingRegionRead.Absence orphanProbe;
    private boolean done,negativePassed;int age;private Path worldDir;
    private final boolean chart=Boolean.getBoolean("qa.riftstrata.chart");
    private ChunkPos expected;private Path targetRegion;private BlockPos origin;
    private static final net.minecraft.resources.ResourceLocation TOWN=new net.minecraft.resources.ResourceLocation("riftstrata","wild_badlands_settlement");
    public NativeRecovery(){if(Boolean.getBoolean("qa.riftstrata.checkout"))MinecraftForge.EVENT_BUS.addListener(this::tick);}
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
            @Override public void displayClientMessage(Component msg,boolean overlay){if(overlay)cues++;}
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
        check(cues==1&&p.getInventory().getItem(5).save(new CompoundTag()).equals(before),"held map or cooldown");log("PASS stale pickup/double quick no movement/charge oldMapPreserved true");
        // Depleted merchant and full pockets are distinct vanilla cases; do not reject a normal cursor pickup merely because pockets are full.
        setup(new ItemStack(Items.PAPER),true);check(m.getSlot(2).getItem().isEmpty(),"sold-out result");m.clicked(2,0,ClickType.PICKUP,p);
        check(m.getCarried().isEmpty()&&o.getUses()==o.getMaxUses()&&m.getSlot(0).getItem().getCount()==2&&m.getSlot(1).getItem().getCount()==1,"sold-out spent");
        for(int i=0;i<36;i++)p.getInventory().setItem(i,new ItemStack(Items.COBBLESTONE,64));
        setup(new ItemStack(Items.PAPER),false);check(m.quickMoveStack(p,2).isEmpty()&&o.getUses()==0&&m.getSlot(0).getItem().getCount()==2&&m.getSlot(1).getItem().getCount()==1,"full bags charged");
        // Genuine vanilla path positive: paid once by pickup and quick move, and nothing more.
        m.clicked(2,0,ClickType.PICKUP,p);check(m.getCarried().is(Items.PAPER)&&m.getCarried().getCount()==1&&o.getUses()==1&&m.getSlot(0).getItem().isEmpty()&&m.getSlot(1).getItem().isEmpty(),"ordinary click did not trade exactly once");
        p.getInventory().setItem(8,ItemStack.EMPTY);setup(new ItemStack(Items.PAPER),false);m.clicked(2,0,ClickType.QUICK_MOVE,p);
        check(o.getUses()==1&&p.getInventory().countItem(Items.PAPER)==1&&m.getSlot(0).getItem().isEmpty()&&m.getSlot(1).getItem().isEmpty(),"quick control did not trade exactly once");log("PASS full bag shift/sold-out/paid pickup/paid quick");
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
