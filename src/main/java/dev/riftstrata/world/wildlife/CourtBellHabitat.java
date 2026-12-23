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
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import java.util.ArrayList;

/** Native placement may only admit a new court bell keeper inside existing loaded palace pieces.
 * No structure search, generation, tickets or extra spawner. */
public final class CourtBellHabitat {
    private static final ResourceLocation FAR_RIFT = new ResourceLocation("riftstrata", "far_rift");
    private static final ResourceLocation PALACE = new ResourceLocation("riftstrata", "far_rift/sites/collapsed_palace");
    private CourtBellHabitat() {}
    static boolean isFarRift(ServerLevel level) { return level.dimension().location().equals(FAR_RIFT); }
    static boolean matches(ServerLevel level, BlockPos feet) {
        return isInsidePalaceWing(level,feet) && unoccupied(level,feet);
    }
    /** Shared read-only loaded palace proof for the genuinely related residents. */
    public static boolean isInsidePalaceWing(ServerLevel level, BlockPos feet) {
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
    private static boolean unoccupied(ServerLevel level, BlockPos feet) {
        var nearby = new ArrayList<BellKeeper>(1);
        level.getEntities(EntityTypeTest.forClass(BellKeeper.class), new AABB(feet).inflate(12),
                BellKeeper::isAlive, nearby, 1);
        return nearby.isEmpty();
    }
    private static boolean contains(StructureStart start, BlockPos at) {
        if (start == null || !start.isValid() || start.getPieces().size() > 8) return false;
        // The authored encounter focus at local (8,0,9) and its native seven-wide
        // ritual pad belong to the boss. Only a surrounding palace wing is eligible.
        for (var raw : start.getPieces()) {
            if (!(raw instanceof PoolElementStructurePiece piece) || !piece.getBoundingBox().isInside(at)) continue;
            BlockPos focus = piece.getPosition().offset(StructureTemplate.transform(
                    new BlockPos(8,0,9), Mirror.NONE, piece.getRotation(), BlockPos.ZERO));
            long dx = (long)at.getX() - focus.getX(), dz = (long)at.getZ() - focus.getZ();
            if (dx*dx + dz*dz > 25) return true;
        }
        return false;
    }
}
