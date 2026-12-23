package dev.riftstrata.world.underground;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Read the original vanilla drop event, never change the drops or grant items. */
@Mod.EventBusSubscriber(modid="riftstrata")
public final class CrimsonHunterCarrion {
    private CrimsonHunterCarrion(){}
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void actualDrops(LivingDropsEvent event){
        if(event.isCanceled()||event.isRecentlyHit()||!(event.getEntity().level() instanceof ServerLevel level)
                ||!(event.getSource().getEntity() instanceof CrimsonHunter hunter)
                ||!event.getEntity().getUUID().equals(hunter.currentPrey())
                ||event.getEntity().getType()!=net.minecraft.world.entity.EntityType.ZOMBIE)return;
        for(ItemEntity item:event.getDrops()){
            if(!item.getItem().is(Items.ROTTEN_FLESH)||!unowned(item))continue;
            hunter.rememberActualCarrion(item,level.getGameTime());
            // The actual drop event supplies the ItemEntity UUID; no fabricated claim.
            break;
        }
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void pickup(net.minecraftforge.event.entity.player.EntityItemPickupEvent event){
        ItemEntity item=event.getItem();
        if(!(item.level() instanceof ServerLevel level))return;
        for(var hunter:level.getEntitiesOfClass(CrimsonHunter.class,item.getBoundingBox().inflate(14,5,14),
            CrimsonHunter::isAlive))hunter.invalidateCarrion(item.getUUID());
    }
    static boolean unowned(ItemEntity item){
        CompoundTag tag=item.saveWithoutId(new CompoundTag());
        return !tag.contains("Owner")&&!tag.contains("Thrower");
    }
}
