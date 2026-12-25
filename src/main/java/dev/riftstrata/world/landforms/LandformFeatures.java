package dev.riftstrata.world.landforms;

import com.mojang.serialization.Codec;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraftforge.common.world.BiomeModifier;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

public final class LandformFeatures {
    private static final DeferredRegister<Feature<?>> FEATURES =
        DeferredRegister.create(ForgeRegistries.FEATURES, "riftstrata");
    private static final DeferredRegister<Codec<? extends BiomeModifier>> BIOME_MODIFIER_CODECS =
        DeferredRegister.create(ForgeRegistries.Keys.BIOME_MODIFIER_SERIALIZERS, "riftstrata");
    static {
        FEATURES.register("crystal_cavern", () -> new CaveLandform(false));
        FEATURES.register("underground_lake", UndergroundLake::new);
        FEATURES.register("obsidian_rift", ObsidianRift::new);
        FEATURES.register("fluorescent_forest", FluorescentGlade::new);
        FEATURES.register("glacier_cave", GlacierCave::new);
        FEATURES.register("ancient_grove", GiantGrove::new);
        FEATURES.register("floating_rocks", FloatingRocks::new);
        FEATURES.register("hydrothermal_vents", HydrothermalSeep::new);
        FEATURES.register("cave_cascade", CaveCascade::new);
        FEATURES.register("badlands_production_late", dev.riftstrata.world.badlands.BadlandsProductionLateFeature::new);
        FEATURES.register("lost_village_production_late", dev.riftstrata.world.lostvillage.LostVillageProductionLateFeature::new);
        BIOME_MODIFIER_CODECS.register("ordinary_hostile_weights", OrdinaryHostileWeights::codecValue);
        FEATURES.register("starlit_pool", StarlitPool::new);
        BIOME_MODIFIER_CODECS.register("cave_cascade_late", CaveCascadeLateModifier::codecValue);
    }
    private LandformFeatures() {}
    public static void register(IEventBus bus) {
        FEATURES.register(bus);
        BIOME_MODIFIER_CODECS.register(bus);
    }
}
