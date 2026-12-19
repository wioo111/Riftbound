package dev.riftbound.encounter;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Bounded nearby shelter hints; no weather, blocks, visibility or player movement changes. */
final class ColdFrontHint {
    private ColdFrontHint() {}

    static boolean snowy(ServerLevel level, BlockPos pos) {
        return level.getBiome(pos).value().coldEnoughToSnow(pos);
    }

    static BlockPos find(ServerLevel level, BlockPos center) {
        for (int distance : new int[] {5, 9, 13, 17}) {
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                BlockPos column = center.relative(direction, distance);
                if (level.getChunkSource().getChunkNow(column.getX() >> 4, column.getZ() >> 4) == null) continue;
                for (int y : new int[]{0, -1, 1}) {
                    BlockPos feet = column.above(y);
                    var floor = level.getBlockState(feet.below());
                    if (level.canSeeSky(feet) || !level.isEmptyBlock(feet) || !level.isEmptyBlock(feet.above())
                            || !floor.isFaceSturdy(level, feet.below(), Direction.UP)
                            || !floor.getFluidState().isEmpty() || floor.is(Blocks.POWDER_SNOW)
                            || floor.is(Blocks.MAGMA_BLOCK) || floor.is(Blocks.CAMPFIRE) || floor.is(Blocks.SOUL_CAMPFIRE)
                            || !level.getWorldBorder().isWithinBounds(feet)) continue;
                    return feet;
                }
            }
        }
        return null;
    }

    static void pulse(ServerLevel level, Player player, BlockPos shelter) {
        if (!(player instanceof ServerPlayer observer)) return;
        Vec3 eye = player.getEyePosition();
        Vec3 direction = Vec3.atCenterOf(shelter).subtract(eye).multiply(1, .45, 1).normalize();
        if (direction.lengthSqr() < .5) return;
        BlockPos sound = null;
        for (var glimpse : ColdGustDetail.GLIMPSES) {
            Vec3 point = eye.add(direction.scale(glimpse.distance()));
            if (!localRayLoaded(level, eye, point)
                    || level.clip(new ClipContext(eye, point, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player))
                        .getType() != HitResult.Type.MISS) break;
            level.sendParticles(observer, ParticleTypes.SNOWFLAKE, false, point.x, point.y, point.z,
                glimpse.flakes(), glimpse.taper(), .12, glimpse.taper(), .025);
            sound = BlockPos.containing(point);
        }
        // Position is a local bearing, not certification that the entire walk to shelter is safe.
        if (sound != null) level.playSound(null, sound, SoundEvents.SNOW_STEP, SoundSource.AMBIENT, .8f, .6f);
    }

    private static boolean localRayLoaded(ServerLevel level, Vec3 from, Vec3 to) {
        var chunks = level.getChunkSource();
        for (int x = ColdGustDetail.firstChunk(from.x, to.x); x <= ColdGustDetail.lastChunk(from.x, to.x); x++) {
            for (int z = ColdGustDetail.firstChunk(from.z, to.z); z <= ColdGustDetail.lastChunk(from.z, to.z); z++) {
                if (chunks.getChunkNow(x, z) == null) return false;
            }
        }
        return true;
    }
}
