package dev.riftstrata.world.crafts5;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

final class StarlightLamp extends Block {
    static final IntegerProperty LEVEL = IntegerProperty.create("level", 0, 15);
    StarlightLamp(Properties p) {
        super(p);
        registerDefaultState(stateDefinition.any().setValue(LEVEL, 0));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(LEVEL); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(LEVEL, context.getLevel().getBestNeighborSignal(context.getClickedPos()));
    }
    @Override public void neighborChanged(BlockState s, Level level, BlockPos pos, Block neighbor, BlockPos source, boolean moved) {
        if (level.isClientSide) return;
        int signal = level.getBestNeighborSignal(pos);
        if (s.getValue(LEVEL) != signal)
            level.setBlock(pos, s.setValue(LEVEL, signal), Block.UPDATE_CLIENTS);
    }
}
