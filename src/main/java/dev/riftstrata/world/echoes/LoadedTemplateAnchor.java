package dev.riftstrata.world.echoes;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/** Reads the real serialized pool element identity, not its size, debug name, or registry guess. */
final class LoadedTemplateAnchor {
    private LoadedTemplateAnchor() {}

    static String templateId(ServerLevel level, PoolElementStructurePiece piece) {
        var encoded = StructurePoolElement.CODEC.encodeStart(
            RegistryOps.create(NbtOps.INSTANCE, level.registryAccess()), piece.getElement()).result();
        return encoded.isPresent() && encoded.get() instanceof CompoundTag tag
            ? tag.getString("location") : "";
    }

    static BlockPos world(PoolElementStructurePiece piece, BlockPos local) {
        return piece.getPosition().offset(StructureTemplate.transform(local, Mirror.NONE, piece.getRotation(), BlockPos.ZERO));
    }
}
