package dev.riftstrata.world.riftlife;

import dev.riftstrata.Riftstrata;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.*;

@Mod.EventBusSubscriber(modid = Riftstrata.ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class RiftLife {
    private static final DeferredRegister<EntityType<?>> TYPES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, Riftstrata.ID);
    private RiftLife() {}

    public static final RegistryObject<EntityType<StarDeer>> STAR_DEER = TYPES.register("star_deer",
            () -> EntityType.Builder.of(StarDeer::new, MobCategory.CREATURE).sized(.87F, 1.63F)
                    .clientTrackingRange(8).build("riftstrata:star_deer"));
    public static final RegistryObject<EntityType<CrystalButterfly>> CRYSTAL_BUTTERFLY = TYPES.register("crystal_butterfly",
            () -> EntityType.Builder.of(CrystalButterfly::new, MobCategory.AMBIENT).sized(.43F, .42F)
                    .clientTrackingRange(6).build("riftstrata:crystal_butterfly"));

    public static final RegistryObject<EntityType<FloatingWhale>> FLOATING_WHALE = TYPES.register("floating_whale",
            () -> EntityType.Builder.of(FloatingWhale::new, MobCategory.CREATURE).sized(2.40F, 1.25F).clientTrackingRange(10).build("riftstrata:floating_whale"));

    public static final RegistryObject<EntityType<RockShell>> ROCK_SHELL = TYPES.register("rock_shell",
            () -> EntityType.Builder.of(RockShell::new, MobCategory.CREATURE).sized(.94F, .75F).clientTrackingRange(7).build("riftstrata:rock_shell"));

    public static final RegistryObject<EntityType<RiftHound>> RIFT_HOUND = TYPES.register("rift_hound",
            () -> EntityType.Builder.of(RiftHound::new, MobCategory.MONSTER).sized(1.02F, .92F).clientTrackingRange(8)
                    .build("riftstrata:rift_hound"));

    public static final RegistryObject<EntityType<VoidEel>> VOID_EEL = TYPES.register("void_eel",
            () -> EntityType.Builder.of(VoidEel::new, MobCategory.MONSTER).sized(1.12F, .55F).clientTrackingRange(8)
                    .build("riftstrata:void_eel"));

    public static final RegistryObject<EntityType<LostSentinel>> LOST_SENTINEL = TYPES.register("lost_sentinel",
            () -> EntityType.Builder.of(LostSentinel::new, MobCategory.MONSTER).sized(.86F, 2.04F).clientTrackingRange(8)
                    .build("riftstrata:lost_sentinel"));

    public static final RegistryObject<EntityType<CourtGuard>> COURT_GUARD = TYPES.register("court_guard",
            () -> EntityType.Builder.of(CourtGuard::new, MobCategory.MONSTER).sized(1.45F, 3.0F).clientTrackingRange(8)
                    .build("riftstrata:court_guard"));

    public static void register(IEventBus bus) { TYPES.register(bus); WhaleSounds.register(bus); RockShellSounds.register(bus); CourtGuardSounds.register(bus); ButterflySounds.register(bus); CourtAndDeerSounds.register(bus); }

    @SubscribeEvent public static void attributes(EntityAttributeCreationEvent event) {
        event.put(FLOATING_WHALE.get(), FloatingWhale.attributes().build());
        event.put(ROCK_SHELL.get(), RockShell.attributes().build());
        event.put(RIFT_HOUND.get(), RiftHound.attributes().build());
        event.put(VOID_EEL.get(), VoidEel.attributes().build());
        event.put(LOST_SENTINEL.get(), LostSentinel.attributes().build());
        event.put(COURT_GUARD.get(), CourtGuard.attributes().build());
        event.put(STAR_DEER.get(), StarDeer.attributes().build());
        event.put(CRYSTAL_BUTTERFLY.get(), CrystalButterfly.attributes().build());
    }

    @SubscribeEvent public static void placement(SpawnPlacementRegisterEvent event) {
        event.register(FLOATING_WHALE.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                FloatingWhale::canSpawn, SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(ROCK_SHELL.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                RockShell::canSpawn, SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(RIFT_HOUND.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                RiftHound::canSpawn, SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(VOID_EEL.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                VoidEel::canSpawn, SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(LOST_SENTINEL.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                LostSentinel::canSpawn, SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(COURT_GUARD.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                CourtGuard::canSpawn, SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(STAR_DEER.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                StarDeer::canSpawn, SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(CRYSTAL_BUTTERFLY.get(), SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                CrystalButterfly::canSpawn, SpawnPlacementRegisterEvent.Operation.REPLACE);
    }
}
