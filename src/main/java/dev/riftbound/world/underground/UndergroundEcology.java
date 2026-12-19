package dev.riftbound.world.underground;

import dev.riftbound.Riftbound;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class UndergroundEcology {
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, Riftbound.ID);
    public static final RegistryObject<EntityType<CragBurrower>> CRAG_BURROWER = ENTITIES.register(
        "crag_burrower", () -> EntityType.Builder.<CragBurrower>of(CragBurrower::new, MobCategory.MONSTER)
            .sized(.90f, .58f).clientTrackingRange(6).updateInterval(2).build(Riftbound.ID + ":crag_burrower"));

    private UndergroundEcology() {}

    public static void register(IEventBus bus) {
        ENTITIES.register(bus);
        bus.addListener(UndergroundEcology::attributes);
        bus.addListener(UndergroundEcology::placements);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(CRAG_BURROWER.get(), CragBurrower.attributes().build());
    }

    private static void placements(SpawnPlacementRegisterEvent event) {
        event.register(CRAG_BURROWER.get(), SpawnPlacements.Type.ON_GROUND,
            Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, CragBurrower::canSpawn, SpawnPlacementRegisterEvent.Operation.REPLACE);
    }
}
