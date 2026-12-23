package dev.riftstrata.world.abyss;

import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.animal.AbstractSchoolingFish;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** One local pulse shared by deep-sea tide hints and a restored conduit site. */
public final class SchoolingCurrent {
    private static final int INSPECT = 16, MOVER_LIMIT = 3;
    private static final double PREDICT_TICKS = 4, MAX_TRAVEL_SQR = 1.25 * 1.25;
    private static final EntityTypeTest<net.minecraft.world.entity.Entity, AbstractSchoolingFish> FISH =
        EntityTypeTest.forClass(AbstractSchoolingFish.class);

    private SchoolingCurrent() {}

    public static void nudge(ServerLevel level, BlockPos origin, int radius,
                             double innerDistanceSqr, double attraction, double damping) {
        pulse(level, origin, radius, innerDistanceSqr, attraction, damping, INSPECT, false);
    }

    /** Restore one local current; an empty deep room may use its own existing upper waterway.
     * Across both queries inspect no more than 16 fish and never move more than 3. */
    public static void nudgeRestored(ServerLevel level, BlockPos core, BlockPos upper) {
        var deep = pulse(level, core, 5, 2.0, .09, .95, INSPECT, false);
        if (deep.moved() != 0 || deep.inspected() == INSPECT || upper == null) return;
        // Do not attract the upper fish down the shaft or through a player's replacement blocks.
        // A fixed, small native water aperture is required; never ask the chunk provider to load it.
        if (!WaterSweep.allWater(upper.getX()-1, upper.getY(), upper.getZ()-1,
                upper.getX()+2, upper.getY()+2, upper.getZ()+2,
                (x,y,z) -> plainLoadedWater(level,x,y,z))) return;
        pulse(level, upper, 5, 2.0, .09, .95, INSPECT-deep.inspected(), true);
    }

    private record Pulse(int inspected, int moved) {}

    private static Pulse pulse(ServerLevel level, BlockPos origin, int radius,
                               double innerDistanceSqr, double attraction, double damping,
                               int budget, boolean horizontalOnly) {
        var candidates = new ArrayList<AbstractSchoolingFish>(budget);
        level.getEntities(FISH, new AABB(origin).inflate(radius), SchoolingCurrent::freeWildFish, candidates, budget);
        Vec3 target = Vec3.atCenterOf(origin);
        int moved = 0;
        for (var fish : candidates) {
            Vec3 delta = target.subtract(fish.position()).multiply(1, horizontalOnly ? 0 : .2, 1);
            double distanceSqr = delta.lengthSqr();
            if (distanceSqr <= innerDistanceSqr || distanceSqr > radius * radius) continue;
            Vec3 velocity = fish.getDeltaMovement().add(delta.normalize().scale(attraction)).scale(damping);
            Vec3 travel = velocity.scale(PREDICT_TICKS);
            if (travel.lengthSqr() > MAX_TRAVEL_SQR) continue;

            AABB volume = fish.getBoundingBox().expandTowards(travel);
            // Check the entire conservative sweep: wet endpoints are insufficient at cave edges.
            // Do not trust isInWater alone: vanilla refreshes it on the entity tick.
            if (!WaterSweep.allWater(volume.minX, volume.minY, volume.minZ, volume.maxX, volume.maxY, volume.maxZ,
                    (x, y, z) -> plainLoadedWater(level, x, y, z))) continue;
            fish.setDeltaMovement(velocity);
            if (++moved == MOVER_LIMIT) break;
        }
        return new Pulse(candidates.size(), moved);
    }

    private static boolean freeWildFish(AbstractSchoolingFish fish) {
        return fish.isAlive() && fish.isInWater() && !fish.fromBucket()
            && !fish.isPersistenceRequired() && !fish.hasCustomName();
    }

    private static boolean plainLoadedWater(ServerLevel level, int x, int y, int z) {
        BlockPos pos = new BlockPos(x, y, z);
        if (level.isOutsideBuildHeight(pos) || !level.getWorldBorder().isWithinBounds(pos)) return false;
        var chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
        return chunk != null && chunk.getBlockState(pos).is(Blocks.WATER);
    }
}
