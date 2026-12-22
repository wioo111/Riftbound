package dev.riftstrata.world.crafts;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.common.loot.LootModifier;
import net.minecraftforge.registries.ForgeRegistries;

/** Single additive roll for exact tables named by the data-driven condition. */
final class CraftsCacheLoot extends LootModifier {
    static final Codec<CraftsCacheLoot> CODEC=RecordCodecBuilder.create(i->codecStart(i).and(i.group(
            ResourceLocation.CODEC.fieldOf("item").forGetter(x->x.id),
            Codec.floatRange(0,1).fieldOf("chance").forGetter(x->x.chance),
            Codec.intRange(1,3).fieldOf("max_count").forGetter(x->x.max))).apply(i,CraftsCacheLoot::new));
    private final ResourceLocation id;
    private final float chance;
    private final int max;
    private CraftsCacheLoot(LootItemCondition[] conditions,ResourceLocation id,float chance,int max){
        super(conditions);this.id=id;this.chance=chance;this.max=max;
    }
    @Override public Codec<? extends IGlobalLootModifier> codec(){return CODEC;}
    @Override protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot,LootContext cx){
        var item=ForgeRegistries.ITEMS.getValue(id);
        if(item==null||item==Items.AIR||loot.stream().anyMatch(s->s.is(item))||cx.getRandom().nextFloat()>=chance)return loot;
        loot.add(new ItemStack(item,1+cx.getRandom().nextInt(max)));
        return loot;
    }
}
