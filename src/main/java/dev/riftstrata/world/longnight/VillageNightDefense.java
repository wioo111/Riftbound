package dev.riftstrata.world.longnight;

import dev.riftstrata.Riftstrata;
import dev.riftstrata.encounter.BloodNight;
import dev.riftstrata.world.wildlife.LongNightCreatures;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.entity.BellBlockEntity;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.VanillaGameEvent;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Event-driven extension to existing bells, village panic and iron golems. Does not replace native goals. */
@Mod.EventBusSubscriber(modid = Riftstrata.ID)
public final class VillageNightDefense {
    private static final int BELL_COOLDOWN = 26, PANIC_TICKS = 65, GUARD_TICKS = 100;
    private static final int MAX_BELLS = 48, MAX_GUARDS = 12;
    private static final double BELL_RADIUS = 10, VILLAGER_RADIUS = 10, CHASE_RADIUS = 13;
    private static final Map<ServerLevel, Scratch> ACTIVE = new WeakHashMap<>();
    private record Guard(BlockPos origin, UUID target, long until) {}

    private static final class Scratch {
        final LinkedHashMap<Long, Long> bells = new LinkedHashMap<>();
        final LinkedHashMap<UUID, Guard> guards = new LinkedHashMap<>();
    }
    private VillageNightDefense() {}

