package dev.riftstrata.world.wildlife;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Ordinary monsters use vanilla local spawn/cap logic, not an additional scheduler. */
public final class LongNightCreatures {
    private static final DeferredRegister<EntityType<?>> TYPES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, "riftstrata");
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, "riftstrata");
    private static final Map<String, RegistryObject<SoundEvent>> SOUND = new LinkedHashMap<>();
    static final Map<String, RegistryObject<EntityType<LongNightBeast>>> ALL = new LinkedHashMap<>();
    static {
        add("wendigo", LongNightBeast.Wendigo::new, .82f, 3.45f);
        add("wraith", LongNightBeast.Wraith::new, .65f, 1.89f);
        add("coffin_revenant", LongNightBeast.Coffin::new, .86f, 1.96f);
        add("werewolf", LongNightBeast.Werewolf::new, .78f, 2.07f);
        add("mimic", LongNightBeast.Mimic::new, .72f, 1.71f);
        add("night_hag", LongNightBeast.Hag::new, .66f, 1.84f);
        add("drowner", LongNightBeast.Drowner::new, .75f, 1.54f);
        add("shriek_wraith", LongNightBeast.Shrieker::new, .68f, 1.93f);
    }
    private static void add(String id, EntityType.EntityFactory<LongNightBeast> factory, float width, float height) {
        ALL.put(id, TYPES.register(id, () -> EntityType.Builder.of(factory, MobCategory.MONSTER)
                .sized(width, height).clientTrackingRange(8).build("riftstrata:" + id)));
        String[] cues = switch (id) {
            case "coffin_revenant" -> new String[]{"hurt","death","alert","action","knock","creak","splinter"};
            case "shriek_wraith" -> new String[]{"hurt","death","alert","action","inhale"};
            case "wraith" -> new String[]{"hurt","death","alert","action","drift","manifest"};
            case "night_hag" -> new String[]{"hurt","death","alert","action","hum","basket","curse"};
            case "werewolf" -> new String[]{"hurt","death","alert","action","howl","growl","scrape"};
            case "wendigo" -> new String[]{"hurt", "death", "alert", "action", "branch", "breath", "impact"};
            case "mimic" -> new String[]{"hurt", "death", "alert", "action", "echo_sheep", "echo_villager",
                    "echo_animal_hurt", "echo_door", "echo_step", "voice_crack"};
            case "drowner" -> new String[]{"hurt", "death", "alert", "action", "reverse", "swim", "shore", "enter", "leave"};
            default -> new String[]{"hurt", "death", "alert", "action"};
        };
        for (String cue : cues) {
            String name = "night." + id + "." + cue;
            SOUND.put(name, SOUNDS.register(name, () -> name.equals("night.werewolf.howl")
                    ? SoundEvent.createFixedRangeEvent(new ResourceLocation("riftstrata", name),29F)
                    : SoundEvent.createVariableRangeEvent(new ResourceLocation("riftstrata", name))));
        }
    }
    private LongNightCreatures() {}
    public static void register(IEventBus bus) {
        TYPES.register(bus); SOUNDS.register(bus);
        bus.addListener(LongNightCreatures::attributes);
        bus.addListener(LongNightCreatures::placements);
    }
    private static void attributes(EntityAttributeCreationEvent event) {
        for (var row : ALL.entrySet()) {
            var data = LongNightBeast.Profile.of(row.getKey());
            event.put(row.getValue().get(), WildMonster.basic(data.health, data.speed, data.damage, data.range).build());
        }
    }
    private static void placements(SpawnPlacementRegisterEvent event) {
        ALL.forEach((id, ref) -> event.register(ref.get(), SpawnPlacements.Type.ON_GROUND,
            Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
            (type, world, reason, pos, random) -> Monster.checkMonsterSpawnRules(type, world, reason, pos, random)
                && qualifies(id, world, pos, reason), SpawnPlacementRegisterEvent.Operation.REPLACE));
    }
    public static boolean qualifies(String id, ServerLevelAccessor world, BlockPos pos, MobSpawnType reason) {
        if (reason != MobSpawnType.NATURAL && reason != MobSpawnType.CHUNK_GENERATION) return true;
        var level = world.getLevel();
        if (!level.dimension().equals(Level.OVERWORLD) || level.getDifficulty() == Difficulty.PEACEFUL
                || !level.hasChunkAt(pos)) return false;
        // An underground shriek or the original upper-cave wraith habitat
        // cannot see sunlight. Their native Monster light check remains.
        boolean subterranean=(id.equals("shriek_wraith")||id.equals("wraith"))&&!level.canSeeSky(pos);
        if(!subterranean&&!level.isNight())return false;
        return (!id.equals("werewolf") || WerewolfPresence.fullMoon(level))
                && LongNightHabitat.matches(id, level, pos);
    }
    public static EntityType<?> type(String id) { return ALL.containsKey(id) ? ALL.get(id).get() : null; }
    static SoundEvent sound(EntityType<?> type, String cue) {
        var key = ForgeRegistries.ENTITY_TYPES.getKey(type);
        return SOUND.get("night." + key.getPath() + "." + cue).get();
    }
    public static boolean isLongNightCreature(net.minecraft.world.entity.Entity entity) {
        return entity instanceof LongNightBeast;
    }
    public static boolean isSpectral(net.minecraft.world.entity.Entity entity) {
        return entity instanceof LongNightBeast.Wraith || entity instanceof LongNightBeast.Shrieker;
    }
    public static boolean disperseSpectral(net.minecraft.world.entity.Entity entity, Vec3 source) {
        if (entity instanceof LongNightBeast.Wraith wraith) {
            wraith.revealAndRetreat(source);
            return true;
        }
        if (entity instanceof LongNightBeast.Shrieker shrieker) {
            shrieker.interrupt(80);
            shrieker.setTarget(null);
            return true;
        }
        return false;
    }
    public static net.minecraft.world.entity.Mob createBloodNightMob(ServerLevel level,
            net.minecraft.util.RandomSource random, boolean village) {
        String[] choices = village ? new String[]{"coffin_revenant","mimic","night_hag","wraith"}
                : new String[]{"wendigo","wraith"};
        return ALL.get(choices[random.nextInt(choices.length)]).get().create(level);
    }
    /** Existing loaded wraiths only; genuine ringing callers invoke once, after successful ring. */
    public static int repelWraiths(ServerLevel level, BlockPos bell, double radius) {
        double bounded = Math.max(0, Math.min(16, radius));
        Vec3 center = Vec3.atCenterOf(bell);
        int n = 0;
        for (LongNightBeast mob : level.getEntitiesOfClass(LongNightBeast.class, new AABB(center, center).inflate(bounded),
                m -> m instanceof LongNightBeast.Wraith && m.isAlive() && m.distanceToSqr(center) <= bounded * bounded)) {
            ((LongNightBeast.Wraith) mob).revealAndRetreat(center);
            if (++n == 8) break;
        }
        return n;
    }
}
