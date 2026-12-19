package dev.riftbound.world.landforms;

import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

public final class LandformFeatures {
    private static final DeferredRegister<Feature<?>> FEATURES =
        DeferredRegister.create(ForgeRegistries.FEATURES, "riftbound");
    static {
        FEATURES.register("crystal_cavern", () -> new CaveLandform(false));
        FEATURES.register("underground_lake", () -> new CaveLandform(true));
        FEATURES.register("fluorescent_forest", () -> new LocalLandform(LocalLandform.Kind.GLOW));
        FEATURES.register("ancient_grove", () -> new LocalLandform(LocalLandform.Kind.GROVE));
        FEATURES.register("obsidian_rift", () -> new LocalLandform(LocalLandform.Kind.RIFT));
        FEATURES.register("glacier_cave", () -> new LocalLandform(LocalLandform.Kind.GLACIER));
        FEATURES.register("cave_cascade", () -> new LocalLandform(LocalLandform.Kind.CASCADE));
        FEATURES.register("hydrothermal_vents", () -> new LocalLandform(LocalLandform.Kind.VENT));
        FEATURES.register("floating_rocks", () -> new LocalLandform(LocalLandform.Kind.FLOAT));
    }
    private LandformFeatures() {}
    public static void register(IEventBus bus) { FEATURES.register(bus); }
}
