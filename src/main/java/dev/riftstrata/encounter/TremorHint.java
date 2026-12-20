package dev.riftstrata.encounter;

import dev.riftstrata.Riftstrata;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import java.util.function.Predicate;

/** Direction to an existing underground point of interest. Reads loaded structure metadata only. */
final class TremorHint {
    private static final ResourceLocation[] STRUCTURES = {
        new ResourceLocation(Riftstrata.ID, "ancient_waystation"),
        new ResourceLocation(Riftstrata.ID, "corruption_rift"),
        new ResourceLocation(Riftstrata.ID, "crimson_nest")
    };
    private static final int MAX_REFERENCES = 8, MAX_PIECES = 64;
    private static final int RANGE = 24;
    private TremorHint() {}

    static BlockPos find(ServerLevel level, Player player) {
        BlockPos pos = player.blockPosition();
        if (pos.getY() > 48 || level.canSeeSky(pos)) return null;
        var chunks = level.getChunkSource();
        int cx = pos.getX() >> 4, cz = pos.getZ() >> 4;
        LevelChunk center = chunks.getChunkNow(cx, cz);
        if (center == null) return null;
        LevelChunk[] sources = new LevelChunk[9];
        sources[0] = center;
        int i = 1;
        for (int dz = -1; dz <= 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                if (dx != 0 || dz != 0) sources[i++] = chunks.getChunkNow(cx + dx, cz + dz);
            }
        }
        return nearest(level, pos, STRUCTURES, p -> p.getY() <= 48, sources);
    }

    static BlockPos nearest(ServerLevel level, BlockPos pos, ResourceLocation[] ids, Predicate<BlockPos> allowed) {
        var chunks = level.getChunkSource();
        var chunk = chunks.getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null) return null;
        // Tide keeps the original current-chunk-only path.
        return nearest(level, pos, ids, allowed, new LevelChunk[]{chunk});
    }

    private static BlockPos nearest(ServerLevel level, BlockPos pos, ResourceLocation[] ids,
                                    Predicate<BlockPos> allowed, LevelChunk[] sources) {
        var chunks = level.getChunkSource();
        var structures = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        BlockPos best = null;
        double bestDistance = RANGE * RANGE;
        for (ResourceLocation id : ids) {
            var structure = structures.get(id);
            if (structure == null) continue;
            LongSet refs;
            if (sources.length == 1) {
                refs = sources[0].getReferencesForStructure(structure);
                if (refs.size() > MAX_REFERENCES) continue;
            } else {
                var unique = new LongOpenHashSet(MAX_REFERENCES);
                boolean bounded = true;
                for (LevelChunk source : sources) {
                    if (source != null && !mergeReferences(unique, source.getReferencesForStructure(structure))) {
                        bounded = false;
                        break;
                    }
                }
                if (!bounded) continue;
                refs = unique;
            }
            for (var it = refs.iterator(); it.hasNext();) {
                long ref = it.nextLong();
                var root = chunks.getChunkNow(ChunkPos.getX(ref), ChunkPos.getZ(ref));
                if (root == null) continue;
                var start = root.getStartForStructure(structure);
                if (start == null || !start.isValid() || start.getPieces().size() > MAX_PIECES) continue;
                for (var piece : start.getPieces()) {
                    var box = piece.getBoundingBox();
                    BlockPos target = new BlockPos(
                        Mth.clamp(pos.getX(), box.minX(), box.maxX()),
                        Mth.clamp(pos.getY(), box.minY(), box.maxY()),
                        Mth.clamp(pos.getZ(), box.minZ(), box.maxZ()));
                    double distance = target.distSqr(pos);
                    if (!betterTarget(distance, bestDistance, target, best, sources.length != 1)
                            || !level.getWorldBorder().isWithinBounds(target)
                            || chunks.getChunkNow(target.getX() >> 4, target.getZ() >> 4) == null
                            || !allowed.test(target)) continue;
                    best = target;
                    bestDistance = distance;
                }
            }
        }
        return best;
    }

    static boolean betterTarget(double distance, double bestDistance, BlockPos target, BlockPos best, boolean neighboring) {
        return distance >= 16 && (distance < bestDistance
            || (neighboring && distance == bestDistance && best != null && target.compareTo(best) < 0));
    }

    /** At most the old eight distinct roots per structure, including duplicates across chunks. */
    static boolean mergeReferences(LongSet unique, LongSet refs) {
        if (refs.size() > MAX_REFERENCES) return false;
        for (var it = refs.iterator(); it.hasNext();) {
            long ref = it.nextLong();
            if (unique.size() == MAX_REFERENCES && !unique.contains(ref)) return false;
            unique.add(ref);
        }
        return true;
    }

    static void pulse(ServerLevel level, Player player, BlockPos target) {
        if (target == null || target.distSqr(player.blockPosition()) > RANGE * RANGE
                || level.getChunkSource().getChunkNow(target.getX() >> 4, target.getZ() >> 4) == null) return;
        var delta = net.minecraft.world.phys.Vec3.atCenterOf(target).subtract(player.getEyePosition()).normalize();
        var near = player.getEyePosition().add(delta.scale(1.1));
        level.sendParticles(ParticleTypes.POOF, near.x, near.y, near.z, 6, .22, .22, .22, .02);
        level.playSound(null, target, SoundEvents.DEEPSLATE_BREAK, SoundSource.AMBIENT, 1.75f, .65f);
    }
}
