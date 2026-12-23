package dev.riftstrata.world.ancient;

import dev.riftstrata.Riftstrata;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Ancient-region entity registrations; called from the common mod entry point. */
public final class AncientMobContent {
    private static final DeferredRegister<EntityType<?>> ENTITIES =
        DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, Riftstrata.ID);
    public static final RegistryObject<EntityType<CopperSentinel>> COPPER_SENTINEL =
        ENTITIES.register("copper_sentinel", () -> EntityType.Builder.of(CopperSentinel::new, MobCategory.MONSTER)
            .sized(.78f, 1.45f).clientTrackingRange(8).updateInterval(3).build("riftstrata:copper_sentinel"));

    public static final RegistryObject<EntityType<RuinScavenger>> RUIN_SCAVENGER =
        ENTITIES.register("ruin_scavenger", () -> EntityType.Builder.of(RuinScavenger::new, MobCategory.CREATURE)
            .sized(.62f, .58f).clientTrackingRange(8).updateInterval(3).build("riftstrata:ruin_scavenger"));

    private AncientMobContent() {}

    public static void register(IEventBus bus) {
        ENTITIES.register(bus);
        AncientImmersionSounds.register(bus);
        bus.addListener(AncientMobContent::attributes);
        bus.addListener(AncientMobContent::placement);
    }

    private static void placement(net.minecraftforge.event.entity.SpawnPlacementRegisterEvent event){
        event.register(COPPER_SENTINEL.get(), net.minecraft.world.entity.SpawnPlacements.Type.ON_GROUND,
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                CopperRuinHabitat::canSpawn,net.minecraftforge.event.entity.SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(RUIN_SCAVENGER.get(), net.minecraft.world.entity.SpawnPlacements.Type.ON_GROUND,
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                CopperRuinHabitat::canScavengerSpawn,net.minecraftforge.event.entity.SpawnPlacementRegisterEvent.Operation.REPLACE);
    }
    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(COPPER_SENTINEL.get(), CopperSentinel.attributes().build());
        event.put(RUIN_SCAVENGER.get(), RuinScavenger.attributes().build());
    }
}
