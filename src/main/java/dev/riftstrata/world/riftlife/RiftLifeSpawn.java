package dev.riftstrata.world.riftlife;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

final class RiftLifeSpawn {
    private RiftLifeSpawn() {}

    static boolean loaded(Level level, AABB b) {
        return level.hasChunkAt(BlockPos.containing(b.minX,b.minY,b.minZ))
                && level.hasChunkAt(BlockPos.containing(b.minX,b.minY,b.maxZ))
                && level.hasChunkAt(BlockPos.containing(b.maxX,b.minY,b.minZ))
                && level.hasChunkAt(BlockPos.containing(b.maxX,b.minY,b.maxZ));
    }

    static boolean surface(EntityType<?> type, ServerLevelAccessor level, BlockPos pos) {
        return level.getLevel().dimension().location().toString().equals("riftstrata:far_rift")
                && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                && level.getFluidState(pos).isEmpty()
                && level.getFluidState(pos.above()).isEmpty();
    }
}
