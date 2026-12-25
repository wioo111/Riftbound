package dev.riftstrata.world.abyss;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ProtoChunk;

/** Region-local finite inhabitant; uses the same exact native serialized-birth contract as sea districts. */
final class LargeWreckResident {
    private LargeWreckResident(){}
    static boolean populate(WorldGenRegion region,ProtoChunk supplied,ChunkPos root,ResourceLocation asset,BlockPos origin,Rotation rotation){
        return AbyssDistrictResidents.populateWreck(region,supplied,root,asset,origin,rotation);
    }
}
