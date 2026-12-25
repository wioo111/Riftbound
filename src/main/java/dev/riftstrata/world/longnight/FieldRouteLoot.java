package dev.riftstrata.world.longnight;

import java.util.Map;
import dev.riftstrata.world.wayfinding.VillageWayfinding;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.entity.vehicle.MinecartChest;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.*;
import net.minecraft.world.phys.AABB;

/** Put a regional record with stock supplies. All paths are free, including when no surveyed structure exists.
 * A chest or cart is populated only by vanilla's original loot unpack. Never run a survey or generate terrain here. */
final class FieldRouteLoot {
    private static final Map<String,String> SOURCES=Map.ofEntries(
        Map.entry("minecraft:chests/village/village_plains_house","lost_village"),
        Map.entry("minecraft:chests/village/village_desert_house","lost_village"),
        Map.entry("minecraft:chests/village/village_savanna_house","lost_village"),
        Map.entry("minecraft:chests/village/village_taiga_house","lost_village"),
        Map.entry("minecraft:chests/village/village_snowy_house","lost_village"),
        Map.entry("minecraft:chests/shipwreck_map","deep_sea_trench"),
        Map.entry("riftstrata:chests/abyss/large_wreck_captain","deep_sea_trench"),
        Map.entry("minecraft:chests/abandoned_mineshaft","expansion_mine"),
        Map.entry("minecraft:chests/ruined_portal","far_rift_ring"),
        Map.entry("minecraft:chests/ancient_city","ancient_waystation"));
    private FieldRouteLoot(){}
    static boolean apply(ObjectArrayList<ItemStack> loot,LootContext ctx){
        var table=ctx.getQueriedLootTableId();if(table==null)return false;
        String name=SOURCES.get(table.toString());if(name==null)return false;
        ServerLevel level=ctx.getLevel();
        if(!level.getServer().isSameThread()||!level.dimension().equals(Level.OVERWORLD)
            ||level.getServer().getLootData().getLootTable(table).getParamSet()!=LootContextParamSets.CHEST)return true;
        var vec=ctx.getParamOrNull(LootContextParams.ORIGIN);
        if(vec==null||!Double.isFinite(vec.x)||!Double.isFinite(vec.y)||!Double.isFinite(vec.z))return true;
        BlockPos at=BlockPos.containing(vec);
        if(level.isOutsideBuildHeight(at)||!level.getWorldBorder().isWithinBounds(at))return true;
        var c=level.getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4);if(c==null)return true;
        if(name.equals("expansion_mine")){
            // Vanilla mine rewards come from cart entities, not imaginary barrels along rails.
            if(level.getEntitiesOfClass(MinecartChest.class,new AABB(at),v->v.isAlive()&&v.position().distanceToSqr(vec)<1).isEmpty())return true;
            if(level.getBiome(at).is(BiomeTags.IS_BADLANDS))name="wild_badlands_settlement";
        }else if(!(c.getBlockEntity(at) instanceof RandomizableContainerBlockEntity))return true;
        var target=new ResourceLocation("riftstrata",name);
        // No permanent 'seen' flag or progress gate. A lost record can be found again at another place.
        if(loot.stream().anyMatch(stack->target.equals(VillageWayfinding.fieldTarget(stack))))return true;
        if(ctx.getParamOrNull(LootContextParams.THIS_ENTITY) instanceof ServerPlayer p){
            var inv=p.getInventory();
            for(int slot=0;slot<inv.getContainerSize();slot++)if(target.equals(VillageWayfinding.fieldTarget(inv.getItem(slot))))return true;
        }
        // Only exact local/current entrance evidence can create a vanilla map. Otherwise the book
        // names observable landmarks, and its explicit in-air gesture can start the ordinary bounded search later.
        loot.add(VillageWayfinding.newExplorationMap(level,at,target).orElseGet(()->VillageWayfinding.newClueBook(level,at,target)));
        return true;
    }
}
