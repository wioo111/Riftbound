package dev.riftstrata.world.landforms;

import com.mojang.serialization.Codec;
import dev.riftstrata.world.underground.CragBurrower;
import dev.riftstrata.world.underground.UndergroundEcology;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraftforge.common.world.BiomeModifier;
import net.minecraftforge.common.world.ModifiableBiomeInfo;

/** Change only four exact vanilla natural biome weights and add the existing
 * rock-face ambusher to ordinary cave habitats once at biome loading. Native
 * groups, all other weights, the category cap and special spawn sources remain. */
record OrdinaryHostileWeights() implements BiomeModifier {
    private static final Codec<OrdinaryHostileWeights> CODEC=Codec.unit(new OrdinaryHostileWeights());
    static Codec<OrdinaryHostileWeights> codecValue(){return CODEC;}
    static boolean ordinary(EntityType<?> t){
        return t==EntityType.ZOMBIE||t==EntityType.SKELETON||t==EntityType.SPIDER||t==EntityType.CREEPER;
    }
    static int revised(int weight){return weight==0?0:Math.max(1,(int)((3L*weight+5)/10));}
    static boolean targets(Holder<Biome> biome){
        return biome.is(BiomeTags.IS_OVERWORLD)||biome.is(new ResourceLocation("riftstrata","corruption"))
                ||biome.is(new ResourceLocation("riftstrata","crimson"));
    }
    @Override public void modify(Holder<Biome> biome,Phase phase,ModifiableBiomeInfo.BiomeInfo.Builder builder){
        if(phase!=Phase.AFTER_EVERYTHING||!targets(biome))return;
        var rows=builder.getMobSpawnSettings().getSpawner(MobCategory.MONSTER);
        if(rows==null)return;
        for(int i=0;i<rows.size();i++){
            var row=rows.get(i);if(!ordinary(row.type))continue;
            int old=row.getWeight().asInt(),adjusted=revised(old);
            if(adjusted!=old)rows.set(i,new MobSpawnSettings.SpawnerData(row.type,adjusted,row.minCount,row.maxCount));
        }
        if(CragBurrower.ordinaryCaveBiome(biome)){
            var crag=UndergroundEcology.CRAG_BURROWER.get();
            // This same exact data-pack modifier owns admission and the new
            // ordinary habitat row, so disabling it restores the prior table.
            if(rows.stream().noneMatch(row->row.type==crag))
                rows.add(new MobSpawnSettings.SpawnerData(crag,24,1,1));
        }
    }
    @Override public Codec<? extends BiomeModifier> codec(){return CODEC;}
}
