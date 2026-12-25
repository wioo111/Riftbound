package dev.riftstrata.world.wildlife;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.monster.Monster;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class WildCreatures {
    private static final String MOD = "riftstrata";
    private static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MOD);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, MOD);
    private static final Map<String, RegistryObject<SoundEvent>> CUES = new HashMap<>();

    public static final RegistryObject<EntityType<SilentMiner>> SILENT_MINER =
            type("silent_miner", SilentMiner::new, 0.68F, 1.89F);
    public static final RegistryObject<EntityType<BellKeeper>> BELL_KEEPER =
            type("bell_keeper", BellKeeper::new, 0.77F, 2.07F);
    public static final RegistryObject<EntityType<IronMaskPrisoner>> IRON_MASK_PRISONER =
            type("iron_mask_prisoner", IronMaskPrisoner::new, 0.77F, 1.95F);
    public static final RegistryObject<EntityType<AshFeatherHunter>> ASH_FEATHER_HUNTER =
            type("ash_feather_hunter", AshFeatherHunter::new, 0.73F, 1.9F);
    public static final RegistryObject<EntityType<AcidBeetle>> ACID_BEETLE =
            type("acid_beetle", AcidBeetle::new, 0.96F, 0.67F);
    public static final RegistryObject<EntityType<SteleBearer>> STELE_BEARER =
            type("stele_bearer", SteleBearer::new, 1.05F, 2.15F);
    public static final RegistryObject<EntityType<LamplessWatchman>> LAMPLESS_WATCHMAN =
            type("lampless_watchman", LamplessWatchman::new, 0.66F, 2.03F);
    public static final RegistryObject<EntityType<BoneStitcher>> BONE_STITCHER =
            type("bone_stitcher", BoneStitcher::new, 0.93F, 0.81F);
    public static final RegistryObject<EntityType<RedCladGhost>> RED_CLAD_GHOST =
            type("red_clad_ghost", RedCladGhost::new, 0.68F, 1.81F);
    public static final RegistryObject<EntityType<CorpseDog>> CORPSE_DOG =
            type("corpse_dog", CorpseDog::new, 0.91F, 0.76F);

    private WildCreatures() {}

    private static <T extends Monster> RegistryObject<EntityType<T>> type(
            String id, EntityType.EntityFactory<T> factory, float width, float height) {
        String[] cues = switch (id) {
            case "acid_beetle" -> new String[]{"hurt","death","alert","action","slither","vent"};
            case "corpse_dog" -> new String[]{"hurt","death","alert","action","pant","growl","gnaw"};
            case "iron_mask_prisoner" -> new String[]{"hurt","death","alert","action","drag"};
            case "ash_feather_hunter" -> new String[]{"hurt","death","alert","action","feather","draw","release"};
            case "lampless_watchman" -> new String[]{"hurt","death","alert","action","clink","failure"};
            case "stele_bearer" -> new String[]{"hurt","death","alert","action","drag","chain","fall"};
            case "bell_keeper" -> new String[]{"hurt", "death", "alert", "action", "ring", "step"};
            case "red_clad_ghost" -> new String[]{"hurt", "death", "alert", "action", "cloth", "appear"};
            default -> new String[]{"hurt", "death", "alert", "action"};
        };
        for (String cue : cues) {
            String key = "wild." + id + "." + cue;
            CUES.put(key, SOUNDS.register(key, () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(MOD, key))));
        }
        return TYPES.register(id, () -> EntityType.Builder.of(factory, MobCategory.MONSTER)
                .sized(width, height).clientTrackingRange(8).build(MOD + ":" + id));
    }

    public static void register(IEventBus bus) {
        TYPES.register(bus);
        SOUNDS.register(bus);
        bus.addListener(WildCreatures::attributes);
        bus.addListener(WildCreatures::placement);
    }

    static SoundEvent sound(EntityType<?> type, String cue) {
        ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(type);
        return CUES.get("wild." + key.getPath() + "." + cue).get();
    }

    // Settlement-local natural spawn rows use the same vanilla dark-ground
    // contract. Merely registering placement does not add any biome spawn row.
    private static <T extends Monster> void settlementGround(
            net.minecraftforge.event.entity.SpawnPlacementRegisterEvent event, EntityType<T> type) {
        event.register(type,net.minecraft.world.entity.SpawnPlacements.Type.ON_GROUND,
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                Monster::checkMonsterSpawnRules,net.minecraftforge.event.entity.SpawnPlacementRegisterEvent.Operation.REPLACE);
    }

    private static void placement(net.minecraftforge.event.entity.SpawnPlacementRegisterEvent event) {
        settlementGround(event, ASH_FEATHER_HUNTER.get());
        settlementGround(event, BONE_STITCHER.get());
        settlementGround(event, ACID_BEETLE.get());
        settlementGround(event, SILENT_MINER.get());
        settlementGround(event, LAMPLESS_WATCHMAN.get());
        event.register(CORPSE_DOG.get(),net.minecraft.world.entity.SpawnPlacements.Type.ON_GROUND,
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                CorpseDogHabitat::canSpawn,net.minecraftforge.event.entity.SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(RED_CLAD_GHOST.get(), net.minecraft.world.entity.SpawnPlacements.Type.ON_GROUND,
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                RedCladGhost::canAppear, net.minecraftforge.event.entity.SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(BELL_KEEPER.get(), net.minecraft.world.entity.SpawnPlacements.Type.ON_GROUND,
                net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, world, reason, pos, random) -> {
                    if (reason != net.minecraft.world.entity.MobSpawnType.NATURAL
                            && reason != net.minecraft.world.entity.MobSpawnType.CHUNK_GENERATION) return true;
                    var level = world.getLevel();
                    return CourtBellHabitat.isFarRift(level) ? CourtBellHabitat.matches(level, pos)
                            : Monster.checkMonsterSpawnRules(type, world, reason, pos, random);
                }, net.minecraftforge.event.entity.SpawnPlacementRegisterEvent.Operation.REPLACE);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(SILENT_MINER.get(), SilentMiner.attributes().build());
        event.put(BELL_KEEPER.get(), BellKeeper.attributes().build());
        event.put(IRON_MASK_PRISONER.get(), IronMaskPrisoner.attributes().build());
        event.put(ASH_FEATHER_HUNTER.get(), AshFeatherHunter.attributes().build());
        event.put(ACID_BEETLE.get(), AcidBeetle.attributes().build());
        event.put(STELE_BEARER.get(), SteleBearer.attributes().build());
        event.put(LAMPLESS_WATCHMAN.get(), LamplessWatchman.attributes().build());
        event.put(BONE_STITCHER.get(), BoneStitcher.attributes().build());
        event.put(RED_CLAD_GHOST.get(), RedCladGhost.attributes().build());
        event.put(CORPSE_DOG.get(), CorpseDog.attributes().build());
    }
}
