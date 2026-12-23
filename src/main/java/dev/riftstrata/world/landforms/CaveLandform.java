package dev.riftstrata.world.landforms;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.WorldGenRegion;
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

    private static final int CRYSTAL_MIN_Y = -45, CRYSTAL_MAX_Y = 17;
    private static final int MAX_FULL_MASK_TRIALS = 3;
    private static final int MASK_REJECTED = 0, MASK_ORIGINAL = 1, MASK_LEGACY_LIGHT_AIR = 2;

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        // Only the chunk decoration stage may cut terrain. Reject /place and any live-world feature call.
        if (!(ctx.level() instanceof WorldGenRegion level)) return false;
        int originalY = ctx.origin().getY();
        int lo = Math.max(CRYSTAL_MIN_Y, level.getMinBuildHeight() + 3);
        int hi = Math.min(CRYSTAL_MAX_Y, level.getMaxBuildHeight() - 7);
        if (hi < lo || originalY < lo || originalY > hi || lake) return false;
        var decorationCenter = level.getCenter();
        if (decorationCenter.x != (ctx.origin().getX() >> 4)
                || decorationCenter.z != (ctx.origin().getZ() >> 4)) return false;
        var centerChunk = level.getChunk(decorationCenter.x, decorationCenter.z);
        // BelowZeroRetrogen can reject part of the mask's writes even when its reads fit.
        // Leave marked upgrades and any known center structure starts/references untouched.
        if (centerChunk.isUpgrading() || centerChunk.isOldNoiseGeneration() || !centerChunk.getAllStarts().isEmpty()
                || !centerChunk.getAllReferences().isEmpty()) return false;
        int cx = (ctx.origin().getX() & ~15), cz = (ctx.origin().getZ() & ~15);
        int first = ctx.random().nextInt(4), height = hi - lo + 1, tried = 0;
        // The normal placement stream provides a random starting Y, and only a
        // bounded, local mouth probe searches the rest of its existing height band.
        BlockPos fallbackBase = null;
        int fallbackFacing = 0;
        candidateSearch:
        for (int dy = 0; dy < height; dy++) {
            var base = new BlockPos(cx, lo + (originalY - lo + dy) % height, cz);
            for (int i = 0; i < 4; i++) {
                int facing = (first + i) & 3;
                if (!hasMouth(level, base, facing)
                        || !validHost(level, at(base, facing, 8, 2, 6))
                        || !validHost(level, at(base, facing, 8, 1, 12))) continue;
                if (++tried > MAX_FULL_MASK_TRIALS) break candidateSearch;
                int gate = maskFit(level, base, facing);
                if (gate == MASK_ORIGINAL) return build(level, base, facing);
                if (gate == MASK_LEGACY_LIGHT_AIR && fallbackBase == null) {
                    fallbackBase = base;
                    fallbackFacing = facing;
                }
            }
        }
        // The historical solid-center-light route retains precedence throughout the original
        // three probes. Only after it fails may a fully guarded dry cavity use the side-rib lights.
        return fallbackBase != null && build(level, fallbackBase, fallbackFacing);
    }

    private static BlockPos at(BlockPos base, int facing, int x, int y, int z) {
        return switch (facing) {
            case 1 -> base.offset(15 - z, y, x);
            case 2 -> base.offset(15 - x, y, 15 - z);
            case 3 -> base.offset(z, y, 15 - x);
            default -> base.offset(x, y, z);
        };
    }

    private boolean validHost(WorldGenLevel level, BlockPos sample) {
        var biome = level.getBiome(sample);
        return lake ? biome.is(Biomes.LUSH_CAVES) || biome.is(Biomes.DRIPSTONE_CAVES)
            : biome.is(BiomeTags.IS_OVERWORLD);
    }


    private static int crown(int x, int z) {
        return CrystalRoomShape.originalCrown(x, z);
    }

    private static boolean cavity(int x, int y, int z) {
        if (y < 1 || x < 2 || x > 13 || z < 2) return false;
        if (z == 11) return x >= 7 && x <= 8 && y <= 3;
        return z <= 10 && y <= crown(x, z);
    }

    private static boolean basin(int x, int z) {
        return x >= 5 && x <= 10 && z >= 4 && z <= 8;
    }

    private static boolean dryStoneOrAir(WorldGenLevel level, BlockPos p) {
        var s = level.getBlockState(p);
        return s.getFluidState().isEmpty() && (s.isAir() || s.is(BlockTags.BASE_STONE_OVERWORLD));
    }

    private int maskFit(WorldGenLevel level, BlockPos base, int facing) {
        // Protect the terrain actually changed and the direct fluid-facing boundary.
        // Remote corners of the old rectangular envelope are no longer sampled.
        boolean legacyLightAir = false;
        for (int x = 1; x <= 14; x++) for (int z = 1; z <= 12; z++) {
            boolean chamberFloor = x >= 2 && x <= 13 && z >= 2 && z <= 10;
            boolean throatFloor = x >= 7 && x <= 8 && z == 11;
            if ((chamberFloor || throatFloor) && !rock(level, at(base, facing, x, 0, z))) return MASK_REJECTED;
            for (int y = 1; y <= 6; y++) {
                boolean cut = cavity(x, y, z);
                if (!cut && !cavity(x - 1, y, z) && !cavity(x + 1, y, z)
                        && !cavity(x, y + 1, z) && !cavity(x, y - 1, z)
                        && !cavity(x, y, z - 1) && !cavity(x, y, z + 1)) continue;
                BlockPos p = at(base, facing, x, y, z);
                // Keep supported crystal and light anchor positions safe to replace, not freestanding additions in a fissure.
                boolean crystal = (x == 3 || x == 12) && (z == 3 || z == 6 || z == 9) && y <= 2;
                boolean light = x == 8 && y == 4 && (z == 4 || z == 9);
                if (light) {
                    // Modern crystal rooms clear these old light cells. The optional lake still
                    // places its light here and continues to require original rock as before.
                    var cell = level.getBlockState(p);
                    if (!cell.getFluidState().isEmpty()) return MASK_REJECTED;
                    if (!cell.is(BlockTags.BASE_STONE_OVERWORLD)) {
                        if (lake || !cell.isAir()) return MASK_REJECTED;
                        legacyLightAir = true;
                    }
                } else if (crystal ? !rock(level, p) : !dryStoneOrAir(level, p)) return MASK_REJECTED;
            }
        }
        if (!lake) return legacyLightAir ? MASK_LEGACY_LIGHT_AIR : MASK_ORIGINAL;
        for (int x = 4; x <= 11; x++) for (int z = 3; z <= 9; z++) {
            if (!basin(x, z) && !basin(x - 1, z) && !basin(x + 1, z)
                    && !basin(x, z - 1) && !basin(x, z + 1)) continue;
            // Lowered sources need an intact bottom and all horizontal retaining sides,
            // including the cut beneath the walkable calcite exit step.
            for (int y = -3; y <= 0; y++) if (!rock(level, at(base, facing, x, y, z))) return MASK_REJECTED;
        }
        return MASK_ORIGINAL;
    }

    private static boolean hasMouth(WorldGenLevel level, BlockPos base, int facing) {
        // A natural two-wide, two-high dry mouth, with the old gallery's walkable floor untouched.
        for (int x = 7; x <= 8; x++) for (int z = 12; z <= 13; z++) {
            if (!dryAir(level, at(base, facing, x, 1, z))
                    || !dryAir(level, at(base, facing, x, 2, z))
                    || !rock(level, at(base, facing, x, 0, z))) return false;
        }
        return true;
    }

    private boolean build(WorldGenLevel level, BlockPos base, int facing) {
        boolean gallery = CrystalRoomShape.gallery(base.getX() >> 4, base.getZ() >> 4, base.getY());
        for (int x = 2; x <= 13; x++) for (int z = 2; z <= 10; z++) {
            int crown = lake ? crown(x, z) : CrystalRoomShape.crown(gallery, x, z);
            for (int y = 1; y <= crown; y++)
                level.setBlock(at(base, facing, x, y, z), Blocks.CAVE_AIR.defaultBlockState(), 2);
        }
        for (int x = 7; x <= 8; x++) for (int y = 1; y <= 3; y++)
            level.setBlock(at(base, facing, x, y, 11), Blocks.CAVE_AIR.defaultBlockState(), 2);

        // A paired pale mineral sill identifies the two-wide return throat from inside.
        // These are the existing verified stone supports, not the untouched natural gallery.
        for (int x = 7; x <= 8; x++)
            level.setBlock(at(base, facing, x, 0, 11), Blocks.CALCITE.defaultBlockState(), 2);

        for (int z = 3; z <= 9; z += 3) for (int x : new int[]{3, 12}) {
            level.setBlock(at(base, facing, x, 0, z), Blocks.CALCITE.defaultBlockState(), 2);
            int support = lake ? 1 : CrystalRoomShape.crystalBaseHeight(gallery, x, z);
            for (int y = 1; y <= support; y++)
                level.setBlock(at(base, facing, x, y, z), Blocks.AMETHYST_BLOCK.defaultBlockState(), 2);
            level.setBlock(at(base, facing, x, support + 1, z), Blocks.AMETHYST_CLUSTER.defaultBlockState()
                .setValue(AmethystClusterBlock.FACING, Direction.UP), 2);
        }
        for (int z : new int[]{4, 9}) {
            if (lake) level.setBlock(at(base, facing, 8, 4, z), Blocks.SHROOMLIGHT.defaultBlockState(), 2);
            else {
                // Both inset ribs and two existing-size lamps replace cells the old mask already cut.
                int x = CrystalRoomShape.lightWall(gallery, z);
                level.setBlock(at(base, facing, x, 0, z), Blocks.CALCITE.defaultBlockState(), 2);
                level.setBlock(at(base, facing, x, 1, z), Blocks.CALCITE.defaultBlockState(), 2);
                level.setBlock(at(base, facing, x, 2, z), Blocks.SHROOMLIGHT.defaultBlockState(), 2);
                level.setBlock(at(base, facing, x, 3, z), Blocks.TUFF.defaultBlockState(), 2);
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
