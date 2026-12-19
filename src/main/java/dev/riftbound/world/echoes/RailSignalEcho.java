package dev.riftbound.world.echoes;

import dev.riftbound.Riftbound;
import java.util.LinkedHashMap;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.PoweredRailBlock;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** An audible/visible confirmation of real repaired railway state. No blocks or player edits are stored here. */
@Mod.EventBusSubscriber(modid = Riftbound.ID)
public final class RailSignalEcho {
    private static final ResourceLocation WAYSTATION = new ResourceLocation(Riftbound.ID, "ancient_waystation");
    private static final BlockPos WEST_BUTTON = new BlockPos(2, 2, 8), EAST_BUTTON = new BlockPos(22, 2, 8);
    private static final int MAX_PENDING = 4;
    // Only real button presses create entries. Server thread only; no persistent or recurring area scan.
    private static final WeakHashMap<ServerLevel, LinkedHashMap<BlockPos, Query>> PENDING = new WeakHashMap<>();

    private RailSignalEcho() {}

    private record Query(PoolElementStructurePiece root, boolean west, long checkAt) {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void click(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !Level.OVERWORLD.equals(level.dimension())
                || !(event.getEntity() instanceof ServerPlayer player) || player.isSpectator()
                || event.getHand() != InteractionHand.MAIN_HAND || event.getUseBlock() == Event.Result.DENY) return;
        BlockPos button = event.getPos();
        BlockState state = loadedState(level, button);
        if (state == null || !state.is(Blocks.STONE_BUTTON) || state.getValue(BlockStateProperties.POWERED)) return;
        var query = locate(level, button);
        if (query == null) return;
        var pending = PENDING.computeIfAbsent(level, k -> new LinkedHashMap<>());
        if (pending.size() < MAX_PENDING) pending.putIfAbsent(button.immutable(), query);
    }

    @SubscribeEvent public static void finishButtonTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) return;
        var pending = PENDING.get(level);
        if (pending == null) return;
        long now = level.getGameTime();
        for (var it = pending.entrySet().iterator(); it.hasNext();) {
            var entry = it.next();
            var query = entry.getValue();
            if (now < query.checkAt()) continue;
            it.remove();
            BlockState button = loadedState(level, entry.getKey());
            if (now != query.checkAt() || button == null || !button.is(Blocks.STONE_BUTTON)
                    || !button.getValue(BlockStateProperties.POWERED) || !complete(level, query)) continue;
            var marker = world(query.root(), new BlockPos(11, 2, 7));
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, marker.getX() + .5, marker.getY() + .22, marker.getZ() + .5,
                8, .36, .08, .36, .012);
            level.playSound(null, entry.getKey(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, .8f, .78f);
        }
        if (pending.isEmpty()) PENDING.remove(level);
    }

    private static boolean complete(ServerLevel level, Query query) {
        RailShape axis = query.root().getRotation().rotate(Direction.EAST).getAxis() == Direction.Axis.X
            ? RailShape.EAST_WEST : RailShape.NORTH_SOUTH;
        for (int x = 2; x <= 22; x++) {
            BlockState rail = loadedState(level, world(query.root(), new BlockPos(x, 2, 7)));
            if (rail == null || !rail.hasProperty(BlockStateProperties.WATERLOGGED)
                    || rail.getValue(BlockStateProperties.WATERLOGGED)) return false;
            if (x == (query.west() ? 2 : 22) || x == 6 || x == 17) {
                if (!rail.is(Blocks.POWERED_RAIL) || rail.getValue(PoweredRailBlock.SHAPE) != axis
                        || !rail.getValue(BlockStateProperties.POWERED)) return false;
            } else if (!(rail.is(Blocks.RAIL) && rail.getValue(RailBlock.SHAPE) == axis)
                    && !(rail.is(Blocks.POWERED_RAIL) && rail.getValue(PoweredRailBlock.SHAPE) == axis)) return false;
        }
        return true;
    }

    private static Query locate(ServerLevel level, BlockPos button) {
        var structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(WAYSTATION);
        var chunks = level.getChunkSource();
        var current = chunks.getChunkNow(button.getX() >> 4, button.getZ() >> 4);
        if (structure == null || current == null) return null;
        var refs = current.getReferencesForStructure(structure);
        if (refs.size() > 8) return null;
        for (var it = refs.iterator(); it.hasNext();) {
            long ref = it.nextLong();
            var origin = chunks.getChunkNow(ChunkPos.getX(ref), ChunkPos.getZ(ref));
            if (origin == null) continue;
            var start = origin.getStartForStructure(structure);
            if (start == null || !start.isValid() || start.getPieces().isEmpty()
                    || !(start.getPieces().get(0) instanceof PoolElementStructurePiece root)
                    || root.getBoundingBox().getYSpan() != 35) continue;
            if (button.equals(world(root, WEST_BUTTON))) return new Query(root, true, level.getGameTime() + 1);
            if (button.equals(world(root, EAST_BUTTON))) return new Query(root, false, level.getGameTime() + 1);
        }
        return null;
    }

    private static BlockPos world(PoolElementStructurePiece piece, BlockPos local) {
        return piece.getPosition().offset(StructureTemplate.transform(local, Mirror.NONE, piece.getRotation(), BlockPos.ZERO));
    }

    private static BlockState loadedState(ServerLevel level, BlockPos pos) {
        var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        return chunk == null ? null : chunk.getBlockState(pos);
    }
}
