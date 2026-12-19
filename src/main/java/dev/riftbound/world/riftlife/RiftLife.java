package dev.riftbound.world.riftlife;

import dev.riftbound.Riftbound;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.*;

@Mod.EventBusSubscriber(modid = Riftbound.ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class RiftLife {
    private static final DeferredRegister<EntityType<?>> TYPES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, Riftbound.ID);
    private RiftLife() {}

    public static final RegistryObject<EntityType<StarDeer>> STAR_DEER = TYPES.register("star_deer",
            () -> EntityType.Builder.of(StarDeer::new, MobCategory.CREATURE).sized(.87F, 1.63F)
                    .clientTrackingRange(8).build("riftbound:star_deer"));
    public static final RegistryObject<EntityType<CrystalButterfly>> CRYSTAL_BUTTERFLY = TYPES.register("crystal_butterfly",
            () -> EntityType.Builder.of(CrystalButterfly::new, MobCategory.AMBIENT).sized(.43F, .42F)
                    .clientTrackingRange(6).build("riftbound:crystal_butterfly"));

    public static void register(IEventBus bus) { TYPES.register(bus); }

    @SubscribeEvent public static void attributes(EntityAttributeCreationEvent event) {
        event.put(STAR_DEER.get(), StarDeer.attributes().build());
        event.put(CRYSTAL_BUTTERFLY.get(), CrystalButterfly.attributes().build());
    }

    @SubscribeEvent public static void placement(SpawnPlacementRegisterEvent event) {
        event.register(STAR_DEER.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                StarDeer::canSpawn, SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(CRYSTAL_BUTTERFLY.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                CrystalButterfly::canSpawn, SpawnPlacementRegisterEvent.Operation.REPLACE);
    }
}
