package dev.riftstrata.world.landforms;

import com.mojang.serialization.Codec;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraftforge.common.world.BiomeModifier;
import net.minecraftforge.common.world.ModifiableBiomeInfo;

/** Change only the four exact vanilla natural biome candidates, once at biome
 * loading. The native spawn cap, light checks, groups, structure overrides,
 * spawners, summons, raids, transformations and persisted entities are intact. */
record OrdinaryHostileWeights() implements BiomeModifier {
    private static final Codec<OrdinaryHostileWeights> CODEC=Codec.unit(new OrdinaryHostileWeights());
    static Codec<OrdinaryHostileWeights> codecValue(){return CODEC;}
    private static boolean ordinary(EntityType<?> t){
        return t==EntityType.ZOMBIE||t==EntityType.SKELETON||t==EntityType.SPIDER||t==EntityType.CREEPER;
    }
    static int revised(int weight){return weight==0?0:Math.max(1,(int)((3L*weight+5)/10));}
    @Override public void modify(Holder<Biome> biome,Phase phase,ModifiableBiomeInfo.BiomeInfo.Builder builder){
        if(phase!=Phase.AFTER_EVERYTHING||!biome.is(BiomeTags.IS_OVERWORLD)
                &&!biome.is(new ResourceLocation("riftstrata","corruption"))&&!biome.is(new ResourceLocation("riftstrata","crimson")))return;
        var rows=builder.getMobSpawnSettings().getSpawner(MobCategory.MONSTER);
        if(rows==null)return;
        for(int i=0;i<rows.size();i++){
            var row=rows.get(i);if(!ordinary(row.type))continue;
            int old=row.getWeight().asInt(),adjusted=revised(old);
            if(adjusted!=old)rows.set(i,new MobSpawnSettings.SpawnerData(row.type,adjusted,row.minCount,row.maxCount));
        }
    }
    @Override public Codec<? extends BiomeModifier> codec(){return CODEC;}
}
