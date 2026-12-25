package dev.riftstrata.world.landforms;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.tags.BiomeTags;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraftforge.common.world.BiomeModifier;
import net.minecraftforge.common.world.ModifiableBiomeInfo;

record CaveCascadeLateModifier(Holder<PlacedFeature> feature, Optional<Holder<PlacedFeature>> badlandsFeature, Optional<Holder<PlacedFeature>> lostVillageFeature) implements BiomeModifier {
    private static final Codec<CaveCascadeLateModifier> CODEC = RecordCodecBuilder.create(i->i.group(
        PlacedFeature.CODEC.fieldOf("feature").forGetter(CaveCascadeLateModifier::feature),
        PlacedFeature.CODEC.optionalFieldOf("badlands_feature").forGetter(CaveCascadeLateModifier::badlandsFeature),
        PlacedFeature.CODEC.optionalFieldOf("lost_village_feature").forGetter(CaveCascadeLateModifier::lostVillageFeature)
    ).apply(i,CaveCascadeLateModifier::new));
    private static final ResourceKey<PlacedFeature> STARFALL = ResourceKey.create(
        Registries.PLACED_FEATURE, new ResourceLocation("riftstrata", "starfall_crater"));
    private static final GenerationStep.Decoration STEP = GenerationStep.Decoration.TOP_LAYER_MODIFICATION;

    static Codec<CaveCascadeLateModifier> codecValue() { return CODEC; }

    @Override
    public void modify(Holder<Biome> biome, Phase phase, ModifiableBiomeInfo.BiomeInfo.Builder builder) {
        // The old ADD phase has completed. In plains, append only behind the existing
        // Starfall holder; the explicit graph edge prevents moving any old stage-10 slot.
        if (phase != Phase.AFTER_EVERYTHING) return;
        boolean cave = biome.is(Biomes.LUSH_CAVES) || biome.is(Biomes.DRIPSTONE_CAVES);
        var settings = builder.getGenerationSettings();
        if(cave||biome.is(Biomes.PLAINS)&&settings.getFeatures(STEP).stream().anyMatch(f->f.is(STARFALL)))
            settings.addFeature(STEP, feature);
        // Late exact authored source repair follows the preserved cascade edge.
        // No-op in all chunks without a fresh successful native source witness.
        if(biome.is(BiomeTags.IS_OVERWORLD)||biome.is(new ResourceLocation("riftstrata","corruption"))||biome.is(new ResourceLocation("riftstrata","crimson")))
            {
                badlandsFeature.ifPresent(f->settings.addFeature(STEP,f));
                lostVillageFeature.ifPresent(f->settings.addFeature(STEP,f));
            }
    }

    @Override public Codec<? extends BiomeModifier> codec() { return CODEC; }
}
