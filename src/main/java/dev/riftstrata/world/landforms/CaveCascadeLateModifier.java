package dev.riftstrata.world.landforms;

import com.mojang.serialization.Codec;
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

record CaveCascadeLateModifier(Holder<PlacedFeature> feature) implements BiomeModifier {
    private static final Codec<CaveCascadeLateModifier> CODEC = PlacedFeature.CODEC
        .fieldOf("feature").xmap(CaveCascadeLateModifier::new, CaveCascadeLateModifier::feature).codec();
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
        if (!cave && !biome.is(Biomes.PLAINS)) return;
        var settings = builder.getGenerationSettings();
        if (!cave && settings.getFeatures(STEP).stream().noneMatch(f -> f.is(STARFALL))) return;
        settings.addFeature(STEP, feature);
    }

    @Override public Codec<? extends BiomeModifier> codec() { return CODEC; }
}
