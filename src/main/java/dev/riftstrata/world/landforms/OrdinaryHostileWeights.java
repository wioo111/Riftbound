package dev.riftstrata.world.landforms;

import com.mojang.serialization.Codec;
import dev.riftstrata.world.underground.CragBurrower;
import dev.riftstrata.world.underground.UndergroundEcology;
import java.util.List;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraftforge.common.world.BiomeModifier;
import net.minecraftforge.common.world.ModifiableBiomeInfo;

/**
 * Modify the native ordinary biome spawn list once during biome loading.
 * The four stock vanilla identities retain positive entries but fewer draws
 * and one position per native pack. The source is shared by surface night
 * and underground darkness; native placement/light, category caps and
 * special spawning mechanisms continue unchanged.
 *
 * Existing weight-only policy stays intact outside exact stock and our two
 * authored biome rows; there is no new
 * pack reduction on an observably overridden or duplicate row.
 */
record OrdinaryHostileWeights() implements BiomeModifier {
    private static final Codec<OrdinaryHostileWeights> CODEC=Codec.unit(new OrdinaryHostileWeights());
    // Private causal control changes only these three values to 100,4,4.
    // Positive retained species have at least weight one, even the stock
    // desert zombie and snowy skeleton rows. No species is added by this rule.
    private static final int STOCK_WEIGHT_PERCENT=15,STOCK_MIN_COUNT=1,STOCK_MAX_COUNT=1;
    private static final Set<String> STOCK_OVERWORLD=Set.of(
        "badlands","bamboo_jungle","beach","birch_forest","cherry_grove",
        "cold_ocean","dark_forest","deep_cold_ocean","deep_frozen_ocean",
        "deep_lukewarm_ocean","deep_ocean","desert","dripstone_caves",
        "eroded_badlands","flower_forest","forest","frozen_ocean","frozen_peaks",
        "frozen_river","grove","ice_spikes","jagged_peaks","jungle",
        "lukewarm_ocean","lush_caves","mangrove_swamp","meadow","ocean",
        "old_growth_birch_forest","old_growth_pine_taiga","old_growth_spruce_taiga",
        "plains","river","savanna","savanna_plateau","snowy_beach","snowy_plains",
        "snowy_slopes","snowy_taiga","sparse_jungle","stony_peaks","stony_shore",
        "sunflower_plains","swamp","taiga","warm_ocean","windswept_forest",
        "windswept_gravelly_hills","windswept_hills","windswept_savanna","wooded_badlands"
    );
    static Codec<OrdinaryHostileWeights> codecValue(){return CODEC;}
    static boolean ordinary(EntityType<?> t){
        return t==EntityType.ZOMBIE||t==EntityType.SKELETON||t==EntityType.SPIDER||t==EntityType.CREEPER;
    }
    // Keep the existing 30% weight-only policy on non-stock rows, without
    // imposing a new singleton pack on unknown or observably altered data.
    static int revised(int weight){return weight==0?0:Math.max(1,(int)((3L*weight+5)/10));}
    private static int stockWeight(String key,int weight){
        // stockKey accepts plains only from the exact minecraft biome key.
        // Retain the 15% singleton rule in every other known biome.
        int percent="plains".equals(key)?10:STOCK_WEIGHT_PERCENT;
        return weight==0?0:Math.max(1,(int)((percent*(long)weight+50)/100));
    }
    static boolean targets(Holder<Biome> biome){
        return biome.is(BiomeTags.IS_OVERWORLD)||biome.is(new ResourceLocation("riftstrata","corruption"))
                ||biome.is(new ResourceLocation("riftstrata","crimson"));
    }
    private static String stockKey(Holder<Biome> biome){
        var key=biome.unwrapKey().orElse(null);
        if(key==null)return null;
        var id=key.location();
        // The mod's own two explicit hostile biome tables have known
        // authored four-species rows. Keep every other mod creature/row.
        if(id.getNamespace().equals("riftstrata")&&(id.getPath().equals("corruption")||id.getPath().equals("crimson")))
            return id.getPath();
        return biome.is(BiomeTags.IS_OVERWORLD)&&id.getNamespace().equals("minecraft")
            &&STOCK_OVERWORLD.contains(id.getPath())?id.getPath():null;
    }
    private static int expectedStockWeight(String biome,EntityType<?> type){
        if(biome.equals("corruption")||biome.equals("crimson"))
            return type==EntityType.ZOMBIE||type==EntityType.SPIDER?60:65;
        if(type==EntityType.ZOMBIE)return biome.equals("desert")?19:biome.equals("old_growth_pine_taiga")?100:95;
        if(type==EntityType.SKELETON)return biome.equals("snowy_plains")||biome.equals("ice_spikes")?20:100;
        return 100;
    }
    private static boolean exactStockRow(String key,List<MobSpawnSettings.SpawnerData> original,
            List<MobSpawnSettings.SpawnerData> rows,MobSpawnSettings.SpawnerData row){
        if(key==null||row.minCount!=4||row.maxCount!=4
                ||row.getWeight().asInt()!=expectedStockWeight(key,row.type))return false;
        int oldCount=0,currentCount=0;
        for(var item:original)if(item.type==row.type){
            if(item!=row)return false; // never reinterpret a distinct replacement as the stock source row
            oldCount++;
        }
        for(var item:rows)if(item.type==row.type)currentCount++;
        return oldCount==1&&currentCount==1;
    }
    @Override public void modify(Holder<Biome> biome,Phase phase,ModifiableBiomeInfo.BiomeInfo.Builder builder){
        if(phase!=Phase.AFTER_EVERYTHING||!targets(biome))return;
        var rows=builder.getMobSpawnSettings().getSpawner(MobCategory.MONSTER);
        if(rows==null)return;
        String key=stockKey(biome);
        List<MobSpawnSettings.SpawnerData> original=List.of();
        if(key!=null){
            try{
                original=biome.value().modifiableBiomeInfo().getOriginalBiomeInfo()
                    .mobSpawnSettings().getMobs(MobCategory.MONSTER).unwrap();
            }catch(RuntimeException unknown){key=null;}
        }
        for(int i=0;i<rows.size();i++){
            var row=rows.get(i);if(!ordinary(row.type))continue;
            int old=row.getWeight().asInt();
            boolean stock=exactStockRow(key,original,rows,row);
            int adjusted=stock?stockWeight(key,old):revised(old);
            int min=stock?STOCK_MIN_COUNT:row.minCount,max=stock?STOCK_MAX_COUNT:row.maxCount;
            if(adjusted!=old||min!=row.minCount||max!=row.maxCount)
                rows.set(i,new MobSpawnSettings.SpawnerData(row.type,adjusted,min,max));
        }
        if(CragBurrower.ordinaryCaveBiome(biome)){
            var crag=UndergroundEcology.CRAG_BURROWER.get();
            // Existing exact data-pack modifier still owns this same habitat
            // row and Crag's matching canSpawn modifier lookup.
            if(rows.stream().noneMatch(row->row.type==crag))
                rows.add(new MobSpawnSettings.SpawnerData(crag,24,1,1));
        }
    }
    @Override public Codec<? extends BiomeModifier> codec(){return CODEC;}
}
