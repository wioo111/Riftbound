package dev.riftstrata.world.longnight;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.riftstrata.Riftstrata;
import dev.riftstrata.world.wayfinding.VillageWayfinding;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.common.loot.LootModifier;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

/** A narrowly scoped additive loot roll: no change to stock pools, trades or already-filled containers. */
public final class VillageTrailLoot extends LootModifier {
    public static final Codec<VillageTrailLoot> CODEC=RecordCodecBuilder.create(i ->
        codecStart(i).and(i.group(
            ResourceLocation.CODEC.fieldOf("item").forGetter(m -> m.item),
            Codec.floatRange(0.0F,1.0F).fieldOf("chance").forGetter(m -> m.chance),
            Codec.BOOL.optionalFieldOf("cartographer",false).forGetter(m -> m.cartographer)))
        .apply(i,VillageTrailLoot::new));
    private static final DeferredRegister<Codec<? extends IGlobalLootModifier>> REGISTER =
        DeferredRegister.create(ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS,Riftstrata.ID);
    static { REGISTER.register("village_trail",() -> CODEC); }
    private final ResourceLocation item;
    private final float chance;
    private final boolean cartographer;
    private VillageTrailLoot(LootItemCondition[] conditions,ResourceLocation item,float chance,boolean cartographer) {
        super(conditions);
        this.item=item;
        this.chance=chance;
        this.cartographer=cartographer;
    }
    public static void register(IEventBus bus) { REGISTER.register(bus); }
    @Override public Codec<? extends IGlobalLootModifier> codec() { return CODEC; }
    @Override protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot,LootContext cx) {
        if(cartographer){if(FieldRouteLoot.apply(loot,cx))return loot;return cartographerClue(loot,cx);}
        var reward=ForgeRegistries.ITEMS.getValue(item);
        if (reward==null || reward==Items.AIR || cx.getRandom().nextFloat()>=chance) return loot;
        for (var stack:loot) if (stack.is(reward)) return loot;
        loot.add(new ItemStack(reward));
        return loot;
    }
    /** Exactly one optional clue in a real cartographer container; do not change or reroll stock loot. */
    private ObjectArrayList<ItemStack> cartographerClue(ObjectArrayList<ItemStack> loot,LootContext cx){
        var level=cx.getLevel();var origin=cx.getParamOrNull(LootContextParams.ORIGIN);
        if(level.dimension()!=Level.OVERWORLD || origin==null||!Double.isFinite(origin.x)||!Double.isFinite(origin.y)||!Double.isFinite(origin.z))return loot;
        var at=BlockPos.containing(origin);
        if(level.isOutsideBuildHeight(at)||!level.getWorldBorder().isWithinBounds(at))return loot;
        var chunk=level.getChunkSource().getChunkNow(at.getX()>>4,at.getZ()>>4);
        if(chunk==null || !(chunk.getBlockEntity(at) instanceof RandomizableContainerBlockEntity chest))return loot;
        var table=cx.getQueriedLootTableId();
        if(table==null)return loot;
        boolean modern=table.equals(new ResourceLocation("riftstrata","chests/reshape/lost_village/cartographer_cache"));
        if(!modern&&!table.equals(new ResourceLocation("minecraft","chests/village/village_cartographer"))
                &&!table.equals(new ResourceLocation("riftstrata","chests/long_night/cartographer")))return loot;
        if(modern&&!dev.riftstrata.world.wayfinding.Wayfinding.nativeCartographerCache(level,at))return loot;
        if(level.getServer().getLootData().getLootTable(table).getParamSet()!=LootContextParamSets.CHEST||!net.minecraft.world.phys.Vec3.atCenterOf(at).equals(origin)||!FieldRouteLoot.nativeUnpack(false)||!FieldRouteLoot.hasRoom(chest,loot))return loot;
        for(var stack:loot)if(VillageWayfinding.mapTarget(stack)!=null || (stack.is(Items.WRITTEN_BOOK)
                &&stack.hasTag()&&stack.getTag().getBoolean("RiftstrataCartographerClue")))return loot;
        if(modern&&cx.getParamOrNull(LootContextParams.THIS_ENTITY) instanceof net.minecraft.server.level.ServerPlayer p)
            for(int i=0;i<p.getInventory().getContainerSize();i++)
                if(VillageWayfinding.CORRUPTION.equals(VillageWayfinding.fieldTarget(p.getInventory().getItem(i))))return loot;
        if(cx.getRandom().nextFloat()<chance){
            var chart=VillageWayfinding.newExplorationMap(level,at,VillageWayfinding.CORRUPTION);
            if(chart.isPresent()){loot.add(chart.get());return loot;}
        }
        var book=VillageWayfinding.newClueBook(level,at,VillageWayfinding.CORRUPTION);
        book.getOrCreateTag().putBoolean("RiftstrataCartographerClue",true);
        loot.add(book);
        return loot;
    }
}