    private static boolean night(ServerLevel level) {
        var phase = BloodNight.phase(level);
        return phase == BloodNight.Phase.RISING || phase == BloodNight.Phase.DEEP;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void bellRang(VanillaGameEvent event) {
        if (event.getVanillaEvent() != GameEvent.BLOCK_CHANGE || !(event.getLevel() instanceof ServerLevel level)) return;
        BlockPos at = BlockPos.containing(event.getEventPosition());
        // BellBlock emits BLOCK_CHANGE after its real vanilla strike. Require that actual new swing.
        // No villager/raid/phase prerequisite: an abandoned bell can still reveal nearby wraiths.
        if (!level.hasChunkAt(at) || !(level.getBlockEntity(at) instanceof BellBlockEntity bell)
            || !bell.shaking || bell.ticks != 0) return;
        Scratch scratch = ACTIVE.computeIfAbsent(level, ignored -> new Scratch());
        long now = level.getGameTime(), key = at.asLong();
        if (scratch.bells.getOrDefault(key, Long.MIN_VALUE) > now) return;
        if (scratch.bells.size() >= MAX_BELLS) {
            var it = scratch.bells.keySet().iterator();
            it.next(); it.remove();
        }
        scratch.bells.put(key, now + BELL_COOLDOWN);
        LongNightCreatures.repelWraiths(level, at, BELL_RADIUS);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void threatenedTarget(LivingChangeTargetEvent event) {
        if (!(event.getNewTarget() instanceof Villager villager)
            || !(villager.level() instanceof ServerLevel level)) return;
        if (event.getEntity() instanceof net.minecraft.world.entity.Mob mob && mob.getTarget() == villager) return;
        rallyToSafety(level, villager.blockPosition(), event.getEntity());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void actualInjury(LivingHurtEvent event) {
        if (!(event.getEntity() instanceof Villager villager) || !(villager.level() instanceof ServerLevel level)
            || event.getAmount() <= 0 || !(event.getSource().getEntity() instanceof LivingEntity danger)) return;
        rallyToSafety(level, villager.blockPosition(), danger);
    }

    /**
     * F can announce a verified nearby threat. Vanilla PANIC chooses movement away from the source;
     * we never move villagers to a bell, an attacking mob or an unverified "safe" waypoint.
     */
    public static int rallyToSafety(ServerLevel level, BlockPos center, LivingEntity danger) {
        if (!(danger instanceof Enemy) || !danger.isAlive() || danger.level() != level
            || !LongNightCreatures.isLongNightCreature(danger) || !night(level) || !level.hasChunkAt(center)
            || !level.hasChunkAt(danger.blockPosition()) || level.getRaidAt(center) != null
            || danger.distanceToSqr(Vec3.atCenterOf(center)) > CHASE_RADIUS * CHASE_RADIUS) return 0;

        int noticed = 0;
        var area = new AABB(center).inflate(VILLAGER_RADIUS, 5, VILLAGER_RADIUS);
        for (Villager villager : level.getEntitiesOfClass(Villager.class, area, v -> v.isAlive()
                && !v.isTrading() && v.distanceToSqr(danger) <= VILLAGER_RADIUS * VILLAGER_RADIUS
                && level.getRaidAt(v.blockPosition()) == null && v.hasLineOfSight(danger))) {
            // Do not rewrite an existing native danger or interrupt an active merchant dialogue.
            var brain = villager.getBrain();
            if (brain.hasMemoryValue(MemoryModuleType.HURT_BY_ENTITY) || brain.hasMemoryValue(MemoryModuleType.NEAREST_HOSTILE))
                continue;
            if (villager.isSleeping()) villager.stopSleeping();
            brain.setMemoryWithExpiry(MemoryModuleType.NEAREST_HOSTILE, danger, PANIC_TICKS);
            brain.setMemoryWithExpiry(MemoryModuleType.HURT_BY_ENTITY, danger, PANIC_TICKS);
            if (++noticed >= 8) break;
        }
        if (noticed > 0) hireNearbyGuard(level, center, danger);
        return noticed;
    }

    /**
     * Safe bone-flute call. Real loaded village, daytime and a walkable meeting tile only.
     * Sleeping, trading, in-flight, panicked and duty-bound villagers keep their usual state.
     */
    public static int rallyNearby(net.minecraft.server.level.ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        BlockPos feet = player.blockPosition();
        if (!player.isAlive() || player.isSpectator() || !player.onGround()
            || !fullyLoaded(level, feet, 12) || !level.isVillage(feet) || !safeGatheringTile(level, feet)) return 0;
        if (!level.isDay() || BloodNight.phase(level) != BloodNight.Phase.NONE
            || level.getRaidAt(feet) != null) return -1;
        String key = "riftstrata:next_safe_village_rally";
        var data = player.getPersistentData();
        long now = level.getGameTime();
        if (data.getLong(key) > now) return 0;
        data.putLong(key, now + 120);
        if (!level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, new AABB(feet).inflate(12, 5, 12),
                mob -> mob instanceof Enemy && mob.isAlive()).isEmpty()) return -1;

        int count = 0;
        var villagers = level.getEntitiesOfClass(Villager.class, new AABB(feet).inflate(7, 2, 7),
            v -> v.isAlive() && !v.isSleeping() && !v.isTrading() && v.onGround()
                && v.distanceToSqr(Vec3.atCenterOf(feet)) <= 49 && v.hasLineOfSight(player)
                && level.getRaidAt(v.blockPosition()) == null);
        for (Villager villager : villagers) {
            var brain = villager.getBrain();
            if ((!brain.isActive(net.minecraft.world.entity.schedule.Activity.IDLE)
                    && !brain.isActive(net.minecraft.world.entity.schedule.Activity.MEET))
                || brain.hasMemoryValue(MemoryModuleType.WALK_TARGET)
                || brain.hasMemoryValue(MemoryModuleType.NEAREST_HOSTILE)
                || brain.hasMemoryValue(MemoryModuleType.HURT_BY)
                || brain.hasMemoryValue(MemoryModuleType.HURT_BY_ENTITY)) continue;
            brain.setMemoryWithExpiry(MemoryModuleType.WALK_TARGET,
                new net.minecraft.world.entity.ai.memory.WalkTarget(feet, .48f, 2), 70);
            if (++count >= 4) break;
        }
        return count;
    }

    private static boolean fullyLoaded(ServerLevel level, BlockPos center, int radius) {
        for (int x = (center.getX() - radius) >> 4; x <= (center.getX() + radius) >> 4; x++)
            for (int z = (center.getZ() - radius) >> 4; z <= (center.getZ() + radius) >> 4; z++)
                if (!level.hasChunkAt(new BlockPos(x << 4, center.getY(), z << 4))) return false;
        return true;
    }

    private static boolean safeGatheringTile(ServerLevel level, BlockPos feet) {
        var floor = level.getBlockState(feet.below());
        var stand = level.getBlockState(feet);
        return stand.getCollisionShape(level, feet).isEmpty()
            && level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty()
            && stand.getFluidState().isEmpty()
            && level.getFluidState(feet.above()).isEmpty()
            && floor.isFaceSturdy(level, feet.below(), net.minecraft.core.Direction.UP)
            && !floor.is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK)
            && !floor.is(net.minecraft.world.level.block.Blocks.CAMPFIRE)
            && !floor.is(net.minecraft.world.level.block.Blocks.SOUL_CAMPFIRE)
            && !stand.is(net.minecraft.tags.BlockTags.FIRE)
            && !stand.is(net.minecraft.world.level.block.Blocks.SWEET_BERRY_BUSH)
            && !stand.is(net.minecraft.world.level.block.Blocks.POWDER_SNOW);
    }

    private static void hireNearbyGuard(ServerLevel level, BlockPos center, LivingEntity danger) {
        Scratch scratch = ACTIVE.computeIfAbsent(level, ignored -> new Scratch());
        if (scratch.guards.size() >= MAX_GUARDS) return;
        var candidates = level.getEntitiesOfClass(IronGolem.class, new AABB(center).inflate(9, 4, 9),
            golem -> golem.isAlive() && golem.getTarget() == null && !golem.isPlayerCreated()
                && golem.distanceToSqr(danger) <= 11 * 11 && golem.hasLineOfSight(danger));
        if (candidates.isEmpty()) return;
        IronGolem nearest = candidates.stream().min(java.util.Comparator.comparingDouble(danger::distanceToSqr)).orElseThrow();
        nearest.setTarget(danger);
        if (nearest.getTarget() == danger)
            scratch.guards.put(nearest.getUUID(), new Guard(center.immutable(), danger.getUUID(), level.getGameTime() + GUARD_TICKS));
    }

    @SubscribeEvent
    public static void standingGuard(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)
            || Math.floorMod(level.getGameTime(), 5) != 0) return;
        Scratch scratch = ACTIVE.get(level);
        if (scratch == null || scratch.guards.isEmpty()) return;
        long now = level.getGameTime();
        boolean activeNight = night(level);
        var all = scratch.guards.entrySet().iterator();
        while (all.hasNext()) {
            var item = all.next();
            var guard = item.getValue();
            if (!(level.getEntity(item.getKey()) instanceof IronGolem golem)
                || golem.getTarget() == null || !golem.getTarget().getUUID().equals(guard.target())) {
                all.remove(); continue;
            }
            LivingEntity current = golem.getTarget();
            Vec3 center = Vec3.atCenterOf(guard.origin());
            if (!activeNight || now >= guard.until() || !current.isAlive() || level.getRaidAt(guard.origin()) != null
                || golem.distanceToSqr(center) > CHASE_RADIUS * CHASE_RADIUS
                || current.distanceToSqr(center) > CHASE_RADIUS * CHASE_RADIUS) {
                golem.setTarget(null);
                all.remove();
            }
        }
    }
}
