package dev.riftstrata.world.landforms;

import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

public final class LandformFeatures {
    private static final DeferredRegister<Feature<?>> FEATURES =
        DeferredRegister.create(ForgeRegistries.FEATURES, "riftstrata");
    static {
        FEATURES.register("crystal_cavern", () -> new CaveLandform(false));
        FEATURES.register("obsidian_rift", ObsidianRift::new);
        FEATURES.register("fluorescent_forest", FluorescentGlade::new);
        FEATURES.register("ancient_grove", GiantGrove::new);
        FEATURES.register("floating_rocks", FloatingRocks::new);
        FEATURES.register("hydrothermal_vents", HydrothermalSeep::new);
        FEATURES.register("cave_cascade", CaveCascade::new);
    }
    private LandformFeatures() {}
    public static void register(IEventBus bus) { FEATURES.register(bus); }
}
