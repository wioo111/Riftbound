package dev.riftstrata.world.badlands;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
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
    private static final ResourceLocation SEAL=new ResourceLocation("riftstrata","old_king_seal");
    private record Snapshot(ChestBlockEntity chest,BadlandsProductionTown.Instance instance,ItemStack signature,int source,int actor){}
    static void mark(ChestBlockEntity chest,BadlandsProductionTown.Instance i){
        if(i.world(LOCAL).equals(chest.getBlockPos())){
            chest.getPersistentData().put(MARK,i.save());chest.setChanged();
        }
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
            if(s.isEmpty()||!BuiltInRegistries.ITEM.getKey(s.getItem()).equals(SEAL))return null;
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
            BadlandsProductionAtmosphere.onRewardTaken(p,s.instance(),s.chest().getBlockPos());
            s.chest().getPersistentData().putBoolean(TAKEN,true);s.chest().setChanged();
        }catch(RuntimeException ignored){/* Never interfere with the completed vanilla transaction. */}
    }
}
