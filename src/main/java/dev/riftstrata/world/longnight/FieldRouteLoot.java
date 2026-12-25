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
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.nbt.Tag;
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
        Map.entry("minecraft:chests/ancient_city","ancient_waystation"),
        Map.entry("minecraft:chests/igloo_chest","ice_temple"),
        Map.entry("minecraft:chests/simple_dungeon","crystal_cavern"),
        Map.entry("riftstrata:chests/corruption_cache","crimson_nest"),
        Map.entry("riftstrata:chests/wilderness/altar","corruption_ravine"),
        Map.entry("riftstrata:chests/wilderness/reshape_mine_deep","ancient_waystation"),
        Map.entry("riftstrata:chests/wilderness/reshape_court_relic","far_rift_ring"));
    private FieldRouteLoot(){}
    private static final StackWalker FRAMES=StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);
    private static final java.lang.invoke.MethodType FILL=java.lang.invoke.MethodType.methodType(void.class,
        net.minecraft.world.Container.class,net.minecraft.world.level.storage.loot.LootParams.class,long.class);
    private static final java.lang.invoke.MethodType UNPACK=java.lang.invoke.MethodType.methodType(void.class,net.minecraft.world.entity.player.Player.class);
    // The actual original caller proves which kind of inventory is being opened. Nearby existing chests and a
    // matching ORIGIN alone do not: a standalone table preview may use exactly that same position and seed.
    // Both descriptors have exactly one method in their stock class (checked against the pinned Forge bytes).
    // Run only on supported tables at genuine candidate inventories, never per tick or for general loot.
    static boolean nativeUnpack(boolean cart){
        var owner=cart?net.minecraft.world.entity.vehicle.ContainerEntity.class:RandomizableContainerBlockEntity.class;
        return FRAMES.walk(frames->{
            var it=frames.limit(32).iterator();
            while(it.hasNext()){
                var f=it.next();
                if(f.getDeclaringClass()!=net.minecraft.world.level.storage.loot.LootTable.class||!FILL.equals(f.getMethodType()))continue;
                if(!it.hasNext())return false;
                var caller=it.next();
                return caller.getDeclaringClass()==owner&&UNPACK.equals(caller.getMethodType());
            }
            return false;
        });
    }
    // Vanilla splits stock to fill at most its available cells. A clue must never push an original item off the end.
    // Count the real filled slots without touching a still-sealed inventory or invoking its unpack twice.
    static boolean hasRoom(RandomizableContainerBlockEntity chest,ObjectArrayList<ItemStack> loot){
        if(!(chest instanceof ChestBlockEntity)&&!(chest instanceof BarrelBlockEntity))return false;
        var saved=chest.saveWithoutMetadata();
        if(saved.contains("LootTable"))return false;
        var items=saved.getList("Items",Tag.TAG_COMPOUND);
        return spare(loot,chest.getContainerSize()-items.size(),chest.getMaxStackSize());
    }
    static boolean spare(ObjectArrayList<ItemStack> loot,int slots,int cap){
        if(slots<1||cap<1)return false;
        for(var item:loot){
            if(item.isEmpty())continue;
            int max=Math.min(cap,item.getMaxStackSize());if(max<1)return false;
            long need=1L+(item.getCount()-1L)/max;
            if(need>=slots)return false;
            slots-=(int)need;
        }
        return true;
    }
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
            var carts=level.getEntitiesOfClass(MinecartChest.class,new AABB(at),v->v.isAlive()&&v.position().distanceToSqr(vec)<1);
            if(carts.size()!=1)return true;
            var cart=carts.get(0);if(cart.getLootTable()!=null||!cart.position().equals(vec)||!nativeUnpack(true))return true;
            int empty=0;for(var stack:cart.getItemStacks())if(stack.isEmpty())empty++;
            if(!spare(loot,empty,cart.getMaxStackSize()))return true;
            if(level.getBiome(at).is(BiomeTags.IS_BADLANDS))name="wild_badlands_settlement";
        }else if(!(c.getBlockEntity(at) instanceof RandomizableContainerBlockEntity chest)||!net.minecraft.world.phys.Vec3.atCenterOf(at).equals(vec)||!nativeUnpack(false)||!hasRoom(chest,loot))return true;
        if((table.getPath().equals("chests/wilderness/reshape_mine_deep")||table.getPath().equals("chests/wilderness/reshape_court_relic"))
                &&!dev.riftstrata.world.wayfinding.Wayfinding.nativeDeepRecordSource(level,at,table))return true;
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
