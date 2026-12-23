package dev.riftstrata.world.wildlife;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/** Native placement may only admit a new court bell keeper inside existing loaded palace pieces.
 * No structure search, generation, tickets or extra spawner. */
final class CourtBellHabitat {
    private static final ResourceLocation FAR_RIFT = new ResourceLocation("riftstrata", "far_rift");
    private static final ResourceLocation PALACE = new ResourceLocation("riftstrata", "far_rift/sites/collapsed_palace");
    private CourtBellHabitat() {}
    static boolean isFarRift(ServerLevel level) { return level.dimension().location().equals(FAR_RIFT); }
    static boolean matches(ServerLevel level, BlockPos feet) {
        if (!isFarRift(level) || level.getDifficulty() == Difficulty.PEACEFUL
                || !level.getWorldBorder().isWithinBounds(feet)
                || level.isOutsideBuildHeight(feet.below()) || level.isOutsideBuildHeight(feet.above(2))) return false;
        var chunks = level.getChunkSource();
        var local = chunks.getChunkNow(feet.getX() >> 4, feet.getZ() >> 4);
        if (local == null) return false;
        var floor = local.getBlockState(feet.below());
        if (floor.getBlock().hasDynamicShape() || !floor.getFluidState().isEmpty()
                || !floor.isFaceSturdy(EmptyBlockGetter.INSTANCE, feet.below(), Direction.UP)
                || !local.getBlockState(feet).isAir() || !local.getBlockState(feet.above()).isAir()
                || !local.getBlockState(feet.above(2)).isAir()) return false;
        var structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(PALACE);
        if (structure == null) return false;
        if (contains(local.getStartForStructure(structure), feet)) return true;
        var refs = local.getReferencesForStructure(structure);
        if (refs.size() > 8) return false;
        for (var it = refs.iterator(); it.hasNext();) {
            long ref = it.nextLong();
            if (ref == local.getPos().toLong()) continue;
            var startChunk = chunks.getChunkNow(ChunkPos.getX(ref), ChunkPos.getZ(ref));
            if (startChunk != null && contains(startChunk.getStartForStructure(structure), feet)) return true;
        }
        return false;
    }
    private static boolean contains(StructureStart start, BlockPos at) {
        if (start == null || !start.isValid() || start.getPieces().size() > 8) return false;
        return start.getPieces().stream().anyMatch(piece -> piece.getBoundingBox().isInside(at));
    }
}
