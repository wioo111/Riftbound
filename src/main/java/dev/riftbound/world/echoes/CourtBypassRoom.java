package dev.riftbound.world.echoes;

import dev.riftbound.Riftbound;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;

/** Resolve a natural court anchor and inspect only actual saved, already loaded block states. */
final class CourtBypassRoom {
    static final ResourceLocation REALM = new ResourceLocation(Riftbound.ID, "far_rift");
    private static final ResourceLocation PALACE = new ResourceLocation(Riftbound.ID, "far_rift/sites/collapsed_palace");
    private CourtBypassRoom() {}

    static PoolElementStructurePiece resolve(ServerLevel level, BlockPos anchor, CourtBypassLine.Square local) {
        if (!REALM.equals(level.dimension().location())) return null;
        var registry = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        var structure = registry.get(PALACE);
        var chunks = level.getChunkSource();
        var chunk = chunks.getChunkNow(anchor.getX() >> 4, anchor.getZ() >> 4);
        if (chunk == null || structure == null) return null;
        var refs = chunk.getReferencesForStructure(structure);
        if (refs.size() > 4) return null;
        for (var it = refs.iterator(); it.hasNext();) {
            long ref = it.nextLong();
            var origin = chunks.getChunkNow(ChunkPos.getX(ref), ChunkPos.getZ(ref));
            if (origin == null) continue;
            var start = origin.getStartForStructure(structure);
            if (start == null || !start.isValid() || start.getPieces().size() != 1
                    || !(start.getPieces().get(0) instanceof PoolElementStructurePiece piece)) continue;
            if (piece.getBoundingBox().isInside(anchor) && anchor.equals(world(piece, local))
                    && PALACE.toString().equals(LoadedTemplateAnchor.templateId(level, piece))) return piece;
        }
        return null;
    }

    static BlockPos world(PoolElementStructurePiece piece, CourtBypassLine.Square local) {
        return LoadedTemplateAnchor.world(piece, new BlockPos(local.x(), local.y(), local.z()));
    }

    static boolean open(ServerLevel level, PoolElementStructurePiece piece) {
        for (var path : CourtBypassLine.PATH) {
            var feet = world(piece, path);
            if (!piece.getBoundingBox().isInside(feet)) return false;
            var chunk = level.getChunkSource().getChunkNow(feet.getX() >> 4, feet.getZ() >> 4);
            if (chunk == null || !chunk.getBlockState(feet).isAir() || !chunk.getBlockState(feet.above()).isAir()) return false;
            var floor = chunk.getBlockState(feet.below());
            if ((!floor.is(Blocks.POLISHED_BLACKSTONE_BRICKS) && !floor.is(Blocks.SMOOTH_BASALT))
                    || !floor.isFaceSturdy(level, feet.below(), Direction.UP)) return false;
        }
        return true;
    }

    static void signal(ServerLevel level, PoolElementStructurePiece piece) {
        for (var marker : new CourtBypassLine.Square[]{new CourtBypassLine.Square(11,1,2),
                new CourtBypassLine.Square(11,1,9), new CourtBypassLine.Square(11,1,16)}) {
            var pos = world(piece, marker);
            level.sendParticles(ParticleTypes.END_ROD, pos.getX() + .5, pos.getY() + .4, pos.getZ() + .5,
                8, .3, .22, .3, .016);
        }
        level.playSound(null, world(piece, new CourtBypassLine.Square(11,1,9)),
            SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.1f, .65f);
    }
}
