package dev.riftstrata.encounter;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.ForgeEventFactory;

/** Bounded nearby shelter hints; no weather, blocks, visibility or player movement changes. */
final class ColdFrontHint {
    // One independent, audio-only seed per pulse, like Level's private sound RNG.
    private static final RandomSource SOUND_RANDOM = RandomSource.createThreadSafe();
    private ColdFrontHint() {}

    static boolean snowy(ServerLevel level, BlockPos pos) {
        return level.getBiome(pos).value().getPrecipitationAt(pos) == Biome.Precipitation.SNOW;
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
        if (!(player instanceof ServerPlayer observer) || observer instanceof FakePlayer || !level.isRaining()) return;
        Vec3 eye = player.getEyePosition();
        Vec3 bearing = Vec3.atCenterOf(shelter).subtract(eye).multiply(1, .45, 1);
        if (bearing.horizontalDistanceSqr() < .0625 || !localRayLoaded(level, eye, eye)
                || !snowy(level, player.blockPosition()) || !level.canSeeSky(player.blockPosition())) return;
        Vec3 direction = bearing.normalize();
        Vec3 near = eye.add(direction.scale(.85));
        if (!visible(level, player, eye, near)) return;
        level.sendParticles(observer, ParticleTypes.SNOWFLAKE, false, near.x, near.y, near.z, 3, .14, .12, .14, .025);
        Vec3 far = eye.add(direction.scale(2.35));
        BlockPos audible = BlockPos.containing(near);
        if (visible(level, player, eye, far)) {
            level.sendParticles(observer, ParticleTypes.SNOWFLAKE, false, far.x, far.y, far.z, 4, .09, .12, .09, .025);
            audible = BlockPos.containing(far);
        }
        // Local bearing only. The hint does not certify the whole route to the shelter.
        soundToOwner(level, observer, audible);
    }

    private static void soundToOwner(ServerLevel level, ServerPlayer observer, BlockPos audible) {
        // This is a private shelter bearing, not ambient weather for nearby players.
        // Keep Forge's normal positional sound cancellation/transformation and range.
        Vec3 at = Vec3.atCenterOf(audible);
        long seed = SOUND_RANDOM.nextLong();
        var event = ForgeEventFactory.onPlaySoundAtPosition(level, at.x, at.y, at.z,
            BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.SNOW_STEP), SoundSource.AMBIENT, .8f, .6f);
        if (event.isCanceled() || event.getSound() == null || observer.level() != level || observer.connection == null
                || !observer.connection.isAcceptingMessages()) return;
        float range = event.getSound().value().getRange(event.getNewVolume());
        if (observer.distanceToSqr(at.x, at.y, at.z) >= (double)range * range) return;
        observer.connection.send(new ClientboundSoundPacket(event.getSound(), event.getSource(),
            at.x, at.y, at.z, event.getNewVolume(), event.getNewPitch(), seed));
    }

    private static boolean visible(ServerLevel level, Player player, Vec3 from, Vec3 to) {
        return localRayLoaded(level, from, to)
            && level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player))
                .getType() == HitResult.Type.MISS;
    }

    private static boolean localRayLoaded(ServerLevel level, Vec3 from, Vec3 to) {
        if (!level.getWorldBorder().isWithinBounds(BlockPos.containing(from))
                || !level.getWorldBorder().isWithinBounds(BlockPos.containing(to))
                || from.y < level.getMinBuildHeight() || from.y >= level.getMaxBuildHeight()
                || to.y < level.getMinBuildHeight() || to.y >= level.getMaxBuildHeight()) return false;
        var chunks = level.getChunkSource();
        for (int x = firstChunk(from.x, to.x); x <= lastChunk(from.x, to.x); x++) {
            for (int z = firstChunk(from.z, to.z); z <= lastChunk(from.z, to.z); z++) {
                if (chunks.getChunkNow(x, z) == null) return false;
            }
        }
        return true;
    }

    // Match the small endpoint expansion Minecraft's ray traversal can make at an exact seam.
    static int firstChunk(double a, double b) { return (int) Math.floor((Math.min(a, b) - .00001) / 16); }
    static int lastChunk(double a, double b) { return (int) Math.floor((Math.max(a, b) + .00001) / 16); }
}
