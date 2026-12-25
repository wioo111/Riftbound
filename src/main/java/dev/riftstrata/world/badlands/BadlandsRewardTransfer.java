package dev.riftstrata.world.badlands;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

/** Transaction observer: only an actual transfer from the original worldgen
 * deep cache into the clicking survival player's inventory or carried stack.
 * No synthetic rewards, no slot mutation, no retained player/menu references. */
public final class BadlandsRewardTransfer {
    private static final String MARK="RiftstrataBadlandsDeepCache",TAKEN="RiftstrataBadlandsDeepCacheTaken";
    private static final BlockPos LOCAL=new BlockPos(110,10,8);
    private static final String PROVENANCE="RiftstrataBadlandsCacheOrigin";
    private static final ResourceLocation LOOT=new ResourceLocation("riftstrata","chests/production/badlands/deep_hall");
    private static final ResourceLocation SEAL=new ResourceLocation("riftstrata","old_king_seal");
    private record Snapshot(ChestBlockEntity chest,BadlandsProductionTown.Instance instance,ItemStack signature,int source,int actor){}
    static void mark(ChestBlockEntity chest,BadlandsProductionTown.Instance i){
        if(i.world(LOCAL).equals(chest.getBlockPos())){
            chest.getPersistentData().put(MARK,i.save());chest.setChanged();
        }
    }
    private static CompoundTag signature(ServerLevel level,BadlandsProductionTown.Instance i){
        var t=i.save();t.putLong("Seed",level.getSeed());t.putString("Dimension",level.dimension().location().toString());return t;
    }
    /** Only the exact native original loot unpack receives a receipt. No
     * generic player-inserted seal can acquire source provenance. */
    public static Object beforeLoot(RandomizableContainerBlockEntity raw,ResourceLocation table){
        try{
            if(!LOOT.equals(table)||!(raw instanceof ChestBlockEntity chest)||!(raw.getLevel() instanceof ServerLevel l))return null;
            var i=BadlandsProductionTown.Instance.read(chest.getPersistentData().getCompound(MARK));
            if(i.isEmpty()||!i.get().world(LOCAL).equals(raw.getBlockPos()))return null;
            // The loot may be unpacked by a hopper; still prove the actual
            // newly generated item, without awarding the player event.
            var at=chest.getBlockPos();var c=l.getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4);
            if(c==null||c.getBlockEntity(at)!=raw||BadlandsProductionTown.loadedInstance(l,c).filter(i.get()::equals).isEmpty())return null;
            return signature(l,i.get());
        }catch(RuntimeException ignored){return null;}
    }
    public static void afterLoot(RandomizableContainerBlockEntity raw,ResourceLocation remaining,Object receipt){
        if(remaining!=null||!(receipt instanceof CompoundTag marker)||!(raw instanceof ChestBlockEntity chest))return;
        try{
            ItemStack seal=null;
            for(int n=0;n<chest.getContainerSize();n++){
                var item=chest.getItem(n);
                if(item.isEmpty()||!BuiltInRegistries.ITEM.getKey(item.getItem()).equals(SEAL))continue;
                if(seal!=null||item.getCount()!=1)return;seal=item;
            }
            if(seal!=null){
                seal.getOrCreateTag().put(PROVENANCE,marker.copy());
                // A region reward also continues the existing adventure. Only
                // issue a chart from the established proven entrance; otherwise
                // use an honest vanilla book with the existing route clue and
                // the same seal's existing sensing gesture. No far chunk search.
                if(raw.getLevel() instanceof ServerLevel l){
                    var target=new ResourceLocation("riftstrata","ancient_waystation");
                    int empty=-1;for(int n=0;n<chest.getContainerSize();n++)if(chest.getItem(n).isEmpty()){empty=n;break;}
                    if(empty>=0){
                        var book=dev.riftstrata.world.wayfinding.VillageWayfinding.newExplorationMap(l,chest.getBlockPos(),target).orElseGet(()->{
                            var clue=dev.riftstrata.world.wayfinding.VillageWayfinding.newClueBook(l,chest.getBlockPos(),target);
                            var page=net.minecraft.network.chat.Component.translatable("riftstrata.badlands.deep_seal_clue");
                            clue.getOrCreateTag().getList("pages",net.minecraft.nbt.Tag.TAG_STRING).add(net.minecraft.nbt.StringTag.valueOf(net.minecraft.network.chat.Component.Serializer.toJson(page)));
                            clue.setHoverName(net.minecraft.network.chat.Component.translatable("riftstrata.badlands.deep_seal_title"));
                            return clue;
                        });
                        chest.setItem(empty,book);
                    }
                }
                chest.setChanged();
            }
        }catch(RuntimeException ignored){}
    }
    private static boolean survival(ServerPlayer p){return p.isAlive()&&p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL;}
    private static boolean matches(ItemStack a,ItemStack b){return !a.isEmpty()&&ItemStack.isSameItemSameTags(a,b);}
    private static int sourceCount(ChestBlockEntity c,ItemStack key){
        int n=0;for(int i=0;i<c.getContainerSize();i++){var s=c.getItem(i);if(matches(s,key))n+=s.getCount();}return n;
    }
    private static int actorCount(ServerPlayer p,AbstractContainerMenu menu,ItemStack key){
        int n=0;var inv=p.getInventory();
        for(int i=0;i<inv.getContainerSize();i++){var s=inv.getItem(i);if(matches(s,key))n+=s.getCount();}
        var held=menu.getCarried();return n+(matches(held,key)?held.getCount():0);
    }
    private static boolean owns(ServerPlayer p,ChestBlockEntity chest,BadlandsProductionTown.Instance i){
        var at=chest.getBlockPos();var l=p.serverLevel();var c=l.getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4);
        return c!=null&&i.world(LOCAL).equals(at)&&c.getBlockEntity(at)==chest&&BadlandsProductionTown.loadedInstance(l,c).filter(i::equals).isPresent()
                &&p.distanceToSqr(at.getX()+.5,at.getY()+.5,at.getZ()+.5)<=64;
    }
    public static Object before(AbstractContainerMenu menu,int index,ClickType type,Player actor){
        try{
            if(!(actor instanceof ServerPlayer p)||!survival(p)||p.containerMenu!=menu||!(menu instanceof ChestMenu m)
                    ||!(m.getContainer() instanceof ChestBlockEntity chest)||index<0||index>=chest.getContainerSize()
                    ||!(type==ClickType.PICKUP||type==ClickType.QUICK_MOVE||type==ClickType.SWAP)
                    ||chest.getPersistentData().getBoolean(TAKEN))return null;
            var i=BadlandsProductionTown.Instance.read(chest.getPersistentData().getCompound(MARK));
            if(i.isEmpty()||!owns(p,chest,i.get()))return null;
            ItemStack s=menu.getSlot(index).getItem();
            if(s.isEmpty()||!BuiltInRegistries.ITEM.getKey(s.getItem()).equals(SEAL)||s.getTag()==null
                    ||!s.getTag().getCompound(PROVENANCE).equals(signature(p.serverLevel(),i.get())))return null;
            var key=s.copy();key.setCount(1);
            return new Snapshot(chest,i.get(),key,sourceCount(chest,key),actorCount(p,menu,key));
        }catch(RuntimeException ignored){return null;}
    }
    public static void after(AbstractContainerMenu menu,Player actor,Object receipt){
        if(!(receipt instanceof Snapshot s)||!(actor instanceof ServerPlayer p))return;
        try{
            if(!survival(p)||p.containerMenu!=menu||!owns(p,s.chest(),s.instance())||s.chest().getPersistentData().getBoolean(TAKEN))return;
            int removed=s.source()-sourceCount(s.chest(),s.signature());
            int received=actorCount(p,menu,s.signature())-s.actor();
            if(removed<=0||received!=removed)return;
            dev.riftstrata.world.wayfinding.VillageWayfinding.rewardedBadlands(p,s.instance(),s.chest().getBlockPos(),s.signature());
            BadlandsProductionAtmosphere.onRewardTaken(p,s.instance(),s.chest().getBlockPos());
            s.chest().getPersistentData().putBoolean(TAKEN,true);s.chest().setChanged();
        }catch(RuntimeException ignored){/* Never interfere with the completed vanilla transaction. */}
    }
}
