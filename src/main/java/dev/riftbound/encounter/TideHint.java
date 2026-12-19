package dev.riftbound.encounter;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Follow bubbles toward an already loaded submerged vanilla wreck. No changes to air or blocks. */
final class TideHint {
    private static final ResourceLocation[] WRECK = {new ResourceLocation("minecraft", "shipwreck")};
    private TideHint() {}

    static boolean diving(Player player) {
        return player.isUnderWater() && player.getY() < player.level().getSeaLevel() - 5;
    }

    static BlockPos find(ServerLevel level, Player player) {
        if (!diving(player)) return null;
        return TremorHint.nearest(level, player.blockPosition(), WRECK,
            target -> wet(level, target) || wet(level, target.above()));
    }

    static boolean wet(ServerLevel level, BlockPos pos) { return level.getFluidState(pos).is(FluidTags.WATER); }

    static void pulse(ServerLevel level, Player player, BlockPos wreck) {
        var facing = Vec3.atCenterOf(wreck).subtract(player.getEyePosition()).normalize();
        var near = player.getEyePosition().add(facing.scale(1.2));
        var nearBlock = BlockPos.containing(near);
        var nearChunk = level.getChunkSource().getChunkNow(nearBlock.getX() >> 4, nearBlock.getZ() >> 4);
        if (nearChunk == null || !nearChunk.getFluidState(nearBlock).is(FluidTags.WATER)) return;
        level.sendParticles(ParticleTypes.BUBBLE, near.x, near.y, near.z, 7, .18, .19, .18, .025);
        level.playSound(null, wreck, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, SoundSource.AMBIENT, .85f, .7f);
    }
}
