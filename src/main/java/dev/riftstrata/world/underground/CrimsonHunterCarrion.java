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
    private static final String PROOF="RiftstrataHunterCarrion";
    private CrimsonHunterCarrion(){}
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void actualDrops(LivingDropsEvent event){
        if(event.isCanceled()||event.isRecentlyHit()||!(event.getEntity().level() instanceof ServerLevel level)
                ||!(event.getSource().getEntity() instanceof CrimsonHunter hunter)
                ||!event.getEntity().getUUID().equals(hunter.currentPrey())
                ||event.getEntity().getType()!=net.minecraft.world.entity.EntityType.ZOMBIE)return;
        for(ItemEntity item:event.getDrops()){
            if(!item.getItem().is(Items.ROTTEN_FLESH)||!unowned(item))continue;
            // Store short-lived source identity on the original existing item,
            // not on a second copied stack or a hunter that could leave the area.
            CompoundTag proof=new CompoundTag();
            proof.putUUID("Hunter",hunter.getUUID());proof.putUUID("Item",item.getUUID());
            proof.putString("Dimension",level.dimension().location().toString());
            proof.putInt("Count",item.getItem().getCount());proof.putLong("Until",level.getGameTime()+200);
            proof.putDouble("X",item.getX());proof.putDouble("Y",item.getY());proof.putDouble("Z",item.getZ());
            item.getPersistentData().put(PROOF,proof);
            break;
        }
    }
    static boolean marked(ItemEntity item){return item.getPersistentData().contains(PROOF,net.minecraft.nbt.Tag.TAG_COMPOUND);}
    static CompoundTag validProof(ItemEntity item,ServerLevel level){
        if(!marked(item))return null;
        CompoundTag proof=item.getPersistentData().getCompound(PROOF);
        var origin=new net.minecraft.world.phys.Vec3(proof.getDouble("X"),proof.getDouble("Y"),proof.getDouble("Z"));
        if(!proof.hasUUID("Hunter")||!proof.hasUUID("Item")||!proof.getUUID("Item").equals(item.getUUID())
                ||!proof.getString("Dimension").equals(level.dimension().location().toString())
                ||!proof.contains("X",net.minecraft.nbt.Tag.TAG_DOUBLE)||!proof.contains("Y",net.minecraft.nbt.Tag.TAG_DOUBLE)||!proof.contains("Z",net.minecraft.nbt.Tag.TAG_DOUBLE)
                ||!Double.isFinite(origin.x)||!Double.isFinite(origin.y)||!Double.isFinite(origin.z)
                ||!item.isAlive()||!item.getItem().is(Items.ROTTEN_FLESH)||!unowned(item)
                ||item.getItem().getCount()!=proof.getInt("Count")||level.getGameTime()>=proof.getLong("Until")
                ||proof.getLong("Until")>level.getGameTime()+200||item.position().distanceToSqr(origin)>9){
            item.getPersistentData().remove(PROOF);return null;
        }
        return proof;
    }
    static boolean unowned(ItemEntity item){
        CompoundTag tag=item.saveWithoutId(new CompoundTag());
        return !tag.contains("Owner")&&!tag.contains("Thrower");
    }
}
