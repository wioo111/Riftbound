package dev.riftbound.world.landforms;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Individual features compose small silhouettes in one chunk; no neighbor reads or queued fluid writes. */
final class LocalLandform extends Feature<NoneFeatureConfiguration> {
    enum Kind { GLOW, GROVE, RIFT, GLACIER, CASCADE, VENT, FLOAT }
    private final Kind kind;
    LocalLandform(Kind kind) { super(NoneFeatureConfiguration.CODEC); this.kind = kind; }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        BlockPos origin = ctx.origin();
        int x = origin.getX() & 15, z = origin.getZ() & 15, y = origin.getY();
        if (x < 5 || x > 10 || z < 5 || z > 10 || y - 3 < level.getMinBuildHeight()
                || y + 12 >= level.getMaxBuildHeight()) return false;
        if (!supported(level, origin)) return false;

        Map<BlockPos, BlockState> plan = new LinkedHashMap<>();
        switch (kind) {
            case GLOW -> {
                for (int n = -3; n <= 3; n += 3) {
                    paint(plan, origin.offset(n,0,0), Blocks.MOSS_BLOCK.defaultBlockState());
                    paint(plan, origin.offset(n,1,0), Blocks.OAK_LOG.defaultBlockState());
                    paint(plan, origin.offset(n,2,0), Blocks.SHROOMLIGHT.defaultBlockState());
                    paint(plan, origin.offset(n,3,0), Blocks.AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
                    paint(plan, origin.offset(n,2,1), Blocks.AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
                    paint(plan, origin.offset(n,2,-1), Blocks.AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
                }
            }
            case GROVE -> {
                for (int dy=0;dy<7;dy++) for(int dx=0;dx<2;dx++) for(int dz=0;dz<2;dz++)
                    paint(plan, origin.offset(dx,dy,dz), Blocks.DARK_OAK_LOG.defaultBlockState());
                for (int n=-3;n<=3;n++) {
                    int h = 3 - Math.abs(n);
                    for(int dy=0;dy<h;dy++) {
                        plan.putIfAbsent(origin.offset(n,dy,0),Blocks.ROOTED_DIRT.defaultBlockState());
                        plan.putIfAbsent(origin.offset(0,dy,n),Blocks.ROOTED_DIRT.defaultBlockState());
                    }
                }
                paint(plan,origin.offset(0,7,0),Blocks.MOSS_BLOCK.defaultBlockState());
            }
            case RIFT -> {
                for(int n=-3;n<=3;n++) for(int slope : new int[]{-1,1}) {
                    paint(plan,origin.offset(n,0,slope*2),Blocks.BLACKSTONE.defaultBlockState());
                    for(int dy=1;dy<= 1+Math.floorMod(n+slope,3);dy++)
                        paint(plan,origin.offset(n,dy,slope*2),Blocks.OBSIDIAN.defaultBlockState());
                    paint(plan,origin.offset(n,0,slope*3),Blocks.BASALT.defaultBlockState());
                }
            }
            case GLACIER -> {
                for(int n=-3;n<=3;n++) {
                    int h=2+Math.floorMod(n*2,4);
                    for(int dy=0;dy<h;dy++) {
                        paint(plan,origin.offset(n,dy,2),Blocks.PACKED_ICE.defaultBlockState());
                        if ((n&1)==0) paint(plan,origin.offset(n,dy,-2),Blocks.BLUE_ICE.defaultBlockState());
                    }
                }
            }
            case CASCADE -> {
                // Two-block clear-sided spring above a stepped dry calcite spillway.
                // Each source has a horizontal containment ring; bottom is solid tuff.
                for (int levelY = 1; levelY <= 2; levelY++) {
                    paint(plan, origin.offset(0,levelY,0), Blocks.WATER.defaultBlockState());
                    for (int d : new int[]{-1,1}) {
                        paint(plan,origin.offset(d,levelY,0),Blocks.GLASS.defaultBlockState());
                        paint(plan,origin.offset(0,levelY,d),Blocks.GLASS.defaultBlockState());
                    }
                }
                paint(plan, origin, Blocks.TUFF.defaultBlockState());
                for (int n=1;n<=3;n++)
                    paint(plan, origin.offset(n,0,0), Blocks.CALCITE.defaultBlockState());
            }
            case VENT -> {
                for(int n=-2;n<=2;n+=2) {
                    paint(plan,origin.offset(n,0,0),Blocks.MAGMA_BLOCK.defaultBlockState());
                    paint(plan,origin.offset(n,0,1),Blocks.BLACKSTONE.defaultBlockState());
                    paint(plan,origin.offset(n,1,1),Blocks.TUFF.defaultBlockState());
                }
            }
            case FLOAT -> {
                for(int n : new int[]{-3,2}) for(int dx=-1;dx<=1;dx++) for(int dz=-1;dz<=1;dz++)
                    if(Math.abs(dx)+Math.abs(dz)<=1) {
                        paint(plan,origin.offset(n+dx,8,dz),Blocks.STONE.defaultBlockState());
                        if(dx==0 && dz==0) {
                            paint(plan,origin.offset(n,7,0),Blocks.TUFF.defaultBlockState());
                            paint(plan,origin.offset(n,9,0),Blocks.MOSS_BLOCK.defaultBlockState());
                        }
                    }
            }
        }
        if (kind != Kind.FLOAT) {
            for (BlockPos p : plan.keySet())
                if (p.getY() == y && !supported(level, p)) return false;
        }
        for (BlockPos p : plan.keySet()) {
            var state = level.getBlockState(p);
            if (kind == Kind.VENT) {
                if (!state.is(Blocks.WATER) || !state.getFluidState().isSource()) return false;
            } else if (!state.isAir()) return false;
        }
        if (kind == Kind.VENT) {
            for (int n=-2;n<=2;n+=2) for(int h=1;h<=5;h++) {
                var fluid = level.getFluidState(origin.offset(n,h,0));
                if (!fluid.is(net.minecraft.tags.FluidTags.WATER) || !fluid.isSource()) return false;
            }
        }
        // Write containment first. Source blocks are inserted only after the basin walls exist.
        plan.forEach((p, state) -> { if (!state.is(Blocks.WATER)) level.setBlock(p, state, 2); });
        plan.forEach((p, state) -> { if (state.is(Blocks.WATER)) level.setBlock(p, state, 2); });

        return true;
    }

    private static boolean supported(WorldGenLevel level, BlockPos p) {
        var floor = level.getBlockState(p.below());
        return floor.is(BlockTags.BASE_STONE_OVERWORLD) || floor.is(BlockTags.DIRT)
            || floor.is(Blocks.GRAVEL) || floor.is(Blocks.SAND) || floor.is(Blocks.RED_SAND);
    }
    private static void paint(Map<BlockPos, BlockState> plan, BlockPos p, BlockState state) {
        plan.put(p, state);
    }
}
