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
        var candidates = new ArrayList<AbstractSchoolingFish>(INSPECT);
        level.getEntities(FISH, new AABB(origin).inflate(radius), SchoolingCurrent::freeWildFish, candidates, INSPECT);
        Vec3 target = Vec3.atCenterOf(origin);
        int moved = 0;
        for (var fish : candidates) {
            Vec3 delta = target.subtract(fish.position()).multiply(1, .2, 1);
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
            if (++moved == MOVER_LIMIT) return;
        }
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
