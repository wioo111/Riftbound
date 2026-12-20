package dev.riftbound.encounter;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

/** Bounded nearby shelter hints; no weather, blocks, visibility or player movement changes. */
final class ColdFrontHint {
    private ColdFrontHint() {}

    static boolean snowy(ServerLevel level, BlockPos pos) {
        return snowy(level.getBiome(pos).value(), pos);
    }

    static boolean snowy(Biome biome, BlockPos pos) {
        return biome.getPrecipitationAt(pos) == Biome.Precipitation.SNOW;
    }

    static BlockPos find(ServerLevel level, BlockPos center) {
        for (int distance : new int[] {5, 9, 13, 17}) {
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                BlockPos column = center.relative(direction, distance);
                var chunk = level.getChunkSource().getChunkNow(column.getX() >> 4, column.getZ() >> 4);
                if (chunk == null) continue;
                for (int y : new int[]{0, -1, 1}) {
                    BlockPos feet = column.above(y);
                    if (shelter(level, chunk, feet)) return feet;
                }
            }
        }
        return null;
    }

    /** Reuse the selection checks while a player is being directed to this exact site. */
    static boolean shelter(ServerLevel level, LevelChunk chunk, BlockPos feet) {
        if (chunk.getPos().x != (feet.getX() >> 4) || chunk.getPos().z != (feet.getZ() >> 4)
                || feet.getY() <= level.getMinBuildHeight() || feet.getY() >= level.getMaxBuildHeight() - 1
                || !level.getWorldBorder().isWithinBounds(feet) || level.canSeeSky(feet)
                || !chunk.getBlockState(feet).isAir() || !chunk.getBlockState(feet.above()).isAir()) return false;
        BlockPos under = feet.below();
        var floor = chunk.getBlockState(under);
        return floor.getFluidState().isEmpty()
            && !floor.is(Blocks.POWDER_SNOW) && !floor.is(Blocks.MAGMA_BLOCK)
            && !floor.is(Blocks.CAMPFIRE) && !floor.is(Blocks.SOUL_CAMPFIRE)
            && floor.isFaceSturdy(level, under, Direction.UP);
    }

    static void pulse(ServerLevel level, Player player, BlockPos shelter) {
        var facing = Vec3.atCenterOf(shelter).subtract(player.getEyePosition()).normalize();
        var near = player.getEyePosition().add(facing.scale(1.5));
        level.sendParticles(ParticleTypes.SNOWFLAKE, near.x, near.y, near.z, 7, .25, .23, .25, .025);
        level.playSound(null, player.blockPosition(), SoundEvents.SNOW_STEP, SoundSource.AMBIENT, .8f, .6f);
    }
}
