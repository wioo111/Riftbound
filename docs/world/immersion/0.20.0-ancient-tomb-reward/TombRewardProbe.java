package privateqa.tombreward19;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.*;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.fml.common.Mod;

/** QA only: use actual native natural barrel or one clearly declared controlled comparison barrel. */
@Mod("tombreward19qa")
public final class TombRewardProbe {
    private static final BlockPos TOMB = new BlockPos(23,99,3076), STAND=TOMB.west(), CONTROL=TOMB.south(), CONTROL_STAND=CONTROL.west();
    private static final BlockPos ROOT = new BlockPos(0,88,3056);
    private static final long NATURAL_SEED=1420576918118739619L;
    private static final ResourceLocation TABLE=new ResourceLocation("riftstrata","chests/ancient/tomb");
    private static final ResourceLocation STRUCTURE=new ResourceLocation("riftstrata","ancient_waystation");
    private static final UUID USER=UUID.fromString("19001900-0000-4000-8000-000000001900");
    private static final Set<String> ALLOWED=Set.of("minecraft:protection","minecraft:unbreaking","minecraft:efficiency","minecraft:feather_falling");
    private final String mode=System.getProperty("tomb19.mode","");
    private ServerLevel level; private ServerPlayer p; private EmbeddedChannel wire; private int stage,ticks;
    public TombRewardProbe(){
        if(Boolean.getBoolean("tomb19.native")){
            MinecraftForge.EVENT_BUS.addListener(this::start);
            MinecraftForge.EVENT_BUS.addListener(this::tick);
        }
    }
    private static void log(String s){System.out.println("NATIVE_TOMB19 "+s);}
    private static void need(boolean v,String s){if(!v)throw new IllegalStateException(s);}
    private void start(ServerStartedEvent e){
        try{
            need(Set.of("old-open","new-fresh","new-cold").contains(mode),"explicit mode");
            var server=e.getServer();
            need(server.getWorldPath(LevelResource.ROOT).normalize().getFileName().toString().equals("Tomb19Synthetic"),"private world only");
            level=server.overworld();need(level.getSeed()==12001L&&level.getForcedChunks().isEmpty(),"exact natural world and no force tickets");
            p=new ServerPlayer(server,level,new GameProfile(USER,"Tomb19QA"));
            var c=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(c);
            c.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();
            server.getPlayerList().placeNewPlayer(c,p);server.getConnection().getConnections().add(c);
            p.setGameMode(GameType.SURVIVAL);
            p.teleportTo(level,STAND.getX()+.5,STAND.getY(),STAND.getZ()+.5,0,0);
            level.getChunkSource().move(p);
            stage=1;
            log("START "+mode+" natural barrel="+TOMB+" one controlled initial stand "+STAND);
        }catch(Throwable t){hold(t);}
    }
    private void drain(){
        wire.runPendingTasks();Object q;
        while((q=wire.readOutbound())!=null)try{
            if(q instanceof ClientboundPlayerPositionPacket pos)p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(pos.getId()));
            else if(q instanceof ClientboundKeepAlivePacket ping)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(ping.getId()));
        }finally{ReferenceCountUtil.release(q);}
    }
    private void tick(TickEvent.ServerTickEvent e){
        if(e.phase!=TickEvent.Phase.END||stage==0)return;
        try{
            p.doTick();drain();ticks++;
            need(ticks<1400&&p.isAlive()&&level.getForcedChunks().isEmpty(),"bounded active native actor");
            if(ticks%20==0){p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(p.getX(),p.getY(),p.getZ(),p.onGround()));level.getChunkSource().move(p);}
            if(level.getChunkSource().getChunkNow(TOMB.getX()>>4,TOMB.getZ()>>4)==null
                ||level.getChunkSource().getChunkNow(ROOT.getX()>>4,ROOT.getZ()>>4)==null
                ||!level.isPositionEntityTicking(TOMB))return;
            need(level.getBlockState(STAND.below()).is(Blocks.DEEPSLATE_BRICKS)&&level.getBlockState(STAND).isAir()
                    &&level.getBlockState(STAND.above()).isAir(),"native dry supported stand");
            if(!mode.equals("new-cold"))need(p.getMainHandItem().isEmpty()&&p.getOffhandItem().isEmpty(),"empty hands");
            var root=level.getChunkSource().getChunkNow(ROOT.getX()>>4,ROOT.getZ()>>4);
            var type=level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(STRUCTURE);
            var start=root.getStartForStructure(type);
            need(start!=null&&start.isValid()&&start.getChunkPos().equals(root.getPos())
                    &&start.getPieces().stream().anyMatch(w->w.getBoundingBox().isInside(TOMB)),"actual persisted natural tomb start");
            if(mode.equals("new-cold")){cold();finish();return;}
            var natural=tile(TOMB); var nbt=natural.saveWithFullMetadata();
            need(nbt.getString("LootTable").equals(TABLE.toString())&&nbt.getLong("LootTableSeed")==NATURAL_SEED
                    &&!nbt.contains("Items"),"untouched real original tomb seed/tag");
            log("REAL_NATURAL root="+root.getPos()+" pos="+TOMB+" seed="+NATURAL_SEED);
            if(mode.equals("old-open")){
                var old=predict(TOMB,NATURAL_SEED);
                need(!hasBook(old),"old package has no enchanted pool");
                var moved=openAndTake(TOMB,old,false);
                need(!moved.isEmpty(),"old actual pickup");
                var after=tile(TOMB).saveWithFullMetadata();
                need(!after.contains("LootTable")&&after.contains("Items",Tag.TAG_LIST),"native old opened inventory");
                log("OLD_OPEN_PASS retained_sha="+shaItems(after)+" originalPickup="+moved.save(new CompoundTag()));
                finish();return;
            }
            newFresh();finish();
        }catch(Throwable t){hold(t);}
    }
    private RandomizableContainerBlockEntity tile(BlockPos at){
        need(level.getBlockState(at).is(Blocks.BARREL),"actual barrel "+at);
        var be=level.getBlockEntity(at);
        need(be instanceof RandomizableContainerBlockEntity,"actual native container "+at);
        return (RandomizableContainerBlockEntity)be;
    }
    private List<ItemStack> predict(BlockPos at,long seed){
        var params=new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN,Vec3.atCenterOf(at))
            .withParameter(LootContextParams.THIS_ENTITY,p).withLuck(p.getLuck()).create(LootContextParamSets.CHEST);
        return level.getServer().getLootData().getLootTable(TABLE).getRandomItems(params,seed);
    }
    private static boolean hasBook(List<ItemStack> rows){return rows.stream().anyMatch(x->x.is(Items.ENCHANTED_BOOK));}
    private static String shaItems(CompoundTag tag)throws Exception{
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
            .digest(tag.getList("Items",Tag.TAG_COMPOUND).toString().getBytes(StandardCharsets.UTF_8)));
    }
    private static Map<String,Integer> counts(List<ItemStack> rows){
        Map<String,Integer> out=new TreeMap<>();
        for(var s:rows)if(!s.isEmpty()) {
            var copy=s.copy();copy.setCount(1);
            out.merge(copy.save(new CompoundTag()).toString(),s.getCount(),Integer::sum);
        }
        return out;
    }
    private void checkEnchantment(ItemStack s){
        need(s.is(Items.ENCHANTED_BOOK)&&s.getCount()==1,"one native enchanted book");
        var data=EnchantedBookItem.getEnchantments(s);
        need(data.size()==1,"one actual stored enchantment");
        var e=data.getCompound(0);String id=e.getString("id");
        var value=net.minecraftforge.registries.ForgeRegistries.ENCHANTMENTS.getValue(new ResourceLocation(id));
        need(ALLOWED.contains(id)&&value!=null&&e.getShort("lvl")>=value.getMinLevel()&&e.getShort("lvl")<=value.getMaxLevel(),"actual allowed enchantment and native level "+e);
    }
    private void checkTwoRolls(List<ItemStack> rows){
        Map<Item,Integer> sums=new HashMap<>();int enchanted=0;
        for(var s:rows)if(!s.isEmpty()){
            if(s.is(Items.ENCHANTED_BOOK)){checkEnchantment(s);enchanted+=s.getCount();}
            else sums.merge(s.getItem(),s.getCount(),Integer::sum);
        }
        int rolls=0;
        for(var e:sums.entrySet()){
            int unit=e.getKey()==Items.AMETHYST_SHARD?4:e.getKey()==Items.GOLD_INGOT||e.getKey()==Items.BOOK?2:e.getKey()==Items.NAME_TAG?1:0;
            need(unit>0&&e.getValue()%unit==0,"original reward unchanged "+e);rolls+=e.getValue()/unit;
        }
        need(rolls==2&&enchanted<=1,"original 2 rolls + at most 1 bonus");
    }
    private void openNative(BlockPos at){
        Vec3 target=Vec3.atCenterOf(at);
        var hit=level.clip(new ClipContext(p.getEyePosition(),target,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
        need(hit.getType()==HitResult.Type.BLOCK&&hit.getBlockPos().equals(at),"native reachable barrel ray "+hit);
        var interaction=p.gameMode.useItemOn(p,level,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
        need(p.containerMenu!=p.inventoryMenu&&p.containerMenu.slots.size()>=27&&interaction.consumesAction(),"actual native chest menu "+interaction);
    }
    private List<ItemStack> menuRows(){
        List<ItemStack> rows=new ArrayList<>();
        for(int i=0;i<27;i++)rows.add(p.containerMenu.getSlot(i).getItem().copy());
        return rows;
    }
    private ItemStack openAndTake(BlockPos at,List<ItemStack> expected,boolean preferBook){
        openNative(at);var rows=menuRows();
        need(counts(rows).equals(counts(expected)),"real menu matches production table "+counts(rows)+" expected "+counts(expected));
        checkTwoRolls(rows);
        int slot=-1;
        for(int i=0;i<rows.size();i++)if(!rows.get(i).isEmpty()&&(!preferBook||rows.get(i).is(Items.ENCHANTED_BOOK))){slot=i;break;}
        need(slot>=0,"native real reward slot");
        var item=rows.get(slot);
        var moved=p.containerMenu.quickMoveStack(p,slot);
        need(!moved.isEmpty()&&ItemStack.isSameItemSameTags(moved,item)&&p.containerMenu.getSlot(slot).getItem().isEmpty(),"one actual native quick move result");
        int actual=0;for(int i=0;i<p.getInventory().getContainerSize();i++){
            var s=p.getInventory().getItem(i);if(ItemStack.isSameItemSameTags(s,item))actual+=s.getCount();
        }
        need(actual>=moved.getCount(),"actual player inventory");
        if(preferBook)checkEnchantment(moved);
        var retained=counts(menuRows());p.closeContainer();
        openNative(at);need(retained.equals(counts(menuRows())),"same actual barrel never replenishes on reopening");p.closeContainer();
        log("OPEN_NATIVE pos="+at+" actualBook="+hasBook(rows)+" acquired="+moved.save(new CompoundTag())+" supportSeedTable=true");
        return moved;
    }
    private void newFresh(){
        long positive=0,negative=0;int tested=0;
        List<ItemStack> predictedNatural=predict(TOMB,NATURAL_SEED);
        checkTwoRolls(predictedNatural);
        for(long i=1;i<=128;i++){
            var rows=predict(CONTROL,i);checkTwoRolls(rows);tested++;
            if(hasBook(rows)&&positive==0)positive=i;
            if(!hasBook(rows)&&negative==0)negative=i;
            if(positive!=0&&negative!=0)break;
        }
        need(positive!=0&&negative!=0,"bounded actual table both outcomes");
        boolean naturalBook=hasBook(predictedNatural);
        log("TABLE_NATIVE_SAMPLES tested="+tested+" firstPositive="+positive+" firstNegative="+negative+" unchangedNaturalSeedBook="+naturalBook);
        openAndTake(TOMB,predictedNatural,naturalBook);
        // The second, opposite outcome is explicitly a single controlled barrel
        // in this disposable world; never edit the natural seed or its contents.
        need(level.getBlockState(CONTROL).isAir()&&level.getBlockState(CONTROL.above()).isAir()
            &&level.getBlockState(CONTROL.below()).is(Blocks.DEEPSLATE_BRICKS)
            &&level.getBlockState(CONTROL_STAND).isAir()&&level.getBlockState(CONTROL_STAND.above()).isAir(),"clear private control");
        level.setBlockAndUpdate(CONTROL,Blocks.BARREL.defaultBlockState());
        long selected=naturalBook?negative:positive;
        tile(CONTROL).setLootTable(TABLE,selected);
        p.teleportTo(level,CONTROL_STAND.getX()+.5,CONTROL_STAND.getY(),CONTROL_STAND.getZ()+.5,0,0);
        drain();
        var expected=predict(CONTROL,selected);
        need(hasBook(expected)!=naturalBook,"opposite control");
        log("CONTROL_ONE_ARTIFICIAL_BARREL pos="+CONTROL+" selectedSeed="+selected+" book="+hasBook(expected));
        openAndTake(CONTROL,expected,!naturalBook);
        log("NEW_FRESH_PASS native natural and controlled opposite, one valid stored enchantment actually acquired, original rewards retained");
    }
    private void cold()throws Exception {
        var tag=tile(TOMB).saveWithFullMetadata();String expected=System.getProperty("tomb19.oldItemsSha","");
        need(expected.length()==64&&!tag.contains("LootTable")&&tag.contains("Items",Tag.TAG_LIST)&&shaItems(tag).equals(expected),"already opened A original items exact");
        openNative(TOMB);need(!hasBook(menuRows()),"no retroactive bonus in opened old natural barrel");p.closeContainer();
        var after=tile(TOMB).saveWithFullMetadata();need(!after.contains("LootTable")&&shaItems(after).equals(expected),"native reopen preserved old items exact");
        log("NEW_COLD_PASS same natural barrel no retroactive loot; retained_sha="+expected);
    }
    private void hold(Throwable t){log("HOLD "+t);finish();}
    private void finish(){
        stage=0;if(p!=null){if(p.containerMenu!=p.inventoryMenu)p.closeContainer();level.getServer().getPlayerList().remove(p);p=null;}
        if(wire!=null){wire.finishAndReleaseAll();wire=null;}log("STOP_NOW");
    }
}
