package dev.riftstrata.world.underground;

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

public final class UndergroundEcology {
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, Riftstrata.ID);
    public static final RegistryObject<EntityType<CragBurrower>> CRAG_BURROWER = ENTITIES.register(
        "crag_burrower", () -> EntityType.Builder.<CragBurrower>of(CragBurrower::new, MobCategory.MONSTER)
            .sized(.90f, .58f).clientTrackingRange(6).updateInterval(2).build(Riftstrata.ID + ":crag_burrower"));

    public static final RegistryObject<EntityType<CorrosionWing>> CORROSION_WING = ENTITIES.register(
        "corrosion_wing", () -> EntityType.Builder.<CorrosionWing>of(CorrosionWing::new, MobCategory.MONSTER)
            .sized(.78f, .60f).clientTrackingRange(6).updateInterval(2).build(Riftstrata.ID + ":corrosion_wing"));

    public static final RegistryObject<EntityType<BloodSacCrawler>> BLOOD_SAC_CRAWLER = ENTITIES.register(
        "blood_sac_crawler", () -> EntityType.Builder.<BloodSacCrawler>of(BloodSacCrawler::new, MobCategory.MONSTER)
            .sized(.84f, .53f).clientTrackingRange(6).updateInterval(2).build(Riftstrata.ID + ":blood_sac_crawler"));

    public static final RegistryObject<EntityType<CrimsonHunter>> CRIMSON_HUNTER = ENTITIES.register(
        "crimson_hunter", () -> EntityType.Builder.<CrimsonHunter>of(CrimsonHunter::new, MobCategory.MONSTER)
            .sized(.90f, .91f).clientTrackingRange(6).updateInterval(2).build(Riftstrata.ID + ":crimson_hunter"));

    private UndergroundEcology() {}

    public static void register(IEventBus bus) {
        ENTITIES.register(bus);
        CragBurrowerSounds.register(bus);
        CorrosionWingSounds.register(bus);
        BloodSacCrawlerSounds.register(bus);
        CrimsonHunterSounds.register(bus);
        bus.addListener(UndergroundEcology::attributes);
        bus.addListener(UndergroundEcology::placements);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(CRAG_BURROWER.get(), CragBurrower.attributes().build());
        event.put(CORROSION_WING.get(), CorrosionWing.attributes().build());
        event.put(BLOOD_SAC_CRAWLER.get(), BloodSacCrawler.attributes().build());
        event.put(CRIMSON_HUNTER.get(), CrimsonHunter.attributes().build());
    }

    private static void placements(SpawnPlacementRegisterEvent event) {
        event.register(CRAG_BURROWER.get(), SpawnPlacements.Type.ON_GROUND,
            Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, CragBurrower::canSpawn, SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(CORROSION_WING.get(), SpawnPlacements.Type.ON_GROUND,
            Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, CorrosionWing::canSpawn, SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(BLOOD_SAC_CRAWLER.get(), SpawnPlacements.Type.ON_GROUND,
            Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BloodSacCrawler::canSpawn, SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(CRIMSON_HUNTER.get(), SpawnPlacements.Type.ON_GROUND,
            Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, CrimsonHunter::canSpawn, SpawnPlacementRegisterEvent.Operation.REPLACE);
    }
}
