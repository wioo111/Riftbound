package dev.riftstrata.world.longnight;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.riftstrata.Riftstrata;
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
            Codec.floatRange(0.0F,1.0F).fieldOf("chance").forGetter(m -> m.chance)))
        .apply(i,VillageTrailLoot::new));
    private static final DeferredRegister<Codec<? extends IGlobalLootModifier>> REGISTER =
        DeferredRegister.create(ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS,Riftstrata.ID);
    static { REGISTER.register("village_trail",() -> CODEC); }
    private final ResourceLocation item;
    private final float chance;
    private VillageTrailLoot(LootItemCondition[] conditions,ResourceLocation item,float chance) {
        super(conditions);
        this.item=item;
        this.chance=chance;
    }
    public static void register(IEventBus bus) { REGISTER.register(bus); }
    @Override public Codec<? extends IGlobalLootModifier> codec() { return CODEC; }
    @Override protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot,LootContext cx) {
        var reward=ForgeRegistries.ITEMS.getValue(item);
        if (reward==null || reward==Items.AIR || cx.getRandom().nextFloat()>=chance) return loot;
        for (var stack:loot) if (stack.is(reward)) return loot;
        loot.add(new ItemStack(reward));
        return loot;
    }
}
