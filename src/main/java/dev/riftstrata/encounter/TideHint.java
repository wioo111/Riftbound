package dev.riftstrata.encounter;

import dev.riftstrata.Riftstrata;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.animal.AbstractSchoolingFish;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Follow bubbles toward an already loaded submerged vanilla wreck. No changes to air or blocks. */
final class TideHint {
    private static final ResourceLocation[] WRECK = {new ResourceLocation("minecraft", "shipwreck")};
    private static final ResourceLocation TRENCH = new ResourceLocation(Riftstrata.ID, "abyss_trench");
    static final BlockPos WRECK_CHEST = new BlockPos(13, 28, 16);
    static final BlockPos APPROACH = new BlockPos(14, 27, 15);
    private TideHint() {}

    static boolean diving(Player player) {
        if (!DiveHintSafety.enoughAir(player.getAirSupply()) || !player.isUnderWater() || player.getY() > player.level().getSeaLevel() - 10) return false;
        var biome = player.level().getBiome(player.blockPosition());
        return biome.is(Biomes.DEEP_OCEAN) || biome.is(Biomes.DEEP_COLD_OCEAN)
            || biome.is(Biomes.DEEP_FROZEN_OCEAN) || biome.is(Biomes.DEEP_LUKEWARM_OCEAN);
    }

    record Target(BlockPos entrance, BlockPos chest) {}

    static Target find(ServerLevel level, Player player) {
        if (!diving(player)) return null;
        Target trench = trenchWreck(level, player.blockPosition());
        if (trench != null) return trench;
        BlockPos wreck = TremorHint.nearest(level, player.blockPosition(), WRECK,
            target -> wet(level, target) || wet(level, target.above()));
        return wreck == null ? null : new Target(wreck, null);
    }

    private static Target trenchWreck(ServerLevel level, BlockPos pos) {
        var chunks = level.getChunkSource();
        var local = chunks.getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        var type = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(TRENCH);
        if (type == null || local == null) return null;
        var refs = local.getReferencesForStructure(type);
        if (refs.size() > 8) return null;
        double bestD = 24 * 24;
        Target best = null;
        for (var it = refs.iterator(); it.hasNext();) {
            long ref = it.nextLong();
            var startChunk = chunks.getChunkNow(ChunkPos.getX(ref), ChunkPos.getZ(ref));
            if (startChunk == null) continue;
            var start = startChunk.getStartForStructure(type);
            if (start == null || !start.isValid() || start.getPieces().size() != 1
                    || !(start.getPieces().get(0) instanceof PoolElementStructurePiece piece)) continue;
            BlockPos chest = templatePos(piece, WRECK_CHEST);
            BlockPos entrance = templatePos(piece, APPROACH);
            var chestChunk = chunks.getChunkNow(chest.getX() >> 4, chest.getZ() >> 4);
            var entranceChunk = chunks.getChunkNow(entrance.getX() >> 4, entrance.getZ() >> 4);
            double distance = entrance.distSqr(pos);
            if (distance < 16 || distance >= bestD || chestChunk == null || entranceChunk == null
                    || !level.getWorldBorder().isWithinBounds(entrance)
                    || !level.getWorldBorder().isWithinBounds(chest)
                    || !chestChunk.getBlockState(chest).is(Blocks.CHEST)
                    || !entranceChunk.getBlockState(entrance).is(Blocks.WATER)) continue;
            bestD = distance;
            best = new Target(entrance, chest);
        }
        return best;
    }

    static boolean validChest(ServerLevel level, BlockPos entrance, BlockPos chest) {
        if (chest == null || level.isOutsideBuildHeight(chest)
                || !level.getWorldBorder().isWithinBounds(chest)) return false;
        // Cardinal template rotation preserves all three one-block offsets.
        if (Math.abs(entrance.getX() - (long) chest.getX()) != 1
                || chest.getY() - (long) entrance.getY() != 1
                || Math.abs(entrance.getZ() - (long) chest.getZ()) != 1) return false;
        var chunk = level.getChunkSource().getChunkNow(chest.getX() >> 4, chest.getZ() >> 4);
        return chunk != null && chunk.getBlockState(chest).is(Blocks.CHEST);
    }

    private static BlockPos templatePos(PoolElementStructurePiece piece, BlockPos local) {
        return piece.getPosition().offset(StructureTemplate.transform(local, Mirror.NONE, piece.getRotation(), BlockPos.ZERO));
    }

    static boolean wet(ServerLevel level, BlockPos pos) { return level.getFluidState(pos).is(FluidTags.WATER); }

    static void pulse(ServerLevel level, Player player, BlockPos wreck) {
        var facing = Vec3.atCenterOf(wreck).subtract(player.getEyePosition()).normalize();
        var near = player.getEyePosition().add(facing.scale(1.2));
        var nearBlock = BlockPos.containing(near);
        var nearChunk = level.getChunkSource().getChunkNow(nearBlock.getX() >> 4, nearBlock.getZ() >> 4);
        if (nearChunk == null || !nearChunk.getFluidState(nearBlock).is(FluidTags.WATER)) return;
        level.sendParticles(ParticleTypes.BUBBLE, near.x, near.y, near.z, 7, .18, .19, .18, .025);
        level.playSound(null, wreck, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, SoundSource.AMBIENT, .85f, .7f);
        int reacted = 0, inspected = 0;
        for (var fish : level.getEntitiesOfClass(AbstractSchoolingFish.class, new AABB(wreck).inflate(4),
                f -> f.isAlive() && !f.fromBucket() && !f.isPersistenceRequired() && !f.hasCustomName())) {
            if (++inspected > 16) break;
            if (!fish.isInWater()) continue; // Skip fish vanilla currently reports as dry.
            Vec3 delta = Vec3.atCenterOf(wreck).subtract(fish.position()).multiply(1, .2, 1);
            if (delta.lengthSqr() < 2 || delta.lengthSqr() > 16) continue;
            Vec3 drift = delta.normalize().scale(.07);
            BlockPos next = BlockPos.containing(fish.position().add(drift.scale(4)));
            var fishChunk = level.getChunkSource().getChunkNow(next.getX() >> 4, next.getZ() >> 4);
            if (fishChunk == null || !fishChunk.getBlockState(next).is(Blocks.WATER)) continue;
            fish.setDeltaMovement(fish.getDeltaMovement().add(drift).scale(.97));
            if (++reacted == 3) break;
        }
    }
}
