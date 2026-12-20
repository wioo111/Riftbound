package dev.riftstrata;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Read-only, synchronous and post-impact. Never resolves a missing chunk or a block entity. */
final class LoadedSwipeSight implements BlockGetter {
    private final ServerLevel level;
    private boolean incomplete;

    private LoadedSwipeSight(ServerLevel level) { this.level=level; }

    static boolean visible(ServerLevel level, Entity actor, Vec3 from, Vec3 target) {
        var reader=new LoadedSwipeSight(level);
        var hit=reader.clip(new ClipContext(from,target,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,actor));
        return !reader.incomplete && hit.getType()==HitResult.Type.MISS;
    }

    static int chunk(int x) { return x >> 4; }

    @Override public BlockState getBlockState(BlockPos p) {
        var loaded=level.getChunkSource().getChunkNow(chunk(p.getX()),chunk(p.getZ()));
        if (loaded!=null) return loaded.getBlockState(p);
        incomplete=true;
        return Blocks.AIR.defaultBlockState();
    }
    @Override public FluidState getFluidState(BlockPos p) { return getBlockState(p).getFluidState(); }
    @Override public BlockEntity getBlockEntity(BlockPos p) {
        // Some custom shapes might request one. No immediate/queued creation,
        // or assumption that a shape that requested unavailable data is clear.
        incomplete=true;
        return null;
    }
    @Override public int getHeight() { return level.getHeight(); }
    @Override public int getMinBuildHeight() { return level.getMinBuildHeight(); }
}
