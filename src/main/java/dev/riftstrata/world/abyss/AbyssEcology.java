package dev.riftstrata.world.abyss;

import dev.riftstrata.Riftstrata;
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

public final class AbyssEcology {
    private static final DeferredRegister<EntityType<?>> TYPES =
        DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, Riftstrata.ID);
    public static final RegistryObject<EntityType<LanternJelly>> LANTERN_JELLY =
        TYPES.register("lantern_jelly", () -> EntityType.Builder.<LanternJelly>of(LanternJelly::new, MobCategory.WATER_AMBIENT)
            .sized(0.82F, 0.91F).clientTrackingRange(6).updateInterval(3).build("riftstrata:lantern_jelly"));

    public static final RegistryObject<EntityType<AbyssStalker>> ABYSS_STALKER =
        TYPES.register("abyss_stalker", () -> EntityType.Builder.<AbyssStalker>of(AbyssStalker::new, MobCategory.WATER_CREATURE)
            .sized(1.52F, 0.95F).clientTrackingRange(7).updateInterval(2).build("riftstrata:abyss_stalker"));

    public static final RegistryObject<EntityType<WreckHermit>> WRECK_HERMIT =
        TYPES.register("wreck_hermit", () -> EntityType.Builder.<WreckHermit>of(WreckHermit::new, MobCategory.WATER_CREATURE)
            .sized(.82F, .64F).clientTrackingRange(6).updateInterval(3).build("riftstrata:wreck_hermit"));

    private AbyssEcology() {}

    /** Invoke once from the mod's shared registration. */
    public static void register(IEventBus bus) {
        TYPES.register(bus);
        LanternJellySounds.register(bus);
        AbyssStalkerSounds.register(bus);
        WreckHermitSounds.register(bus);
        bus.addListener(AbyssEcology::attributes);
        bus.addListener(AbyssEcology::spawnPlacements);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(LANTERN_JELLY.get(), LanternJelly.attributes().build());
        event.put(ABYSS_STALKER.get(), AbyssStalker.attributes().build());
        event.put(WRECK_HERMIT.get(), WreckHermit.attributes().build());
    }

    private static void spawnPlacements(SpawnPlacementRegisterEvent event) {
        event.register(LANTERN_JELLY.get(), SpawnPlacements.Type.IN_WATER, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
            LanternJelly::canSpawn, SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(ABYSS_STALKER.get(), SpawnPlacements.Type.IN_WATER, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
            AbyssStalker::canSpawn, SpawnPlacementRegisterEvent.Operation.REPLACE);
    }
}
