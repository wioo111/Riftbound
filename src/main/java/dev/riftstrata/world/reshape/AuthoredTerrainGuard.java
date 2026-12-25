package dev.riftstrata.world.reshape;

import dev.riftstrata.world.badlands.BadlandsProductionLateFeature;
import dev.riftstrata.world.lostvillage.LostVillageProductionLateFeature;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkStatus;

/**
 * Preserve terrain-adapted authored source after the center chunk has already
 * completed its final vanilla decoration. Only cross-chunk WorldGenRegion
 * writes may be denied, and only with an exact live immutable receipt for a
 * still-new ProtoChunk. Native gameplay, ordinary generation, old saves and
 * all coordinates outside that actual source retain the normal setter.
 */
public final class AuthoredTerrainGuard {
    private AuthoredTerrainGuard(){}
    /** Native OreFeature writes directly to a LevelChunkSection instead of
     * WorldGenRegion.setBlock. Invoke only after vanilla canPlaceOre has
     * executed, so no original random draw is skipped. */
    public static boolean denyOre(WorldGenLevel level,BlockPos pos,BlockState proposed){
        return level instanceof WorldGenRegion region&&deny(region,pos,proposed);
    }
    public static boolean deny(WorldGenRegion region,BlockPos pos,BlockState proposed){
        var center=region.getCenter();int x=pos.getX()>>4,z=pos.getZ()>>4;
        if((x==center.x&&z==center.z)||!Level.OVERWORLD.equals(region.getLevel().dimension()))return false;
        // Native WorldGenRegion.getChunk(..., false) only reads its supplied
        // in-memory chunk list; it never creates/loads a chunk or adds tickets.
        var target=region.getChunk(x,z,ChunkStatus.FEATURES,false);
        if(target==null)return false;
        return BadlandsProductionLateFeature.protectsExternalWrite(region.getLevel(),target,pos,proposed)
                ||LostVillageProductionLateFeature.protectsExternalWrite(region.getLevel(),target,pos,proposed);
    }
}
