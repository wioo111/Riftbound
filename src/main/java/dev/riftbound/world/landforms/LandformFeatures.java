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
    }
    private LandformFeatures() {}
    public static void register(IEventBus bus) { FEATURES.register(bus); }
}
