package dev.riftstrata.encounter.crater;

import dev.riftstrata.Riftstrata;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegisterEvent;

/** Pregenerated visual story marker; runtime falling stars cannot call this mutation path. */
@Mod.EventBusSubscriber(modid = Riftstrata.ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class NaturalCrater extends Feature<NoneFeatureConfiguration> {
    public NaturalCrater() { super(NoneFeatureConfiguration.CODEC); }

    @SubscribeEvent public static void register(RegisterEvent event) {
        event.register(Registries.FEATURE, new ResourceLocation(Riftstrata.ID, "starfall_crater"), NaturalCrater::new);
    }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        if (!(context.level() instanceof WorldGenRegion level)
                || !level.getLevel().dimension().equals(Level.OVERWORLD)) return false;
        BlockPos origin = context.origin();
        int x = origin.getX(), z = origin.getZ(), y = origin.getY();
        var home = level.getCenter();
        if (home.x != x >> 4 || home.z != z >> 4 || !CraterFootprint.fitsChunk(x & 15, z & 15)
                || y <= level.getSeaLevel() + 1 || y >= level.getMaxBuildHeight()) return false;
        var chunk = level.getChunk(home.x, home.z);
        if (chunk.isUpgrading() || chunk.isOldNoiseGeneration()) return false;
        if (!chunk.getAllStarts().isEmpty() || !chunk.getAllReferences().isEmpty()) return false;

        // Normalize only after dimension, local edge, old-generation and structure guards.
        // WORLD_SURFACE_WG can include a harmless single surface layer.
        if (shortCover(level.getBlockState(origin.below()))) y--;
        if (y <= level.getSeaLevel() + 1 || y + 2 >= level.getMaxBuildHeight()) return false;
        origin = new BlockPos(x, y, z);

        // Entire seven-by-seven preflight before first write; no neighbor chunk is touched.
        for (int dx = -CraterFootprint.GUARD; dx <= CraterFootprint.GUARD; dx++) {
            for (int dz = -CraterFootprint.GUARD; dz <= CraterFootprint.GUARD; dz++) {
                BlockPos top = origin.offset(dx, -1, dz);
                BlockState cover = level.getBlockState(top.above());
                int surface = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, top.getX(), top.getZ());
                if ((!cover.isAir() && !shortCover(cover))
                        || (surface != y && (cover.isAir() || surface != y + 1))
                        || !level.isEmptyBlock(top.above(2))
                        || !natural(level.getBlockState(top)) || !natural(level.getBlockState(top.below()))
                        || !level.getBlockState(top.below()).isFaceSturdy(level, top.below(), Direction.UP)) return false;
            }
        }
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            if (!CraterFootprint.scar(dx, dz)) continue;
            BlockPos top = origin.offset(dx, -1, dz);
            // Only the scar can lose native short cover; the full guard stays untouched.
            if (shortCover(level.getBlockState(top.above())))
                level.setBlock(top.above(), Blocks.AIR.defaultBlockState(), 2);
            if (CraterFootprint.hollow(dx, dz)) {
                level.setBlock(top.below(), Blocks.COBBLED_DEEPSLATE.defaultBlockState(), 2);
                level.setBlock(top, Blocks.AIR.defaultBlockState(), 2);
            } else level.setBlock(top, Blocks.COARSE_DIRT.defaultBlockState(), 2);
        }
        return true;
    }

    private static boolean shortCover(BlockState state) {
        return !state.hasBlockEntity() && state.getFluidState().isEmpty()
                && (state.is(Blocks.GRASS) || state.is(Blocks.FERN)
                    || (state.is(Blocks.SNOW) && state.getValue(SnowLayerBlock.LAYERS) == 1));
    }

    private static boolean natural(BlockState state) {
        return state.getFluidState().isEmpty() && !state.hasBlockEntity()
            && (state.is(Blocks.DIRT) || state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.STONE) || state.is(Blocks.ANDESITE));
    }
}
