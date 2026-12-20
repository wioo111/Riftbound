package dev.riftstrata.progression;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Vector3f;

final class LifeCrystalBlock extends Block {
    private static final VoxelShape SHAPE = box(2, 0, 4, 14, 14, 12);
    private static final DustParticleOptions SPARK = new DustParticleOptions(new Vector3f(.73f, .15f, .22f), .65f);

    LifeCrystalBlock(Properties properties) { super(properties); }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        var floor = pos.below();
        return level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return canSurvive(defaultBlockState(), context.getLevel(), context.getClickedPos()) ? defaultBlockState() : null;
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level,
                                  BlockPos pos, BlockPos neighborPos) {
        if (direction == Direction.DOWN && !canSurvive(state, level, pos)) return Blocks.AIR.defaultBlockState();
        return super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(6) == 0)
            level.addParticle(SPARK, pos.getX() + .25 + random.nextDouble() * .5, pos.getY() + .55,
                pos.getZ() + .4 + random.nextDouble() * .2, 0, .014, 0);
    }

    static final class CaveFeature extends Feature<NoneFeatureConfiguration> {
        CaveFeature(Codec<NoneFeatureConfiguration> codec) { super(codec); }

        @Override
        public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
            var level = context.level();
            var origin = context.origin();
            // Snap sampled air down to the floor, with a small bound on per-attempt work.
            var pos = origin.mutable();
            for (int i = 0; i < 6; i++, pos.move(Direction.DOWN)) {
                if (!level.getBlockState(pos).isAir() || level.canSeeSky(pos)) return false;
                var floor = level.getBlockState(pos.below());
                if (floor.is(Blocks.STONE) || floor.is(Blocks.DEEPSLATE) || floor.is(Blocks.TUFF)
                    || floor.is(Blocks.CALCITE) || floor.is(Blocks.MOSS_BLOCK) || floor.is(Blocks.CLAY)
                    || floor.is(Blocks.DRIPSTONE_BLOCK) || floor.is(Blocks.ANDESITE) || floor.is(Blocks.DIORITE)
                    || floor.is(Blocks.GRANITE)) {
                    var crystal = ProgressionContent.LIFE_BLOCK.get().defaultBlockState();
                    if (!crystal.canSurvive(level, pos) || !level.getBlockState(pos.above()).isAir()) return false;
                    setBlock(level, pos, crystal);
                    return true;
                }
            }
            return false;
        }
    }
}
