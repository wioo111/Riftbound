package dev.riftbound.world.landforms;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/** Chunk-internal underground alcove, connected to a preexisting dry gallery. */
final class CaveLandform extends Feature<NoneFeatureConfiguration> {
    private final boolean lake;

    CaveLandform(boolean lake) {
        super(NoneFeatureConfiguration.CODEC);
        this.lake = lake;
    }

    private static boolean rock(WorldGenLevel level, BlockPos p) {
        var state = level.getBlockState(p);
        return state.is(BlockTags.BASE_STONE_OVERWORLD) && state.getFluidState().isEmpty();
    }

    private static boolean dryAir(WorldGenLevel level, BlockPos p) {
        var state = level.getBlockState(p);
        return state.isAir() && state.getFluidState().isEmpty();
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        int y = ctx.origin().getY();
        if (y - 3 < level.getMinBuildHeight() || y + 6 >= level.getMaxBuildHeight()) return false;
        int cx = (ctx.origin().getX() & ~15), cz = (ctx.origin().getZ() & ~15);
        int first = ctx.random().nextInt(4);
        for (int i = 0; i < 4; i++) {
            int facing = (first + i) & 3;
            if (build(level, new BlockPos(cx, y, cz), facing, false))
                return build(level, new BlockPos(cx, y, cz), facing, true);
        }
        return false;
    }

    private static BlockPos at(BlockPos base, int facing, int x, int y, int z) {
        return switch (facing) {
            case 1 -> base.offset(15 - z, y, x);
            case 2 -> base.offset(15 - x, y, 15 - z);
            case 3 -> base.offset(z, y, 15 - x);
            default -> base.offset(x, y, z);
        };
    }

    private static int crystalCrown(boolean gallery, int x, int z) {
        if (gallery) return x >= 5 && x <= 10 ? 5 : (Math.abs(z - 6) <= 2 ? 4 : 3);
        int radius = Math.abs(2*x - 15) + Math.abs(2*z - 12);
        return radius < 10 ? 5 : (radius < 16 ? 4 : 3);
    }

    private boolean validHost(WorldGenLevel level, BlockPos sample) {
        var biome = level.getBiome(sample);
        return lake ? biome.is(Biomes.LUSH_CAVES) || biome.is(Biomes.DRIPSTONE_CAVES)
            : biome.is(BiomeTags.IS_OVERWORLD);
    }

    private boolean build(WorldGenLevel level, BlockPos base, int facing, boolean write) {
        // Y=0 is the shore/walk floor; open four blocks into the old cave, never create the old cave.
        if (!write) {
            // Reject biome-boundary bleed even when the placed feature's original anchor is valid.
            if (!validHost(level, at(base, facing, 8, 2, 6))
                    || !validHost(level, at(base, facing, 8, 1, 12))) return false;
            for (int x = 7; x <= 8; x++) for (int z = 12; z <= 13; z++) {
                if (!rock(level, at(base, facing, x, 0, z))) return false;
                for (int y = 1; y <= 2; y++)
                    if (!dryAir(level, at(base, facing, x, y, z))) return false;
            }
            for (int x = 1; x <= 14; x++) for (int z = 1; z <= 11; z++) {
                for (int y = lake ? -3 : 0; y <= 6; y++)
                    if (!rock(level, at(base, facing, x, y, z))) return false;
            }
            return true;
        }

        // Alternate a long vaulted gallery and a split crystalline fan. The walk corridor and
        // existing cave entry always stay open. No geometry extends past the original stone preflight.
        boolean gallery = ((((base.getX() >> 4) * 17) ^ (base.getZ() >> 4) ^ base.getY()) & 1) == 0;
        for (int x = 2; x <= 13; x++) for (int z = 2; z <= 10; z++) {
            int crown = lake
                ? (x == 2 || x == 13 || z == 2 || z == 10 ? 3 : 5)
                : crystalCrown(gallery, x, z);
            for (int y = 1; y <= crown; y++)
                level.setBlock(at(base, facing, x, y, z), Blocks.CAVE_AIR.defaultBlockState(), 2);
        }
        for (int x = 7; x <= 8; x++) for (int y = 1; y <= 3; y++)
            level.setBlock(at(base, facing, x, y, 11), Blocks.CAVE_AIR.defaultBlockState(), 2);

        for (int z = 3; z <= 9; z += 3) for (int side : new int[]{-1, 1}) {
            int x = side < 0 ? 3 : 12;
            int baseHeight = !lake && !gallery && ((z == 6) == (side < 0)) ? 2 : 1;
            level.setBlock(at(base, facing, x, 0, z), Blocks.CALCITE.defaultBlockState(), 2);
            for (int y = 1; y <= baseHeight; y++)
                level.setBlock(at(base, facing, x, y, z), Blocks.AMETHYST_BLOCK.defaultBlockState(), 2);
            level.setBlock(at(base, facing, x, baseHeight + 1, z), Blocks.AMETHYST_CLUSTER.defaultBlockState()
                .setValue(AmethystClusterBlock.FACING, Direction.UP), 2);
        }
        for (int z : new int[]{4, 9}) {
            if (lake) level.setBlock(at(base, facing, 8, 4, z), Blocks.SHROOMLIGHT.defaultBlockState(), 2);
            else {
                // Hide the solid vanilla light source in an exposed rib of the side wall, not
                // suspended above the trail. It lights in low graphics without rendering effects.
                int x = gallery ? 2 : (z == 4 ? 2 : 13);
                level.setBlock(at(base, facing, x, 3, z), Blocks.TUFF.defaultBlockState(), 2);
                level.setBlock(at(base, facing, x, 2, z), Blocks.SHROOMLIGHT.defaultBlockState(), 2);
                level.setBlock(at(base, facing, x, 1, z), Blocks.CALCITE.defaultBlockState(), 2);
                level.setBlock(at(base, facing, x, 0, z), Blocks.CALCITE.defaultBlockState(), 2);
            }
        }

        if (lake) {
            // Fill after carving. All horizontal neighbors at either water level are solid rock
            // or another basin source; the preflight also protects the rock floor below the basin.
            for (int x = 5; x <= 10; x++) for (int z = 4; z <= 8; z++) {
                level.setBlock(at(base, facing, x, -2, z), Blocks.WATER.defaultBlockState(), 2);
                level.setBlock(at(base, facing, x, -1, z), Blocks.WATER.defaultBlockState(), 2);
                level.setBlock(at(base, facing, x, 0, z), Blocks.CAVE_AIR.defaultBlockState(), 2);
            }
            // Walkable step one level above the basin floor, connected to the south bank.
            level.setBlock(at(base, facing, 8, -1, 8), Blocks.CALCITE.defaultBlockState(), 2);
        }
        return true;
    }
}
