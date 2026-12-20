package dev.riftstrata.encounter;

import dev.riftstrata.Riftstrata;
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
        return nearest(level, pos, STRUCTURES, p -> p.getY() <= 48);
    }

    static BlockPos nearest(ServerLevel level, BlockPos pos, ResourceLocation[] ids, Predicate<BlockPos> allowed) {
        var chunks = level.getChunkSource();
        var chunk = chunks.getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null) return null;
        var structures = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        BlockPos best = null;
        double bestDistance = RANGE * RANGE;
        for (ResourceLocation id : ids) {
            var structure = structures.get(id);
            if (structure == null) continue;
            var refs = chunk.getReferencesForStructure(structure);
            if (refs.size() > MAX_REFERENCES) continue;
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
                    if (distance < 16 || distance >= bestDistance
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

    static void pulse(ServerLevel level, Player player, BlockPos target) {
        if (target == null || target.distSqr(player.blockPosition()) > RANGE * RANGE
                || level.getChunkSource().getChunkNow(target.getX() >> 4, target.getZ() >> 4) == null) return;
        var delta = net.minecraft.world.phys.Vec3.atCenterOf(target).subtract(player.getEyePosition()).normalize();
        var near = player.getEyePosition().add(delta.scale(1.1));
        level.sendParticles(ParticleTypes.POOF, near.x, near.y, near.z, 6, .22, .22, .22, .02);
        level.playSound(null, target, SoundEvents.DEEPSLATE_BREAK, SoundSource.AMBIENT, 1.75f, .65f);
    }
}
