package privateqa.craftreeval;

import com.mojang.authlib.GameProfile;
import dev.riftstrata.world.lostvillage.LostVillageProductionStructure;
import dev.riftstrata.world.wayfinding.VillageWayfinding;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.io.File;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Actual already generated modern village source in an immutable donor clone.
 * The three case admissions are explicitly controlled; actual vanilla use,
 * normal native server ticks, actual pickup and native chest menu transfer. */
@Mod("private_craft_village")
public final class VillageNatural {
    static final BlockPos[] TARGET={new BlockPos(70,32,17),new BlockPos(98,32,11),new BlockPos(83,15,38)};
    static final BlockPos[] STAND={new BlockPos(69,32,17),new BlockPos(97,32,11),new BlockPos(84,15,38)};
    static final UUID ACTOR=UUID.fromString("8d13075b-f95f-4f7e-8eb2-2de54d342288");
    static final String ARCH="riftstrata:archaeology/village",CRYPT="riftstrata:chests/reshape/lost_village/crypt_relic";
    static final File EXPECTED=new File("craft-village-native-inventory.nbt");
    ServerPlayer p;ServerLevel w;EmbeddedChannel wire;LostVillageProductionStructure.Instance instance;
    int index,phase,wait,previousWear,acks;boolean cold,stopped,record;long since;ItemStack expected=ItemStack.EMPTY;
    Map<CompoundTag,Integer> before,contents;Set<UUID> prior=new HashSet<>();
    public VillageNatural(){MinecraftForge.EVENT_BUS.register(this);}
    static void need(boolean b,String m){if(!b)throw new IllegalStateException(m);}
    static int prop(String n){return Integer.parseInt(System.getProperty("qa.craftv."+n));}
    static void row(String s){System.out.println("CRAFT_VILLAGE "+s);}
    @SubscribeEvent public void tick(TickEvent.ServerTickEvent e){
        if(!Boolean.getBoolean("qa.craftv.enabled")||stopped||e.phase!=TickEvent.Phase.END)return;
        try{
            if(p==null){if(++wait>=40)begin(e.getServer());return;}
            pump();
            need(p.isAlive()&&p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL&&p.getInventory().countItem(Items.BRUSH)==1,"native survival actor killed, changed mode, or gained/lost brush");
            if(phase!=1)need(w.getChunkSource().getChunkNow(target().getX()>>4,target().getZ()>>4)!=null,"actual source became unavailable during transaction");
            switch(phase){case 1->admitted();case 2->brush();case 3->pickup();case 4->cache();case 5->coldWait();default->throw new IllegalStateException("phase");}
            need(w.getGameTime()-since<280,"bounded scene timeout index="+index+" phase="+phase);
        }catch(Throwable f){stopped=true;row("HOLD "+f);f.printStackTrace();}
    }
    void begin(MinecraftServer srv)throws Exception{
        String name=srv.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName().toString();
        need(name.equals("CraftVillageNatural"),"private actual donor clone only");
        cold=Boolean.getBoolean("qa.craftv.cold");w=srv.overworld();
        var root=new ChunkPos(prop("rx"),prop("rz"));var origin=new BlockPos(prop("x"),prop("y"),prop("z"));
        instance=new LostVillageProductionStructure.Instance(root,origin,Rotation.valueOf(System.getProperty("qa.craftv.turn")),prop("version"),prop("end"),prop("approach"),prop("endx"));
        need(instance.valid(),"reviewed exact native instance identity");
        p=new ServerPlayer(srv,w,new GameProfile(ACTOR,"CraftVillageQA"));
        var conn=new Connection(PacketFlow.SERVERBOUND);wire=new EmbeddedChannel(conn);conn.setProtocol(ConnectionProtocol.PLAY);wire.runPendingTasks();
        srv.getPlayerList().placeNewPlayer(conn,p);srv.getConnection().getConnections().add(conn);
        need(p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL,"actual Survival admission");
        if(!cold){
            need(p.getInventory().isEmpty(),"new actor not empty");
            p.getInventory().setItem(0,new ItemStack(Items.BRUSH));p.getInventory().selected=0;
        }else{
            need(EXPECTED.isFile(),"previous actual warm inventory evidence missing");
            var tag=NbtIo.readCompressed(EXPECTED);
            need(tag.getList("Inventory",Tag.TAG_COMPOUND).equals(p.getInventory().save(new ListTag())),"cold actual persisted inventory differs");
            record=tag.getBoolean("record");
            row("COLD_INVENTORY exact=true");
        }
        need(p.getMainHandItem().is(Items.BRUSH),"one controlled ordinary brush");
        admit();
    }
    BlockPos target(){return instance.world(TARGET[index]);}
    BlockPos stand(){return instance.world(STAND[index]);}
    void admit(){
        var at=stand();acks=0;phase=1;since=w.getGameTime();
        // Independent disclosed controlled case entrance, not an unassisted traversal claim.
        p.teleportTo(w,at.getX()+.5,at.getY(),at.getZ()+.5,0,0);
        row("ADMISSION scene="+index+" stand="+at.asLong()+" target="+target().asLong()+" cold="+cold);
    }
    void pump(){
        wire.runPendingTasks();wire.runScheduledPendingTasks();Object m;
        for(int i=0;i<4096&&(m=wire.readOutbound())!=null;i++)try{
            if(m instanceof ClientboundKeepAlivePacket k)p.connection.handleKeepAlive(new ServerboundKeepAlivePacket(k.getId()));
            else if(m instanceof ClientboundPlayerPositionPacket k){
                need(phase==1&&++acks<=4,"server corrected position after actual use");
                p.connection.handleAcceptTeleportPacket(new ServerboundAcceptTeleportationPacket(k.getId()));
            }
        }finally{ReferenceCountUtil.release(m);}
    }
    Map<CompoundTag,Integer> stock(Collection<ItemStack> xs){
        var out=new HashMap<CompoundTag,Integer>();
        for(var x:xs)if(!x.isEmpty()&&!x.is(Items.BRUSH)){var key=x.save(new CompoundTag());key.putByte("Count",(byte)1);out.merge(key,x.getCount(),Integer::sum);}
        return out;
    }
    Map<CompoundTag,Integer> inventory(){return stock(p.getInventory().items);}
    static Map<CompoundTag,Integer> add(Map<CompoundTag,Integer> a,Map<CompoundTag,Integer> b){
        var out=new HashMap<>(a);b.forEach((k,n)->out.merge(k,n,Integer::sum));return out;
    }
    void admitted(){
        var at=target();var floor=stand().below();var c=w.getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4);
        var sc=w.getChunkSource().getChunkNow(floor.getX()>>4,floor.getZ()>>4);
        if(c==null||sc==null||acks==0)return; // ordinary actor tickets only
        need(LostVillageProductionStructure.loadedFinalInstance(w,c).filter(instance::equals).isPresent()
            &&LostVillageProductionStructure.loadedFinalInstance(w,sc).filter(instance::equals).isPresent(),"exact final native source owner");
        var feet=stand();
        need(p.blockPosition().equals(feet)&&w.noCollision(p,p.getBoundingBox())
            &&w.getBlockState(floor).isCollisionShapeFullBlock(w,floor)
            &&w.getBlockState(feet).isAir()&&w.getBlockState(feet.above()).isAir(),"actual physical safe source stand");
        before=inventory();prior.clear();for(var i:w.getEntitiesOfClass(ItemEntity.class,new AABB(at).inflate(4)))prior.add(i.getUUID());
        previousWear=p.getMainHandItem().getDamageValue();expected=ItemStack.EMPTY;
        var delta=Vec3.atCenterOf(at).subtract(p.getEyePosition());
        float yaw=(float)(Math.atan2(-delta.x,delta.z)*180/Math.PI),pitch=(float)(-Math.atan2(delta.y,Math.sqrt(delta.x*delta.x+delta.z*delta.z))*180/Math.PI);
        p.setYRot(yaw);p.setXRot(pitch);p.setYHeadRot(yaw);
        var hit=p.pick(4.5,1,false);
        need(hit instanceof BlockHitResult&&((BlockHitResult)hit).getBlockPos().equals(at),"real source ray hit");
        if(index<2){
            if(cold){
                need(c.getBlockState(at).is(Blocks.GRAVEL)&&c.getBlockEntity(at)==null,"cold spent original deposit restored or duplicated");
            }else{
                need(c.getBlockState(at).is(Blocks.SUSPICIOUS_GRAVEL)&&c.getBlockState(at.below()).is(Blocks.MOSSY_COBBLESTONE)
                    &&c.getBlockEntity(at) instanceof BrushableBlockEntity,"actual authored supported brushable");
                var tile=(BrushableBlockEntity)c.getBlockEntity(at);var tag=tile.saveWithFullMetadata();
                need(tag.getString("LootTable").equals(ARCH)&&tile.getItem().isEmpty(),"actual fresh unopened authored deposit");
                row("SEALED scene="+index+" seed="+tag.getLong("LootTableSeed"));
            }
            var result=p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,(BlockHitResult)hit);
            if(cold){phase=5;since=w.getGameTime();}
            else{need(p.isUsingItem(),"native brush did not start: "+result);phase=2;since=w.getGameTime();}
        }else{
            var tile=c.getBlockEntity(at);need(tile instanceof ChestBlockEntity&&c.getBlockState(at).is(Blocks.CHEST),"actual authored crypt chest");
            var box=(ChestBlockEntity)tile;var tag=box.saveWithFullMetadata();
            if(cold)need(!tag.contains("LootTable")&&box.isEmpty(),"cold spent chest regenerated");
            else need(tag.getString("LootTable").equals(CRYPT),"exact original native unopened crypt table");
            p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,(BlockHitResult)hit);
            need(p.containerMenu instanceof ChestMenu,"actual native chest menu absent");phase=4;since=w.getGameTime();
        }
    }
    void brush(){
        var at=target();var be=w.getBlockEntity(at);
        if(be instanceof BrushableBlockEntity tile){
            if(expected.isEmpty()&&!tile.getItem().isEmpty()){
                expected=tile.getItem().copy();
                need(expected.getCount()==1&&!tile.saveWithoutMetadata().contains("LootTable"),"native authored brush roll/consume");
                if(expected.is(Items.FILLED_MAP)){
                    var key=VillageWayfinding.fieldTarget(expected);var mark=expected.getTagElement(VillageWayfinding.MAP_TAG);
                    need(key!=null&&key.toString().equals("riftstrata:lost_village")&&mark!=null&&mark.contains("anchor",Tag.TAG_LONG)
                        &&mark.getLong("anchor")!=instance.entryFeet().asLong()
                        &&(!mark.contains("root")||mark.contains("root",Tag.TAG_LONG)&&mark.getLong("root")!=instance.root().toLong()),"current own-village chart escaped exclusion");
                }
                row("UNPACK scene="+index+" item="+expected.save(new CompoundTag()));
            }
            return;
        }
        need(w.getBlockState(at).is(Blocks.GRAVEL)&&!expected.isEmpty()
            &&p.getMainHandItem().getDamageValue()==previousWear+1,"actual brush completion and one wear");
        phase=3;since=w.getGameTime();
    }
    void pickup(){
        var gain=stock(List.of(expected));var wanted=add(before,gain);
        if(inventory().equals(wanted)){
            need(w.getEntitiesOfClass(ItemEntity.class,new AABB(target()).inflate(4),i->!prior.contains(i.getUUID())&&ItemStack.isSameItemSameTags(i.getItem(),expected)).isEmpty(),"duplicate drop after actual inventory");
            row("BRUSH_PASS scene="+index+" inventoryActual=true item="+expected.save(new CompoundTag())+" nativeWear=1");next();return;
        }
        need(inventory().equals(before),"unexpected inventory change during pickup");
        // Walk a small ordinary native packet step, still on the same supported floor.
        var drops=w.getEntitiesOfClass(ItemEntity.class,new AABB(target()).inflate(4),i->!prior.contains(i.getUUID())&&ItemStack.isSameItemSameTags(i.getItem(),expected));
        if(drops.size()!=1)return;var d=drops.get(0);var dir=d.position().subtract(p.position()).multiply(1,0,1);
        if(dir.lengthSqr()<.001)return;
        var offset=dir.normalize().scale(.08);var to=p.position().add(offset);
        if(w.noCollision(p,p.getBoundingBox().move(offset))&&p.onGround())
            p.connection.handleMovePlayer(new ServerboundMovePlayerPacket.Pos(to.x,to.y,to.z,true));
    }
    void cache(){
        var m=(ChestMenu)p.containerMenu;
        var box=m.getContainer();need(box==w.getBlockEntity(target())&&box.getContainerSize()==27,"same actual single crypt container");
        var loot=new ArrayList<ItemStack>();for(int j=0;j<27;j++)if(!box.getItem(j).isEmpty())loot.add(box.getItem(j).copy());
        if(cold){
            need(loot.isEmpty()&&inventory().equals(before),"cold crypt repeat changed inventory");
            p.closeContainer();row("CRYPT_COLD_PASS empty=true inventoryExact=true");next();return;
        }
        need(!loot.isEmpty()&&!((ChestBlockEntity)box).saveWithoutMetadata().contains("LootTable"),"native loot never unpacked");
        contents=stock(loot);record=loot.stream().anyMatch(x->new ResourceLocation("riftstrata","record_last_bell").equals(net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(x.getItem())));
        for(int j=0;j<27;j++)if(m.getSlot(j).hasItem())m.clicked(j,0,ClickType.QUICK_MOVE,p);
        need(p.getInventory().countItem(Items.BRUSH)==1&&p.getMainHandItem().getDamageValue()==previousWear,"crypt transfer cannot give or consume test brush");
        need(box.isEmpty()&&inventory().equals(add(before,contents)),"real chest transfer lost/duplicated native stock");
        p.closeContainer();row("CRYPT_PASS transferred=true recordActuallyObtained="+record+" distinct="+contents.size());next();
    }
    void coldWait(){
        if(w.getGameTime()-since<45)return;
        p.releaseUsingItem();need(w.getBlockState(target()).is(Blocks.GRAVEL)&&w.getBlockEntity(target())==null
            &&inventory().equals(before)&&p.getMainHandItem().getDamageValue()==previousWear,"spent native deposit produced reward again");
        row("BRUSH_COLD_PASS scene="+index+" noRepeat=true inventoryExact=true");next();
    }
    void next(){
        index++;if(index<TARGET.length){admit();return;}
        try{
            if(!cold){var t=new CompoundTag();t.put("Inventory",p.getInventory().save(new ListTag()));t.putBoolean("record",record);need(!EXPECTED.exists(),"existing warm inventory evidence");NbtIo.writeCompressed(t,EXPECTED);}
            stopped=true;row((cold?"COLD_COMPLETE":"WARM_COMPLETE")+" actualSourceCases=3 recordActuallyObtained="+record+" naturalTraversal=false");
            w.getServer().getPlayerList().remove(p);wire.finishAndReleaseAll();
        }catch(Exception e){throw new IllegalStateException(e);}
    }
}
