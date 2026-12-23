package dev.riftstrata.world.echoes;

import dev.riftstrata.Riftstrata;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PoweredRailBlock;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** One confirmation for the final successful survival placement at a natural living waystation. */
@Mod.EventBusSubscriber(modid = Riftstrata.ID)
public final class RailwayRepairEcho {
    private static final ResourceLocation WAYSTATION = new ResourceLocation(Riftstrata.ID, "ancient_waystation");
    private static final String TEMPLATE = Riftstrata.ID + ":ancient/waystation_living_railway";
    private static final BlockPos GAP = new BlockPos(11, 2, 7);
    private static final BlockPos TORCH = new BlockPos(11, 2, 6);
    private static final BlockPos LAMP = TORCH.above();

    private RailwayRepairEcho() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlacement(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !Level.OVERWORLD.equals(level.dimension())
                || !(event.getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer
                || player.gameMode.getGameModeForPlayer() != GameType.SURVIVAL
                || !event.getBlockSnapshot().getReplacedBlock().isAir()) return;
        var placed = event.getPlacedBlock();
        boolean rail = placed.is(Blocks.POWERED_RAIL);
        if (!rail && !placed.is(Blocks.REDSTONE_TORCH)) return;
        var root = naturalRoot(level, event.getPos(), rail ? GAP : TORCH);
        if (root == null) return;
        // Only the second placement can enqueue confirmation; the lamp alone never proves the track is fixed.
        var counterpart = state(level, world(root, rail ? TORCH : GAP));
        if (rail ? !litTorch(counterpart) : !alignedGap(root, counterpart)) return;
        var server = level.getServer();
        // After the placement transaction and synchronous neighbor updates, even when another mod rolls it back.
        server.tell(new TickTask(server.getTickCount(), () -> confirm(level, root)));
    }

    private static void confirm(ServerLevel level, PoolElementStructurePiece root) {
        var gap = world(root, GAP);
        var lamp = state(level, world(root, LAMP));
        var gapState = state(level, gap);
        if (!repairLampLit(lamp)
                || !litTorch(state(level, world(root, TORCH)))
                || !alignedGap(root, gapState) || !gapState.getValue(PoweredRailBlock.POWERED)) return;
        for (int x = 2; x <= 22; x++) {
            if (x == 11) continue;
            var rail = state(level, world(root, new BlockPos(x, 2, 7)));
            if (rail == null) return;
            boolean booster = x == 2 || x == 6 || x == 17 || x == 22;
            if (booster) {
                if (!rail.is(Blocks.POWERED_RAIL) || rail.getValue(PoweredRailBlock.SHAPE) != axis(root)
                        || ((x == 6 || x == 17) && !rail.getValue(PoweredRailBlock.POWERED))) return;
            } else if (!rail.is(Blocks.RAIL) || rail.getValue(RailBlock.SHAPE) != axis(root)) return;
            if (rail.getValue(BlockStateProperties.WATERLOGGED)) return;
        }
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, gap.getX() + .5, gap.getY() + .3, gap.getZ() + .5,
            7, .26, .1, .26, .015);
        level.playSound(null, gap, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, .65f, .9f);
    }

    static boolean repairLampLit(BlockState state) {
        return state != null && state.is(Blocks.REDSTONE_LAMP) && state.getValue(BlockStateProperties.LIT);
    }

    private static boolean litTorch(BlockState state) {
        return state != null && state.is(Blocks.REDSTONE_TORCH) && state.getValue(BlockStateProperties.LIT);
    }

    private static boolean alignedGap(PoolElementStructurePiece root, BlockState state) {
        return state != null && state.is(Blocks.POWERED_RAIL) && state.getValue(PoweredRailBlock.SHAPE) == axis(root)
            && !state.getValue(BlockStateProperties.WATERLOGGED);
    }

    private static RailShape axis(PoolElementStructurePiece root) {
        return root.getRotation().rotate(Direction.EAST).getAxis() == Direction.Axis.X
            ? RailShape.EAST_WEST : RailShape.NORTH_SOUTH;
    }

    private static PoolElementStructurePiece naturalRoot(ServerLevel level, BlockPos target, BlockPos marker) {
        var structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(WAYSTATION);
        var chunks = level.getChunkSource();
        var current = chunks.getChunkNow(target.getX() >> 4, target.getZ() >> 4);
        if (structure == null || current == null) return null;
        var references = current.getReferencesForStructure(structure);
        if (references.size() > 8) return null;
        for (var it = references.iterator(); it.hasNext();) {
            long ref = it.nextLong();
            var origin = chunks.getChunkNow(ChunkPos.getX(ref), ChunkPos.getZ(ref));
            if (origin == null) continue;
            var start = origin.getStartForStructure(structure);
            if (start != null && start.isValid() && !start.getPieces().isEmpty()
                    && start.getPieces().get(0) instanceof PoolElementStructurePiece root
                    && target.equals(world(root, marker))
                    && TEMPLATE.equals(LoadedTemplateAnchor.templateId(level, root))) return root;
        }
        return null;
    }

    private static BlockPos world(PoolElementStructurePiece root, BlockPos relative) {
        return LoadedTemplateAnchor.world(root, relative);
    }

    private static BlockState state(ServerLevel level, BlockPos p) {
        if (!level.getWorldBorder().isWithinBounds(p)) return null;
        var chunk = level.getChunkSource().getChunkNow(p.getX() >> 4, p.getZ() >> 4);
        return chunk == null ? null : chunk.getBlockState(p);
    }
}
