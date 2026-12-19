package dev.riftbound.world.riftlife;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ServerLevelAccessor;

final class RiftLifeSpawn {
    private RiftLifeSpawn() {}

    static boolean surface(EntityType<?> type, ServerLevelAccessor level, BlockPos pos) {
        return level.getLevel().dimension().location().toString().equals("riftbound:far_rift")
                && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                && level.getFluidState(pos).isEmpty()
                && level.getFluidState(pos.above()).isEmpty();
    }
}
